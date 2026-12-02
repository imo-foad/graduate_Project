# Android Phase 0 — application foundation

Scope: the shared foundation for the native Android client. No product feature screen, no
authentication request, no backend change. Visual tokens are documented separately in
[`ANDROID_DESIGN_SYSTEM.md`](ANDROID_DESIGN_SYSTEM.md).

## 1. Initial inventory (what existed before this phase)

| Area | State found | Consequence |
| --- | --- | --- |
| Android root | `android/` with a single `:app` module, Gradle 9.5 wrapper, AGP 9.3.1, Kotlin 2.4.21, Compose BOM 2026.11.01, `compileSdk 37.1`, `minSdk 26`, `targetSdk 37`, Java 17 | Kept unchanged; no new modules, no version upgrades |
| App module | `settings.gradle.kts`, root + app `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, manifest with `supportsRtl` | Extended, not replaced |
| Compose UI | `MainActivity` + a single `Text(stringResource(R.string.app_name))` smoke screen | Replaced by the navigation host; the brand title is still rendered so the existing launch test keeps passing |
| Theme | `lightColorScheme()`/`darkColorScheme()` Material defaults | Replaced by the extracted brand theme |
| Navigation | `AppRoutes` object with ten route constants, no `NavHost` | Extended with argument patterns, typed destinations and a real graph |
| Network | `SupabaseHttpClientFactory` (Ktor 3.6.2 + OkHttp + JSON, `expectSuccess = false`), `SupabaseConfig` from `BuildConfig` | Extended with timeouts, auth-header plugin, result/error mapping, injectable engine |
| Security | `core/security` empty | Implemented (§5) |
| Localization | `values/strings.xml` with `app_name` only; no Arabic resources | Implemented (§7) |
| Design system | No tokens, no shared components; brand colours and fonts not applied | Implemented (§8) |
| Tests | `SupabaseConfigTest` (JVM), `AlumniConnectLaunchTest` (instrumentation) | Kept; new JVM suites added |
| Backend docs | `docs/openapi.yaml`, `docs/ANDROID_INTEGRATION.md`, `docs/PRODUCT_DECISIONS.md` | Read, not modified |
| Design source | `Alumni_Connect_AI_redesign.html` (attachment, not in the repository) | Read in full; tokens extracted (§8, design-system doc) |
| Assets | Logo and campus image embedded as base64 data URIs; other icons inline SVG | Original PNG/JPEG bytes extracted into `drawable-nodpi`; only required back-arrow SVG implemented as a vector |

Compatibility problems found: none that required a dependency change. The only additions are two
**test-only** libraries (`kotlinx-coroutines-test`, `ktor-client-mock`) at versions compatible with
the existing Kotlin/Ktor baseline. No production dependency was added: secure storage uses the
platform Keystore directly, preferences use `SharedPreferences`, and dependency injection is a manual
container.

## 2. Architecture

```
android/app/src/main/java/com/alumniconnect/ai/
├── AlumniConnectApplication.kt   # owns AppContainer
├── AlumniConnectApp.kt           # language → theme → navigation
├── MainActivity.kt               # single activity, appcompat-free
├── core/
│   ├── common/                   # AppResult, dispatchers
│   │   └── error/                # AppError, mappers, localized message ids
│   ├── designsystem/             # tokens + shared components + previews
│   ├── di/                       # manual composition root
│   ├── localization/             # language model, resolver, preference, provider
│   ├── navigation/               # routes, typed destinations, NavHost, placeholder screen
│   ├── network/                  # SupabaseConfig, ApiClient, auth header plugin, token provider
│   ├── security/                 # Keystore cipher, token store abstraction + implementation
│   └── theme/                    # AlumniConnectTheme over the design tokens
├── data/
│   ├── dto/                      # ApiErrorBody (documented backend error shapes)
│   ├── remote/                   # SupabaseHttpClientFactory
│   └── repository/               # DefaultSessionRepository
├── domain/
│   ├── model/                    # AccountTokens, SessionState
│   └── repository/               # SessionRepository contract
└── feature/                      # empty placeholders for later phases
```

Layering rules: `domain` has no Android dependency; `data` depends on `domain` and `core`; Compose
code lives in `core`/`feature` and never performs I/O. One module only — a multi-module split would
add build time and indirection with no current benefit.

## 3. Navigation

- Routes live in `AppRoutes` (single registry, no string literals in screens):
  `auth/sign-in`, `auth/register`, `auth/email-confirmation`, `feed`, `bookmarks`, `opportunities`,
  `profile`, `company`, `notifications`, `admin`, plus `opportunities/{opportunityId}`.
- `AppDestinations` provides typed destinations so callers build routes through the compiler instead
  of free text.
- `AppNavHost` registers every route. Argument routes use `navArgument` with `NavType.StringType`;
  argument values are path-encoded (`encodePathSegment`) so a value containing `/` or a space cannot
  break the route.
- Back handling: `navController.navigateUp()` from the shared top bar; system back is handled by
  Navigation Compose.
- `startDestination` is a parameter (default `feed`). Phase 1 decides between the auth graph and the
  authenticated graph; nothing else needs to change.
- The development-only design system showcase has one route, `debug/design-system`. It is registered by
  `AppNavHost` only when `showDesignSystemShowcase` is `true`, and that parameter defaults to
  `BuildConfig.DEBUG`: the route is absent from the release navigation graph rather than hidden inside a
  screen. No production screen links to it.
- Only placeholder destinations exist: they verify registration, navigation, back stack and argument
  passing. No login, profile, jobs, CV or social screen was built.

## 4. Session model

- `AccountTokens` (domain): `accessToken`, optional `refreshToken`, absolute
  `expiresAtEpochSeconds`, `tokenType`; `expiryState(now, skew = 30 s)` returns `Valid`,
  `Expired` or `Unknown`, and `isExpired` treats `Unknown` like `Expired` so a token whose expiry
  cannot be trusted is never sent.
- `AuthSessionResponse` (data DTO) follows the Supabase Auth token-response contract:
  `access_token`, `refresh_token`, `expires_in` (a duration) and `expires_at` (an absolute timestamp).
  The absolute `expires_at` is used as is; `expires_in` is converted to an absolute deadline at the
  moment the response is received, using the injectable clock. Missing or non-positive values are mapped to
  `null` (an explicit `Unknown` expiry) instead of an invented deadline.
- `AppClock` (core/common) is the only time source for expiry decisions. Production uses
  `SystemAppClock`; tests inject a fixed clock, so no test depends on the real wall clock.
- `SessionState`: `SignedOut` | `Authenticated(tokens)` | `RefreshRequired(tokens)`; exposed as a
  `StateFlow` from `SessionRepository`, so future screens observe session changes without polling.
- An expired access token with a usable refresh token restores as `RefreshRequired`, **not** signed out,
  and its persisted refresh token is kept. Phase 1 adds the actual refresh request; until then no access
  token is sent, so a protected request fails as
  `AppError.Unauthorized` instead of using stale credentials.
- `SessionRepository`: `restore()`, `save(tokens)`, `clear()`, `currentAccessToken()`; state and
  storage operations are serialised with a `Mutex` so a clear cannot race a save and leave a stale
  token on disk. `currentAccessToken()` re-checks expiry on every call and returns `null` (moving the
  state to `RefreshRequired` or `SignedOut`) rather than an expired token.
- Storage failures are treated as *signed out*, never as a usable session. No authentication,
  registration, refresh or logout UI is implemented — Phase 1 owns that.

## 5. Secure token storage

```
AccountTokens → kotlinx JSON → AES/GCM/NoPadding (Android Keystore key) → Base64 → SharedPreferences(alumni_connect_secure)
```

- `SecretCipher` abstraction; production implementation `KeystoreSecretCipher` uses the platform
  `KeyGenerator` with `KeyGenParameterSpec` (AES-256, GCM, `ENCRYPTION_PADDING_NONE`,
  `setRandomizedEncryptionRequired(true)`). No custom cryptography.
- Payload layout: `[12-byte IV][ciphertext+tag]`; a fresh IV per write.
- Tokens are never stored in plaintext and never logged. Ordinary preferences live in a different
  file (`alumni_connect_user`) and hold only the language choice.
- Failure handling: invalid Base64, failed decryption (`AEADBadTagException`), invalidated key
  (`KeyPermanentlyInvalidatedException`) or unreadable JSON clear the corrupted entry and surface
  `SecureStorageException` → `AppError.SecureStorage` → signed out. A key that was permanently
  invalidated is deleted so it can be regenerated safely.
- `save` and `remove` use `SharedPreferences.commit()` and fail loudly if the write is rejected,
  instead of pretending the session was persisted or cleared.
- `clear()` reports failures: it signs the in-memory session out first, deletes the persisted envelope,
  and also invalidates the Keystore key (deleting the alias). Invalidation stays necessary because a
  failed removal would otherwise leave a ciphertext that the same key can still decrypt after a restart.
  Any failure is propagated to the caller; nothing is suppressed.
- Tests cover round-trip, plaintext absence, missing value, corruption, cipher failure, write failure,
  removal failure, key invalidation (including when removal fails), restart after a successful logout,
  restart after a failed cleanup, and rejection of an empty access token.
- The real Keystore path is device-only and is covered by the instrumentation suite
  `KeystoreCredentialStoreTest`: a real application context, a generated AES-GCM Keystore key, a unique
  test key alias and an isolated preferences file, with the preferences and alias removed after each test.
  No real user token is used.

## 6. Networking

`SupabaseHttpClientFactory` is the only HTTP client construction point (Ktor + OkHttp, JSON via
kotlinx.serialization).

- Base URL: `SupabaseConfig` from `BuildConfig.SUPABASE_URL` / `SUPABASE_ANON_KEY` (Gradle property or
  environment variable). Missing values still compile; the client simply has no base URL.
- Timeouts: connect 15 s, request 30 s, socket 30 s.
- `expectSuccess = false`: every non-2xx response is turned into `AppResult.Failure(AppError)` by
  `ApiClient`/`executeApiCall`, including a parsed backend error code and `Retry-After`.
- `AuthHeaderPlugin` adds `apikey` to every request and `Authorization: Bearer <token>` when
  `AccessTokenProvider` returns one. An explicit `Authorization` header set by a caller is preserved.
  Token refresh is intentionally absent (Phase 1); the plugin reads the provider per request, so
  refresh can be added without changing call sites.
- No logging plugin is installed at all, so headers and bodies cannot leak into logcat.
- `CancellationException` is rethrown, never mapped to an error.
- Only the public anon key is present; no service-role key, database password or AI key exists in the
  Android project.

## 7. Errors

`AppError` distinguishes: no internet, DNS failure, connection timeout, server unavailable,
400/422 validation, 401 unauthorized, 403 forbidden, 404 not found, 409 conflict, 429 rate limiting
(with retry delay), 5xx server errors, malformed/unparsable responses, secure-storage failure and
unknown.

- `ErrorMapper` maps transport/serialization exceptions; `HttpStatusMapper` maps status codes plus the
  documented `ApiErrorBody` shapes (Edge Functions, PostgREST, GoTrue).
- Backend `message` text is **not** carried into the error model — only stable codes — so internal
  details cannot reach the UI.
- `AppError.messageRes()` maps each case to a translated string; Turkish/Arabic/English text lives in
  resources, not in the technical layer.
- `AppErrorView` renders the localized message and an optional retry action.

## 8. Localization and RTL

- Languages: Arabic (`ar`, RTL) and English (`en`, LTR). Resources:
  `res/values/strings.xml` (English, default) and `res/values-ar/strings.xml` (Arabic).
- No user-facing string is hardcoded in Kotlin; shared components receive text from the caller, and
  error strings resolve through resources.
- `LanguagePreferences` persists the choice (`null` = follow the system). `LanguageResolver` order:
  saved preference → first supported system locale → English.
- `AppLocalization` builds a locale-specific `Configuration`/`Context`, provides it through
  `LocalAppResources`, sets `LocalLayoutDirection` from the language and exposes `appString()`.
  This avoids adding AppCompat and changes language instantly without restarting the app.
- RTL correctness: direction-aware padding, auto-mirrored back icon, Material 3 components inherit the
  provided direction. The `values-ar` locale also forces RTL at the resource level, so Arabic strings
  keep correct bidi behaviour even on an English device.
- Tests: `LanguageResolverTest` (preference precedence, regional variants, fallback, direction, tags)
  and `StringResourceParityTest` (key parity, no empty values, Arabic values are actually Arabic).

## 9. Dependencies

Production (unchanged baseline): Compose BOM 2026.11.01 (UI, Material 3, tooling preview), Activity
Compose, Lifecycle runtime/viewmodel Compose, Navigation Compose, Ktor client (core, OkHttp,
content-negotiation, kotlinx-json), kotlinx-serialization-json.

Added for tests only:

| Library | Version | Why |
| --- | --- | --- |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | 1.11.0 | Deterministic `runTest`/test dispatchers for suspend storage and session tests |
| `io.ktor:ktor-client-mock` | same as Ktor (3.6.2) | Verify base URL resolution and auth headers without network calls |

Deliberately not added: Hilt/Dagger, AppCompat, DataStore, Retrofit, a HTTP logging interceptor,
`androidx.security:security-crypto` (the Keystore API is used directly and is maintained).

## 10. Local setup, build and tests

Requirements: JDK 17+, Android SDK platform 37.1, build tools 36.0.0.

```bash
cd android
# optional client configuration (public values only)
export SUPABASE_URL="https://YOUR_PROJECT.supabase.co"
export SUPABASE_ANON_KEY="YOUR_PUBLIC_ANON_KEY"

./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease :app:lintRelease
```

Instrumentation needs an emulator/device. The Android Client CI workflow runs both
`:app:connectedDebugAndroidTest` and `:app:connectedReleaseAndroidTest` on an Android 30 Google APIs
x86_64 emulator. The Release instrumentation invocation selects `ANDROID_TEST_BUILD_TYPE=release` and
uses the runner's temporary debug signing config only to install the non-debuggable test APK; this key
is never used for a distributed build. The build job also assembles and lints the release variant. Locally:

```bash
cd android
./gradlew :app:connectedDebugAndroidTest
./gradlew -PANDROID_TEST_BUILD_TYPE=release :app:connectedReleaseAndroidTest
```

Unit suites:

| Suite | Covers |
| --- | --- |
| `SupabaseConfigTest` (existing) | configuration completeness and URL normalisation |
| `SupabaseHttpClientTest` | base URL resolution, anon key, bearer token, explicit header, per-request provider |
| `HttpStatusMapperTest` | status → error mapping, codes, `Retry-After` precedence |
| `ErrorMapperTest` | exception → error mapping, wrapped errors |
| `ApiErrorBodyTest` | documented error body shapes and malformed bodies |
| `EncryptedTokenStoreTest` | encryption round-trip, no plaintext, corruption, failures |
| `DefaultSessionRepositoryTest` | restore/save/clear, reactive state, failure safety |
| `LanguageResolverTest` | preference precedence, fallback, RTL flags, tags |
| `StringResourceParityTest` | Arabic/English resource parity |
| `AppNavigationRoutesTest` | route registry, unique routes, argument encoding, typed destinations |

## 11. Security considerations

- Only the public anon key is compiled into the app; privileged Supabase secrets remain backend-only.
- Tokens are encrypted with a non-exportable Keystore key; the app never implements its own crypto.
- No token, header or body is logged; no logging plugin exists.
- `android:allowBackup="false"`, `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`
  exclude the encrypted credential file from cloud backup and device-to-device transfer.
- In-app language switching requires App Bundle language splits to be disabled
  (`bundle { language { enableSplit = false } }`); otherwise Arabic resources may be missing at
  runtime on a device whose language split excluded them.
- `BuildConfig` values come from Gradle properties/environment variables, never from committed files.
- Network calls are explicit about authentication: no global token means a signed-out request cannot
  accidentally use a stale token.

## 12. Out of scope in this phase

Authentication screens and calls, registration, email confirmation, OTP, refresh, logout UI, graduate
profiles, career history, opportunities, applications, CV upload/parsing, AI recommendations,
notifications UI and the social feed. Backend code, migrations, OpenAPI and backend CI workflows were
not modified; the Android Client CI workflow is defined in `.github/workflows/android-client.yml`.

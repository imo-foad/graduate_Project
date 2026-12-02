# Alumni Connect AI — Android application

Native Android client for Alumni Connect AI, built with Kotlin and Jetpack Compose. It consumes the
existing Supabase backend in this repository; it does not modify it.

Phase 0 delivers the application foundation only: structure, navigation, secure session storage,
networking, unified errors, Arabic/English localization, RTL/LTR support and the shared design system
extracted from the approved UI design. Feature screens are not part of this phase.

- Foundation and architecture: [`../docs/ANDROID_PHASE0_FOUNDATION.md`](../docs/ANDROID_PHASE0_FOUNDATION.md)
- Design system and extracted brand identity: [`../docs/ANDROID_DESIGN_SYSTEM.md`](../docs/ANDROID_DESIGN_SYSTEM.md)
- Backend contract: [`../docs/ANDROID_INTEGRATION.md`](../docs/ANDROID_INTEGRATION.md), [`../docs/openapi.yaml`](../docs/openapi.yaml)

## Technology baseline

- Kotlin, native Android, Jetpack Compose, Material 3.
- Navigation Compose, Kotlin Coroutines/Flow.
- Ktor client (OkHttp engine) + kotlinx.serialization for the documented Supabase contracts.
- Android Keystore (AES-GCM) for credential encryption; `SharedPreferences` for the encrypted blob and
  for the non-sensitive language preference.
- Manual dependency container (`core/di`) — no annotation processor.
- No XML screen layouts, no WebView UI, no Flutter.

## Open the project

Open the `android/` directory in Android Studio (the directory containing `settings.gradle.kts`).
Do not open the repository root as an Android Studio project.

Requirements:

- JDK 17 or newer.
- Android SDK platform 37, minor API level 1.
- Android SDK Build Tools 36.0.0 or newer.
- Internet access on the first Gradle sync.

## Build and verification

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Everything CI runs:

```bash
./gradlew --no-daemon --stacktrace \
  :app:assembleDebug \
  :app:testDebugUnitTest \
  :app:lintDebug \
  :app:assembleRelease \
  :app:lintRelease
```

Instrumentation tests require an emulator or device:

```bash
./gradlew :app:connectedDebugAndroidTest
./gradlew -PANDROID_TEST_BUILD_TYPE=release :app:connectedReleaseAndroidTest
```

They cover the real Android Keystore AES-GCM store, navigation (including argument passing and system
back), original brand asset packaging, the debug-only design system showcase and English/Arabic RTL/LTR
switching. CI runs the instrumentation suite against both Debug and Release on an Android 30 emulator.
The Release test uses the runner-generated debug signing config solely for CI installation; it is not a
production signing configuration or a distributable APK.

## Development-only design system showcase

`DesignSystemShowcase` renders the extracted colours, typography, components and both layout directions.
It is registered at the route `debug/design-system` only when `BuildConfig.DEBUG` is true
(`AppNavHost(showDesignSystemShowcase = BuildConfig.DEBUG)`), so it does not exist in the release
navigation graph. No production screen links to it.

## Supabase client configuration

Only the public project URL and anon/publishable key are used. Provide them as Gradle properties or
environment variables; never commit them:

```bash
export SUPABASE_URL="https://YOUR_PROJECT.supabase.co"
export SUPABASE_ANON_KEY="YOUR_PUBLIC_ANON_KEY"
./gradlew :app:assembleDebug
```

Gradle properties with the same names take precedence over environment variables. If the values are
omitted the project still compiles and the client reports an incomplete configuration to the
application layer.

Never place a Supabase `service_role` key, database password, provider secret, signing secret or real
user credential in the Android project or APK. The anon key is public client configuration, not an
authorization bypass; backend RLS and authenticated JWTs remain authoritative.

## Package layout

- `core/`: common result/error model, design system, dependency container, localization, navigation,
  networking, security, theme.
- `data/`: remote client, DTOs, repository implementations.
- `domain/`: models and repository contracts.
- `feature/`: placeholder packages for later phases (no product UI implemented).
- `src/test/`: JVM unit tests.
- `src/androidTest/`: device/emulator instrumentation tests.

## Fonts and licences

IBM Plex Sans Arabic, IBM Plex Mono (SIL OFL 1.1) and Noto Naskh Arabic (SIL OFL 1.1) are bundled in
`app/src/main/res/font`. Licence texts are in [`licenses/`](licenses).

## Original brand image resources

The original embedded images from the approved UI HTML are preserved byte-for-byte in
`app/src/main/res/drawable-nodpi/`:

- `alumni_connect_logo.png` — 182 × 154 px, RGBA.
- `alumni_connect_campus.jpg` — 860 × 342 px, RGB.

Use `R.drawable.alumni_connect_logo` and `R.drawable.alumni_connect_campus` from Compose screens.
They are assets only; Phase 0 does not add a splash or product screen.

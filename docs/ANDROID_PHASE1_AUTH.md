# Android Phase 1 — Graduate Authentication

## Scope and dependency

This implementation adds the Android authentication and account-lifecycle layer on top of the Phase 0 foundation. It does not change Supabase migrations, Edge Functions, RLS, OpenAPI, or any backend contract. It does not implement Profile, career history, opportunities, applications, training, waitlists, bookmarks, CV, recommendations, notifications, or Social Feed.

The Phase 0 foundation is merged into `main`. Phase 1 is a separate feature branch and a separate pull request based on that merged foundation; it must not be merged until its own CI and review pass.

## HTML source and visual contract

The Compose screens were built from the supplied Alumni Connect AI HTML mock-up (screens 1–4: Start, Login, Create Account, Check Your Email), including the embedded assets.

| Token | Value |
| --- | --- |
| Navy | `#12275C` |
| Gold | `#F2B51F` |
| Main canvas | `#FAFBFD` |
| Outer canvas | `#FAF9F5` |
| Info background | `#E6ECF8` |
| Info foreground | `#2A3A6A` |
| Field border | `#D5DBE8` |
| Secondary label | `#6B7590` |
| Placeholder | `#9AA3B8` |
| Frame border | `#CFD5E3` |
| Error | `#E5472B` |

The HTML artboard is 340 × 700 CSS pixels. The Compose frame uses the matching 340 × 700 dp artboard and scrolls vertically on smaller screens. Login uses a 48 dp navy top bar, 26 dp wave section, 104 dp logo, 44 dp rounded inputs, 46 dp primary action, and 112 dp lower building photo. Registration and confirmation use a 78 dp header, the gold-edged wave, and the smaller 40 dp field treatment. Cairo variable TTF is bundled with the SIL Open Font License 1.1. IBM Plex Sans Arabic from the Phase 0 design system is the fallback family. The institution logo and campus photo are reused from the Phase 0 drawable resources; their content matches the HTML-embedded logo and building images byte-for-byte.

The page direction follows the selected app language. Email, phone, password, and synthetic demo-code inputs are explicitly LTR even when the surrounding screen is RTL.

## Architecture

- `feature/auth/domain`: registration and identity models, input validation, safe callback parser, and the auth repository contract.
- `feature/auth/data`: Supabase request/response DTOs and `DefaultAuthRepository`.
- `feature/auth/presentation`: `AuthViewModel`, one-shot navigation events, immutable Compose UI state, and the four authentication screens plus the authenticated/recovery placeholders.
- `core/network`: the shared public `apikey` header remains in use. A session Bearer token is excluded from the password grant, refresh-token grant, and public registration request. An explicit Bearer token is retained for finalization.
- `core/security` and `domain/repository/SessionRepository`: the existing Phase 0 encrypted token envelope and Android Keystore key continue to own persistence. Phase 1 does not introduce another token store.

No business rules live in Composables. The ViewModel performs validation and coordinates use cases through `AuthRepository`; the repository owns HTTP and session transitions.

## Registration and confirmation contract

Registration is sent to `POST /functions/v1/register` with `email`, optional `phone`, `password`, `full_name`, and `synthetic_id`. `resend_confirmation: true` is included only after the user explicitly taps Resend. Client validation mirrors the current contract: full name 2–200 characters, email at most 254 characters, password 10–128 characters, optional E.164 phone, and a synthetic identifier matching `SYNTH-[A-Z0-9]+(-[A-Z0-9]+)*` with a maximum length of 48.

The synthetic identity is demo registry data only. The app never generates it, never uses it as a login identifier, never asks for a real national ID, and never persists or logs the raw value. The registration tuple needed for an explicit retry/resend remains in ViewModel memory only and is cleared after finalization, logout, or ViewModel destruction.

A `202 PENDING_EMAIL_VERIFICATION` is shown as a request to check email, not proof that an email was delivered. `email_delivery=UNCONFIRMED` is deliberately mapped to an unconfirmed domain state. The initial request consumes one of the five total confirmation attempts; four remain for explicit resends. The UI applies the 60-second cooldown and also respects a backend `retry_after_seconds` response. No automatic resend or retry is performed.

The error mapper keeps stable backend codes for UI decisions and maps them to localized Arabic/English copy. It does not show raw exception messages or response bodies.

## Callback and finalization

The existing Supabase project configuration and Android manifest do not currently declare a canonical app callback/redirect URI. The app therefore does **not** invent a URI, register a speculative intent filter, or claim that email links can already reopen the Android app. This remains an external release blocker until the project owner configures and approves the redirect URI.

The callback parser accepts the documented token-return form (access token and refresh token in the callback fragment) and recognizes a PKCE authorization code separately. PKCE is reported as not configured; it is not falsely treated as a completed session. When the redirect is approved, configure the exact same URI in all required places:

1. Supabase Auth redirect URL allow-list (and Site URL where required by the project).
2. Set the non-secret Gradle property or environment variable `SUPABASE_AUTH_REDIRECT_URL` to that exact canonical URI. It defaults to blank, so MainActivity ignores every incoming URI until configured.
3. The registration/confirmation redirect destination used by the backend's Supabase signup flow.
4. The Android activity intent filter (scheme, host, and path must exactly match the approved URI). For HTTPS App Links, also configure domain verification.
5. The app's callback handling/test configuration.

The callback format must be explicitly selected. The current finalization path expects the token-return fragment. A PKCE deployment must additionally implement the one-time authorization-code exchange against Supabase Auth before calling finalization. Until these settings are approved, callback activation is an external configuration blocker and no intent filter is committed. The app intentionally reports PKCE links as not configured rather than trying to exchange them using an assumed verifier or redirect.

For token-return callbacks, the app calls `POST /functions/v1/finalize-registration` with the public `apikey`, explicit `Authorization: Bearer <confirmed access token>`, and an empty JSON object. The local encrypted session is written only after finalization succeeds. A callback fingerprint prevents repeating the same finalization in the current ViewModel. If the server finalization succeeds but secure persistence fails, the repository remembers the finalized token pair in memory and retries local persistence without resending finalization. After a process restart the backend must continue to treat finalization idempotently; no callback token is written to ordinary preferences or logs.

## Session restore, refresh, and logout

Startup displays the splash gate while the encrypted session is read and checked, so the sign-in screen is not flashed before restoration completes.

The refresh endpoint is `POST /auth/v1/token?grant_type=refresh_token`; the request uses the latest refresh token. A coroutine `Mutex` provides single-flight refresh: concurrent callers wait, then re-check the latest session before sending another refresh. A successful response replaces the complete encrypted access/refresh pair in one SessionRepository save. Invalid/revoked refresh grants clear the session. Network/server failures preserve the last stored pair and keep the app in the recoverable session state; an expired token is never sent as a protected-request Bearer token.

`POST /rest/v1/rpc/list_my_identities` is the source of truth for human identities. Student, Graduate, and Faculty identities are mapped independently; multiple identities are preserved. The client does not infer a role from an email, synthetic ID, or UI selection. Unknown future identity values remain Unknown. If the request is unavailable, the app reports that identity details are unavailable rather than inventing a role.

The current integration contract does not document a remote sign-out endpoint. Logout therefore clears the local SessionRepository and encrypted store, invalidates the local Keystore encryption key according to the Phase 0 implementation, clears in-memory identities and account-scoped registration data, and navigates to the signed-out graph. A storage cleanup failure is shown as an incomplete sign-out with a retry action; it is not reported as success. Language preferences are stored separately and are not cleared.

## Complexity and performance

- Form validation is O(n) in the submitted field length and O(1) auxiliary space, excluding the input strings.
- Callback parameter parsing is O(n) in callback URL length and O(n) space for decoded parameter values.
- Refresh coordination has O(1) synchronization state and one in-flight refresh request per repository.
- Identity mapping is O(k) time and O(k) result space for the k identity records returned by the RPC. No client pagination is added because the current RPC contract returns the current account's identity list as one response.
- Token encryption/decryption and persistence remain in the Phase 0 IO dispatcher and Android Keystore path; no crypto or disk I/O is added to the main thread.

## Tests

New JVM tests cover login/registration validation, synthetic-ID restrictions, callback parsing, protected-vs-public Authorization header behavior, token refresh rotation/concurrency, and the rule that callback tokens are not persisted when finalization fails. Instrumented Compose tests cover the approved login labels in Arabic and English.

Run from the repository root:

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest
```

The second command requires a running emulator/device. The branch must also pass the repository's existing backend/contract CI checks unchanged; this phase makes no backend edits. The current execution environment could create GitHub branches and commits but did not have a checked-out Android workspace to run Gradle locally, so remote CI results must be treated as the build/test evidence and reported precisely.

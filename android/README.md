# Alumni Connect AI — Android application

This directory is the native Android client workspace. It is intentionally isolated from the existing Node.js/Supabase backend at the repository root.

## Technology baseline

- Native Android application in Kotlin.
- Jetpack Compose for UI; no XML screen layouts and no WebView-based UI.
- Gradle Kotlin DSL and the Gradle Wrapper.
- MVVM-oriented feature packages with separate data and domain layers.
- Ktor HTTP client for the Supabase REST, Auth, RPC and Edge Function contracts.
- Kotlin serialization for JSON payloads.
- AndroidX Lifecycle and Navigation Compose foundations.

The initial Compose content is only a launch/build smoke test. It is not a product screen or a design implementation. Product screens, branding assets, visual styling and detailed navigation are intentionally deferred until the project owner approves the design phase.

## Open the project

Open the `android/` directory in Android Studio (the directory containing `settings.gradle.kts`). Do not open the repository root as an Android Studio project.

Requirements:
- JDK 17 or newer.
- Android SDK platform 37, minor API level 1.
- Android SDK Build Tools 36.0.0 or newer.
- Internet access on the first Gradle sync so the Wrapper and Maven dependencies can be downloaded.

## Build and verification

From this directory:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Run all CI checks with:

```bash
./gradlew --no-daemon --stacktrace \
  :app:assembleDebug \
  :app:testDebugUnitTest \
  :app:lintDebug
```

The repository's backend checks remain separate and continue to run from the repository root.

## Supabase client configuration

The Android app accepts only the public Supabase project URL and anon/publishable key. Supply them as Gradle properties or environment variables; do not commit credentials:

```bash
export SUPABASE_URL="https://YOUR_PROJECT.supabase.co"
export SUPABASE_ANON_KEY="YOUR_PUBLIC_ANON_KEY"
./gradlew :app:assembleDebug
```

Gradle properties with the same names take precedence over environment variables. If the values are omitted, the project still compiles and the app reports the client configuration as incomplete to the future application layer.

Never place a Supabase `service_role` key, database password, provider secret, signing secret or real user credential in the Android project or APK. The anon key is public client configuration, not an authorization bypass; backend RLS and authenticated JWTs remain authoritative.

## Backend integration contract

Before implementing an endpoint, follow:
- `../docs/ANDROID_INTEGRATION.md`
- `../docs/openapi.yaml`

Important existing contracts include email/password registration with email confirmation, JWT-based authenticated requests, caller-scoped profile data, verified-company permissions, CV upload/parsing restrictions, Social Feed v3, one-level threaded comment replies and human-owned post bookmarks.

The Android client must not invent fields or bypass RPC authorization. It must send the public `apikey` header, use the current authenticated access token for protected calls, refresh with the latest refresh token, and avoid logging tokens or synthetic identity identifiers.

## Package layout

- `core/`: app-wide navigation, networking, theme, security and common utilities.
- `data/`: remote DTOs, mappers, local data sources and repository implementations.
- `domain/`: business models, repository contracts and use cases.
- `feature/`: isolated feature areas for auth, feed, bookmarks, opportunities, profiles, companies, notifications and administration.
- `src/test/`: local JVM unit tests.
- `src/androidTest/`: device/emulator instrumentation tests.

Feature directories are placeholders only at this stage. No product UI has been implemented.

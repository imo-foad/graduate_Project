# Android Phase 3 — Opportunities, applications and training

## Scope

Native Kotlin + Jetpack Compose implementation for the approved catalogue types only: JOB, INTERNSHIP and TRAINING.

This client feature owns opportunity browsing, opportunity details, job/internship applications, direct training registration, personal activity/history and saved opportunities. It does not create or publish opportunities and does not upload, parse, replace or delete CV files.

## Architecture

- `feature/opportunities/domain` contains immutable models, the repository contract and small presentation guards.
- `feature/opportunities/data` contains PostgREST DTOs, mapping and the Ktor adapter.
- `feature/opportunities/presentation` contains the ViewModel, screen state and Compose UI.
- `feature/opportunities/navigation` owns its routes and standalone NavHost.
- `feature/opportunities/di` defines the feature dependency boundary.

The adapter receives the existing ApiClient and an authenticated user-id provider. It does not construct an HTTP client, read local token storage, or possess privileged credentials. The user-id provider is used only for the required graduate_id field when saving an opportunity; database RLS remains authoritative.

The shared application navigation host and composition root are intentionally unchanged. The feature can be previewed and exercised through OpportunitiesFeatureNavHost; final app-root registration is a separate integration step because this phase's change boundary forbids edits to the shared host/container.

## API contract

| Use case | Contract |
|---|---|
| Catalogue/details | GET /rest/v1/opportunities |
| Active CV metadata | GET /rest/v1/cv_documents |
| Submit JOB/INTERNSHIP | POST /rest/v1/rpc/apply_for_job |
| Applicant history | GET /rest/v1/applications, GET /rest/v1/application_status_history |
| Withdraw | POST /rest/v1/rpc/withdraw_application |
| TRAINING registration | POST /rest/v1/rpc/register_for_event |
| Registration history | GET /rest/v1/event_registrations, GET /rest/v1/event_registration_status_history |
| Cancel registration | POST /rest/v1/rpc/cancel_event_registration |
| Saved opportunities | GET/POST/DELETE /rest/v1/saved_opportunities |

Every read uses an explicit field projection. Catalogue pagination fetches one extra row to determine hasMore; the extra row is not displayed. Search and filters are sent to PostgREST, not simulated by filtering a single page in memory.

## Business rules

- The Android domain enum intentionally exposes only JOB, INTERNSHIP and TRAINING.
- JOB and INTERNSHIP use the same application RPC and persisted status lifecycle.
- CV is optional unless requires_cv is true. Only caller-owned active CV metadata is offered. File upload and document lifecycle management belong to Phase 4.
- The UI permits withdrawal only for non-terminal, non-seed applications. The RPC is still the final authority and may reject an action based on current server state.
- TRAINING has its own direct-registration RPC. REGISTERED and WAITLISTED are displayed exactly as returned by the server.
- Capacity, FIFO ordering and automatic waitlist promotion are never calculated by Android.
- Training cancellation is offered only before the opportunity's reported start time. The backend revalidates timing and eligibility.
- Saved opportunities use saved_opportunities; social post bookmarks are unrelated.

## Validation

From the Android project directory run:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease :app:lintRelease
```

Device/emulator verification should cover RTL and LTR, loading/empty/offline states, search/filter/pagination, details, save/unsave, both CV-required and CV-optional applications, status history, withdrawal confirmation, direct registration, waitlisted result and pre-start cancellation.

Do not mark runtime API validation complete until the app is connected to a configured Supabase environment and exercised with an authenticated synthetic graduate account.

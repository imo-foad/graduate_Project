# Android integration contract — Alumni Connect AI

Backend only: this repository contains the Supabase backend contract; the Android client is a separate Native Android/Kotlin + Jetpack Compose workstream. The machine-readable contract is `docs/openapi.yaml`.

## 1. Client configuration and security

The Android app receives only:
- `SUPABASE_URL`
- the Supabase anon/publishable key

Send `apikey: <anon key>` with every Auth, REST and Edge Function request. After authentication, send `Authorization: Bearer <access_token>` on authenticated requests.

Never ship a service-role key, demo password or AI key in the APK. Do not log or persist the raw synthetic identifier. The synthetic identifier is used only during demo registration verification; it is never a login credential. There is no National-ID HMAC secret, institutional provider token or SMS provider credential in this demo flow.

## 2. Registration: email + password + synthetic identity

Registration is a two-step flow. The client must not choose an account role. The university demo
does **not** call a real institutional provider and does **not** send an SMS OTP. It verifies a
clearly fake `SYNTH-...` identifier against the backend's local synthetic registry. This is demo
verification only, never a real National-ID or institutional claim.

**Step A — submit registration details**

```http
POST {SUPABASE_URL}/functions/v1/register
apikey: <anon key>
Content-Type: application/json

{
  "email": "student@example.test",
  "phone": "+201XXXXXXXXX",
  "password": "<password>",
  "full_name": "<full name>",
  "synthetic_id": "SYNTH-STUDENT-0001"
}
```

`email` is the canonical Auth identifier and the confirmation target. `phone` is optional contact
data; it is never used as an Auth identifier and never triggers an SMS. `synthetic_id` must be one of
the fake identifiers seeded in the private local registry. A real-looking 14-digit National ID is
rejected with `422 INVALID_SYNTHETIC_ID`; an unknown `SYNTH-...` value is rejected with
`422 SYNTHETIC_IDENTITY_NOT_FOUND`.

Expected outcomes:
- `202 PENDING_EMAIL_VERIFICATION`: the account and synthetic identities exist, but the account is
  not active. The body reports `email_confirmation: "REQUESTED"` and
  `email_delivery: "UNCONFIRMED"`. Auth accepting the request is **not** proof that the email was
  delivered. Do not show a "delivered" message; tell the user to check their inbox.
- `409 EMAIL_ALREADY_REGISTERED`, `PHONE_ALREADY_REGISTERED` or `IDENTITY_ALREADY_LINKED`: resolve
  the existing account/identity; do not create aliases.
- `422 INVALID_SYNTHETIC_ID` or `SYNTHETIC_IDENTITY_NOT_FOUND`: the demo identifier is not in the
  local registry. Do not bypass this or fabricate an identity.
- `429 EMAIL_RESEND_COOLDOWN`: an explicit resend was requested too soon. Respect
  `retry_after_seconds` and show the user when another resend can be requested.
- `429 EMAIL_RESEND_MAX_ATTEMPTS`: the five-attempt confirmation-email budget is exhausted.
- `503 EMAIL_CONFIRMATION_REQUEST_FAILED`: the pending account and identity association remain.
  Do not claim delivery. The user may explicitly request a resend after the cooldown.
- **Idempotent retry:** resubmitting the same `email` + `synthetic_id` pair without
  `resend_confirmation` resumes only that exact pending account and does not send a duplicate email.
  It returns `email_confirmation: ALREADY_REQUESTED` when a send was already claimed.
- **Explicit resend:** include `"resend_confirmation": true` only after the user taps a resend action.
  The backend enforces a 60-second cooldown and a maximum of five total attempts (including the first).
  A different identity cannot recover an orphaned pending account because recovery requires the exact
  digest stored in Auth Admin-owned `app_metadata`. This retry does not change the existing password;
  use password recovery if it must be changed.

**Step B — confirm the email**

Supabase sends a confirmation link to the address. The Android client opens that link (deep link or
browser) and Supabase returns a session in the redirect fragment. Keep the resulting access token
only after the email is confirmed. Then call:

```http
POST {SUPABASE_URL}/functions/v1/finalize-registration
apikey: <anon key>
Authorization: Bearer <access_token>
Content-Type: application/json

{}
```

This activates the account only when both conditions are true:
1. Supabase Auth has an `email_confirmed_at` timestamp.
2. At least one verified synthetic identity is associated with the account.

Until then, ordinary account operations are blocked. A pending owner may still read their own
verification status/identities as documented. Phone confirmation is not required and is not checked.

## 3. Login and refresh

**New email-first accounts use email + password.** Legacy synthetic demo accounts keep phone +
password compatibility.

```http
POST {SUPABASE_URL}/auth/v1/token?grant_type=password
apikey: <anon key>
Content-Type: application/json

{
  "email": "student@example.test",
  "password": "<password>"
}
```

For a legacy demo account, send `phone` instead of `email`. Never send the synthetic identifier or
any National ID to the token endpoint.

**Refresh** uses only the latest refresh token:

```http
POST {SUPABASE_URL}/auth/v1/token?grant_type=refresh_token
apikey: <anon key>
Content-Type: application/json

{ "refresh_token": "<latest refresh_token>" }
```

Persist the new refresh token returned after each successful refresh. Never store a stale refresh
token as the current token.

## 4. Human identities and account capabilities

One human account may have multiple verified synthetic identities:
- `STUDENT`
- `GRADUATE`
- `FACULTY`

The local synthetic registry determines the identities; the user cannot self-select or grant a privileged role. Every such identity is marked `SYNTHETIC_SEED` and is demo data, not institutional verification. Use `POST /rest/v1/rpc/list_my_identities` to read the caller's own identities. The response is caller-scoped.

A `graduate_profiles` career profile is provisioned only for a verified `GRADUATE` identity (legacy invitation/demo accounts remain compatible). A student/faculty-only identity must not be treated as a graduate just because it has an app account.

Companies are separate entities, not human account types. Company memberships use `OWNER`, `RECRUITER`, and `VIEWER`. Only `OWNER` and `RECRUITER` may manage opportunities or applications; `VIEWER` is read-only. Publishing, new applications and recommendation discovery require a platform-verified company. A transition to `SUSPENDED` or `REJECTED` invalidates cached recommendations and removes that company's listings from fresh candidate results. While unverified, members cannot edit an `ACTIVE` listing; they may close it as a safe deactivation action. DRAFT editing is allowed, but publishing still requires verification. Platform admin access is provisioned out-of-band and cannot be self-selected.

### 4.1 Profile and career management

**Basic profile (`profiles`)**

- Read the authenticated caller's own row with `GET /rest/v1/profiles?select=id,full_name,avatar_url`.
- Update the caller's own display name with `PATCH /rest/v1/profiles?id=eq.<auth.uid>` and a body such as `{"full_name":"New display name"}`.
- RLS derives ownership from the JWT. Do not send another user's id as an ownership claim.
- `full_name` must contain 1–200 non-whitespace characters.
- `avatar_url` is currently server-managed. There is no approved avatar bucket or client upload endpoint in this version, and authenticated clients cannot PATCH an arbitrary URL. Do not construct public URLs or upload avatars to the private CV bucket.

**Professional profile (`graduate_profiles`)**

- A row is provisioned only for a verified `GRADUATE` identity. A `STUDENT` or `FACULTY` account may still read and update its own basic `profiles` row without a graduate career profile.
- The owner can read and PATCH supported fields: `college`, `department`, `major`, `graduation_year`, `degree`, `employment_status`, `location`, `career_interests`, `work_preferences`, and `hidden_fields`.
- PATCH is partial: an omitted property is unchanged, `null` clears a nullable field, and an empty string remains distinct from `null` where the database permits it. Existing constraints remain authoritative; graduation year is limited to 1990–2100.
- `hidden_fields` accepts only `location`, `career_interests`, `work_preferences`, and `avatar_url`. Do not treat client-side hiding as authorization; private graduate and career rows are RLS-scoped to their owner.

**Career history (`career_history`)**

- Read only the caller's own rows. Add a past role using `POST /rest/v1/career_history` with `graduate_id=<auth.uid>`, company, title, start date, and required end date. The database assigns `SELF_REPORTED` provenance.
- Edit supported details on an owned row with PATCH. Ownership, provenance, and `is_current` are not client-writable.
- Current employment must use `POST /rest/v1/rpc/set_current_job` with `p_company_name`, `p_job_title`, and `p_start_date` (plus optional field/description). It creates one current row with no end date and closes the previous current row at the new start date.
- The caller must own a graduate profile. A Student/Faculty-only account receives HTTP 403 `GRADUATE_PROFILE_REQUIRED` for the current-job RPC and cannot insert career history directly.
- A past row permits equal start/end dates; an end date earlier than its start date is rejected. Starting a new current job earlier than the previous current job returns `START_BEFORE_PREVIOUS`.
- There is no client DELETE/archive endpoint. Career history is preserved for auditability; correct an incorrect self-reported entry through the supported update operation.

Company memberships and institutional affiliations do not grant direct read access to another person's private `profiles`, `graduate_profiles`, or `career_history` rows. Public Social Feed projections remain a separate, explicitly limited API surface; they do not expose private account or career fields.

## 5. Opportunity catalogue

The only active product types are:
- `JOB`
- `INTERNSHIP`
- `TRAINING`

`EVENT`, `CONFERENCE`, `VOLUNTEER`, `SCHOLARSHIP` and `COMPETITION` are not active product types. Existing historical records are retained for audit/integrity, but must not be presented as actionable opportunities or reactivated.

Read the catalogue using `GET /rest/v1/opportunities` with PostgREST filters, pagination and an explicit selection, for example:

```
?type=eq.JOB&order=deadline.asc&limit=20&offset=0&select=*,job_details(*),opportunity_skills(*),requires_cv
```

The catalogue is read-only to clients. Do not insert, update or delete opportunity rows directly.

## 6. JOB and INTERNSHIP applications

JOB and INTERNSHIP share the same application lifecycle. Both use `POST /rest/v1/rpc/apply_for_job` (the historical RPC name is kept for compatibility):

```json
{
  "p_opportunity_id": "<uuid>",
  "p_cv_document_id": null,
  "p_note": "Optional note"
}
```

CV is optional by default. A verified company OWNER/RECRUITER may set `requires_cv=true` for a specific JOB/INTERNSHIP while that opportunity is still DRAFT, using `POST /rest/v1/rpc/set_opportunity_cv_requirement`. If required, the applicant must supply an active CV document owned by the applicant. An uploaded but inactive or another user's CV is not sufficient.

Candidate application states and allowed movement:

- `SUBMITTED` → `UNDER_REVIEW`, `REJECTED`, or candidate `WITHDRAWN`.
- `UNDER_REVIEW` → `SHORTLISTED`, `REJECTED`, or candidate `WITHDRAWN`.
- `SHORTLISTED` → `INTERVIEW`, `REJECTED`, or candidate `WITHDRAWN`.
- `INTERVIEW` → `ACCEPTED`, `REJECTED`, or candidate `WITHDRAWN`.
- `ACCEPTED`, `REJECTED` and `WITHDRAWN` are terminal.

Company OWNER/RECRUITER or platform admin processes employer decisions through `POST /rest/v1/rpc/update_application_status`. Candidates withdraw through `POST /rest/v1/rpc/withdraw_application` from any non-terminal phase. No status skipping, reopening or reapplication after `WITHDRAWN` is allowed. The server writes status history and sends in-app notifications; the app should render the persisted status rather than infer transitions.

The unique application key is per graduate and opportunity; a withdrawn application remains in history and cannot be resubmitted.

## 7. TRAINING direct registration and FIFO waitlist

TRAINING registration is direct; no organizer approval is part of this flow. Use:
- `POST /rest/v1/rpc/register_for_event` to register or join the waitlist.
- `POST /rest/v1/rpc/cancel_event_registration` to cancel your registration.

The RPC names are historical; the active contract is TRAINING-only. A full program without waitlist enabled returns `EVENT_FULL`. If waitlist is enabled, participants enter FIFO order by `registered_at`, then stable registration ID.

When a confirmed `REGISTERED` participant cancels, the backend decrements the confirmed counter and promotes the oldest eligible `WAITLISTED` participant in the same database transaction. The promoted participant receives an in-app notification. Ineligible queue entries are skipped but remain WAITLISTED for audit/review. If the training is closed/cancelled, registration window has not opened, or waitlisting is disabled, no promotion occurs. Cancelling a `WAITLISTED` participant does not free a seat and does not trigger promotion.

Read current registrations from `/rest/v1/event_registrations`, and their append-only lifecycle from `/rest/v1/event_registration_status_history`. The server records candidate actions and automatic promotion as separate history sources.

## 8. CV upload, parsing and deletion

Upload CV files only to the private `cv-documents` bucket under `<uid>/<filename>.pdf|docx` (maximum 5 MB), then create the caller-owned `cv_documents` metadata. Do not make the bucket public.

Digital-text PDF and DOCX parsing is supported. Scanned/image-only PDFs requiring OCR are not supported in the current scope. PDF text is reconstructed from positioned text runs, so a two-column CV is read column by column and an employer/title gap is kept as a separate field instead of being merged; DOCX tables keep each cell boundary. Arabic diacritics, tatweel and punctuation are normalized for skill matching while the stored suggestion text is preserved. Extraction quality is measured only on a curated synthetic corpus: do not present parser output as guaranteed-correct for real CVs, and keep OCR out of scope until the product owner approves a privacy-safe approach.

### 8.1 CV parser request and response

The endpoint accepts exactly one field. `cv_document_id` must be a `cv_documents` row owned by the caller; the storage object must sit under the caller's own `<uid>/` prefix.

```http
POST {SUPABASE_URL}/functions/v1/parse-cv
apikey: <anon key>
Authorization: Bearer <access_token>
Content-Type: application/json

{ "cv_document_id": "8b6f0f4e-2a3d-4c58-9d7e-1f2a3b4c5d6e" }
```

Only a `PENDING` or `FAILED` document can be parsed. A repeated call on a parsed document returns `409 CV_ALREADY_PARSED`; a concurrent call returns `409 CV_ALREADY_PROCESSING`.

A successful `200` response contains exactly these fields:

```json
{
  "cv_document_id": "8b6f0f4e-2a3d-4c58-9d7e-1f2a3b4c5d6e",
  "status": "DONE",
  "suggestions_count": 4,
  "suggestion_counts": {
    "skills": 1,
    "experience": 1,
    "certifications": 1,
    "courses": 1
  },
  "suggestions": [
    {
      "kind": "SKILL",
      "payload": { "skill_id": "KOTLIN", "matched_term": "Kotlin" }
    },
    {
      "kind": "EXPERIENCE",
      "payload": {
        "company_name": "Nile Digital Labs",
        "job_title": "Backend Intern",
        "description": "Built REST endpoints and maintained test fixtures.",
        "start_date": "2024-01-01",
        "end_date": "2024-08-31",
        "is_current": false,
        "raw_text": "Backend Intern | Nile Digital Labs | Jan 2024 - Aug 2024",
        "confidence": 1
      }
    },
    {
      "kind": "CERTIFICATION",
      "payload": {
        "title": "AWS Certified Cloud Practitioner",
        "issuer": "Amazon Web Services",
        "issue_date": "2024-01-01",
        "raw_text": "AWS Certified Cloud Practitioner | Amazon Web Services | 2024",
        "confidence": 0.9
      }
    },
    {
      "kind": "COURSE",
      "payload": {
        "title": "Advanced TypeScript",
        "issuer": "Coursera",
        "issue_date": "2023-01-01",
        "duration": "8 weeks",
        "raw_text": "Advanced TypeScript | Coursera | 2023 | 8 weeks",
        "confidence": 0.9
      }
    }
  ],
  "confirmation_required": true,
  "review_rpc": "review_cv_suggestions",
  "extraction_mode": "local_dictionary_and_section_rules"
}
```

- `status` is `DONE`; the document is marked parsed only after its suggestions are stored.
- `suggestions_count` is the number of suggestion rows persisted and equals the length of `suggestions` (the combined list is capped at 200).
- `suggestion_counts` reports the parser's per-kind extraction counts. The keys are exactly `skills`, `experience`, `certifications` and `courses`; `experience` is singular while the other two are plural.
- `confirmation_required` is always `true`.
- `review_rpc` is always `review_cv_suggestions`.
- `extraction_mode` is always `local_dictionary_and_section_rules` (local dictionary matching plus section rules; no external model and no OCR).
- `suggestions` carries no database id. Read the ids from `cv_suggestions` before reviewing them.

### 8.2 Suggestion kinds and payloads

Only the four kinds below are produced. `PROJECT` is not a CV parser suggestion kind, and parsed projects, education entries and OCR text are never returned as suggestions.

| kind | Required payload fields | Optional payload fields |
|---|---|---|
| `SKILL` | `skill_id`, `matched_term` | none |
| `EXPERIENCE` | `raw_text`, `confidence` | `company_name`, `job_title`, `description`, `start_date`, `end_date`, `is_current` |
| `CERTIFICATION` | `title`, `raw_text`, `confidence` | `issuer`, `issue_date`, `duration`, `reference_url` |
| `COURSE` | `title`, `raw_text`, `confidence` | `issuer`, `issue_date`, `duration`, `reference_url` |

- `skill_id` is an existing `skills.id` from the read-only skills dictionary (a text id such as `KOTLIN`), not a UUID. `matched_term` is the preserved term that matched, at most 160 characters.
- `EXPERIENCE` omits `company_name`/`job_title` instead of guessing when the header is ambiguous. `start_date`/`end_date` are `YYYY-MM-DD`; `is_current` is present only when a start date was found. `confidence` is between 0 and 1.
- `CERTIFICATION` and `COURSE` share the same payload shape. `duration` is the duration text the parser found (for example `8 weeks`), `reference_url` is at most 500 characters.
- `raw_text` is the source excerpt the parser used, capped at 2000 characters for `EXPERIENCE` and 1500 for `CERTIFICATION`/`COURSE`.

### 8.3 Review workflow

Parsing never writes to the graduate profile: no skill, career history row, certification or course is created, and the graduate must confirm each item. The parser does not auto-confirm or auto-save anything.

1. Parse the document and keep the returned suggestions for display.
2. Read the persisted rows to obtain the ids:

```
GET /rest/v1/cv_suggestions?select=id,kind,payload,status&cv_document_id=eq.<cv_document_id>
```

3. Send the graduate's decisions to the RPC named by `review_rpc`:

```http
POST {SUPABASE_URL}/rest/v1/rpc/review_cv_suggestions
apikey: <anon key>
Authorization: Bearer <access_token>
Content-Type: application/json

{
  "p_decisions": [
    { "id": "<cv_suggestions.id>", "status": "CONFIRMED" },
    { "id": "<cv_suggestions.id>", "status": "REJECTED" }
  ]
}
```

The response is `{ "confirmed": 1, "rejected": 1 }`. Send at most 100 decisions per call; reviewing the rest in a later call is supported, and an item left untouched stays `PENDING`. Each decision may include a corrected `payload` object instead of accepting the stored extraction.

- `CONFIRMED` `SKILL` adds a graduate skill; `EXPERIENCE` adds a career history entry; `CERTIFICATION` adds a certification; `COURSE` adds a course. All are stored with `source=CV_CONFIRMED`.
- A `CONFIRMED` `EXPERIENCE` needs non-blank `company_name`, `job_title` and a `YYYY-MM-DD` `start_date` (plus `end_date` unless `is_current` is true), otherwise the call returns `422 CV_EXPERIENCE_NEEDS_REVIEW`. An existing current job returns `409 CURRENT_JOB_CONFLICT`. An end date before the start date returns `422 INVALID_CV_DATE_RANGE`.
- A `CONFIRMED` `CERTIFICATION` or `COURSE` needs a non-blank `title`, otherwise `422 CV_CREDENTIAL_NEEDS_REVIEW`.
- A decision for an item the caller does not own, or one that is no longer `PENDING`, returns `404 CV_SUGGESTION_NOT_FOUND`.

The legacy skill-only `POST /rest/v1/rpc/confirm_cv_suggestions` accepts `p_confirm` and `p_reject` arrays of suggestion ids. It confirms only `SKILL` suggestions; the other kinds can only be rejected through it, never confirmed. It is therefore not a substitute for `review_cv_suggestions`; use it only for an existing skill-only flow.

### 8.4 CV parser errors and limits

| HTTP | Codes |
|---|---|
| 400 | `INVALID_REQUEST` |
| 401 | `UNAUTHENTICATED` |
| 403 | `ACCOUNT_UNAVAILABLE` |
| 404 | `CV_DOCUMENT_NOT_FOUND` |
| 405 | `METHOD_NOT_ALLOWED` |
| 409 | `CV_ALREADY_PROCESSING`, `CV_ALREADY_PARSED` |
| 413 | `CV_DOCUMENT_TOO_LARGE` |
| 422 | `CV_FILE_TYPE_MISMATCH`, `CV_SIZE_MISMATCH`, `CV_INVALID_FILE`, `CV_NO_TEXT_FOUND`, `CV_TOO_MANY_PAGES`, `INVALID_CV_SUGGESTIONS`, `CV_SKILL_NOT_FOUND` |
| 429 | `RATE_LIMIT_EXCEEDED` |
| 500 | `CV_LOOKUP_FAILED`, `CV_PROCESSING_CLAIM_FAILED`, `CV_FINALIZATION_FAILED`, `CV_PROCESSING_FAILED`, `SERVER_CONFIGURATION_ERROR` |
| 502 | `CV_DOWNLOAD_FAILED` |
| 503 | `RATE_LIMIT_UNAVAILABLE` |

The endpoint also enforces: 5 MB maximum size, `pdf` or `docx` file type, storage path under `<uid>/`, at most 40 PDF pages, and digital text only (a text-empty PDF returns `422 CV_NO_TEXT_FOUND` and marks the document `FAILED`; a later `parse-cv` call on that document is accepted by the claim and will fail again on the same bytes). A `429` carries `retry_after_seconds` in the body and the same value in the `Retry-After` header.

Delete CV metadata using `POST /rest/v1/rpc/delete_cv_document`, not a direct table DELETE. This queues a durable server-side Storage-object cleanup. The operator-only `cleanup-cv-objects` worker removes bytes through the Storage API and records DONE/FAILED for retry/reconciliation. A FAILED row follows bounded exponential backoff (60 seconds doubling, capped at 30 minutes); abandoned 15-minute worker leases are recovered and reclaimed transactionally. After ten unsuccessful claims, a row remains visible as exhausted until an operator explicitly requeues it. Every `storage_path` that enters the private cleanup queue becomes a permanent tombstone: PENDING, PROCESSING, FAILED and DONE paths cannot be registered again, and CV metadata writes/deletions are serialized with queue insertion by transaction-scoped advisory locks. Every replacement CV must use a fresh unique Storage path. The reconciliation report separates retry-ready, retry-scheduled and exhausted rows. Never call the worker with a user token and never grant the app service-role access.

## 9. Recommendations and career insights

Call `POST /functions/v1/recommend` to refresh recommendations. Show the score as a skills/profile match indicator, not a hiring probability. Use its availability field when present:
- `OPEN`: registration can be started now.
- `UPCOMING`: registration window has not opened.
- `WAITLIST_ONLY`: capacity is reached but a waitlist is enabled.
- `null`: availability is not modelled for this opportunity (for example, a JOB or INTERNSHIP).

Closed opportunities and full TRAINING without waitlist are not actionable recommendations. If recommendation generation returns retryable `STALE_SNAPSHOT`, keep the previously displayed cache and retry rather than discarding it.

Use `POST /rest/v1/rpc/get_career_market_insights` for the platform's career-demand and skill-gap insights. Demand is computed from this platform's active JOB/INTERNSHIP catalogue, not an external labour-market survey.

## 10. In-app notifications

Read `/rest/v1/notifications?order=created_at.desc`. Mark only the caller's own notification as read using the documented `is_read` update. In-app notifications are the product scope; FCM/push delivery is not required currently.

## 11. Social Feed

Social Feed is a core product capability. All reads and writes go through the documented RPCs in `docs/openapi.yaml`; never read or write `social_posts`, `social_post_comments`, `social_post_likes`, `social_post_media` or the moderation tables directly, and never read another user's private profile fields through the feed.

### 11.1 Publishing identities ("Post as")

`POST /rest/v1/rpc/get_my_social_actors` returns every identity the caller may use:

| Field | Meaning |
|---|---|
| `actor_id` | Stable id to send as `p_actor_id`. Never derive or guess one. |
| `actor_type` | `HUMAN` (student, graduate or faculty — one Auth account, no `graduate_profiles` row required) or `ORGANIZATION`. |
| `display_name`, `avatar_url` | Display only. |
| `organization_verified` | True only for a verified company actor. |
| `membership_role` | `OWNER`, `RECRUITER` or `VIEWER` for organization actors; `null` for personal actors. |
| `can_publish` | `false` for a `VIEWER` membership or an inactive actor. Show that row disabled, not hidden. |

The server derives the actor from the JWT plus current membership. A client-supplied `actor_type`, role or profile id is ignored. Authorization is re-evaluated on every write, so losing membership or company verification takes effect immediately.

### 11.2 Creating posts (text, images, shares)

`POST /rest/v1/rpc/create_social_post_v2` with `{p_actor_id, p_content?, p_media_ids?, p_shared_post_id?}`.

- A post needs at least one of: non-blank text (max 5000 chars), at least one owned image id, or a shared original post.
- `p_media_ids` is the ordered image list (max 10). It must contain only media registered by the caller.
- `p_shared_post_id` points at a visible original; shares of shares are rejected with `SOCIAL_SHARE_NOT_ALLOWED`.
- Response: `{post_id, actor_id, actor_type, content, shared_post_id, is_share, created_at, media[]}`.

### 11.3 Image upload and delivery

1. `POST /functions/v1/social-media-upload` as `multipart/form-data` with `file`, `actor_id` and optional `alt_text`.
2. The function validates the real file signature (JPEG, PNG, WebP only), rejects declared-MIME mismatches, SVG/HTML/executable payloads, files over 5 MB and images over 8000x8000, stores the object in the private `social-media` bucket under the caller's own namespace, and returns `{media_id, status: "PENDING", bucket_id, storage_path, mime_type, size_bytes, width, height, alt_text}`.
3. Pass the returned `media_id` values to `create_social_post_v2` or `update_social_post_v2`. Unattached media never becomes public.
4. The feed returns `media[]` ordered by `sort_order` with `storage_path`, `mime_type`, `width`, `height` and `alt_text`.
5. Download with the user JWT: `GET /storage/v1/object/social-media/<storage_path>`. The bucket is private and the Storage policy re-checks the post on every request, so a hidden, removed, deleted or suspended-organization post stops serving its images immediately. There are no permanent public URLs; do not cache image bytes beyond the post's visible lifetime.

Limits: 10 images per post, 5 MB per image, 25 MB per post, JPEG/PNG/WebP only.

### 11.4 Editing and deleting

`POST /rest/v1/rpc/update_social_post_v2` with `{p_post_id, p_content?, p_media?}`.

- `p_media` is the complete desired image state: `[{media_id, alt_text?}, ...]` in display order. Omit the field to keep the current images; send an empty array to remove all of them. Removed images are retired and queued for Storage cleanup.
- Only the actor that created the post may edit it, and only while that actor still has publishing permission.
- A hidden or removed post cannot be edited into visibility (`SOCIAL_POST_NOT_FOUND`).
- `POST /rest/v1/rpc/delete_social_post` deletes only the caller's own post. Comments, likes and shares follow the post; image objects are removed asynchronously by the durable cleanup queue, not by the client.

### 11.5 Shares and reposts

- `POST /rest/v1/rpc/share_social_post` with `{p_actor_id, p_post_id, p_commentary?}` returns `{share_post_id, shared_post_id, actor_id, actor_type, created_at}`.
- A repeated share of the same post by the same actor returns `409 ALREADY_SHARED`; retries are safe.
- `POST /rest/v1/rpc/unshare_social_post` with `{p_share_post_id}` removes only the caller actor's own share (`404 SOCIAL_SHARE_NOT_FOUND` otherwise).
- Feed items expose `shared_post` (original author, content, media) and `shares_count`. `shared_post` is `null` when the original is deleted or no longer visible — render "original unavailable" and never cache the previous original.

### 11.6 Feed, comments and likes

- `POST /rest/v1/rpc/get_social_feed_v2` with `{p_before_created_at?, p_before_id?, p_limit?}`. Use both cursor fields together or neither; `p_limit` 1–50 (default 20). Items: `{id, actor_id, actor_type, actor_name, actor_avatar_url, actor_verified, content, created_at, updated_at, edited_at, likes_count, comments_count, shares_count, liked_by_me, shared_by_me, media[], shared_post}`.
- `POST /rest/v1/rpc/get_social_post_comments_v2` with `{p_post_id, p_before_created_at?, p_before_id?, p_limit?}`.
- `POST /rest/v1/rpc/add_social_comment_v2` `{p_post_id, p_actor_id, p_content}` → `{comment_id, post_id, actor_id, content, created_at}`; `update_social_comment_v2` `{p_comment_id, p_content}`; `delete_social_comment` `{p_comment_id}`.
- `POST /rest/v1/rpc/like_social_post_v2` and `unlike_social_post_v2` with `{p_post_id, p_actor_id}` return `true`; a duplicate like returns `409 ALREADY_LIKED`, an unknown like `404 NOT_LIKED`.
- The legacy RPCs (`get_social_feed`, `create_social_post`, `update_social_post`, `delete_social_post`, `get_social_post_comments`, `add_social_comment`, `update_social_comment`, `delete_social_comment`, `like_social_post`, `unlike_social_post`) still work and act as the caller's personal actor. New clients should use the `_v2` RPCs.

### 11.7 Moderation and reports

`POST /rest/v1/rpc/create_social_content_report` `{p_target_type: "POST"|"COMMENT", p_target_id, p_category, p_details?}`; categories: `SPAM`, `HARASSMENT`, `HATE_OR_VIOLENCE`, `THREATS`, `SCAM`, `PRIVACY`, `INAPPROPRIATE`, `OTHER`. A duplicate open report returns `409 ALREADY_REPORTED`; reporting your own content returns `422 CANNOT_REPORT_OWN_CONTENT`. Reports and moderation history stay private to platform administrators. An image post is reported through its post id — never expose or ask for a Storage path.

### 11.8 Error handling

| HTTP | Codes |
|---|---|
| 401 | `UNAUTHENTICATED` |
| 403 | `ACCOUNT_UNAVAILABLE`, `SOCIAL_ACTOR_NOT_AUTHORIZED`, `ORGANIZATION_NOT_VERIFIED`, `ORGANIZATION_SUSPENDED`, `SOCIAL_MEDIA_NOT_OWNED` |
| 404 | `SOCIAL_ACTOR_NOT_FOUND`, `SOCIAL_POST_NOT_FOUND`, `SOCIAL_COMMENT_NOT_FOUND`, `SOCIAL_SHARE_NOT_FOUND`, `NOT_LIKED` |
| 409 | `ALREADY_SHARED`, `ALREADY_LIKED`, `SOCIAL_MEDIA_ALREADY_REGISTERED`, `ALREADY_REPORTED` |
| 422 | `INVALID_INPUT`, `SOCIAL_MEDIA_INVALID`, `SOCIAL_MEDIA_TOO_LARGE`, `SOCIAL_MEDIA_NOT_ATTACHABLE`, `SOCIAL_MEDIA_UPLOAD_MISSING`, `SOCIAL_MEDIA_LIMIT_EXCEEDED`, `SOCIAL_MEDIA_RETIRED`, `SOCIAL_SHARE_NOT_ALLOWED` |
| 429 | `RATE_LIMIT_EXCEEDED` |

Map them to user-facing text instead of showing the raw code. A `404` on content the caller does not own is deliberate: the API never confirms that another actor's content exists.

### 11.9 Required UX flow

Load the feed, then `get_my_social_actors` for the composer's "Post as" control. Upload each selected image through `/functions/v1/social-media-upload`, keep its `media_id` for preview/reorder/alt-text editing, then call `create_social_post_v2` with the ordered ids and re-read the feed. Editing sends the complete ordered media array; deleting removes the post. Comments and likes use the selected `actor_id`, shares use `share_social_post`, and undo uses the returned `share_post_id`. All validation, MIME and permission failures arrive as the stable codes above.

### 11.10 Threaded replies and Social Post Bookmarks

The original v1/v2 endpoints remain available and keep their original top-level comment response shape. Older clients continue to read top-level comments only. New clients use the additive operations below for threaded replies.

**One-level replies**
- Load top-level comments with `POST /rest/v1/rpc/get_social_post_comments_v3` and `{p_post_id, p_before_created_at?, p_before_id?, p_limit?}`. Each row includes `parent_comment_id: null` and `replies_count`.
- Load one thread with `POST /rest/v1/rpc/get_social_comment_replies_v2` and `{p_parent_comment_id, p_before_created_at?, p_before_id?, p_limit?}`.
- Create a reply with `POST /rest/v1/rpc/reply_to_social_comment_v2` and `{p_comment_id, p_actor_id, p_content}`. The backend derives the post from the selected parent; do not send or infer a post id for this operation.
- Threads are deliberately one level deep. A reply is a child of a top-level comment; replying to a reply is rejected. Parent deletion cascades to its replies.
- Both read endpoints use chronological keyset pagination (created_at ASC, id ASC), default 20 and maximum 50. Send both cursor fields together or neither.
- Replies use the existing social actor authorization and comment-creation rate limit. A company reply requires an active OWNER/RECRUITER actor on a VERIFIED company; VIEWER is read-only.
- A hidden, removed, missing or otherwise unreadable parent is returned as not found. Do not optimistically insert a reply into the thread; refresh from the successful RPC response.
- Render `replies_count` from the root comment response. A count may decrease after moderation or parent deletion.

**Human-owned bookmarks**
- Bookmark a visible post with `POST /rest/v1/rpc/bookmark_social_post_v2` and `{p_post_id}`. Repeating it is safe and does not create duplicates.
- Remove the caller's bookmark with `POST /rest/v1/rpc/unbookmark_social_post_v2` and `{p_post_id}`. Repeating it is safe, including after the post becomes hidden.
- Load saved posts with `POST /rest/v1/rpc/get_my_social_bookmarked_posts_v2` and `{p_before_created_at?, p_before_id?, p_limit?}`. The response uses the Social Feed actor/media/share projection and adds `bookmark_created_at`.
- Use `POST /rest/v1/rpc/get_social_feed_v3` instead of v2 when the feed needs the additive `saved_by_me` boolean. Feed v2 is unchanged for existing clients.
- A bookmark belongs to the authenticated human account, not to the selected HUMAN/ORGANIZATION publishing actor. Do not send a user id or actor id to bookmark operations.
- Bookmark lists are private to their owner. Hidden/removed posts and suspended/unverified organization posts are omitted from saved-post retrieval; a post that becomes visible again may reappear if the bookmark still exists. Permanent post deletion cascades its bookmark row.
- Raw bookmark-table access is denied. Use only the listed RPCs and the current JWT.

**Client state guidance**
- Show bookmark state from `saved_by_me` or the successful bookmark/unbookmark response. Reconcile from the server after errors or refresh.
- For replies, render a separate thread beneath its root comment and never allow a reply action on a reply.
- Keep Loading, Empty, Error, unauthorized and unavailable/hidden-content states distinct. A missing parent/post uses the documented not-found response; do not fabricate cached content.
- Private post images in saved results are still subject to the existing media authorization and Storage checks. A bookmark is not a permanent media-access grant.

## 12. General client rules

- Never send another user's profile ID as an identity input; normal authenticated RPCs derive the caller from the JWT.
- Never write catalogue, application state, training counters, training status history, notification content or social moderation tables directly.
- Treat stable RPC error `message` values as user-facing business outcomes; use `details` only where the contract documents safe requirement information.
- Distinguish seeded sample history (`status_source = SEED_SAMPLE`) from real applications.
- Do not implement tuition/fees, instalments, financial assistance, lectures, exams or course-content features in this app scope.

## Student and faculty academic records

Migration 0034 adds typed `student_academic_records` and `faculty_academic_records`. Authenticated users may read only their own academic row under RLS; writes are service-role only. Student rows expose department, major, academic track, academic level, GPA and explicit `gpa_scale=4.0`. This is a synthetic local fixture convention, not an institutional grading policy. Synthetic identities have `verification_source=SYNTHETIC_SEED` and must never be presented as institution-verified. Administrators are represented only by `private.platform_admins`, not by a public human identity type.

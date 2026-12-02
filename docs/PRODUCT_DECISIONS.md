# Alumni Connect — Product Decisions

**Status:** FINAL — product-owner approved  
**Decision date:** 2026-11-26  
**Applies to:** Backend, database, Supabase Auth, Edge Functions, API contracts, Android integration and tests  
**Authority:** This document is the authoritative product-decision record. It supersedes conflicting assumptions in older Issues, migrations, comments, prompts and documentation. Historical migrations are never rewritten.

---

## 1. Product definition

Alumni Connect is a career platform for opportunities and professional development, serving students, graduates, faculty members, companies, institutions and approved organizations.

The platform's active opportunity catalogue is deliberately limited to three core types:

| Opportunity type | Approved meaning | Active |
|---|---|---:|
| `JOB` | Employment and job vacancies | Yes |
| `INTERNSHIP` | Practical work experience and internships | Yes |
| `TRAINING` | Training programmes and skills development | Yes |
| `EVENT` | Standalone events | No |
| `CONFERENCE` | Standalone conferences | No |
| `VOLUNTEER` | Standalone volunteer opportunities | No |
| `SCHOLARSHIP` | Scholarship programmes | No |
| `COMPETITION` | Competitions | No |

**Final decision:** the active core is `JOB`, `INTERNSHIP`, and `TRAINING` only.

Events, conferences and volunteering are not independent opportunity types in this product scope. A professional event may be described or announced through an appropriate existing product surface where supported, but must not be represented as an active opportunity type or consume the Job/Internship/Training application or registration workflows.

Scholarships and Competitions remain permanently cancelled.

### Historical data and forward-only scope enforcement

- Never delete historical opportunity, application, registration or audit rows merely to enforce product scope.
- Keep old migrations immutable.
- Use a new forward-only migration to make SQL's active-type predicate accept exactly `JOB`, `INTERNSHIP`, and `TRAINING`.
- Reject creation or reactivation of excluded types through database/server enforcement, not just UI validation.
- Exclude excluded types from discovery, recommendation candidates, fresh results, cached results, registration and application entry points.
- Preserve historical rows for audit and referential integrity. Deactivate existing excluded opportunities safely; do not expose them as currently actionable opportunities.
- Existing historical migrations may contain old enums and functions. Their presence is not permission to re-enable those features.
- TypeScript, SQL, API schemas, seed validation, fixtures and Android contracts must agree on the same active allow-list.

---

## 2. Human identity and authentication

### 2.1 Registration (demo-MVP override, 2026-11-28)

The university demo uses a local synthetic identity registry, not a real institutional provider and
not SMS. A new human account requires:

1. Full name.
2. Email address (the canonical Supabase Auth identifier and confirmation target).
3. Optional phone number (contact data only).
4. Password.
5. A fake `SYNTH-...` identifier that exists in the private local synthetic registry.

The account is created as `PENDING_VERIFICATION`. It becomes `ACTIVE` only after both:
- Supabase Auth records `email_confirmed_at`; and
- at least one verified identity (`STUDENT`, `GRADUATE` or `FACULTY`) is associated with the account.

Every registry-backed identity is marked `SYNTHETIC_SEED`. This is simulated demo verification, not
a real National-ID or institutional claim. Unknown identifiers and real-looking 14-digit National
IDs are rejected. The synthetic identifier is not a login credential.

### 2.2 Login

New email-first accounts use **email + password**. Legacy synthetic demo accounts retain
phone + password compatibility.

- Do not use a synthetic identifier or National ID to log in.
- Do not create fake email aliases from a phone number or identifier.
- Do not require an OTP challenge on every login.
- Phone is contact data for the demo MVP; it is not a second Auth identifier for new accounts.

### 2.3 One human account, multiple verified identities

The human identity types are:

- `STUDENT`
- `GRADUATE`
- `FACULTY`

One human has one authenticated account and may hold more than one legitimate institutional identity/affiliation at the same time.

Examples include a graduate who is also a faculty member, or a student who later becomes a graduate.

Rules:

- The user must never grant themselves a role by sending a role string or editing profile metadata.
- The institution's authoritative response determines verified identities and relevant attributes.
- Model identities/affiliations as multiple verified relationships attached to one human account, rather than creating duplicate Auth accounts for each role.
- Role transitions must preserve account continuity, relevant history and ownership.
- Server-side authorization must check verified identity/affiliation and account state. Client-supplied role metadata is never authoritative.
- Do not assume that every human can hold every role; accept only combinations confirmed by the institutional source.

### 2.4 Sensitive identifier handling

- Do not return the synthetic identifier from public APIs.
- Do not place it in JWT claims, analytics, ordinary logs, exception text, notifications or client metadata.
- The private registry stores only a SHA-256 lookup digest and a short hint, never the raw identifier.
- The registry has RLS enabled, no client policy and no `anon`/`authenticated` grant. Only the
  service role can resolve a digest through the dedicated RPC.
- This demo registry is explicitly synthetic (`SYNTHETIC_SEED`). It is not a design for real
  National IDs. A real integration would require a reviewed keyed-digest/encryption design with
  secrets outside source control and a documented retention/key-rotation policy.
- Use fake `SYNTH-...` identifiers only. Never use a real National ID, real student record or
  personal phone number in fixtures or CI.

---

## 3. Email confirmation and the local synthetic registry

### Email confirmation

Email confirmation is the primary registration verification channel. The register Edge Function
creates the Auth user with `email_confirm=false`, requests the Supabase signup confirmation, and
returns `PENDING_EMAIL_VERIFICATION`. Ordinary duplicate registration requests are idempotent and
do not send duplicate messages. A user-initiated resend uses `resend_confirmation: true`; the backend
applies a 60-second cooldown and a five-attempt total budget. Auth accepting the request is not proof
of delivery; the API reports `email_delivery: UNCONFIRMED` until delivery is independently verified.

The finalize endpoint/RPC activates the account only after `auth.users.email_confirmed_at` is set
and a verified identity exists. Unconfirmed accounts cannot sign in.

### Local synthetic identity registry

The demo uses a private local registry seeded by migration 0042 with fake `SYNTH-...` identifiers.
It supports `STUDENT`, `GRADUATE` and `FACULTY`, including multi-identity demo people. Unknown
identifiers are rejected; real-looking National IDs are rejected by the namespace; the registry is
never exposed through PostgREST.

This is not a real institutional integration. Do not claim real university verification, real
National-ID validation or real SMS delivery. The external institution/SMS rows below remain
`BLOCKED_EXTERNAL` for any production claim, but they are **not** required for the demo MVP.

---

## 4. Companies, institutions and organizations

Human accounts authenticate individually. Companies, institutions and other approved organizations are separate platform identities, not shared-login accounts.

### Company publishing

**A company must be VERIFIED before it can publish a JOB or INTERNSHIP.**

- Unverified, rejected or suspended companies cannot publish.
- Company creation does not itself imply verification.
- Verification is performed by an authorized platform administrator using a documented manual review workflow unless an approved external verification source is later provided.
- Preserve verification status history, decision-maker, timestamps and review notes.
- A rejected company may submit corrected evidence for a new review.
- Suspending a company must prevent new publication and, according to a documented operational rule, prevent unauthorized further management of active listings.

### Membership roles

Use individual human accounts linked to organization identities through memberships.

Minimum company roles:

| Role | Permissions |
|---|---|
| `OWNER` | Manage company identity, memberships and all company opportunities |
| `RECRUITER` | Create/manage opportunities and process applications |
| `VIEWER` | Read-only company access |

- Do not let members grant themselves higher roles.
- Only an authorized owner/platform admin may change membership roles or transfer ownership.
- Record the organization identity and the actual authenticated human actor on every organization action.
- Cross-company data access is prohibited by RLS and server-side authorization.

Institutions and other organizations must follow the same separate-identity and verified-membership principles where they are enabled.

### Platform administrators

- Never create an admin through a public signup parameter or client-editable role.
- Use secure out-of-band bootstrap with the minimum privileges and an audit trail.
- Never ship service-role credentials to Android.

---

## 5. JOB and INTERNSHIP application workflow

### Same workflow

**INTERNSHIP uses the same application workflow as JOB.**

Both use the same core application lifecycle, ownership rules, candidate privacy, company permissions, CV requirements and notification semantics.

The opportunity's `type` is the authoritative distinction between `JOB` and `INTERNSHIP`. Do not confuse `opportunities.type` with the employment/engagement attributes in `job_details`.

The server may retain a compatibility RPC name such as `apply_for_job`, but its business contract must support both approved types or be replaced with a clearly named shared application operation. Do not leave Internship discoverable but impossible to apply for.

### Application statuses and transitions

Use the following strict lifecycle:

```text
SUBMITTED
   |
   v
UNDER_REVIEW
   |
   v
SHORTLISTED
   |
   v
INTERVIEW
   |             |
   v             v
ACCEPTED       REJECTED
```

A company may reject an application from any non-terminal review stage. A candidate may withdraw while the application is non-terminal.

Allowed transitions:

| Current status | Allowed next status |
|---|---|
| `SUBMITTED` | `UNDER_REVIEW`, `REJECTED`, `WITHDRAWN` |
| `UNDER_REVIEW` | `SHORTLISTED`, `REJECTED`, `WITHDRAWN` |
| `SHORTLISTED` | `INTERVIEW`, `REJECTED`, `WITHDRAWN` |
| `INTERVIEW` | `ACCEPTED`, `REJECTED`, `WITHDRAWN` |
| `ACCEPTED` | No further transition |
| `REJECTED` | No further transition |
| `WITHDRAWN` | No further transition |

Rules:

- Do not permit skipping a required forward stage, reopening a terminal status, or arbitrary status assignment.
- Only the candidate may withdraw their own application.
- Only authorized `OWNER`/`RECRUITER` members of the owning verified company may process the application.
- `VIEWER` is read-only.
- Preserve immutable status history with the actual human actor, timestamp, source and optional reason/note.
- Notify the candidate for meaningful company status changes and withdrawal confirmation.
- Keep applicant data private; companies may read applications only for their own opportunities.

### No reapplication after withdrawal

**A candidate may apply only once to a given opportunity.**

After an application reaches `WITHDRAWN`, the same candidate cannot submit another application for that same opportunity, even if the opportunity is still open. Retain the original withdrawn application and its history. Do not create a second application row.

Prevent duplicate and concurrent submissions at database level.

---

## 6. TRAINING registration workflow

TRAINING is not a job application.

- Training uses a direct registration workflow.
- No organizer approval is required in the initial product workflow.
- Registration is immediately confirmed when a seat is available.
- A full training programme accepts a waitlist registration only when waitlisting is enabled.
- Registration opening/closing windows and opportunity active state are enforced server-side.
- Cancellation is available to the participant while policy permits.
- Cancellation and registration must be transactional and concurrency-safe.

### FIFO waitlist with automatic promotion

**Waitlist order is first-in, first-out.**

When a confirmed participant cancels and a seat becomes available:

1. Lock/reconcile the training capacity state transactionally.
2. Select the oldest eligible `WAITLISTED` participant.
3. Promote that participant to `REGISTERED` automatically.
4. Update capacity counters and audit history atomically.
5. Send the promoted participant an in-app notification.
6. Repeat only while there are free seats and eligible waitlisted participants.

Use a deterministic tie-breaker (registration creation timestamp followed by stable row ID). Do not allow an organizer or client to bypass FIFO ordering.

Waitlisted participants do not consume confirmed capacity. A cancellation by a waitlisted participant does not create a seat. Do not promote anyone when the programme is cancelled/closed or its registration rules no longer permit participation.

All counts must reconcile to the authoritative registration rows; never trust client-supplied counts.

A participant may cancel a registration and, while registration remains open and rules permit, register again using the same logical registration record; do not create duplicate registration rows.

---

## 7. CV requirements

- CV is **optional by default** for JOB and INTERNSHIP applications.
- A verified company may mark the CV as required for a specific JOB or INTERNSHIP opportunity.
- When required, the server must reject an application without a valid CV owned by the candidate.
- When optional, an application may proceed without a CV.
- A user can attach only their own CV.
- Never expose CV bytes or private storage paths to another candidate or unrelated company.
- Training registration does not require a CV by default.
- Deleting/replacing CV metadata must not orphan private Storage objects. Cleanup must be server-controlled, idempotent and retryable; account deletion must also clean every user-owned CV object.
- Preserve audit and ownership checks around uploads, parse operations, replacement and deletion.

---

## 8. Recommendations and opportunity availability

- Recommendations are advisory, not proof of eligibility.
- The server must revalidate all eligibility and availability rules at the final application/registration operation.
- Hard eligibility and active-type filters run before ranking.
- Only `JOB`, `INTERNSHIP` and `TRAINING` can be active recommendation candidates.
- Excluded, unknown, cancelled, closed, expired or otherwise non-actionable opportunities must not be returned as actionable recommendations.
- JOB and INTERNSHIP use application eligibility and deadlines, not training capacity.
- TRAINING uses registration windows, capacity and waitlist state.
- Fresh and cached recommendations must follow identical rules.
- Any change that affects matching or availability must invalidate relevant cache entries.
- An upcoming training registration may be shown with an explicit upcoming state, but the UI must not imply it can be joined immediately.
- A full training programme without a waitlist must not be returned as actionable.
- A full training programme with FIFO waitlist may be returned as waitlist-only.

Use the current deterministic/free-first matching architecture unless a separately approved technical change is necessary. Do not introduce paid AI providers or transmit CV data to external AI services without approval.

---

## 9. Social Feed and out-of-scope boundaries

The Social Feed remains a core community capability and must not regress while implementing identity and career work.

Preserve existing privacy, ownership, reporting, moderation and rate-limit controls. New human/organization identity work must not accidentally grant users the ability to publish as an organization without verified membership.

The following remain out of scope:
- Scholarships.
- Competitions.
- Tuition, fees, instalments, financial aid and fee exemptions.
- Lectures, exams and academic course-content management.
- Standalone EVENT, CONFERENCE and VOLUNTEER opportunity catalogues.

---

## 10. Delivery and engineering rules

- No direct changes or commits to `main`.
- No merge or auto-merge without the owner's explicit approval.
- No force-push or destructive history rewrite.
- No production Supabase mutation, migration, deployment, deletion or credential rotation without explicit authorization.
- Use disposable local Supabase for database and integration testing.
- No real National IDs, real student records or personal phone numbers in fixtures/CI.
- Migrations are forward-only; never rewrite historical migrations.
- API, SQL, TypeScript, RLS, seeds, fixtures, OpenAPI and Android docs must express the same approved behavior.
- A mock proves only the adapter/test behavior; it does not prove a real external integration.
- Do not ask the product owner to reconfirm any decision in this document. Record technical decisions and proceed.

---

## 10A. Social Feed v2 — unified actors, images and sharing

Approved implementation decisions for the multi-identity Social Feed:

- **One actor abstraction.** `public.social_actors` maps every publishing identity to exactly one real platform identity: a `HUMAN` actor per Auth account (student, graduate or faculty) or an `ORGANIZATION` actor per verified company. No student or faculty member needs a `graduate_profiles` row, and no duplicate Auth account represents one person twice.
- **Organization publishing reuses the existing company model.** Owner and recruiter memberships may publish; a viewer is read-only; suspended or unverified companies cannot publish or stay visible. Authorization is evaluated on every action, never from client-supplied roles.
- **Images are metadata plus a private bucket.** `public.social_post_media` stores validated metadata; bytes live in the private `social-media` bucket. Uploads are validated by real file signature and dimensions (JPEG/PNG/WebP, 5 MB, 8000x8000, 10 per post, 25 MB per post). Delivery re-checks post visibility on every download; no permanent public or signed URL is stored.
- **Shares are references, not copies.** A share is a `social_posts` row with `shared_post_id`; `(shared_post_id, actor_id)` is unique so retries cannot duplicate a share, and shares of shares are rejected. When the original is hidden, removed or deleted, the share stops being readable and its `shared_post` projection becomes null, so moderation cannot be bypassed.
- **Moderation and rate limits extend to the new lifecycle.** Existing report ownership, duplicate-report prevention, audit history and thresholds are preserved. Removing content retires its media, share rate limits apply to the share action itself, and media upload has its own limit.
- **Legacy compatibility.** The original social RPCs remain as wrappers acting as the caller's personal actor; all historical posts, comments and likes are backfilled to the correct human actor without duplicated content.
- **Durable cleanup.** Removed and deleted images enter `private.social_media_cleanup_queue` with a retryable, leased claim/complete/fail lifecycle; retired storage paths can never be re-registered, so a retry cannot delete a newer unrelated post's image.

---
## 10B. Social threaded replies and post bookmarks

Approved additive Social Feed capabilities:

- **Threaded comment replies:** support one level only. A reply belongs to one top-level comment; replies to replies are rejected. Root deletion cascades to its direct replies. Existing v1/v2 clients retain their top-level-only response contracts; new clients use dedicated reply and root-comment v3 RPCs.
- **Social Post Bookmarks:** users save posts as their authenticated human account, independent of the selected publishing actor. Bookmark rows are private and owner-scoped; duplicate save/remove requests are idempotent. Hidden or otherwise unreadable content is omitted from saved-post retrieval, and permanent post deletion removes its bookmarks.
- **Additive feed state:** feed v3 adds `saved_by_me`; existing feed v2 remains available with its prior response shape.
- These capabilities do not change `saved_opportunities`, company publishing rules, social actor authorization, existing rate limits, or moderation policy.

---

## 11. External dependencies — only items that may remain externally blocked

These are dependencies, not undecided product rules:

| Dependency | Required to claim real integration | What can proceed without it |
|---|---|---|
| Institution authoritative identity source | Approved API/database contract, authorized test access and credentials | **Not required for the demo MVP.** The local synthetic registry and `SYNTHETIC_SEED` tests proceed without it. |
| SMS delivery provider | Supabase-supported provider configuration, credentials/sender approval and delivery test | **Not required for the demo MVP.** Registration is email-first and never requests an SMS OTP. Legacy phone demo login uses local Auth only. |
| Company verification evidence | A documented checklist of acceptable evidence and an authorized admin reviewer | Company submission, pending/review/reject/verify state machine, audit log, test fixtures |
| Production Supabase release access | Explicit owner authorization, target environment and release credentials | Local migrations, CI, deployment/runbook design, rollback rehearsal plan |

Do not stop independent implementation because one external dependency is missing. Mark only the real integration as externally blocked, document the exact evidence needed, and continue the rest of the phases.

---

## 12. Decision status

All product decisions described in this document are **FINAL** as of 2026-11-26. No product-scope or business-rule clarification is pending for the three execution phases covered by the Master Execution Prompt.

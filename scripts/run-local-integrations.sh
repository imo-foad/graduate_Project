#!/usr/bin/env bash
# End-to-end checks against the disposable LOCAL Supabase stack only.
# Requires the caller to have started Supabase and applied migrations + catalogue seeds.
set -euo pipefail
cd "$(dirname "$0")/.."

LOG_DIR=".ci-logs"
mkdir -p "$LOG_DIR"
need() { command -v "$1" >/dev/null || { echo "MISSING TOOL: $1" >&2; exit 3; }; }
for t in node supabase psql curl timeout; do need "$t"; done

# Refuse any non-local target before creating Auth users or touching Storage.
node scripts/assert-local-db.mjs "${DB_URL:-postgresql://postgres:postgres@127.0.0.1:54322/postgres}" >/dev/null
LOCAL_ENV="$(mktemp)"
FUNCTION_PID=""
CURRENT_SUITE=""
note_suite() { CURRENT_SUITE="$1"; }
# The decisive lines of the CV suites are published to the public job summary: workflow logs need
# repository-admin credentials, and a passing run must still be inspectable from outside.
publish_suite_result() {
  local log="$LOG_DIR/$1" last
  [ -f "$log" ] || return 0
  last="$(grep -a . "$log" | grep -aviE 'eyJ|bearer|apikey' | tail -n 1 | cut -c1-400)"
  # A public run annotation makes the decisive line readable outside the admin-only logs.
  [ -n "$last" ] && printf '::notice title=CV_PARSER_SUITE::%s | %s\n' "$1" "$last"
  [ -n "${GITHUB_STEP_SUMMARY:-}" ] || return 0
  { printf '**%s**\n\n```\n' "$1"
    grep -a . "$log" | grep -aviE 'eyJ|bearer|apikey' | tail -n 12 | cut -c1-300
    printf '```\n\n'; } >> "$GITHUB_STEP_SUMMARY"
}
cleanup() {
  local status=$?
  trap - EXIT
  # Workflow logs need repository-admin credentials; publish the failing suite (and a short,
  # credential-filtered tail) as a public run annotation so the failure is diagnosable.
  if [ "$status" -ne 0 ]; then
    local tail_text detail
    tail_text="$(tail -n 60 "$LOG_DIR/$CURRENT_SUITE" 2>/dev/null | grep -viE 'eyJ|bearer|apikey|password|secret|token' | tail -n 3 | tr '\n' ' ' | cut -c1-600)"
    detail="$(grep -a -m1 -E 'AssertionError|DIAGNOSTIC|Error:' "$LOG_DIR/$CURRENT_SUITE" 2>/dev/null | grep -viE 'eyJ|bearer|apikey' | cut -c1-500 | tr '\n' ' ')"
    printf '::error title=INTEGRATION_FAILED::%s (exit %s) | %s | %s\n' "${CURRENT_SUITE:-unknown suite}" "$status" "$detail" "$tail_text"
  fi
  if [ -n "$FUNCTION_PID" ]; then kill "$FUNCTION_PID" >/dev/null 2>&1 || true; wait "$FUNCTION_PID" >/dev/null 2>&1 || true; fi
  rm -f "$LOCAL_ENV"
  exit "$status"
}
trap cleanup EXIT

# Export only the local stack values needed by Auth, Storage and the Function.
supabase status -o env \
  --override-name api.url=SUPABASE_URL \
  --override-name auth.anon_key=SUPABASE_ANON_KEY \
  --override-name auth.service_role_key=SUPABASE_SERVICE_ROLE_KEY > "$LOCAL_ENV"
set -a
. "$LOCAL_ENV"
set +a

[ -n "${SUPABASE_URL:-}" ] || { echo "LOCAL SUPABASE URL missing" >&2; exit 4; }
[ -n "${SUPABASE_ANON_KEY:-}" ] || { echo "LOCAL ANON KEY missing" >&2; exit 4; }
[ -n "${SUPABASE_SERVICE_ROLE_KEY:-}" ] || { echo "LOCAL SERVICE ROLE KEY missing" >&2; exit 4; }
node --input-type=module - <<'NODE'
const u = new URL(process.env.SUPABASE_URL);
if (!["127.0.0.1", "localhost", "::1"].includes(u.hostname)) {
  console.error("REFUSING non-local Supabase API URL");
  process.exit(2);
}
NODE

# Disposable password: never write it to the repository, CI logs or artifacts.
export DEMO_PASSWORD="$(node --input-type=module -e 'import { randomBytes } from "node:crypto"; console.log(randomBytes(24).toString("base64url"))')"
echo "Provisioning synthetic Auth demo users (password omitted from logs)"
note_suite "demo-provision-first.log"
node scripts/provision-demo-users.mjs 2>&1 | tee "$LOG_DIR/demo-provision-first.log"
# The second pass verifies that provisioning is idempotent for already-created users.
note_suite "demo-provision-second.log"
node scripts/provision-demo-users.mjs 2>&1 | tee "$LOG_DIR/demo-provision-second.log"

npm run build:seed > "$LOG_DIR/integration-build-seed.log"
DEMO_SEED="supabase/seed/03_demo_profiles.sql"
[ -s "$DEMO_SEED" ] || { echo "DEMO PROFILE SEED MISSING" >&2; exit 1; }

# Run demo-profile/history seed twice and compare stable row counts.
psql "$DB_URL" -X -v ON_ERROR_STOP=1 --single-transaction -q -f "$DEMO_SEED"
EMAILS="'graduate.demo@alumni.test','graduate.android@alumni.test','graduate.data@alumni.test','graduate.cyber@alumni.test'"
PROFILE_COUNT="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.profiles where email in ($EMAILS)")"
GRADUATE_COUNT="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.graduate_profiles gp join public.profiles p on p.id=gp.profile_id where p.email in ($EMAILS)")"
SKILL_COUNT="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.graduate_skills gs join public.profiles p on p.id=gs.graduate_id where p.email in ($EMAILS) and gs.source='SEED'")"
SAMPLE_APP_COUNT_1="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.applications a join public.profiles p on p.id=a.graduate_id where p.email in ($EMAILS) and a.status_source='SEED_SAMPLE'")"
SAMPLE_HISTORY_COUNT_1="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.application_status_history h join public.applications a on a.id=h.application_id join public.profiles p on p.id=a.graduate_id where p.email in ($EMAILS) and h.source_type='SEED_SAMPLE'")"
[ "$PROFILE_COUNT" = "4" ] || { echo "Expected 4 profiles, got $PROFILE_COUNT" >&2; exit 1; }
[ "$GRADUATE_COUNT" = "4" ] || { echo "Expected 4 graduate profiles, got $GRADUATE_COUNT" >&2; exit 1; }
[ "$SKILL_COUNT" -gt 0 ] || { echo "Demo skill seed produced no rows" >&2; exit 1; }
[ "$SAMPLE_APP_COUNT_1" -gt 0 ] || { echo "Demo sample applications are missing" >&2; exit 1; }
psql "$DB_URL" -X -v ON_ERROR_STOP=1 --single-transaction -q -f "$DEMO_SEED"
SAMPLE_APP_COUNT_2="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.applications a join public.profiles p on p.id=a.graduate_id where p.email in ($EMAILS) and a.status_source='SEED_SAMPLE'")"
SAMPLE_HISTORY_COUNT_2="$(psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "select count(*) from public.application_status_history h join public.applications a on a.id=h.application_id join public.profiles p on p.id=a.graduate_id where p.email in ($EMAILS) and h.source_type='SEED_SAMPLE'")"
[ "$SAMPLE_APP_COUNT_1" = "$SAMPLE_APP_COUNT_2" ] || { echo "Demo application seed is not idempotent: $SAMPLE_APP_COUNT_1 -> $SAMPLE_APP_COUNT_2" >&2; exit 1; }
[ "$SAMPLE_HISTORY_COUNT_1" = "$SAMPLE_HISTORY_COUNT_2" ] || { echo "Demo history seed is not idempotent: $SAMPLE_HISTORY_COUNT_1 -> $SAMPLE_HISTORY_COUNT_2" >&2; exit 1; }
echo "PASS Auth provisioning + trigger-created profile rows: profiles=$PROFILE_COUNT, graduates=$GRADUATE_COUNT"
echo "PASS demo profile seed idempotency: skills=$SKILL_COUNT, sample applications=$SAMPLE_APP_COUNT_2, sample history=$SAMPLE_HISTORY_COUNT_2"

# Serve the actual Edge Function through the local Supabase gateway with JWT verification ON.
# The function additionally calls auth.getUser(), so both gateway and handler auth paths are exercised.
supabase functions serve --env-file "$LOCAL_ENV" > "$LOG_DIR/functions-serve.log" 2>&1 &
FUNCTION_PID=$!
READY=0
READY_STREAK=0
CODE="000"
for _ in $(seq 1 60); do
  CODE="$(curl -sS -o /dev/null -w '%{http_code}' -H "apikey: $SUPABASE_ANON_KEY" "$SUPABASE_URL/functions/v1/recommend" 2>/dev/null || true)"
  # The handler rejects non-POST methods before reading the JWT, so a loaded function returns HTTP 405.
  # Require two consecutive 405 responses: a one-off gateway response is not proof of a stable function worker.
  if [ "$CODE" = "405" ]; then
    READY_STREAK=$((READY_STREAK + 1))
    if [ "$READY_STREAK" -ge 2 ]; then READY=1; break; fi
  else
    READY_STREAK=0
  fi
  if ! kill -0 "$FUNCTION_PID" >/dev/null 2>&1; then
    echo "Edge Function serve process exited early (last HTTP $CODE)" >&2
    tail -100 "$LOG_DIR/functions-serve.log" >&2
    exit 1
  fi
  sleep 1
done
[ "$READY" = "1" ] || {
  echo "Edge Function gateway did not become stably ready: expected two consecutive HTTP 405 GET responses, got $CODE (streak $READY_STREAK)" >&2
  tail -100 "$LOG_DIR/functions-serve.log" >&2
  exit 1
}

# The first-admin bootstrap test must run before the synthetic university seed creates
# its ten local platform-admin fixtures. The integration deletes its temporary bootstrap
# account and leaves the one-time bootstrap slot empty for the subsequent synthetic seed.
note_suite "onboarding-integration.log"
timeout 300s node tests/integration/onboarding.integration.mjs 2>&1 | tee "$LOG_DIR/onboarding-integration.log"

# Email-first registration against the local synthetic registry: no SMS, real Mailpit confirmation.
note_suite "registration-integration.log"
timeout 300s node tests/integration/registration.integration.mjs 2>&1 | tee "$LOG_DIR/registration-integration.log"

# Provision/apply the typed synthetic university data twice; target guards run before Auth/database I/O.
echo "Provisioning and applying synthetic university dataset (local only)"
note_suite "university-seed.log"
node scripts/seed-university-demo.mjs 2>&1 | tee "$LOG_DIR/university-seed.log"
# Verify Student/Faculty academic-record privacy and server-owned platform-admin authorization.
note_suite "university-dataset-integration.log"
node tests/integration/university-dataset.integration.mjs 2>&1 | tee "$LOG_DIR/university-dataset-integration.log"

note_suite "http-integration.log"
timeout 300s node tests/integration/local-supabase.integration.mjs 2>&1 | tee "$LOG_DIR/http-integration.log"
# ---- Independent HTTP suites ----------------------------------------------------------------------
# A Social Feed failure must not hide the CV Storage cleanup result, so these two suites are captured
# separately: each keeps its own log and its own exit status. The run continues while the local stack is
# healthy, and the script still exits non-zero when either suite failed.
INDEPENDENT_FAILURES=()
require_independent_suite() {
  local log="$1" label="$2"
  shift 2
  note_suite "$log"
  local status=0
  "$@" 2>&1 | tee "$LOG_DIR/$log" || status=$?
  publish_suite_result "$log"
  if [ "$status" -ne 0 ]; then
    INDEPENDENT_FAILURES+=("$label")
    printf '::error title=INTEGRATION_SUITE_FAILED::%s failed (exit %s); see %s\n' "$label" "$status" "$log"
  fi
  return 0
}

# Social Feed v2: multi-actor publishing, private images, shares and moderation through the real gateway.
require_independent_suite "social-feed-integration.log" "Social Feed HTTP" \
  timeout 300s node tests/integration/social-feed.integration.mjs
# CV Storage cleanup: real private objects, the service-role worker and approved account deletion.
require_independent_suite "cv-cleanup-integration.log" "CV cleanup HTTP" \
  timeout 300s node tests/integration/cv-cleanup.integration.mjs
# A syntax check or a suite that never executed must not look like evidence, so the explicit success
# marker with a positive check count is required before the remaining suites run.
if ! grep -Eq '^CV CLEANUP INTEGRATION PASSED: [1-9][0-9]* checks$' "$LOG_DIR/cv-cleanup-integration.log"; then
  INDEPENDENT_FAILURES+=("CV cleanup HTTP success marker")
  printf '::error title=CV_CLEANUP_MARKER_MISSING::%s\n' \
    "cv-cleanup-integration.log has no 'CV CLEANUP INTEGRATION PASSED: N checks' line with N > 0"
fi
if [ "${#INDEPENDENT_FAILURES[@]}" -ne 0 ]; then
  printf 'INDEPENDENT SUITE FAILURES: %s\n' "${INDEPENDENT_FAILURES[*]}" >&2
  exit 1
fi
note_suite "cv-parse-integration.log"
timeout 300s node tests/integration/cv-parse.integration.mjs 2>&1 | tee "$LOG_DIR/cv-parse-integration.log"
# Repeat the focused cleanup suites three consecutive times to expose race flakiness.
for attempt in 1 2 3; do
  echo "=== CV cleanup HTTP integration pass $attempt/3"
  note_suite "cv-cleanup-integration-$attempt.log"
  timeout 300s node tests/integration/cv-cleanup.integration.mjs 2>&1 | tee "$LOG_DIR/cv-cleanup-integration-$attempt.log"
  publish_suite_result "cv-cleanup-integration-$attempt.log"

  echo "=== CV Storage upload race pass $attempt/3"
  note_suite "cv-storage-upload-race-$attempt.log"
  timeout 300s bash tests/db/cv-storage-upload-race.sh 2>&1 | tee "$LOG_DIR/cv-storage-upload-race-$attempt.log"
  publish_suite_result "cv-storage-upload-race-$attempt.log"
done

for attempt in 1 2 3; do
  echo "=== CV cleanup runner unit tests pass $attempt/3"
  note_suite "cv-cleanup-runner-$attempt.log"
  node --experimental-strip-types --disable-warning=ExperimentalWarning --test tests/cv-cleanup-runner.test.ts 2>&1 | tee "$LOG_DIR/cv-cleanup-runner-$attempt.log"
done
# Malformed, oversized, encrypted, foreign and concurrent CV inputs through the same HTTP gateway.
note_suite "cv-parser-robustness.log"
timeout 300s node tests/integration/cv-parser-robustness.integration.mjs 2>&1 | tee "$LOG_DIR/cv-parser-robustness.log"
publish_suite_result "cv-parser-robustness.log"
note_suite "cv-parser-evaluation.log"
timeout 300s node scripts/evaluate-cv-parser-local.mjs 2>&1 | tee "$LOG_DIR/cv-parser-evaluation.log"
publish_suite_result "cv-parser-evaluation.log"
# Ten independent graduate accounts: unique CVs, profile tracks, review and full app journeys.
note_suite "career-cohort-round1.log"
timeout 900s node tests/integration/career-cohort.integration.mjs round1 2>&1 | tee "$LOG_DIR/career-cohort-round1.log"
note_suite "career-cohort-round2.log"
timeout 900s node tests/integration/career-cohort.integration.mjs round2 2>&1 | tee "$LOG_DIR/career-cohort-round2.log"
# Run after the other demo-account journeys because this deliberately exhausts rate-limit buckets.
note_suite "rate-limits-integration.log"
timeout 300s node tests/integration/rate-limits.integration.mjs 2>&1 | tee "$LOG_DIR/rate-limits-integration.log"

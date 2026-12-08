#!/usr/bin/env bash
# Real database proof: clean local DB -> every discovered migration -> idempotent seeds -> 25 pgTAP files -> concurrency + local HTTP. LOCAL ONLY.
# Needs: Docker, Supabase CLI, psql, Node. `supabase db reset` DESTROYS the local database: DB_URL is validated first.
# Never use a Cloud URL, never `supabase link`. Every failed command fails this script (no silent skips).
set -euo pipefail
cd "$(dirname "$0")/.."

# ---- 0. guard: parsed host must be exactly 127.0.0.1 / localhost / ::1, port numeric (runs BEFORE any other tool)
export DB_URL="${DB_URL:-postgresql://postgres:postgres@127.0.0.1:54322/postgres}"
command -v node >/dev/null || { echo "REFUSING: node is required to validate DB_URL" >&2; exit 2; }
node scripts/assert-local-db.mjs "$DB_URL" || exit 2
EXPECTED_PORT="${SUPABASE_DB_PORT:-54322}"   # [db] port of the local Supabase stack
ACTUAL_PORT="$(node -e 'console.log(new URL(process.argv[1]).port)' "$DB_URL")"
[ "$ACTUAL_PORT" = "$EXPECTED_PORT" ] || { echo "REFUSING: DB_URL port $ACTUAL_PORT != local Supabase DB port $EXPECTED_PORT" >&2; exit 2; }

LOG_DIR=".ci-logs"; mkdir -p "$LOG_DIR"
redact_ci_file() {
  sed -E -i \
    -e 's/sb_secret_[A-Za-z0-9_-]{20,}/[REDACTED_LOCAL_SUPABASE_SECRET]/g' \
    -e 's/sb_publishable_[A-Za-z0-9_-]{20,}/[REDACTED_LOCAL_SUPABASE_PUBLISHABLE]/g' \
    -e 's/^[[:space:]│]*(Secret Key|Publishable Key|Anon Key|Service Role Key|JWT Secret|DB URL)[[:space:]│]*.*/[REDACTED_LOCAL_SUPABASE_VALUE]/' \
    -e 's/eyJ[A-Za-z0-9_-]{20,}[.][A-Za-z0-9_-]{10,}[.][A-Za-z0-9_-]{10,}/[REDACTED_LOCAL_JWT]/g' \
    -e 's/(SERVICE_ROLE_KEY|ANON_KEY|JWT_SECRET|DB_PASSWORD|S3_ACCESS_KEY_ID|S3_SECRET_ACCESS_KEY)[[:space:]]*=[[:space:]]*[^[:space:]]+/[REDACTED_CREDENTIAL_ASSIGNMENT]/Ig' \
    -e 's/Authorization: Bearer [A-Za-z0-9._-]{20,}/Authorization: Bearer [REDACTED]/Ig' \
    -e 's/apikey: [A-Za-z0-9._-]{20,}/apikey: [REDACTED]/Ig' "$1"
}
redact_ci_logs_on_exit() {
  local status=$?
  trap - EXIT
  set +e
  if [ -n "${START_LOG:-}" ]; then rm -f "$START_LOG"; fi
  if [ -d "$LOG_DIR" ]; then
    while IFS= read -r -d '' file; do redact_ci_file "$file"; done < <(find "$LOG_DIR" -type f -print0)
  fi
  # Job logs and summaries are not readable without repository-admin credentials. A workflow error
  # annotation is rendered on the public run page, so announce the failing stage (and a short
  # redacted tail) there. Only already-redacted logs are quoted.
  if [ "$status" -ne 0 ]; then
    local announce=""
    for file in "$LOG_DIR"/db-reset.log "$LOG_DIR"/pgtap.log "$LOG_DIR"/local-integrations.log; do
      [ -s "$file" ] && announce="$(tail -n 4 "$file" | tr '\n' ' ' | cut -c1-700)"
    done
    printf '::error title=DB_TESTS_FAILED::exit %s after %s | %s\n' "$status" "${STAGE:-unknown stage}" "$announce"
  fi
  if [ "$status" -ne 0 ] && [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
      echo "## Database job failed (exit $status)"
      for file in "$LOG_DIR"/environment.txt "$LOG_DIR"/db-reset.log \
                  "$LOG_DIR"/supabase-start.log "$LOG_DIR"/pgtap-15-focused.log "$LOG_DIR"/pgtap.log "$LOG_DIR"/concurrency.log "$LOG_DIR"/cv-cleanup-concurrency.log \
                  "$LOG_DIR"/local-integrations.log; do
        [ -s "$file" ] || continue
        echo "### $(basename "$file")"
        echo '```'
        tail -n 30 "$file"
        echo '```'
      done
    } >> "$GITHUB_STEP_SUMMARY"
  fi
  exit "$status"
}
trap redact_ci_logs_on_exit EXIT
fail() { echo "FAILED: $*" >&2; exit 1; }
need() { command -v "$1" >/dev/null || { echo "MISSING TOOL: $1" >&2; exit 3; }; }
q() { psql "$DB_URL" -X -At -v ON_ERROR_STOP=1 -c "$1"; }

# ---- environment evidence
for t in supabase psql docker npm; do need "$t"; done
echo "=== environment"
{ uname -sr; sed -n 's/^PRETTY_NAME=//p' /etc/os-release 2>/dev/null || true
  docker --version; docker info --format 'docker server {{.ServerVersion}}' 2>/dev/null || true
  echo "node $(node -v)"; echo "supabase CLI $(supabase --version)"; psql --version; } | tee "$LOG_DIR/environment.txt"
docker info >/dev/null 2>&1 || fail "Docker daemon is not reachable"

STAGE="A supabase start"
# ---- A. start local stack and wait for PostgreSQL
echo "=== A. supabase start"
START_LOG="$(mktemp)"
START_STATUS=0
supabase start >"$START_LOG" 2>&1 || START_STATUS=$?
if [ "$START_STATUS" -ne 0 ]; then
  cp "$START_LOG" "$LOG_DIR/supabase-start.log"
fi
rm -f "$START_LOG"
START_LOG=""
[ "$START_STATUS" -eq 0 ] || fail "supabase start failed (exit $START_STATUS; see redacted .ci-logs/supabase-start.log)"
echo "Supabase local stack started."
ready=0; for _ in $(seq 1 30); do q "select 1" >/dev/null 2>&1 && { ready=1; break; }; sleep 2; done
[ "$ready" = 1 ] || fail "PostgreSQL did not become ready on $ACTUAL_PORT"
echo "PostgreSQL server_version: $(q 'show server_version')" | tee -a "$LOG_DIR/environment.txt"

STAGE="B db reset"
# ---- B. clean reset applies EVERY migration (checked in the CLI output AND in the migration table)
echo "=== B. supabase db reset"
supabase db reset 2>&1 | tee "$LOG_DIR/db-reset.log"
shopt -s nullglob; MIGRATIONS=(supabase/migrations/*.sql); shopt -u nullglob
[ "${#MIGRATIONS[@]}" -gt 0 ] || fail "no SQL migrations were dynamically discovered"
PREVIOUS_VERSION=""
for f in "${MIGRATIONS[@]}"; do
  name="$(basename "$f")"
  [[ "$name" =~ ^([0-9]{4})_[A-Za-z0-9][A-Za-z0-9_.-]*[.]sql$ ]] || fail "migration filename is not four-digit versioned: $name"
  version="${BASH_REMATCH[1]}"
  if [[ -n "$PREVIOUS_VERSION" ]] && [[ ! "$version" > "$PREVIOUS_VERSION" ]]; then
    fail "migration versions must be unique and increasing: $name follows $PREVIOUS_VERSION"
  fi
  PREVIOUS_VERSION="$version"
  grep -q "$name" "$LOG_DIR/db-reset.log" || fail "db reset output does not show $name as applied"
done
WANT="$(for f in "${MIGRATIONS[@]}"; do basename "$f" | sed -E 's/^([0-9]{4})_.*/\1/'; done | paste -sd, -)"
GOT="$(q "select coalesce(string_agg(version, ',' order by version), '') from supabase_migrations.schema_migrations")"
[ "$WANT" = "$GOT" ] || fail "migration table has [$GOT], expected [$WANT]"
echo "migrations applied: $GOT"

STAGE="C seeds"
# ---- C. seeds (loaded twice: must be idempotent) + integrity checks
echo "=== C. seeds"
npm run build:seed
for pass in 1 2; do
  for f in supabase/seed/01_skills.sql supabase/seed/02_catalogue.sql; do
    psql "$DB_URL" -X -v ON_ERROR_STOP=1 --single-transaction -q -f "$f" || fail "seed $f failed (pass $pass)"
  done
done
WANT_SKILLS="$(node -e 'console.log(JSON.parse(require("fs").readFileSync("fixtures/skills.json","utf8")).length)')"
WANT_OPPS="$(node -e 'console.log(JSON.parse(require("fs").readFileSync("fixtures/opportunities.json","utf8")).length)')"
[ "$(q 'select count(*) from public.skills')" = "$WANT_SKILLS" ] || fail "skills count != $WANT_SKILLS"
[ "$(q 'select count(*) from public.opportunities')" = "$WANT_OPPS" ] || fail "opportunities count != $WANT_OPPS"
[ "$(q 'select count(*) from public.opportunity_skills os left join public.skills s on s.id = os.skill_id where s.id is null')" = "0" ] || fail "opportunity_skills reference unknown skills"
echo "seed OK: $WANT_SKILLS skills, $WANT_OPPS opportunities (idempotent on second load)"

STAGE="D pgTAP"
# ---- D. pgTAP: all twenty-five files must run and pass
echo "=== D. supabase test db"
EXPECTED_TESTS=(01_register_for_event 02_rpc_rules 03_rls_security 04_storage_cv_ownership 05_recommendation_cache 06_company_workflow 07_admin_company_controls 08_cv_parse_lifecycle 09_cv_intelligence 10_cancelled_scope_guard 12_social_feed 13_social_moderation_rate_limits 14_secure_graduate_onboarding 15_three_type_scope 16_cv_cleanup_queue 17_recommendation_availability 18_identity_and_organizations 19_product_lifecycle 20_synthetic_identity_registry 21_cv_cleanup_lifecycle 22_admin_mobile_read_contracts 22_registration_email_idempotency 23_profile_career_management 23_social_multi_actor_media_sharing 24_social_replies_bookmarks 25_faculty_projects)
for t in "${EXPECTED_TESTS[@]}"; do [ -f "supabase/tests/database/$t.test.sql" ] || fail "missing test file $t"; done
# Run the historically fragile auth/catalogue test alone first; require a real TAP plan.
echo "=== D1. focused Test 15"
supabase test db supabase/tests/database/15_three_type_scope.test.sql 2>&1 | tee "$LOG_DIR/pgtap-15-focused.log"
if grep -Eq '^(not ok|Result: FAIL)|Failed [0-9]+' "$LOG_DIR/pgtap-15-focused.log"; then fail "focused Test 15 reported failures"; fi
grep -Fq "supabase/tests/database/15_three_type_scope.test.sql" "$LOG_DIR/pgtap-15-focused.log" || fail "focused pgTAP output does not show Test 15 execution"
grep -Eq '^Files=1, Tests=[1-9][0-9]*,' "$LOG_DIR/pgtap-15-focused.log" || fail "focused Test 15 did not execute a non-empty TAP plan"
grep -Fxq 'Result: PASS' "$LOG_DIR/pgtap-15-focused.log" || fail "focused Test 15 TAP plan did not pass"
echo "=== D2. full pgTAP suite"
supabase test db 2>&1 | tee "$LOG_DIR/pgtap.log"
for t in "${EXPECTED_TESTS[@]}"; do grep -q "$t.test.sql" "$LOG_DIR/pgtap.log" || fail "pgTAP output does not show $t.test.sql"; done
if grep -Eq '^(not ok|Result: FAIL)|Failed [0-9]+' "$LOG_DIR/pgtap.log"; then fail "pgTAP reported failures"; fi
grep -Eq '^Files=26, Tests=[1-9][0-9]*,' "$LOG_DIR/pgtap.log" || fail "full pgTAP suite did not execute all 26 files with a non-empty TAP plan"
grep -Fxq 'Result: PASS' "$LOG_DIR/pgtap.log" || fail "full pgTAP TAP plan did not pass"

STAGE="E concurrency"
# ---- E. real concurrent sessions
echo "=== E. concurrency"
bash tests/db/concurrency.sh 2>&1 | tee "$LOG_DIR/concurrency.log"

STAGE="E2 CV Storage immutable-path concurrency"
for attempt in 1 2 3; do
  echo "=== CV cleanup metadata concurrency pass $attempt/3"
  bash tests/db/cv-cleanup-concurrency.sh 2>&1 | tee -a "$LOG_DIR/cv-cleanup-concurrency.log"
done

STAGE="F integrations"
# ---- F. local HTTP integration: Auth provisioning + demo seed + Storage API + Edge Function
echo "=== F. local Supabase HTTP integration"
bash scripts/run-local-integrations.sh 2>&1 | tee "$LOG_DIR/local-integrations.log"

echo "DB TESTS PASSED"

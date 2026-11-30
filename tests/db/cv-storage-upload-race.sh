#!/usr/bin/env bash
# Real local Storage API upload vs CV tombstone race (issue #18).
# A temporary AFTER INSERT trigger pauses an actual Storage API upload after its RLS
# policy has acquired the shared path advisory lock, and the second session then deletes
# the metadata. Both orderings are exercised against the real local Storage API, the real
# INSERT policy and the real worker rather than hand-inserted Storage rows.
#
# Verified behaviour of the concurrent (upload-in-flight) ordering: the deletion commits,
# the API's own insert is then re-checked against the fresh tombstone and rejected, and the
# path keeps exactly one durable cleanup entry with no live metadata and no readable bytes.
# A control probe (same trigger, no concurrent deletion) proves the pause itself commits a
# normal upload, so a rejection is attributable to the race and not to the test seam.
set -euo pipefail
cd "$(dirname "$0")/../.."

for tool in node psql curl; do
  command -v "$tool" >/dev/null || { echo "MISSING TOOL: $tool" >&2; exit 3; }
done

DB_URL="${DB_URL:-postgresql://postgres:postgres@127.0.0.1:54322/postgres}"
node scripts/assert-local-db.mjs "$DB_URL" >/dev/null

: "${SUPABASE_URL:?SUPABASE_URL must come from the disposable local Supabase stack}"
: "${SUPABASE_ANON_KEY:?SUPABASE_ANON_KEY must come from the disposable local Supabase stack}"
: "${SUPABASE_SERVICE_ROLE_KEY:?SUPABASE_SERVICE_ROLE_KEY must come from the disposable local Supabase stack}"

node --input-type=module - "$SUPABASE_URL" <<'NODE'
const url = new URL(process.argv[2]);
if (url.protocol !== "http:" || !["127.0.0.1", "localhost", "[::1]"].includes(url.hostname) ||
    url.port !== "54321") {
  console.error("REFUSING Storage race outside the disposable local Supabase API");
  process.exit(2);
}
NODE

TMP="$(mktemp -d)"
TAG="$(node --input-type=module -e 'import { randomUUID } from "node:crypto"; console.log(randomUUID())')"
EMAIL="issue18-storage-race-$TAG@tests.local"
TEST_PASSWORD="$(node --input-type=module -e 'import { randomBytes } from "node:crypto"; console.log(randomBytes(24).toString("base64url"))')"
OWNER=""
USER_TOKEN=""
DELETE_PATH=""
UPLOAD_PATH=""
PREFLIGHT_PATH=""
PROBE_PATH=""
DELETE_DOC=""
UPLOAD_DOC=""
BARRIER_PID=""
BARRIER_READ=""
BARRIER_WRITE=""
BARRIER_KEY=""
DELETE_PID=""
UPLOAD_PID=""
FAILS=0

P() {
  psql "$DB_URL" -X -q -t -A -v ON_ERROR_STOP=1 -c "$1"
}

check() {
  local name="$1" expected="$2" actual="$3"
  if [ "$expected" = "$actual" ]; then
    echo "PASS $name"
  else
    echo "FAIL $name (expected=$expected actual=$actual)"
    FAILS=$((FAILS + 1))
  fi
}

assert_lock_key() {
  local lock_key="${1-}" variable_name="${2:-<unknown>}" call_site="${3:-<unknown>}"
  if [[ ! "$lock_key" =~ ^-?[0-9]+$ ]]; then
    echo "ERROR invalid advisory lock key: variable=$variable_name call_site=$call_site value=${lock_key:-<empty>}" >&2
    return 2
  fi
}

wait_for_app_lock_wait() {
  local app="${1-}" diagnostic_log="${2:-}" lock_key="${3:-}" variable_name="${4:-lock_key}"
  local call_site="${5:-wait_for_app_lock_wait}" count
  if [ -n "$lock_key" ]; then
    assert_lock_key "$lock_key" "$variable_name" "$call_site" || return $?
  fi

  for _ in $(seq 1 1000); do
    if [ -n "$lock_key" ]; then
      count="$(P "select count(*) from pg_catalog.pg_stat_activity a
                   join pg_catalog.pg_locks l on l.pid = a.pid
                  where a.application_name = '$app'
                    and a.state = 'active'
                    and a.wait_event_type = 'Lock'
                    and a.wait_event = 'advisory'
                    and l.locktype = 'advisory'
                    and not l.granted
                    and l.objsubid = 1
                    and ((l.classid::bigint << 32) | l.objid::bigint) = ($lock_key)::bigint")"
    else
      count="$(P "select count(*) from pg_catalog.pg_stat_activity
                   where application_name = '$app'
                     and state = 'active'
                     and wait_event_type = 'Lock'
                     and wait_event = 'advisory'")"
    fi

    if [ "$count" -ge 1 ]; then
      if [ -n "$lock_key" ]; then
        P "select a.pid || ' | ' || coalesce(a.application_name,'') || ' | ' ||
                  coalesce(a.wait_event_type,'') || ' | ' || coalesce(a.wait_event,'') || ' | ' ||
                  coalesce(l.classid::text,'') || ':' || coalesce(l.objid::text,'') || ':' ||
                  coalesce(l.objsubid::text,'') || ' | ' || left(a.query, 500)
             from pg_catalog.pg_stat_activity a
             join pg_catalog.pg_locks l on l.pid = a.pid
            where a.application_name = '$app'
              and a.state = 'active'
              and a.wait_event = 'advisory'
              and l.locktype = 'advisory'
              and not l.granted
              and l.objsubid = 1
              and ((l.classid::bigint << 32) | l.objid::bigint) = ($lock_key)::bigint" >&2
      else
        P "select a.pid || ' | ' || coalesce(a.application_name,'') || ' | ' ||
                  coalesce(a.wait_event_type,'') || ' | ' || coalesce(a.wait_event,'') || ' | ' ||
                  coalesce(l.classid::text,'') || ':' || coalesce(l.objid::text,'') || ':' ||
                  coalesce(l.objsubid::text,'') || ' | ' || left(a.query, 500)
             from pg_catalog.pg_stat_activity a
             left join pg_catalog.pg_locks l
               on l.pid = a.pid and l.locktype = 'advisory' and not l.granted
            where a.application_name = '$app'
              and a.state = 'active'
              and a.wait_event = 'advisory'" >&2
      fi
      return 0
    fi
    sleep 0.01
  done

  echo "TIMEOUT waiting for PostgreSQL advisory lock wait: app=$app variable=$variable_name call_site=$call_site key=${lock_key:-<any-advisory-lock>}" >&2
  P "select a.application_name || ' | ' || coalesce(a.state,'') || ' | ' ||
          coalesce(a.wait_event_type,'') || ' | ' || coalesce(a.wait_event,'') || ' | ' ||
          coalesce(l.classid::text,'') || ':' || coalesce(l.objid::text,'') || ':' ||
          coalesce(l.objsubid::text,'') || ' | ' || left(a.query, 500)
     from pg_catalog.pg_stat_activity a
     left join pg_catalog.pg_locks l on l.pid = a.pid and l.locktype = 'advisory' and not l.granted
    where a.state = 'active' and a.pid <> pg_backend_pid()
    order by a.application_name" >&2 || true
  if [ -n "$diagnostic_log" ] && [ -s "$diagnostic_log" ]; then
    echo "BLOCKED SESSION SQL LOG ($app):" >&2
    tail -n 40 "$diagnostic_log" >&2
  fi
  return 1
}

wait_for_storage_insert_lock_wait() {
  local lock_key="${1-}" variable_name="${2:-lock_key}" call_site="${3:-wait_for_storage_insert_lock_wait}" count
  assert_lock_key "$lock_key" "$variable_name" "$call_site" || return $?

  for _ in $(seq 1 1000); do
    count="$(P "select count(*) from pg_catalog.pg_stat_activity a
                 join pg_catalog.pg_locks l on l.pid = a.pid
                where a.state = 'active'
                  and a.wait_event_type = 'Lock'
                  and a.wait_event = 'advisory'
                  and l.locktype = 'advisory'
                  and not l.granted
                  and l.objsubid = 1
                  and ((l.classid::bigint << 32) | l.objid::bigint) = ($lock_key)::bigint
                  and a.query ~* 'insert'")"
    [ "$count" -ge 1 ] && return 0
    sleep 0.01
  done
  echo "TIMEOUT waiting for Storage API INSERT: variable=$variable_name call_site=$call_site key=$lock_key" >&2
  echo "HINT: the production Storage API issues 'insert into \"objects\"' (unqualified, search_path=storage)." >&2
  echo "      The statement is identified by the exact advisory-lock key, the wait state and the 'insert' text." >&2
  P "select a.application_name || ' | ' || coalesce(a.state,'') || ' | ' ||
          coalesce(a.wait_event_type,'') || ' | ' || coalesce(a.wait_event,'') || ' | ' ||
          coalesce(l.classid::text,'') || ':' || coalesce(l.objid::text,'') || ':' ||
          coalesce(l.objsubid::text,'') || ' | ' || left(a.query, 500)
     from pg_catalog.pg_stat_activity a
     left join pg_catalog.pg_locks l on l.pid = a.pid and l.locktype = 'advisory' and not l.granted
    where a.state = 'active' and a.pid <> pg_backend_pid()
    order by a.application_name" >&2 || true
  return 1
}

start_barrier() {
  local key="$1" marker="$2" line
  BARRIER_KEY="$key"
  unset ISSUE18_BARRIER_PSQL ISSUE18_BARRIER_PSQL_PID 2>/dev/null || true
  coproc ISSUE18_BARRIER_PSQL { psql "$DB_URL" -X -q -A -t; }
  BARRIER_PID="$ISSUE18_BARRIER_PSQL_PID"
  BARRIER_READ="${ISSUE18_BARRIER_PSQL[0]}"
  BARRIER_WRITE="${ISSUE18_BARRIER_PSQL[1]}"
  printf '%s\n' "select pg_catalog.pg_advisory_lock($key);" "\\echo $marker" >&"$BARRIER_WRITE"
  while IFS= read -r -t 10 line <&"$BARRIER_READ"; do
    [ -z "$line" ] && continue
    [ "$line" = "$marker" ] && return 0
  done
  echo "TIMEOUT acquiring deterministic Storage race barrier" >&2
  return 1
}

release_barrier() {
  local marker="$1" line
  [ -n "$BARRIER_PID" ] || return 0
  printf '%s\n' "select pg_catalog.pg_advisory_unlock($BARRIER_KEY);" "\\echo $marker" "\\q" >&"$BARRIER_WRITE"
  while IFS= read -r -t 10 line <&"$BARRIER_READ"; do
    [ "$line" = "$marker" ] && break
  done
  wait "$BARRIER_PID"
  exec {BARRIER_READ}<&-
  exec {BARRIER_WRITE}>&-
  BARRIER_PID=""
}

upload_in_background() {
  local object_path="$1" prefix="$2"
  # Every upload starts a fresh attempt count so the trigger can tell the API's rolled-back
  # permission probe (attempt 1) from the INSERT that commits (attempt 2). Preflight uploads run
  # before the race fixtures (and their sequence) exist.
  P "do \$\$ begin
       if pg_catalog.to_regclass('issue18_storage_race.cv_upload_attempt_seq') is not null then
         alter sequence issue18_storage_race.cv_upload_attempt_seq restart with 1;
       end if;
     end \$\$" >/dev/null
  (
    local code
    code="$(curl -sS -o "$TMP/$prefix.body" -w '%{http_code}' \
      -X POST "$SUPABASE_URL/storage/v1/object/cv-documents/$object_path" \
      -H "apikey: $SUPABASE_ANON_KEY" \
      -H "Authorization: Bearer $USER_TOKEN" \
      -H "Content-Type: application/pdf" \
      -H "x-upsert: false" \
      --data-binary "@$TMP/cv.pdf" 2>"$TMP/$prefix.curl.err")" || code="000"
    printf '%s\n' "$code" > "$TMP/$prefix.status"
  ) &
  UPLOAD_PID=$!
}

download_status() {
  local object_path="$1" prefix="$2"
  curl -sS -o "$TMP/$prefix.body" -w '%{http_code}' \
    "$SUPABASE_URL/storage/v1/object/cv-documents/$object_path" \
    -H "apikey: $SUPABASE_ANON_KEY" \
    -H "Authorization: Bearer $USER_TOKEN" 2>/dev/null || true
}

# Service-role download bypasses owner RLS, so it proves the bytes physically exist (or not) even after
# the owner's metadata and access are gone.
admin_download_status() {
  local object_path="$1" prefix="$2"
  curl -sS -o "$TMP/$prefix.body" -w '%{http_code}' \
    "$SUPABASE_URL/storage/v1/object/cv-documents/$object_path" \
    -H "apikey: $SUPABASE_SERVICE_ROLE_KEY" \
    -H "Authorization: Bearer $SUPABASE_SERVICE_ROLE_KEY" 2>/dev/null || true
}

cleanup() {
  local status=$?
  trap - EXIT
  set +e

  # Release any held barrier before stopping blocked sessions.
  if [ -n "$BARRIER_PID" ]; then
    printf '%s\n' "select pg_catalog.pg_advisory_unlock($BARRIER_KEY);" "\\q" >&"$BARRIER_WRITE" 2>/dev/null
    kill "$BARRIER_PID" >/dev/null 2>&1
    wait "$BARRIER_PID" >/dev/null 2>&1
  fi
  [ -n "$UPLOAD_PID" ] && kill "$UPLOAD_PID" >/dev/null 2>&1
  [ -n "$DELETE_PID" ] && kill "$DELETE_PID" >/dev/null 2>&1
  [ -n "$UPLOAD_PID" ] && wait "$UPLOAD_PID" >/dev/null 2>&1
  [ -n "$DELETE_PID" ] && wait "$DELETE_PID" >/dev/null 2>&1

  # Remove the test-only pause trigger before attempting any Storage cleanup.
  psql "$DB_URL" -X -q -v ON_ERROR_STOP=1 -c \
    "drop trigger if exists zz_issue18_pause_storage_insert on storage.objects;
     drop schema if exists issue18_storage_race cascade;" >/dev/null 2>&1

  if [ -n "$USER_TOKEN" ]; then
    for object_path in "$DELETE_PATH" "$UPLOAD_PATH" "$PREFLIGHT_PATH" "$PROBE_PATH"; do
      [ -n "$object_path" ] || continue
      curl -sS -o /dev/null -X DELETE \
        "$SUPABASE_URL/storage/v1/object/cv-documents/$object_path" \
        -H "apikey: $SUPABASE_ANON_KEY" \
        -H "Authorization: Bearer $USER_TOKEN" >/dev/null 2>&1
    done
  fi

  if [ -n "$OWNER" ]; then
    curl -sS -o /dev/null -X DELETE "$SUPABASE_URL/auth/v1/admin/users/$OWNER" \
      -H "apikey: $SUPABASE_ANON_KEY" \
      -H "Authorization: Bearer $SUPABASE_SERVICE_ROLE_KEY" >/dev/null 2>&1
    psql "$DB_URL" -X -q -v ON_ERROR_STOP=1 -c \
      "delete from public.cv_documents where storage_path in ('$DELETE_PATH', '$UPLOAD_PATH');
       delete from private.cv_cleanup_queue where storage_path in ('$DELETE_PATH', '$UPLOAD_PATH');
       delete from auth.users where id = '$OWNER';" >/dev/null 2>&1
  fi

  check "test-only Storage insert trigger is absent after cleanup" "0" \
    "$(P "select count(*) from pg_catalog.pg_trigger where tgname = 'zz_issue18_pause_storage_insert' and not tgisinternal")"
  check "no test Storage object rows remain after cleanup" "0" \
    "$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name in ('$DELETE_PATH', '$UPLOAD_PATH', '$PREFLIGHT_PATH')")"
  check "no test CV metadata or cleanup tombstones remain after cleanup" "0" \
    "$(P "select (select count(*) from public.cv_documents where storage_path in ('$DELETE_PATH', '$UPLOAD_PATH')) + (select count(*) from private.cv_cleanup_queue where storage_path in ('$DELETE_PATH', '$UPLOAD_PATH'))")"

  rm -rf "$TMP"
  if [ "$status" -ne 0 ]; then exit "$status"; fi
  if [ "$FAILS" -ne 0 ]; then
    echo "CV STORAGE UPLOAD RACE FAILED: $FAILS checks" >&2
    exit 1
  fi
}
trap cleanup EXIT

# Provision one disposable user through local Auth so the upload uses a real authenticated JWT.
node --input-type=module - "$TMP/create-user.json" "$EMAIL" "$TEST_PASSWORD" <<'NODE'
import { writeFileSync } from "node:fs";
const [, , output, email, password] = process.argv;
writeFileSync(output, JSON.stringify({ email, password, email_confirm: true,
  user_metadata: { full_name: "Issue 18 Storage Race Fixture" } }), { mode: 0o600 });
NODE
CREATE_STATUS="$(curl -sS -o "$TMP/create-user.response" -w '%{http_code}' \
  -X POST "$SUPABASE_URL/auth/v1/admin/users" \
  -H "apikey: $SUPABASE_ANON_KEY" \
  -H "Authorization: Bearer $SUPABASE_SERVICE_ROLE_KEY" \
  -H "Content-Type: application/json" \
  --data-binary "@$TMP/create-user.json")"
check "local Auth provisions the disposable race account" "1" "$(case "$CREATE_STATUS" in 200|201) echo 1 ;; *) echo 0 ;; esac)"
OWNER="$(node --input-type=module - "$TMP/create-user.response" <<'NODE'
import { readFileSync } from "node:fs";
const user = JSON.parse(readFileSync(process.argv[2], "utf8"));
process.stdout.write(user.id ?? "");
NODE
)"
[ -n "$OWNER" ] || { echo "PREREQUISITE FAILED: local Auth did not return a user ID" >&2; exit 2; }

node --input-type=module - "$TMP/login.json" "$EMAIL" "$TEST_PASSWORD" <<'NODE'
import { writeFileSync } from "node:fs";
const [, , output, email, password] = process.argv;
writeFileSync(output, JSON.stringify({ email, password }), { mode: 0o600 });
NODE
LOGIN_STATUS="$(curl -sS -o "$TMP/login.response" -w '%{http_code}' \
  -X POST "$SUPABASE_URL/auth/v1/token?grant_type=password" \
  -H "apikey: $SUPABASE_ANON_KEY" \
  -H "Content-Type: application/json" \
  --data-binary "@$TMP/login.json")"
check "disposable race account receives an authenticated Storage token" "200" "$LOGIN_STATUS"
USER_TOKEN="$(node --input-type=module - "$TMP/login.response" <<'NODE'
import { readFileSync } from "node:fs";
const payload = JSON.parse(readFileSync(process.argv[2], "utf8"));
process.stdout.write(payload.access_token ?? "");
NODE
)"
[ -n "$USER_TOKEN" ] || { echo "PREREQUISITE FAILED: local Auth did not return an access token" >&2; exit 2; }

# Only a synthetic PDF is uploaded. Its bytes remain inside the disposable local Storage stack.
printf '%%PDF-1.4\n%% Issue 18 synthetic local Storage race\n1 0 obj << /Type /Catalog >> endobj\n%%%%EOF\n' > "$TMP/cv.pdf"
chmod 600 "$TMP/cv.pdf"
DELETE_PATH="$OWNER/issue18-delete-first-$TAG.pdf"
UPLOAD_PATH="$OWNER/issue18-upload-first-$TAG.pdf"
PREFLIGHT_PATH="$OWNER/issue18-preflight-$TAG.pdf"
PROBE_PATH="$OWNER/issue18-pause-probe-$TAG.pdf"

P "insert into public.cv_documents (graduate_id, storage_path, file_type, size_bytes)
   values ('$OWNER', '$DELETE_PATH', 'pdf', 128)
   returning id" > "$TMP/delete-doc.id"
DELETE_DOC="$(tr -d '[:space:]' < "$TMP/delete-doc.id")"
P "insert into public.cv_documents (graduate_id, storage_path, file_type, size_bytes)
   values ('$OWNER', '$UPLOAD_PATH', 'pdf', 128)
   returning id" > "$TMP/upload-doc.id"
UPLOAD_DOC="$(tr -d '[:space:]' < "$TMP/upload-doc.id")"
[ -n "$DELETE_DOC" ] && [ -n "$UPLOAD_DOC" ] || {
  echo "PREREQUISITE FAILED: could not create both CV metadata fixtures" >&2
  exit 2
}

# Verify the disposable user's JWT and the fresh-path Storage policy independently of the race.
upload_in_background "$PREFLIGHT_PATH" "preflight-upload"
set +e
wait "$UPLOAD_PID"; PREFLIGHT_WAIT_STATUS=$?
set -e
UPLOAD_PID=""
PREFLIGHT_HTTP_STATUS="$(cat "$TMP/preflight-upload.status" 2>/dev/null || echo 000)"
check "authenticated Storage API accepts a fresh user-owned path before the race" "1" \
  "$(case "$PREFLIGHT_HTTP_STATUS" in 200|201) echo 1 ;; *) echo 0 ;; esac)"
check "preflight Storage bytes are readable" "200" "$(download_status "$PREFLIGHT_PATH" "preflight-download")"
PREFLIGHT_DELETE_STATUS="$(curl -sS -o "$TMP/preflight-delete.body" -w '%{http_code}' \
  -X DELETE "$SUPABASE_URL/storage/v1/object/cv-documents/$PREFLIGHT_PATH" \
  -H "apikey: $SUPABASE_ANON_KEY" \
  -H "Authorization: Bearer $USER_TOKEN" 2>"$TMP/preflight-delete.curl.err")" || PREFLIGHT_DELETE_STATUS="000"
check "preflight object cleanup succeeds through Storage API" "1" \
  "$(case "$PREFLIGHT_DELETE_STATUS" in 200|204) echo 1 ;; *) echo 0 ;; esac)"
check "preflight object bytes are gone before race fixtures start" "0" \
  "$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name = '$PREFLIGHT_PATH'")"
[ "$PREFLIGHT_WAIT_STATUS" -eq 0 ] && [ "$PREFLIGHT_HTTP_STATUS" = "200" ] || {
  echo "PREREQUISITE FAILED: authenticated Storage upload preflight did not succeed" >&2
  exit 2
}

# Check the exact authenticated INSERT policy helper against the upload-first path before starting
# either transaction. This separates a baseline auth/RLS failure from a tombstone race.
UPLOAD_POLICY_PROBE="$(P "begin;
  set local role authenticated;
  select set_config('request.jwt.claims',
    jsonb_build_object('sub', '$OWNER', 'role', 'authenticated')::text, true);
  select auth.uid()::text || '|' || private.check_cv_upload_allowed('$UPLOAD_PATH')::text;
  rollback")"
UPLOAD_POLICY_ALLOWED="$(printf '%s\n' "$UPLOAD_POLICY_PROBE" | tail -n 1 | cut -d'|' -f2)"
check "authenticated RLS helper allows a fresh unretired upload path" "true" "$UPLOAD_POLICY_ALLOWED"

# Prove the HTTP Storage API accepts the exact path already referenced by a live cv_documents row.
# This isolates a possible upload-policy issue from the later concurrent tombstone ordering.
upload_in_background "$UPLOAD_PATH" "upload-first-exact-path-preflight"
set +e
wait "$UPLOAD_PID"; EXACT_PATH_UPLOAD_WAIT=$?
set -e
UPLOAD_PID=""
EXACT_PATH_UPLOAD_STATUS="$(cat "$TMP/upload-first-exact-path-preflight.status" 2>/dev/null || echo 000)"
if [ "$EXACT_PATH_UPLOAD_STATUS" != "200" ] && [ "$EXACT_PATH_UPLOAD_STATUS" != "201" ]; then
  echo "EXACT_PATH_STORAGE_PRECHECK_BODY:"
  sed "s/$OWNER/[TEST_USER]/g" "$TMP/upload-first-exact-path-preflight.body" | head -c 1200
  echo
fi
check "Storage API accepts upload to the live CV metadata path before any tombstone" "1" \
  "$(case "$EXACT_PATH_UPLOAD_STATUS" in 200|201) echo 1 ;; *) echo 0 ;; esac)"
check "exact-path preflight uploaded bytes are readable" "200" \
  "$(download_status "$UPLOAD_PATH" "upload-first-exact-path-download")"
EXACT_PATH_DELETE_STATUS="$(curl -sS -o "$TMP/upload-first-exact-path-delete.body" -w '%{http_code}' \
  -X DELETE "$SUPABASE_URL/storage/v1/object/cv-documents/$UPLOAD_PATH" \
  -H "apikey: $SUPABASE_ANON_KEY" \
  -H "Authorization: Bearer $USER_TOKEN" 2>"$TMP/upload-first-exact-path-delete.curl.err")" || EXACT_PATH_DELETE_STATUS="000"
check "exact-path preflight object deletes cleanly before the race" "1" \
  "$(case "$EXACT_PATH_DELETE_STATUS" in 200|204) echo 1 ;; *) echo 0 ;; esac)"
check "exact-path preflight leaves no Storage row before the race" "0" \
  "$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name = '$UPLOAD_PATH'")"
[ "$EXACT_PATH_UPLOAD_WAIT" -eq 0 ] && [ "$EXACT_PATH_UPLOAD_STATUS" = "200" ] && \
  { [ "$EXACT_PATH_DELETE_STATUS" = "200" ] || [ "$EXACT_PATH_DELETE_STATUS" = "204" ]; } || {
  echo "PREREQUISITE FAILED: Storage API does not support upload on the live metadata path" >&2
  exit 2
}

# The second object path has live CV metadata but no Storage row yet. Its HTTP upload is
# paused by an AFTER INSERT trigger after the production RLS policy has acquired the path lock.
check "upload-first object path starts without a Storage object row" "0" \
  "$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name = '$UPLOAD_PATH'")"

# One temporary AFTER INSERT trigger pauses an actual Storage API upload after its RLS policy has
# acquired the shared path advisory lock. It is installed once and reused by the control probe and
# by ordering B, so both go through the identical production policy and lock protocol.
UPLOAD_BARRIER=918180000000001102
P "create schema issue18_storage_race;
   create table issue18_storage_race.upload_first_insert_events (
     storage_path text primary key,
     attempt integer not null,
     backend_pid integer not null,
     txid bigint not null,
     inserted_at timestamptz not null default now()
   );
   -- Counts INSERT attempts per upload request. nextval() is not transactional, so the count survives
   -- the rollback of the API's permission-probe transaction; upload_in_background() restarts it for
   -- every request.
   create sequence issue18_storage_race.cv_upload_attempt_seq;
   create function issue18_storage_race.pause_storage_insert()
   returns trigger language plpgsql security definer set search_path = ''
   as \$pause\$
   declare
     v_attempt bigint;
   begin
     -- The pinned Storage API (supabase CLI 3.3.0 -> storage-api v1.98.5) opens every upload with a
     -- permission-probe INSERT (`UpsertObjectProbe`) inside a transaction it always rolls back, and
     -- only then performs the INSERT that actually commits. Pausing the probe can never prove an
     -- upload-first ordering: its path lock disappears with the rollback, so the real INSERT would
     -- simply meet the already-committed tombstone. Pause only from the second attempt on, i.e. the
     -- write that commits. A build without a permission probe makes attempt 1 the real write, which
     -- the control-probe assertion below detects explicitly.
     v_attempt := pg_catalog.nextval('issue18_storage_race.cv_upload_attempt_seq');
     if new.bucket_id = 'cv-documents' and new.name in ('$UPLOAD_PATH', '$PROBE_PATH', '$DELETE_PATH')
        and v_attempt < 2 then
       return new;
     end if;
     if new.bucket_id = 'cv-documents' and new.name in ('$UPLOAD_PATH', '$PROBE_PATH', '$DELETE_PATH') then
       raise log 'ISSUE18_TEST_UPLOAD_AFTER_INSERT_TRIGGER_REACHED';
       insert into issue18_storage_race.upload_first_insert_events(storage_path, attempt, backend_pid, txid)
       values (new.name, v_attempt::integer, pg_catalog.pg_backend_pid(), pg_catalog.txid_current())
       on conflict (storage_path) do nothing;
       -- Transaction-scoped: released by the upload's own COMMIT/ROLLBACK, so a cancelled
       -- statement can never leave a session lock behind in the API's pooled connection.
       perform pg_catalog.pg_advisory_xact_lock($UPLOAD_BARRIER);
     end if;
     return new;
   end
   \$pause\$;
   create trigger zz_issue18_pause_storage_insert
   after insert on storage.objects
   for each row execute function issue18_storage_race.pause_storage_insert();" >/dev/null

# Control probe: the same trigger pausing a real Storage API upload with NO concurrent deletion must
# still commit. A failure here isolates the pause from the race it is meant to prove.
start_barrier "$UPLOAD_BARRIER" "UPLOAD_BARRIER_READY"
upload_in_background "$PROBE_PATH" "pause-probe"
wait_for_storage_insert_lock_wait "$UPLOAD_BARRIER" "UPLOAD_BARRIER" "pause probe INSERT waits inside the test trigger"
release_barrier "PROBE_BARRIER_RELEASED"
set +e
wait "$UPLOAD_PID"; PROBE_WAIT_STATUS=$?
set -e
UPLOAD_PID=""
PROBE_HTTP_STATUS="$(cat "$TMP/pause-probe.status" 2>/dev/null || echo 000)"
PROBE_BODY="$(tr -d '\n\r' < "$TMP/pause-probe.body" 2>/dev/null | sed "s/$OWNER/[TEST_USER]/g" | cut -c1-200)"
check "a paused Storage API upload commits without any concurrent deletion" "1" \
  "$(case "$PROBE_HTTP_STATUS" in 200|201) echo 1 ;; *) echo 0 ;; esac)"
# The pause must have landed on the INSERT that commits, not on the API's rolled-back probe.
check "the pause target is the committing Storage INSERT, not the permission probe" "1" \
  "$(P "select count(*) from issue18_storage_race.upload_first_insert_events
         where storage_path = '$PROBE_PATH' and attempt >= 2")"
[ "$PROBE_WAIT_STATUS" -eq 0 ] && { [ "$PROBE_HTTP_STATUS" = "200" ] || [ "$PROBE_HTTP_STATUS" = "201" ]; } || \
  echo "PAUSE_PROBE_DIAGNOSTICS http=$PROBE_HTTP_STATUS body=${PROBE_BODY:-<empty>}" >&2
curl -sS -o /dev/null -X DELETE "$SUPABASE_URL/storage/v1/object/cv-documents/$PROBE_PATH" \
  -H "apikey: $SUPABASE_ANON_KEY" -H "Authorization: Bearer $USER_TOKEN" >/dev/null 2>&1 || true
P "delete from issue18_storage_race.upload_first_insert_events where storage_path = '$PROBE_PATH'" >/dev/null

# Ordering A: deletion acquires the shared path lock and remains uncommitted.
DELETE_PATH_LOCK="$(P "select pg_catalog.hashtextextended('$DELETE_PATH', 18082026::bigint)")"
assert_lock_key "$DELETE_PATH_LOCK" "DELETE_PATH_LOCK" "computed before delete-first ordering"
DELETE_BARRIER=918180000000001101
start_barrier "$DELETE_BARRIER" "DELETE_BARRIER_READY"
PGAPPNAME="issue18-storage-delete-first" psql "$DB_URL" -X -q -v ON_ERROR_STOP=1 \
  >"$TMP/delete-first.log" 2>&1 <<SQL &
begin;
set local application_name = 'issue18-storage-delete-first';
select pg_catalog.set_config('request.jwt.claims',
  jsonb_build_object('sub', '$OWNER', 'role', 'authenticated')::text, true);
set local role authenticated;
select public.delete_cv_document('$DELETE_DOC');
reset role;
select pg_catalog.pg_advisory_lock($DELETE_BARRIER);
commit;
SQL
DELETE_PID=$!
wait_for_app_lock_wait "issue18-storage-delete-first" "" "" "no lock-key filter" "delete-first metadata waits for barrier"

upload_in_background "$DELETE_PATH" "delete-first-upload"
wait_for_storage_insert_lock_wait "$DELETE_PATH_LOCK" "DELETE_PATH_LOCK" "delete-first Storage API upload waits on production path lock"
release_barrier "DELETE_BARRIER_RELEASED"
set +e
wait "$DELETE_PID"; DELETE_STATUS=$?
wait "$UPLOAD_PID"; UPLOAD_WAIT_STATUS=$?
set -e
DELETE_PID=""; UPLOAD_PID=""
UPLOAD_HTTP_STATUS="$(cat "$TMP/delete-first-upload.status" 2>/dev/null || echo 000)"
check "storage upload blocks on the path lock while deletion is uncommitted, then is rejected" \
  "1" "$([ "$DELETE_STATUS" -eq 0 ] && { [ "$UPLOAD_HTTP_STATUS" = "400" ] || [ "$UPLOAD_HTTP_STATUS" = "403" ]; } && \
    [ "$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name = '$DELETE_PATH'")" = "0" ] && \
    [ "$(P "select count(*) from private.cv_cleanup_queue where storage_path = '$DELETE_PATH'")" = "1" ] && \
    [ "$(download_status "$DELETE_PATH" "delete-first-download")" != "200" ] && echo 1 || echo 0)"
check "delete-first tombstone is committed with no live CV metadata" "0" \
  "$(P "select count(*) from public.cv_documents d join private.cv_cleanup_queue q on q.storage_path = d.storage_path where q.storage_path = '$DELETE_PATH'")"
# The rejection must be attributable to the retirement guard, not to an unrelated Storage error.
# If the guard were missing, the upload would reach the AFTER INSERT barrier and record an event here.
check "delete-first upload is refused before any Storage INSERT reaches the test barrier" "0" \
  "$(P "select count(*) from issue18_storage_race.upload_first_insert_events where storage_path = '$DELETE_PATH'")"
DELETE_FIRST_BODY="$(tr -d '\n\r' < "$TMP/delete-first-upload.body" 2>/dev/null | sed "s/$OWNER/[TEST_USER]/g" | cut -c1-300)"
echo "DELETE_FIRST_DIAGNOSTICS http=$UPLOAD_HTTP_STATUS trigger_events=$(P "select count(*) from issue18_storage_race.upload_first_insert_events where storage_path = '$DELETE_PATH'") body=${DELETE_FIRST_BODY:-<empty>}"
check "delete-first refusal is a Storage authorization rejection for the retired path" "1" \
  "$(printf '%s' "$DELETE_FIRST_BODY" | grep -qiE 'AccessDenied|row.level security|Unauthorized' && echo 1 || echo 0)"

UPLOAD_PATH_LOCK="$(P "select pg_catalog.hashtextextended('$UPLOAD_PATH', 18082026::bigint)")"
assert_lock_key "$UPLOAD_PATH_LOCK" "UPLOAD_PATH_LOCK" "computed before upload-first ordering"
# Ordering B: the real Storage API INSERT passes its RLS WITH CHECK first. The temporary
# AFTER INSERT trigger pauses that same transaction before commit. The RLS policy has already
# acquired the production path advisory lock; metadata deletion must wait for it to commit.
start_barrier "$UPLOAD_BARRIER" "UPLOAD_BARRIER_READY"
RACE_START_MS="$(date +%s%3N)"
upload_in_background "$UPLOAD_PATH" "upload-first"
wait_for_storage_insert_lock_wait "$UPLOAD_BARRIER" "UPLOAD_BARRIER" "upload-first Storage API INSERT pauses inside test trigger"
UPLOAD_WAIT_MS=$(( $(date +%s%3N) - RACE_START_MS ))

PGAPPNAME="issue18-storage-delete-after-upload" psql "$DB_URL" -X -q -v ON_ERROR_STOP=1 \
  >"$TMP/delete-after-upload.log" 2>&1 <<SQL &
begin;
set local application_name = 'issue18-storage-delete-after-upload';
select pg_catalog.set_config('request.jwt.claims',
  jsonb_build_object('sub', '$OWNER', 'role', 'authenticated')::text, true);
set local role authenticated;
select public.delete_cv_document('$UPLOAD_DOC');
reset role;
commit;
SQL
DELETE_PID=$!
wait_for_app_lock_wait "issue18-storage-delete-after-upload" "$TMP/delete-after-upload.log" "$UPLOAD_PATH_LOCK" "UPLOAD_PATH_LOCK" "upload-first metadata DELETE waits on production path lock"
release_barrier "UPLOAD_BARRIER_RELEASED"
RACE_RELEASE_MS=$(( $(date +%s%3N) - RACE_START_MS ))
set +e
wait "$UPLOAD_PID"; UPLOAD_WAIT_STATUS=$?
wait "$DELETE_PID"; DELETE_STATUS=$?
set -e
UPLOAD_PID=""; DELETE_PID=""
UPLOAD_HTTP_STATUS="$(cat "$TMP/upload-first.status" 2>/dev/null || echo 000)"
if [ "$UPLOAD_HTTP_STATUS" != "200" ] && [ "$UPLOAD_HTTP_STATUS" != "201" ]; then
  echo "UPLOAD_FIRST_STORAGE_ERROR_BODY (test-only response):"
  sed "s/$OWNER/[TEST_USER]/g" "$TMP/upload-first.body" | head -c 1200
  echo
fi
UPLOAD_FIRST_TRIGGER_EVENTS="$(P "select count(*) from issue18_storage_race.upload_first_insert_events where storage_path = '$UPLOAD_PATH'")"
UPLOAD_FIRST_OBJECTS_BEFORE_WORKER="$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name = '$UPLOAD_PATH'")"
UPLOAD_FIRST_QUEUE_PENDING_BEFORE_WORKER="$(P "select count(*) from private.cv_cleanup_queue where storage_path = '$UPLOAD_PATH' and status = 'PENDING'")"
UPLOAD_FIRST_METADATA_BEFORE_WORKER="$(P "select count(*) from public.cv_documents where storage_path = '$UPLOAD_PATH'")"
UPLOAD_FIRST_DOWNLOAD_BEFORE_WORKER="$(download_status "$UPLOAD_PATH" "upload-first-before-worker")"
# One line, sanitized and always published by the workflow annotation, so a failing run is diagnosable
# from the public run page (workflow logs themselves need repository-admin credentials).
UPLOAD_FIRST_ERROR_BODY="$(tr -d '\n\r' < "$TMP/upload-first.body" 2>/dev/null | sed "s/$OWNER/[TEST_USER]/g" | cut -c1-300)"
echo "UPLOAD_FIRST_DIAGNOSTICS http=$UPLOAD_HTTP_STATUS upload_wait=$UPLOAD_WAIT_STATUS delete_exit=$DELETE_STATUS trigger_events=$UPLOAD_FIRST_TRIGGER_EVENTS objects=$UPLOAD_FIRST_OBJECTS_BEFORE_WORKER pending_queue=$UPLOAD_FIRST_QUEUE_PENDING_BEFORE_WORKER live_metadata=$UPLOAD_FIRST_METADATA_BEFORE_WORKER download=$UPLOAD_FIRST_DOWNLOAD_BEFORE_WORKER wait_ms=$UPLOAD_WAIT_MS release_ms=$RACE_RELEASE_MS body=${UPLOAD_FIRST_ERROR_BODY:-<empty>}"
# Ordering B establishes the upload-first outcome deterministically. The upload's own transaction has
# already passed the production RLS WITH CHECK and inserted the row, then pauses inside the test-only
# AFTER INSERT trigger while still holding the production path advisory lock. The metadata deletion must
# therefore wait for that lock, and once the barrier is released the upload commits and MUST return
# HTTP 200/201 with a real object row. A 400/403 here means the synchronization failed to reproduce the
# ordering, which is a test failure rather than an acceptable alternative outcome.
UPLOAD_COMMITTED=0
case "$UPLOAD_HTTP_STATUS" in 200|201) UPLOAD_COMMITTED=1 ;; esac
echo "UPLOAD_FIRST_OUTCOME committed=$UPLOAD_COMMITTED trigger_events=$UPLOAD_FIRST_TRIGGER_EVENTS"
UPLOAD_FIRST_ADMIN_DOWNLOAD_BEFORE_WORKER="$(admin_download_status "$UPLOAD_PATH" "upload-first-admin-before-worker")"
UPLOAD_FIRST_ADMIN_BYTES_MATCH=0
if [ "$UPLOAD_FIRST_ADMIN_DOWNLOAD_BEFORE_WORKER" = "200" ] && \
   cmp -s "$TMP/cv.pdf" "$TMP/upload-first-admin-before-worker.body"; then
  UPLOAD_FIRST_ADMIN_BYTES_MATCH=1
fi
check "upload-first Storage API upload commits with HTTP 200/201" "1" \
  "$(case "$UPLOAD_HTTP_STATUS" in 200|201) echo 1 ;; *) echo 0 ;; esac)"
check "upload-first upload transaction reached the post-INSERT test barrier exactly once" "1" "$UPLOAD_FIRST_TRIGGER_EVENTS"
check "upload-first metadata deletion commits" "0" "$DELETE_STATUS"
check "upload-first keeps exactly one real Storage object row before the worker" "1" "$UPLOAD_FIRST_OBJECTS_BEFORE_WORKER"
check "upload-first object bytes are service-role readable before the worker" "200" "$UPLOAD_FIRST_ADMIN_DOWNLOAD_BEFORE_WORKER"
check "upload-first object bytes match the uploaded fixture before the worker" "1" "$UPLOAD_FIRST_ADMIN_BYTES_MATCH"
check "upload-first path keeps exactly one durable cleanup tombstone" "1" \
  "$(P "select case when count(*) = 1 then 1 else 0 end from private.cv_cleanup_queue where storage_path = '$UPLOAD_PATH'")"
check "upload-first tombstone is pending before the worker" "1" "$UPLOAD_FIRST_QUEUE_PENDING_BEFORE_WORKER"
check "upload-first never leaves live CV metadata next to a tombstone" "0" \
  "$(P "select count(*) from public.cv_documents d join private.cv_cleanup_queue q on q.storage_path = d.storage_path where q.storage_path = '$UPLOAD_PATH'")"
check "upload-first metadata row is gone before the worker" "0" "$UPLOAD_FIRST_METADATA_BEFORE_WORKER"
# Production cv_objects_select authorises a Storage read by owner folder, not by live metadata, so the
# owner may still read the orphan at the Storage layer until the worker removes it. The application's
# download flow resolves cv_documents first, so once the metadata row is gone it can no longer authorise
# a CV download. Asserting Storage-level denial here would require changing production RLS, which this
# suite must never do; the durable cleanup exists precisely to close this orphan window.
check "no live CV metadata authorises an application download for the retired path" "0" \
  "$UPLOAD_FIRST_METADATA_BEFORE_WORKER"
echo "ORPHAN_WINDOW_DIAGNOSTICS owner_storage_read_before_worker=$UPLOAD_FIRST_DOWNLOAD_BEFORE_WORKER admin_storage_read_before_worker=$UPLOAD_FIRST_ADMIN_DOWNLOAD_BEFORE_WORKER"

# The service-role worker removes the actual uploaded bytes and Storage metadata row.
WORKER_STATUS="$(curl -sS -o "$TMP/worker.response" -w '%{http_code}' \
  -X POST "$SUPABASE_URL/functions/v1/cleanup-cv-objects" \
  -H "apikey: $SUPABASE_ANON_KEY" \
  -H "Authorization: Bearer $SUPABASE_SERVICE_ROLE_KEY" \
  -H "Content-Type: application/json" \
  --data '{}')"
check "worker accepts the local service-role cleanup request" "200" "$WORKER_STATUS"
UPLOAD_FIRST_OBJECTS_AFTER_WORKER="$(P "select count(*) from storage.objects where bucket_id = 'cv-documents' and name = '$UPLOAD_PATH'")"
UPLOAD_FIRST_QUEUE_DONE_AFTER_WORKER="$(P "select count(*) from private.cv_cleanup_queue where storage_path = '$UPLOAD_PATH' and status = 'DONE'")"
UPLOAD_FIRST_DOWNLOAD_AFTER_WORKER="$(download_status "$UPLOAD_PATH" "upload-first-after-worker")"
echo "UPLOAD_FIRST_WORKER_DIAGNOSTICS objects_after=$UPLOAD_FIRST_OBJECTS_AFTER_WORKER done_queue=$UPLOAD_FIRST_QUEUE_DONE_AFTER_WORKER download_after=$UPLOAD_FIRST_DOWNLOAD_AFTER_WORKER"
UPLOAD_FIRST_ADMIN_DOWNLOAD_AFTER_WORKER="$(admin_download_status "$UPLOAD_PATH" "upload-first-admin-after-worker")"
echo "UPLOAD_FIRST_WORKER_ADMIN_DIAGNOSTICS admin_download_after=$UPLOAD_FIRST_ADMIN_DOWNLOAD_AFTER_WORKER"
check "no upload-first Storage row survives the worker" "0" "$UPLOAD_FIRST_OBJECTS_AFTER_WORKER"
check "the worker physically deleted the upload-first object (service-role bytes are gone)" "1" \
  "$(case "$UPLOAD_FIRST_ADMIN_DOWNLOAD_AFTER_WORKER" in 200) echo 0 ;; *) echo 1 ;; esac)"
check "the upload-first tombstone reaches DONE after the worker" "1" "$UPLOAD_FIRST_QUEUE_DONE_AFTER_WORKER"
check "no upload-first bytes are downloadable after the worker" "1" \
  "$(case "$UPLOAD_FIRST_DOWNLOAD_AFTER_WORKER" in 200) echo 0 ;; *) echo 1 ;; esac)"

if [ "$FAILS" -eq 0 ]; then
  echo "CV STORAGE UPLOAD RACE PASSED"
else
  echo "CV STORAGE UPLOAD RACE FAILED: $FAILS checks" >&2
  exit 1
fi

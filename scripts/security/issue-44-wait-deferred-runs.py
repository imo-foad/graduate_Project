#!/usr/bin/env python3
"""Wait for deferred Actions runs using paginated list inventory (never prints response bodies)."""
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone

API_VERSION = "2022-11-28"
PAGE_SIZE = 100
MAX_PAGES = 1000


class DeferredRunError(RuntimeError):
    pass


def parse_required_ids(raw: str) -> list[int]:
    values = [item.strip() for item in raw.split(",") if item.strip()]
    try:
        ids = [int(item) for item in values]
    except ValueError as error:
        raise DeferredRunError("deferred run list contains a non-numeric id") from error
    if any(item <= 0 for item in ids):
        raise DeferredRunError("deferred run list contains an invalid id")
    if len(ids) != len(set(ids)):
        raise DeferredRunError("deferred run list contains duplicate ids")
    return sorted(ids)


def validate_run_inventory(runs: list[dict], expected: int) -> dict[int, str]:
    if len(runs) != expected:
        raise DeferredRunError("workflow run pagination did not match total_count")
    statuses: dict[int, str] = {}
    for run in runs:
        try:
            run_id = int(run["id"])
            status = str(run["status"])
        except (KeyError, TypeError, ValueError) as error:
            raise DeferredRunError("workflow run inventory item is incomplete") from error
        if run_id <= 0 or not status or run_id in statuses:
            raise DeferredRunError("workflow run inventory contains an invalid or duplicate item")
        statuses[run_id] = status
    return statuses


def api_json_with_retry(url: str, attempts: int = 6, deadline: float | None = None) -> dict:
    """Retry bounded GitHub rate-limit, secondary-throttle, server and transport failures."""
    last_error = "workflow run inventory request failed"
    for attempt in range(attempts):
        request = urllib.request.Request(
            url,
            headers={
                "Accept": "application/vnd.github+json",
                "Authorization": "Bearer " + os.environ["GITHUB_TOKEN"],
                "X-GitHub-Api-Version": API_VERSION,
                "User-Agent": "issue-44-deferred-run-inventory",
            },
        )
        try:
            with urllib.request.urlopen(request, timeout=45) as response:
                payload = json.loads(response.read(16 * 1024 * 1024 + 1).decode("utf-8"))
            if not isinstance(payload, dict):
                raise DeferredRunError("workflow run inventory response is not an object")
            return payload
        except urllib.error.HTTPError as error:
            status = error.code
            headers = error.headers
            error.close()
            retryable = status == 429 or status in (500, 502, 503, 504)
            delay = None
            if status == 403:
                retry_after = headers.get("Retry-After")
                remaining = headers.get("X-RateLimit-Remaining")
                if retry_after:
                    retryable = True
                    try:
                        delay = int(retry_after)
                    except ValueError:
                        delay = 30
                elif remaining == "0":
                    retryable = True
                    try:
                        reset = int(headers.get("X-RateLimit-Reset", "0"))
                        delay = max(1, min(reset - int(time.time()) + 1, 300))
                    except ValueError:
                        delay = 60
                else:
                    retryable = False
            elif status == 429 or status in (500, 502, 503, 504):
                retry_after = headers.get("Retry-After")
                if retry_after:
                    try:
                        delay = int(retry_after)
                    except ValueError:
                        delay = 30
            last_error = f"workflow run inventory request failed: http={status}"
            if not retryable or attempt + 1 == attempts:
                raise DeferredRunError(last_error) from None
            if delay is None:
                delay = min(5 * (2 ** attempt), 60)
        except (urllib.error.URLError, TimeoutError, OSError) as error:
            last_error = "workflow run inventory transport failure"
            if attempt + 1 == attempts:
                raise DeferredRunError(last_error) from error
            delay = min(5 * (2 ** attempt), 60)
        except (UnicodeDecodeError, json.JSONDecodeError) as error:
            raise DeferredRunError("workflow run inventory JSON parsing failed") from error

        delay = max(1, min(int(delay), 300))
        if deadline is not None and time.monotonic() + delay >= deadline:
            raise DeferredRunError("rate limit wait would exceed the deferred-run deadline")
        print(
            f"DEFERRED_RUN_INVENTORY_RETRY={attempt + 1}/{attempts - 1} "
            f"WAIT_SECONDS={delay}",
            flush=True,
        )
        time.sleep(delay)
    raise DeferredRunError(last_error)


def _collect_run_inventory_once(repo: str, token: str, created_after: str,
                                deadline: float | None) -> dict[int, str]:
    """Enumerate a fixed created-time window; tolerate runs created during pagination."""
    upper = datetime.now(timezone.utc).replace(microsecond=0).strftime("%Y-%m-%dT%H:%M:%SZ")
    statuses: dict[int, str] = {}
    expected = 0
    for page in range(1, MAX_PAGES + 1):
        query = urllib.parse.urlencode({
            "created": created_after + ".." + upper,
            "per_page": PAGE_SIZE,
            "page": page,
        })
        url = f"https://api.github.com/repos/{repo}/actions/runs?{query}"
        payload = api_json_with_retry(url, deadline=deadline)
        page_total = payload.get("total_count")
        batch = payload.get("workflow_runs")
        if not isinstance(page_total, int) or page_total < 0 or not isinstance(batch, list):
            raise DeferredRunError("workflow run inventory response omitted required fields")
        expected = page_total
        for run in batch:
            try:
                run_id = int(run["id"])
                status = str(run["status"])
            except (KeyError, TypeError, ValueError) as error:
                raise DeferredRunError("workflow run inventory item is incomplete") from error
            if run_id <= 0 or not status:
                raise DeferredRunError("workflow run inventory contains an invalid item")
            statuses.setdefault(run_id, status)
        if len(batch) < PAGE_SIZE or len(statuses) >= expected:
            break
    if len(statuses) < expected:
        raise DeferredRunError("workflow run inventory ended before total_count")
    return statuses


def collect_run_statuses(repo: str, token: str, created_after: str,
                         deadline: float | None = None) -> dict[int, str]:
    if not repo or repo.count("/") != 1 or not token or not created_after:
        raise DeferredRunError("required GitHub inventory settings are missing")
    last_error = "workflow run inventory pagination failed"
    for attempt in range(3):
        try:
            return _collect_run_inventory_once(repo, token, created_after, deadline)
        except DeferredRunError as error:
            last_error = str(error)
            if attempt == 2:
                raise
            delay = min(5 * (2 ** attempt), 20)
            print(
                f"DEFERRED_RUN_INVENTORY_PAGINATION_RETRY={attempt + 1}/2 "
                f"REASON=transient-pagination-drift WAIT_SECONDS={delay}",
                flush=True,
            )
            time.sleep(delay)
    raise DeferredRunError(last_error)


def fetch_run_status(repo: str, token: str, run_id: int,
                     deadline: float | None = None) -> str:
    """Read one run's current status directly instead of re-enumerating the live inventory."""
    if not repo or repo.count("/") != 1 or not token or run_id <= 0:
        raise DeferredRunError("required GitHub run status settings are missing")
    payload = api_json_with_retry(
        f"https://api.github.com/repos/{repo}/actions/runs/{run_id}", deadline=deadline
    )
    status = payload.get("status")
    if not isinstance(status, str) or not status:
        raise DeferredRunError(f"workflow run status response omitted status for {run_id}")
    return status


def pending_required_runs(statuses: dict[int, str], required_ids: list[int]) -> list[tuple[int, str]]:
    missing = [run_id for run_id in required_ids if run_id not in statuses]
    if missing:
        raise DeferredRunError("deferred run ids missing from complete inventory: " + ",".join(map(str, missing)))
    return [(run_id, statuses[run_id]) for run_id in required_ids if statuses[run_id] != "completed"]


def main() -> int:
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    token = os.environ.get("GITHUB_TOKEN", "")
    created_after = os.environ.get("DEFERRED_RUN_CREATED_AFTER", "")
    required_ids = parse_required_ids(os.environ.get("DEFERRED_RUN_IDS", ""))
    if not required_ids:
        print("DEFERRED_RUNS_REQUIRED=0 ALL_DEFERRED_RUNS_COMPLETED=true", flush=True)
        return 0

    deadline = time.monotonic() + 320 * 60
    statuses = collect_run_statuses(repo, token, created_after, deadline=deadline)
    pending = pending_required_runs(statuses, required_ids)
    while True:
        completed = len(required_ids) - len(pending)
        print(f"DEFERRED_RUNS_COMPLETED={completed}/{len(required_ids)}", flush=True)
        for run_id, status in pending:
            print(f"DEFERRED_RUN_PENDING id={run_id} status={status}", flush=True)
        if not pending:
            print("ALL_DEFERRED_RUNS_COMPLETED=" + ",".join(map(str, required_ids)), flush=True)
            return 0
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            print("DEFERRED_RUN_WAIT_TIMEOUT=" + ",".join(str(item[0]) for item in pending), flush=True)
            return 2
        time.sleep(min(30, remaining))
        still_pending = []
        for run_id, _ in pending:
            status = fetch_run_status(repo, token, run_id, deadline=deadline)
            if status != "completed":
                still_pending.append((run_id, status))
        pending = still_pending


if __name__ == "__main__":
    try:
        sys.exit(main())
    except DeferredRunError as error:
        print("DEFERRED_RUN_INVENTORY_ERROR=" + str(error), file=sys.stderr, flush=True)
        sys.exit(2)

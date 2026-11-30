"""Offline tests for the deferred Actions run waiter."""
import importlib.util
import io
import json
import time
import unittest
import urllib.parse
import urllib.error
from unittest import mock
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[2] / "scripts/security/issue-44-wait-deferred-runs.py"
SPEC = importlib.util.spec_from_file_location("issue44_wait_deferred_runs", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class DeferredRunWaiterTests(unittest.TestCase):
    def test_complete_inventory_tracks_pending_and_completed_runs(self):
        statuses = MODULE.validate_run_inventory([
            {"id": 11, "status": "completed"},
            {"id": 12, "status": "in_progress"},
            {"id": 13, "status": "queued"},
        ], 3)
        self.assertEqual(statuses, {11: "completed", 12: "in_progress", 13: "queued"})
        self.assertEqual(
            MODULE.pending_required_runs(statuses, [11, 12, 13]),
            [(12, "in_progress"), (13, "queued")],
        )

    def test_inventory_count_mismatch_fails_closed(self):
        with self.assertRaisesRegex(MODULE.DeferredRunError, "total_count"):
            MODULE.validate_run_inventory([{"id": 11, "status": "completed"}], 2)

    def test_inventory_uses_closed_utc_created_range_for_pagination(self):
        payload = {"total_count": 1, "workflow_runs": [{"id": 11, "status": "completed"}]}
        with mock.patch.object(MODULE, "api_json_with_retry", return_value=payload) as request:
            statuses = MODULE.collect_run_statuses("owner/repo", "synthetic-test-token", "2026-11-27T05:00:29Z")
        self.assertEqual(statuses, {11: "completed"})
        query = urllib.parse.parse_qs(urllib.parse.urlsplit(request.call_args.args[0]).query)
        created = query["created"][0]
        self.assertTrue(created.startswith("2026-11-27T05:00:29Z.."))
        self.assertIn("T", created.split("..", 1)[1])

    def test_duplicate_inventory_ids_fail_closed(self):
        with self.assertRaisesRegex(MODULE.DeferredRunError, "duplicate"):
            MODULE.validate_run_inventory([
                {"id": 11, "status": "completed"},
                {"id": 11, "status": "completed"},
            ], 2)

    def test_missing_deferred_id_is_not_treated_as_completed(self):
        with self.assertRaisesRegex(MODULE.DeferredRunError, "missing from complete inventory"):
            MODULE.pending_required_runs({11: "completed"}, [11, 12])

    def test_required_ids_reject_invalid_or_duplicate_values(self):
        self.assertEqual(MODULE.parse_required_ids("12, 11"), [11, 12])
        with self.assertRaises(MODULE.DeferredRunError):
            MODULE.parse_required_ids("12,12")
        with self.assertRaises(MODULE.DeferredRunError):
            MODULE.parse_required_ids("not-a-run")

    def test_empty_deferred_id_list_is_valid(self):
        self.assertEqual(MODULE.parse_required_ids(""), [])

    def test_secondary_rate_limit_403_retries_and_recovers(self):
        response = io.BytesIO(json.dumps({"total_count": 0, "workflow_runs": []}).encode())
        response.status = 200
        rate_limit = urllib.error.HTTPError(
            "https://api.github.com/example", 403, "secondary rate limit",
            {"Retry-After": "2"}, None,
        )
        with mock.patch.dict("os.environ", {"GITHUB_TOKEN": "synthetic-test-token"}):
            with mock.patch.object(MODULE.urllib.request, "urlopen", side_effect=[rate_limit, response]) as request:
                with mock.patch.object(MODULE.time, "sleep") as sleep:
                    payload = MODULE.api_json_with_retry("https://api.github.com/example")
        self.assertEqual(payload["total_count"], 0)
        self.assertEqual(request.call_count, 2)
        sleep.assert_called_once_with(2)

    def test_permission_403_without_rate_limit_metadata_fails_without_retry(self):
        forbidden = urllib.error.HTTPError(
            "https://api.github.com/example", 403, "forbidden", {}, None,
        )
        with mock.patch.dict("os.environ", {"GITHUB_TOKEN": "synthetic-test-token"}):
            with mock.patch.object(MODULE.urllib.request, "urlopen", side_effect=forbidden) as request:
                with mock.patch.object(MODULE.time, "sleep") as sleep:
                    with self.assertRaisesRegex(MODULE.DeferredRunError, "http=403"):
                        MODULE.api_json_with_retry("https://api.github.com/example")
        request.assert_called_once()
        sleep.assert_not_called()

    def test_inventory_accepts_runs_created_while_paginating(self):
        first = {
            "total_count": 101,
            "workflow_runs": [{"id": run_id, "status": "completed"} for run_id in range(1, 101)],
        }
        second = {
            "total_count": 102,
            "workflow_runs": [
                {"id": run_id, "status": "in_progress" if run_id == 102 else "completed"}
                for run_id in range(101, 103)
            ],
        }
        with mock.patch.object(
            MODULE, "api_json_with_retry", side_effect=[first, second]
        ):
            statuses = MODULE.collect_run_statuses(
                "owner/repo", "synthetic-test-token", "2026-11-27T05:00:29Z"
            )
        self.assertEqual(len(statuses), 102)
        self.assertEqual(statuses[1], "completed")
        self.assertEqual(statuses[102], "in_progress")

    def test_pending_runs_are_polled_by_id_instead_of_relisting_the_inventory(self):
        payload = {"id": 12, "status": "completed"}
        with mock.patch.object(MODULE, "api_json_with_retry", return_value=payload) as request:
            status = MODULE.fetch_run_status("owner/repo", "synthetic-test-token", 12)
        self.assertEqual(status, "completed")
        self.assertTrue(request.call_args.args[0].endswith("/actions/runs/12"))

    def test_main_polls_pending_runs_by_id_until_completion(self):
        environment = {
            "GITHUB_REPOSITORY": "owner/repo",
            "GITHUB_TOKEN": "synthetic-test-token",
            "DEFERRED_RUN_CREATED_AFTER": "2026-11-27T05:00:29Z",
            "DEFERRED_RUN_IDS": "11,12",
        }
        with mock.patch.dict("os.environ", environment):
            with mock.patch.object(
                MODULE, "collect_run_statuses", return_value={11: "completed", 12: "in_progress"}
            ):
                with mock.patch.object(
                    MODULE, "fetch_run_status", side_effect=["in_progress", "completed"]
                ) as fetch:
                    with mock.patch.object(MODULE.time, "sleep"):
                        self.assertEqual(MODULE.main(), 0)
        self.assertEqual(fetch.call_count, 2)
        self.assertEqual([call.args[2] for call in fetch.call_args_list], [12, 12])

    def test_rate_limit_wait_beyond_the_deadline_fails_closed(self):
        rate_limit = urllib.error.HTTPError(
            "https://api.github.com/example", 403, "rate limit",
            {"X-RateLimit-Remaining": "0", "X-RateLimit-Reset": str(int(time.time()) + 600)},
            None,
        )
        with mock.patch.dict("os.environ", {"GITHUB_TOKEN": "synthetic-test-token"}):
            with mock.patch.object(MODULE.urllib.request, "urlopen", side_effect=rate_limit):
                with mock.patch.object(MODULE.time, "sleep") as sleep:
                    with self.assertRaisesRegex(MODULE.DeferredRunError, "deadline"):
                        MODULE.api_json_with_retry(
                            "https://api.github.com/example", deadline=MODULE.time.monotonic() + 5
                        )
        sleep.assert_not_called()

    def test_rate_limit_429_retries_with_retry_after(self):
        response = io.BytesIO(json.dumps({"total_count": 0, "workflow_runs": []}).encode())
        response.status = 200
        limited = urllib.error.HTTPError(
            "https://api.github.com/example", 429, "rate limited",
            {"Retry-After": "3"}, None,
        )
        with mock.patch.dict("os.environ", {"GITHUB_TOKEN": "synthetic-test-token"}):
            with mock.patch.object(MODULE.urllib.request, "urlopen", side_effect=[limited, response]) as request:
                with mock.patch.object(MODULE.time, "sleep") as sleep:
                    payload = MODULE.api_json_with_retry("https://api.github.com/example")
        self.assertEqual(payload["total_count"], 0)
        self.assertEqual(request.call_count, 2)
        sleep.assert_called_once_with(3)



if __name__ == "__main__":
    unittest.main()

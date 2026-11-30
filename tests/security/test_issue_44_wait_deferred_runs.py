"""Offline tests for the deferred Actions run waiter."""
import importlib.util
import unittest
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


if __name__ == "__main__":
    unittest.main()

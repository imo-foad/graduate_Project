"""Offline tests for exact repository finding classification."""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[2] / "scripts/security/issue-44-repository-classification.py"
SPEC = importlib.util.spec_from_file_location("issue44_repository_classification", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class RepositoryFindingClassificationTests(unittest.TestCase):
    def fixture(self, root, password=False):
        payload = {
            "meta": {"source_marker": "synthetic university demo dataset"},
            "students": [{"seed_key": "student-demo-1", "full_name": "Demo Student"}],
            "faculty": [{"seed_key": "faculty-demo-1", "full_name": "Demo Faculty"}],
            "administrators": [{"seed_key": "admin-demo-1", "full_name": "Demo Admin"}],
        }
        if password:
            payload["students"][0]["password"] = "synthetic-only"
        path = root / "fixtures" / "university-accounts.json"
        path.parent.mkdir(parents=True)
        path.write_text(json.dumps(payload, indent=2), encoding="utf-8")
        return path, next(i for i, row in enumerate(path.read_text().splitlines(), 1) if '"seed_key"' in row)

    def test_current_fixture_seed_key_is_classified_with_synthetic_schema(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            _, line = self.fixture(root)
            finding = {"RuleID": "generic-api-key", "File": str(root / "fixtures/university-accounts.json"), "StartLine": line}
            classified, unresolved = MODULE.classify_repository_findings([finding], str(root))
            self.assertEqual(classified[0]["classification"], "SYNTHETIC_TEST_DATA")
            self.assertEqual(unresolved, [])

    def test_current_fixture_is_not_classified_with_password_field(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            _, line = self.fixture(root, password=True)
            finding = {"RuleID": "generic-api-key", "File": str(root / "fixtures/university-accounts.json"), "StartLine": line}
            classified, unresolved = MODULE.classify_repository_findings([finding], str(root))
            self.assertEqual(classified, [])
            self.assertEqual(unresolved[0]["classification"], "UNRESOLVED")

    def test_exact_historical_fixture_commit_and_lines_are_required(self):
        finding = {
            "RuleID": "generic-api-key", "File": "fixtures/university-accounts.json",
            "Commit": MODULE.FIXTURE_COMMIT, "StartLine": 19,
        }
        classified, unresolved = MODULE.classify_repository_findings([finding], "/not-used")
        self.assertEqual(classified[0]["classification"], "SYNTHETIC_TEST_DATA")
        self.assertEqual(unresolved, [])
        finding["StartLine"] = 20
        classified, unresolved = MODULE.classify_repository_findings([finding], "/not-used")
        self.assertEqual(classified, [])
        self.assertEqual(unresolved[0]["classification"], "UNRESOLVED")

    def test_exact_mock_provider_uuid_finding_is_false_positive(self):
        finding = {
            "RuleID": "generic-api-key", "File": "tests/competition-provider.test.ts",
            "Commit": "e9ea0301c0e4759f80a471120c0f8a12125b1427", "StartLine": 70,
        }
        classified, unresolved = MODULE.classify_repository_findings([finding], "/not-used")
        self.assertEqual(classified[0]["classification"], "FALSE_POSITIVE")
        self.assertEqual(unresolved, [])
        finding["Commit"] = "0000000000000000000000000000000000000000"
        classified, unresolved = MODULE.classify_repository_findings([finding], "/not-used")
        self.assertEqual(classified, [])
        self.assertEqual(unresolved[0]["classification"], "UNRESOLVED")

    def test_unreviewed_rule_and_path_stay_unresolved(self):
        findings = [
            {"RuleID": "supabase-secret-key", "File": "fixtures/university-accounts.json", "StartLine": 19},
            {"RuleID": "generic-api-key", "File": "tests/unreviewed.test.ts", "Commit": "abc", "StartLine": 10},
        ]
        classified, unresolved = MODULE.classify_repository_findings(findings, "/not-used")
        self.assertEqual(classified, [])
        self.assertEqual(len(unresolved), 2)

    def test_absolute_workspace_paths_normalize_to_repo_paths(self):
        path = "/home/runner/work/repo/repo/fixtures/university-accounts.json"
        self.assertEqual(
            MODULE.normalize_repo_path(path, "/home/runner/work/repo/repo"),
            "fixtures/university-accounts.json",
        )


if __name__ == "__main__":
    unittest.main()

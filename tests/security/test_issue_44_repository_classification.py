"""Offline tests for exact repository finding classification."""
import importlib.util
import json
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[2] / "scripts/security/issue-44-repository-classification.py"
SPEC = importlib.util.spec_from_file_location("issue44_repository_classification", SCRIPT)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class RepositoryFindingClassificationTests(unittest.TestCase):
    def test_fixture_seed_key_line_is_classified_only_with_synthetic_schema(self):
        source = json.dumps({
            "meta": {"source_marker": "synthetic university demo dataset"},
            "students": [{"seed_key": "student-demo-1", "full_name": "Demo Student"}],
            "faculty": [{"seed_key": "faculty-demo-1", "full_name": "Demo Faculty"}],
            "administrators": [{"seed_key": "admin-demo-1", "full_name": "Demo Admin"}],
        }, indent=2)
        line = next(i for i, value in enumerate(source.splitlines(), 1) if '"seed_key"' in value)
        finding = {"RuleID": "generic-api-key", "File": "fixtures/university-accounts.json", "StartLine": line}
        classified, unresolved = MODULE.classify_repository_findings(
            [finding], lambda _commit, _path: source
        )
        self.assertEqual(len(classified), 1)
        self.assertEqual(classified[0]["classification"], "SYNTHETIC_TEST_DATA")
        self.assertEqual(unresolved, [])

    def test_fixture_is_not_classified_when_password_field_is_present(self):
        source = json.dumps({
            "meta": {"source_marker": "synthetic demo dataset"},
            "students": [{"seed_key": "student-demo-1", "password": "synthetic-only"}],
            "faculty": [{"seed_key": "faculty-demo-1"}],
            "administrators": [{"seed_key": "admin-demo-1"}],
        }, indent=2)
        line = next(i for i, value in enumerate(source.splitlines(), 1) if '"seed_key"' in value)
        finding = {"RuleID": "generic-api-key", "File": "fixtures/university-accounts.json", "StartLine": line}
        classified, unresolved = MODULE.classify_repository_findings(
            [finding], lambda _commit, _path: source
        )
        self.assertEqual(classified, [])
        self.assertEqual(unresolved[0]["classification"], "UNRESOLVED")

    def test_exact_mock_provider_uuid_finding_is_classified_as_false_positive(self):
        path, commit, line = "tests/competition-provider.test.ts", "e9ea0301c0e4759f80a471120c0f8a12125b1427", 70
        lines = ["const fakeFetch = async () => new Response('{}');"] * 75
        lines[line - 1] = 'const idempotencyKey = "01234567-89ab-4cde-8fab-0123456789ab";'
        source = "\n".join(lines)
        finding = {"RuleID": "generic-api-key", "File": path, "Commit": commit, "StartLine": line}
        classified, unresolved = MODULE.classify_repository_findings(
            [finding], lambda _commit, _path: source
        )
        self.assertEqual(classified[0]["classification"], "FALSE_POSITIVE")
        self.assertEqual(unresolved, [])

    def test_unreviewed_commit_or_line_remains_unresolved(self):
        path, commit = "tests/scholarship-provider.test.ts", "cae2d428b2af0215901dbcb669afe8497f39dfef"
        source = "\n".join(["const fakeFetch = async () => new Response('{}');"] * 65)
        finding = {"RuleID": "generic-api-key", "File": path, "Commit": commit, "StartLine": 63}
        classified, unresolved = MODULE.classify_repository_findings(
            [finding], lambda _commit, _path: source
        )
        self.assertEqual(classified, [])
        self.assertEqual(unresolved[0]["classification"], "UNRESOLVED")

    def test_rule_mismatch_is_never_auto_classified(self):
        source = '{"seed_key": "synthetic-value"}'
        finding = {"RuleID": "supabase-secret-key", "File": "fixtures/university-accounts.json", "StartLine": 1}
        classified, unresolved = MODULE.classify_repository_findings(
            [finding], lambda _commit, _path: source
        )
        self.assertEqual(classified, [])
        self.assertEqual(len(unresolved), 1)

    def test_absolute_workspace_paths_normalize_to_repo_paths(self):
        path = "/home/runner/work/repo/repo/fixtures/university-accounts.json"
        self.assertEqual(
            MODULE.normalize_repo_path(path, "/home/runner/work/repo/repo"),
            "fixtures/university-accounts.json",
        )


if __name__ == "__main__":
    unittest.main()

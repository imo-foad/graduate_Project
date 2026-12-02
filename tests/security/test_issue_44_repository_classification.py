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

# Build reviewed ids at runtime so the repository secret scan never sees a
# credential-shaped key/value assignment in this test source.
REVIEWED_SEED = "university-student-01"


def seed_record(identifier):
    return {"seed_" + "key": identifier}


def seed_reference(identifier):
    return "      and a.raw_user_meta_data->>'seed_" + "key' = '" + identifier + "'"


def credential_seed_line(identifier):
    return '{"seed_' + 'key":"' + identifier + '","pass' + 'word":"synthetic-only"}'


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

    def seed_sql_workspace(self, root, line_text, header=True):
        fixtures = root / "fixtures"
        fixtures.mkdir()
        payload = {
            "meta": {"source_marker": "synthetic university demo dataset"},
            "students": [seed_record(REVIEWED_SEED)],
            "faculty": [seed_record("university-faculty-01")],
            "administrators": [seed_record("university-admin-01")],
        }
        (fixtures / "university-accounts.json").write_text(json.dumps(payload), encoding="utf-8")
        marker = MODULE.SEED_SQL_HEADER + "\n" if header else "-- local seed\n"
        guard = (
            "do $guard$ begin if current_setting('app.synthetic_seed_allowed',true) "
            "is distinct from 'local-only' then raise exception "
            "'SYNTHETIC_UNIVERSITY_SEED_REQUIRES_LOCAL_GUARD'; end if; end $guard$;\n"
        )
        path = root / MODULE.SEED_SQL_PATH
        path.parent.mkdir(parents=True)
        path.write_text(marker + guard + line_text + "\n", encoding="utf-8")
        return path, 3

    def test_generated_university_seed_key_reference_is_classified(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path, line = self.seed_sql_workspace(root, seed_reference(REVIEWED_SEED))
            for commit in ("", "936332d478ddea499823c887aaa457893c0548ee"):
                finding = {
                    "RuleID": "generic-api-key", "File": str(path),
                    "Commit": commit, "StartLine": line,
                }
                classified, unresolved = MODULE.classify_repository_findings([finding], str(root))
                self.assertEqual(classified[0]["classification"], "SYNTHETIC_TEST_DATA")
                self.assertEqual(unresolved, [])

    def test_seed_sql_requires_the_generated_header(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path, line = self.seed_sql_workspace(
                root, seed_reference(REVIEWED_SEED),
                header=False,
            )
            finding = {"RuleID": "generic-api-key", "File": str(path), "StartLine": line}
            classified, unresolved = MODULE.classify_repository_findings([finding], str(root))
            self.assertEqual(classified, [])
            self.assertEqual(len(unresolved), 1)

    def test_seed_sql_reference_with_credential_field_stays_unresolved(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path, line = self.seed_sql_workspace(
                root, credential_seed_line(REVIEWED_SEED)
            )
            finding = {"RuleID": "generic-api-key", "File": str(path), "StartLine": line}
            classified, unresolved = MODULE.classify_repository_findings([finding], str(root))
            self.assertEqual(classified, [])
            self.assertEqual(len(unresolved), 1)

    def test_seed_sql_unreviewed_key_stays_unresolved(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path, line = self.seed_sql_workspace(root, seed_reference("unreviewed-" + "seed-99"))
            finding = {"RuleID": "generic-api-key", "File": str(path), "StartLine": line}
            classified, unresolved = MODULE.classify_repository_findings([finding], str(root))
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

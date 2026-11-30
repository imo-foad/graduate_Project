"""Evidence-bound classification for repository-history and current-file Gitleaks findings."""
import json
import re
from pathlib import Path, PurePosixPath

FIXTURE_PATH = "fixtures/university-accounts.json"
FIXTURE_COMMIT = "fd65772431df64afd863f78fa5a60e7aba26e346"
FIXTURE_HISTORY_LINES = {
    19, 32, 45, 58, 71, 84, 97, 110, 123, 136, 162, 175, 188, 201,
    214, 227, 240, 253, 266, 281, 291, 301, 311, 321, 331, 341, 351, 361, 371,
}
UUID_TEST_CASES = {
    ("tests/competition-provider.test.ts", "065800f33f5c5381a55114f96bd59b64fe871200", 253),
    ("tests/competition-provider.test.ts", "e9ea0301c0e4759f80a471120c0f8a12125b1427", 70),
    ("tests/scholarship-provider.test.ts", "cae2d428b2af0215901dbcb669afe8497f39dfef", 63),
}
UUID_RE = re.compile(
    r"[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}",
    re.IGNORECASE,
)


def normalize_repo_path(value: str, workspace: str = "") -> str:
    path = str(value or "").replace("\\", "/")
    if workspace:
        root = str(workspace).replace("\\", "/").rstrip("/")
        if path.startswith(root + "/"):
            path = path[len(root) + 1:]
    while path.startswith("./"):
        path = path[2:]
    return PurePosixPath(path).as_posix()


def _synthetic_university_fixture(workspace: str, line_number: int) -> bool:
    try:
        source = (Path(workspace) / FIXTURE_PATH).read_text(encoding="utf-8")
        payload = json.loads(source)
        line = source.splitlines()[line_number - 1]
    except (OSError, UnicodeDecodeError, json.JSONDecodeError, IndexError, TypeError):
        return False
    if not isinstance(payload, dict) or not isinstance(payload.get("meta"), dict):
        return False
    groups = [payload.get("students"), payload.get("faculty"), payload.get("administrators")]
    if not all(isinstance(group, list) and group for group in groups):
        return False
    records = [record for group in groups for record in group]
    if not all(isinstance(record, dict) and isinstance(record.get("seed_key"), str) for record in records):
        return False
    if any(
        re.search(r"password|token|secret|credential", key, re.IGNORECASE)
        for record in records for key in record
    ):
        return False
    marker = str(payload["meta"].get("source_marker", "")).lower()
    return "synthetic" in marker and re.search(r'"seed_key"\s*:', line) is not None


def classify_repository_findings(findings, workspace: str):
    """Classify exact reviewed historical tuples and current seed_key lines; keep all else unresolved."""
    classified = []
    unresolved = []
    for index, finding in enumerate(findings, start=1):
        rule = str(finding.get("RuleID", ""))
        path = normalize_repo_path(str(finding.get("File", "")), workspace)
        commit = str(finding.get("Commit", "") or "")
        try:
            line = int(finding.get("StartLine"))
        except (TypeError, ValueError):
            line = 0
        classification = None
        evidence = ""

        if rule == "generic-api-key" and path == FIXTURE_PATH and line > 0:
            if commit == FIXTURE_COMMIT and line in FIXTURE_HISTORY_LINES:
                classification = "SYNTHETIC_TEST_DATA"
                evidence = (
                    "Exact historical seed_key location in the reviewed synthetic university fixture; "
                    "the historical schema contains synthetic identity/profile metadata only."
                )
            elif not commit and _synthetic_university_fixture(workspace, line):
                classification = "SYNTHETIC_TEST_DATA"
                evidence = (
                    "Exact seed_key field in the current synthetic university fixture; "
                    "the record schema contains identity/profile metadata only."
                )
        elif rule == "generic-api-key" and (path, commit, line) in UUID_TEST_CASES:
            classification = "FALSE_POSITIVE"
            evidence = (
                "Exact historical fixed UUID-shaped value in a provider idempotency test; "
                "the reviewed source injects fakeFetch and contains no fetch() network call."
            )

        record = {
            "finding_id": f"REPO-AUDIT-{index:04d}",
            "rule_id": rule,
            "file": path or "UNMAPPED",
            "commit": commit[:12] if commit else None,
            "line": line or None,
        }
        if classification:
            record.update({
                "classification": classification,
                "confidence": "HIGH",
                "evidence": evidence,
                "remediation": "NO_ACTION_REQUIRED",
            })
            classified.append(record)
        else:
            record.update({
                "classification": "UNRESOLVED",
                "confidence": "UNRESOLVED",
                "evidence": "No exact reviewed rule/path/commit/line classification matched.",
                "remediation": "OWNER_REVIEW_REQUIRED",
            })
            unresolved.append(record)
    return classified, unresolved

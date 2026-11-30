#!/usr/bin/env python3
"""Pinned source contract for the V80a pure holding footprint policy recovery."""
from pathlib import Path
import csv
import hashlib
from collections import Counter

ROOT = Path(__file__).resolve().parents[1]
EXPECTED = {
    "src/main/java/com/bannerclaim/HoldingFootprintPolicy.java": {
        "sha256": "3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14",
        "blob": "f79e76fe89d104bf28bac4f9912e50c9f54fd54f",
    },
    "src/audit/java/com/bannerclaim/HoldingFootprintPolicyAudit.java": {
        "sha256": "27c8306be7f71a6c6681f121e49517d467e9b8b4a3258949b043ba0e3e611780",
        "blob": "1be93963ae36364eba5fa53e7f8b718f1615c0df",
    },
    "docs/architecture-lab-v80a-catalogue.csv": {
        "sha256": "9b1e63b82336e1e0d0640b73df90c247a98f2bd100c93757af9a75a6180a1cf2",
        "blob": "3d42545ef2a0975634c27f6d4efd2e0a1018cd2c",
    },
}
checks = 0

def check(ok, label):
    global checks
    checks += 1
    if not ok:
        raise AssertionError(label)

def sha256(data):
    return hashlib.sha256(data).hexdigest()

def git_blob_sha(data):
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()

for rel, expected in EXPECTED.items():
    data = (ROOT / rel).read_bytes()
    check(sha256(data) == expected["sha256"], f"SHA-256: {rel}")
    check(git_blob_sha(data) == expected["blob"], f"Git blob: {rel}")

rows = list(csv.DictReader((ROOT / "docs/architecture-lab-v80a-catalogue.csv").open(encoding="utf-8", newline="")))
check(len(rows) == 264, "catalogue row count")
check(Counter(row["tier"] for row in rows) == {"1": 66, "2": 66, "3": 66, "4": 66}, "tier distribution")
check(len({row["id"] for row in rows}) == 264, "unique catalogue IDs")
check(all(int(row["width"]) > 0 and int(row["length"]) > 0 for row in rows), "positive dimensions")

build = (ROOT / "build.gradle").read_text(encoding="utf-8")
check("compileHoldingFootprintPolicyAudit" in build, "compile task")
check("auditHoldingFootprintPolicy" in build, "audit task")
check("args 'docs/architecture-lab-v80a-catalogue.csv'" in build, "catalogue audit argument")
check("tasks.named('check') { dependsOn tasks.named('auditHoldingFootprintPolicy') }" in build, "check dependency")

record = (ROOT / "docs/change-records/2026-11-29-holding-footprint-policy-current-main.md").read_text(encoding="utf-8")
for marker in (
    "6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5",
    "3701dce10f4b6b3021e7971b5d1a0870029f02e64d4323b3a7bdd3763ef4eb14",
    "27c8306be7f71a6c6681f121e49517d467e9b8b4a3258949b043ba0e3e611780",
    "9b1e63b82336e1e0d0640b73df90c247a98f2bd100c93757af9a75a6180a1cf2",
    "289d35a072f4ff13b9db64cada33a20e9e72d454",
    "no NBT/SavedData keys",
):
    check(marker in record, f"record marker: {marker}")

print(f"Holding footprint source contract passed: {checks} predicates, 264 catalogue configurations")

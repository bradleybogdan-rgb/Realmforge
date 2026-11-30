#!/usr/bin/env python3
"""Exact-source and wiring contract for the Dragonborn graph prerequisite fuzz audit."""
from pathlib import Path
import hashlib
import sys

ROOT = Path(__file__).resolve().parents[1]
GRAPH = ROOT / "src/main/java/com/bannerclaim/ascendancy/progression/DragonbornGraph.java"
FOUNDATION = ROOT / "src/audit/java/com/bannerclaim/DragonbornFoundationAudit.java"
FUZZ = ROOT / "src/audit/java/com/bannerclaim/DragonbornGraphFuzzAudit.java"
BUILD = ROOT / "build.gradle"
MAIN_WORKFLOW = ROOT / ".github/workflows/source-build-and-traceability.yml"
DEDICATED = ROOT / ".github/workflows/dragonborn-graph-fuzz-source-contract.yml"
RECORD = ROOT / "docs/change-records/2026-11-30-dragonborn-graph-fuzz-audit-current-main.md"

EXPECTED_GRAPH_BLOB = "dbc9d891d75e51972718e74915406352f22d0500"
EXPECTED_FOUNDATION_BLOB = "9c3f6574f8898b190cd6e93ea68546771d1bec64"
EXPECTED_FUZZ_BLOB = "3b3ba2c311eaeac0acfcc10d25da810fa3c593bb"
EXPECTED_FUZZ_SHA256 = "59e42cd3f72eb3ff89a59381b7fec9dda31b298fca13a0bbbd4e970df6106c5c"

def git_blob_sha(data):
    if isinstance(data, str):
        data = data.encode("utf-8")
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()

def sha256(data):
    if isinstance(data, str):
        data = data.encode("utf-8")
    return hashlib.sha256(data).hexdigest()

def self_test():
    assert git_blob_sha(b"abc") == "f2ba8f84ab5c1bce84a7b441cb1959cfc7093b7f"
    assert sha256(b"abc") == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    print("PASS source-contract self-test (2/2)")

def run_contract():
    for path in (GRAPH, FOUNDATION, FUZZ, BUILD, MAIN_WORKFLOW, DEDICATED, RECORD):
        if not path.is_file():
            raise SystemExit("FAIL missing " + str(path.relative_to(ROOT)))
    graph = GRAPH.read_bytes()
    foundation = FOUNDATION.read_bytes()
    fuzz = FUZZ.read_bytes()
    build = BUILD.read_text(encoding="utf-8")
    main_workflow = MAIN_WORKFLOW.read_text(encoding="utf-8")
    dedicated = DEDICATED.read_text(encoding="utf-8")
    record = RECORD.read_text(encoding="utf-8")
    checks = [
        ("original graph Git blob", git_blob_sha(graph) == EXPECTED_GRAPH_BLOB),
        ("original foundation audit Git blob", git_blob_sha(foundation) == EXPECTED_FOUNDATION_BLOB),
        ("fuzz audit exact Git blob", git_blob_sha(fuzz) == EXPECTED_FUZZ_BLOB),
        ("fuzz audit SHA-256", sha256(fuzz) == EXPECTED_FUZZ_SHA256),
        ("existing graph foundation compile task includes fuzz audit", "DragonbornGraphFuzzAudit.java" in build),
        ("existing JavaExec audit loop includes fuzz audit", "DragonbornGraphFuzzAudit" in build),
        ("check wired to generated graph fuzz audit", "auditDragonbornGraphFuzzAudit" in build and "tasks.named('check')" in build),
        ("main source-build still runs configured Gradle build", "clean build" in main_workflow),
        ("dedicated workflow runs contract and fuzz audit", all(x in dedicated for x in (
            "audit_dragonborn_graph_fuzz_source_contract.py", "auditDragonbornGraphFuzzAudit"))),
        ("record confirms test-only, save-neutral scope", all(x in record for x in (
            "test-only", "No save", "No protocol", "not integrated"))),
    ]
    failures = []
    for name, passed in checks:
        print(("PASS " if passed else "FAIL ") + name)
        if not passed:
            failures.append(name)
    print(f"{len(checks)-len(failures)}/{len(checks)} source-contract predicates passed")
    return 1 if failures else 0

if __name__ == "__main__":
    if "--self-test" in sys.argv:
        self_test()
        raise SystemExit(0)
    raise SystemExit(run_contract())

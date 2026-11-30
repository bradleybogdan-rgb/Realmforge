#!/usr/bin/env python3
"""Pinned source contract for the V19 storm-ground audio rules refactor."""
from pathlib import Path
import hashlib

ROOT = Path(__file__).resolve().parents[1]
EXPECTED = {
    "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRules.java": {
        "sha256": "d3407cddf9f041f85fe492106e2dfdbe6124da41849684956e8bc41bec4ef135",
        "blob": "8fd7c6548cee9d03a7b71188a8dd2d678588b782",
    },
    "src/audit/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioRulesAudit.java": {
        "sha256": "146ffdaef1deb99d07263a875e3f3e045485a070423afffe1d4bb5ae57915575",
        "blob": "1d2fa46b93e976178ce09577b50ff47aaa67364b",
    },
    "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonStormGroundAudioV19.java": {
        "sha256": "1b68ecf78a518dfc480b48162d77da229ceced575a7d802270d651e9db180ee7",
        "blob": "2d85ef16db80d8ae8e4d8c75eaa5792f9252e26c",
    },
    "tools/audit_dragonstorm_ground_audio_v19.py": {
        "sha256": "bfb899ec3288f5b33cc253d264fbf73379377fa297825b50d4b19f0037ca8325",
        "blob": "28bfebc978ce2b485c8e6d0c23eaf2fa9aa58505",
    },
}
checks = 0

def check(ok, label):
    global checks
    checks += 1
    if not ok:
        raise AssertionError(label)

def git_blob_sha(data):
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()

for path, expected in EXPECTED.items():
    data = (ROOT / path).read_bytes()
    check(hashlib.sha256(data).hexdigest() == expected["sha256"], f"SHA-256: {path}")
    check(git_blob_sha(data) == expected["blob"], f"Git blob: {path}")

build = (ROOT / "build.gradle").read_text(encoding="utf-8")
check("compileDragonStormGroundAudioRulesAudit" in build, "compile task")
check("auditDragonStormGroundAudioRulesAudit" in build, "audit task")
check("tasks.named('check') { dependsOn tasks.named('auditDragonStormGroundAudioRulesAudit') }" in build, "check dependency")
workflow = (ROOT / ".github/workflows/source-build-and-traceability.yml").read_text(encoding="utf-8")
check("audit_dragonstorm_ground_audio_v19.py" in workflow, "regex source contract step")
check("auditDragonStormGroundAudioRulesAudit" in workflow, "Gradle audit step")
record = (ROOT / "docs/change-records/2026-11-29-v19-ground-audio-rules-current-main.md").read_text(encoding="utf-8")
for marker in (
    "1952c0a6458c13fa4270ecffc7e436cfd20e8d58",
    "1ccde87849bbb896390db96ac6270413931c5916",
    "2d85ef16db80d8ae8e4d8c75eaa5792f9252e26c",
    "401005fbd0218a40f14fc52e4a691928794104954a6d429968fb0fa2d328e223",
    "Realmforge-V19-Thunder-Lightning-Patch.zip",
    "not materialized or independently verified",
    "No save/NBT",
    "migration changes",
):
    check(marker in record, f"record marker: {marker}")
print(f"V19 ground-audio source contract passed: {checks} predicates")

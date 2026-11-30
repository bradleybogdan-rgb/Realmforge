#!/usr/bin/env python3
"""Exact-source contract for the isolated v25.4 profile-name input foundation."""
from pathlib import Path
import hashlib

ROOT = Path(__file__).resolve().parents[1]
HELPER = ROOT / "src/main/java/com/bannerclaim/TargetProfileNameInput.java"
AUDIT = ROOT / "src/audit/java/com/bannerclaim/TargetProfileNameInputAudit.java"
CLIENT = ROOT / "src/main/java/com/bannerclaim/V254TargetsClient.java"
SCREEN = ROOT / "src/main/java/com/bannerclaim/V254TargetsScreen.java"
BUILD = ROOT / "build.gradle"
WORKFLOW = ROOT / ".github/workflows/source-build-and-traceability.yml"
RECORD = ROOT / "docs/change-records/2026-11-29-target-profile-name-buffer-foundation.md"
checks = 0

def require(label: str, ok: bool) -> None:
    global checks
    checks += 1
    if not ok:
        raise AssertionError(label)

def git_blob_sha(path: Path) -> str:
    data = path.read_bytes()
    return hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()

helper = HELPER.read_text(encoding="utf-8")
audit = AUDIT.read_text(encoding="utf-8")
client = CLIENT.read_text(encoding="utf-8")
screen = SCREEN.read_text(encoding="utf-8")
build = BUILD.read_text(encoding="utf-8")
workflow = WORKFLOW.read_text(encoding="utf-8")
record = RECORD.read_text(encoding="utf-8")

require("helper archive blob identity", git_blob_sha(HELPER) == "d71fb52ad2db790a3f6488f64c003c7832a3061a")
require("audit archive blob identity", git_blob_sha(AUDIT) == "f4a0d469571e1616c28b9d99e07eba30f0ab2d0d")
require("30 codepoint bound", "MAX_CODEPOINTS = 30" in helper)
require("pending surrogate state", "pendingHighSurrogate" in helper)
require("codepoint count", "codePointCount" in helper)
require("whole-codepoint backspace", "offsetByCodePoints" in helper)
require("loaded-name sanitation", "wellFormed" in helper)
require("no Minecraft dependency", "net.minecraft" not in helper)
require("deterministic audit seed", "0x52464E414D455F31L" in audit)
require("75k edit-state fuzz", "step < 75_000" in audit)
require("client load uses codepoint helper", "TargetProfileNameInput varName = new TargetProfileNameInput();" in client and "new V254TargetsClient.Profile(varName.value())" in client)
require("screen input uses codepoint helper", "private final TargetProfileNameInput nameInput=new TargetProfileNameInput();" in screen and "nameInput.append(ch)" in screen and "nameInput.backspace()" in screen)
require("profile name UI integration contract wired", "audit_target_profile_name_ui_integration.py" in workflow)
require("standalone Java compile task", "compileTargetProfileNameInputAudit" in build)
require("standalone audit task", "auditTargetProfileNameInput" in build)
require("Java 21 audit compile", "options.release = 21" in build)
require("check wiring", "dependsOn tasks.named('auditTargetProfileNameInput')" in build)
require("source contract wired", "audit_target_profile_name_input_source_contract.py" in workflow)
require("isolated Java audit wired", "auditTargetProfileNameInput" in workflow)
require("source record rollback section", "## Rollback / removal" in record)
print(f"TargetProfileNameInput source contract PASS: {checks} checks")

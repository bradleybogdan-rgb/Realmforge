#!/usr/bin/env python3
"""Exact-source contract for the recovered RFH1 bounded reader and audit."""
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[1]
HELPER = ROOT / "src/main/java/com/bannerclaim/ArchitectureLabPlan.java"
AUDIT = ROOT / "src/audit/java/com/bannerclaim/ArchitectureLabPlanAudit.java"
checks = 0

def require(name: str, ok: bool) -> None:
    global checks
    checks += 1
    if not ok:
        raise AssertionError(name)

helper = HELPER.read_text(encoding="utf-8")
audit = AUDIT.read_text(encoding="utf-8")
helper_blob = subprocess.check_output(["git", "hash-object", str(HELPER)], text=True).strip()
audit_blob = subprocess.check_output(["git", "hash-object", str(AUDIT)], text=True).strip()
require("helper exact archive source blob", helper_blob == "2192298aed805a8994f5653ba5bd8c5a4aa419af")
require("audit exact tested source blob", audit_blob == "65e6ad629418d0c564c18c65caaf71050680e9a6")
require("pure Java helper has no Minecraft imports", "net.minecraft" not in helper)
require("file bound pinned", "MAX_FILE=16_000_000" in helper and "readNBytes(MAX_FILE+1)" in helper)
require("volume bound pinned", "MAX_VOLUME=4_000_000" in helper)
require("path symlink refusal", "LinkOption.NOFOLLOW_LINKS" in helper)
require("dimension and anchor bounds", "w>512||h>512||d>512" in helper and "ax<0||ax>=w" in helper)
require("palette bounds and namespace whitelist", "n<2||n>512" in helper and "(minecraft|bf_blockpack)" in helper)
require("claim block-entity whitelist", '"minecraft:banner"' in helper and "entities.get(claim)" in helper)
require("trailing bytes rejected", "in.read()!=-1" in helper)
require("deterministic fuzz seed", "0x5246483141554449L" in audit)
require("20k valid cases", "k<20_000" in audit)
require("negative boundaries present", "volume limit" in audit and "compressed file size bound" in audit and "symlink path refusal" in audit)
print(f"PASS: RFH1 source contract — {checks} assertions")

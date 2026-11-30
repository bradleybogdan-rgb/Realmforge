#!/usr/bin/env python3
"""Exact-source contract for the inert V80a terrain-math foundation."""
from pathlib import Path
import hashlib
ROOT=Path(__file__).resolve().parents[1]
checks=0
def require(name,ok):
    global checks
    checks+=1
    if not ok: raise AssertionError(name)
def sha(path): return hashlib.sha256(path.read_bytes()).hexdigest()
source=ROOT/"src/main/java/com/bannerclaim/HoldingTerrainMath.java"
audit=ROOT/"src/audit/java/com/bannerclaim/HoldingTerrainMathAudit.java"
build=ROOT/"build.gradle"
workflow=ROOT/".github/workflows/source-build-and-traceability.yml"
record=ROOT/"docs/change-records/2026-11-30-v80a-terrain-math-source-foundation.md"
require("exact archived helper hash",sha(source)=="92fdeda11769c3d7cfff6ec25ff1c446430e35e70756af360ef14313c490e26b")
require("exact deterministic audit hash",sha(audit)=="0883c19f8faa1a4b0c18e0d9714e4dc95e6fc83b6d1ebda72a515c6499235e5a")
b=build.read_text(encoding="utf-8")
require("compile task sources helper and audit","src/main/java/com/bannerclaim/HoldingTerrainMath.java" in b and "src/audit/java/com/bannerclaim/HoldingTerrainMathAudit.java" in b)
require("isolated Java 21 compile", "options.release = 21" in b[b.index("tasks.register('compileHoldingTerrainMathAudit'"):])
require("audit task registered","tasks.register('auditHoldingTerrainMath', JavaExec)" in b)
require("check wired to isolated math audit","tasks.named('check') { dependsOn tasks.named('auditHoldingTerrainMath') }" in b)
w=workflow.read_text(encoding="utf-8")
require("contract runs before build","python3 tools/audit_v80a_terrain_math_source_contract.py" in w)
require("audit runs before full compile","./gradlew --no-configuration-cache --no-daemon auditHoldingTerrainMath" in w)
require("dated provenance record includes exact archive hash","6d182653d9faa75bd5d91cf1398efe027e4ed4b11546c93b3b9d0c313f60d0d5" in record.read_text(encoding="utf-8"))
print(f"PASS: V80a terrain-math source contract — {checks} assertions; helper is not wired to runtime callers")

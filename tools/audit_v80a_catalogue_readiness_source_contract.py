#!/usr/bin/env python3
"""Source contract for the guarded V80a catalogue metadata recovery."""
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
SOURCE=ROOT/"src/main/java/com/bannerclaim/HoldingCatalogue.java"
AUDIT=ROOT/"src/audit/java/com/bannerclaim/HoldingCatalogueReadinessAudit.java"
checks=0
def require(label,condition):
    global checks
    checks+=1
    if not condition: raise AssertionError(label)
s=SOURCE.read_text(encoding="utf-8")
a=AUDIT.read_text(encoding="utf-8")
require("explicit activation false", "RUNTIME_INTEGRATION_ENABLED=false" in s)
require("readiness requires activation and complete assets", "RUNTIME_INTEGRATION_ENABLED&&ASSET_COMPLETE" in s)
require("catalogue index metadata bounded at 264", "EXPECTED_FIXTURES=264" in s and "BY_ID.size()!=EXPECTED_FIXTURES" in s)
require("all metadata groups verified", "CULTURE_SET.size()!=22" in s and "GROUPS.size()!=88" in s)
require("hash-verified resources gate completeness", "verifyPack(f)" in s and "VERIFIED_PACKS.size()==BY_ID.size()" in s)
require("get cannot expose partial fixture", "runtimeReady()?BY_ID.get(id):null" in s)
require("fixtures cannot expose partial catalogue", "runtimeReady()?Collections.unmodifiableCollection(BY_ID.values()):Collections.emptyList()" in s)
require("choose returns empty while closed", "if(!runtimeReady())return \"\"" in s)
require("RFH1 read rejects while closed", "if(!runtimeReady())throw new IOException" in s)
require("audit covers gated selection and reads", "HoldingCatalogue.choose" in a and "HoldingCatalogue.read(null)" in a)
print(f"V80a catalogue readiness source contract passed: {checks} checks")

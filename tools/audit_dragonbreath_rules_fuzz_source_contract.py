#!/usr/bin/env python3
from pathlib import Path
import hashlib

checks=0
def require(condition, label):
    global checks
    checks+=1
    if not condition:
        raise SystemExit("FAIL: "+label)

def git_blob(path):
    data=Path(path).read_bytes()
    return hashlib.sha1(b"blob "+str(len(data)).encode()+b"\0"+data).hexdigest()

require(git_blob("src/main/java/com/bannerclaim/ascendancy/ability/DragonBreathRules.java")=="84891dfb30eb3abb96ed2c4c5d0fc979abd9c82f","exact main helper blob")
require(git_blob("src/audit/java/com/bannerclaim/DragonBreathRulesAudit.java")=="c734ce4249f56ca0a5c88b4537eebed063cdc884","exact main audit blob")
require(git_blob("src/audit/java/com/bannerclaim/DragonBreathRulesFuzzAudit.java")=="ab823c8061ce04c4b7bad40023f11757afbf3fd4","exact main fuzz audit blob")
gradle=Path("build.gradle").read_text(encoding="utf-8")
for text in ("compileDragonBreathRulesRecoveryAudit","auditDragonBreathRulesRecovery","auditDragonBreathRulesFuzzRecovery","options.release = 21","DragonBreathRulesFuzzAudit.java","tasks.named('check')"):
    require(text in gradle,"Gradle wiring: "+text)
source=Path("src/audit/java/com/bannerclaim/DragonBreathRulesFuzzAudit.java").read_text(encoding="utf-8")
for text in ("DragonBreathRules","java.util.Random","100_000","0x5246445245415448L","Long.MIN_VALUE","Long.MAX_VALUE"):
    require(text in source,"audit scope: "+text)
require("net.minecraft" not in source and "net.neoforged" not in source,"pure Java audit")
workflow=Path(".github/workflows/dragonbreath-rules-fuzz-source-contract.yml").read_text(encoding="utf-8")
for text in ("permissions:","contents: read","actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1","actions/setup-java@dd06d9cba3e5552c54d9f8ea23572deb30010f7c","python3 tools/verify_source_change_record.py --base origin/main","python3 tools/audit_dragonbreath_rules_fuzz_source_contract.py","auditDragonBreathRulesRecovery","auditDragonBreathRulesFuzzRecovery"):
    require(text in workflow,"workflow scope: "+text)
require("ubuntu-latest" in workflow,"hosted runner")
print(f"DragonBreathRules fuzz source contract passed: {checks} predicates")

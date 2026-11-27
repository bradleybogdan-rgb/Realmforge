#!/usr/bin/env python3
"""Static contract audit for the controlled-descent helper wired into mode-1 glide."""
from pathlib import Path
import sys

ROOT=Path(__file__).resolve().parents[1]
DRAGONBORN=ROOT/"src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java"
POWERS=ROOT/"src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonPowers.java"
HELPER=ROOT/"src/main/java/com/bannerclaim/ascendancy/ability/DragonWingPhysics.java"
PROGRESS=ROOT/"src/main/java/com/bannerclaim/ascendancy/progression/Progress.java"
BUILD=ROOT/"build.gradle"

def checks_from(dragonborn,powers,helper,progress,build):
    return [
        ("Activity owns an ephemeral glide-open counter", "int glideOpenTicks;" in dragonborn),
        ("glide activation resets the counter", "a.glideOpenTicks = 0;" in powers),
        ("counter is capped to eight ticks", "Math.min(8, a.glideOpenTicks + 1)" in powers),
        ("controlled helper is imported", "import com.bannerclaim.ascendancy.ability.DragonWingPhysics;" in powers),
        ("helper is limited to mode 1", "if (a.glideMode == 1)" in powers and "DragonWingPhysics.advanceDeployed" in powers),
        ("shift selects controlled dive rather than glide", "true, !p.isShiftKeyDown(), false, a.glideOpenTicks" in powers),
        ("motion is applied from helper result", "motion(p, new Vec3(controlled.x(), controlled.y(), controlled.z()));" in powers),
        ("fall-distance reset is gated by stabilization", "if (result.stabilized()) p.fallDistance = 0;" in powers),
        ("mode 2/3 legacy path remains", "else if (velocity.y < -.14) {\n                double limit = -.16;" in powers),
        ("shift-cancel clears both timer and counter", "a.glideEnd = 0;\n                a.glideOpenTicks = 0;" in powers),
        ("helper has eight-tick deployment bound", "Math.max(0,Math.min(1,ticks / 8.0))" in helper),
        ("helper retains controlled-descent stabilization threshold", "openTicks>=8&&motion.y()>=-.22" in helper),
        ("helper rejects non-finite inputs", "Double.isFinite" in helper),
        ("mode1 launch impulse and initial motion are source-backed", "double rise = (mode == 2 ? .78 : grounded ? .40 : .16)" in powers and "motion(p, push.add(0, rise, 0));" in powers),
        ("mode1 counter precharges before descent helper gate", "if (a.glideMode == 1) {\n                a.glideOpenTicks = Math.min(8, a.glideOpenTicks + 1);\n                if (velocity.y < -.14)" in powers),
        ("descent helper gate is the negative-velocity threshold", "if (velocity.y < -.14)" in powers and "DragonWingPhysics.advanceDeployed" in powers),
        ("counter is not persisted", "glideOpenTicks" not in progress),
        ("landing and fuzz audit sources are comma-separated", "'src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java',\\n        'src/audit/java/com/bannerclaim/DragonWingPhysicsFuzzAudit.java'" in build),
        ("landing and fuzz audits are included in the runner list", "'DragonWingLandingSweepAudit', 'DragonWingPhysicsFuzzAudit'].each" in build),
        ("audit JavaExec tasks depend on the shared compile task", "dependsOn tasks.named('compileDragonbornFoundationRulesAudits')" in build and 'tasks.register("audit' in build and ', JavaExec)' in build),
        ("check includes both landing and fuzz audit tasks", "tasks.named('auditDragonWingLandingSweepAudit'),\\n              tasks.named('auditDragonWingPhysicsFuzzAudit')" in build),
    ]

def self_test():
    dragonborn="int glideOpenTicks;"
    powers="""import com.bannerclaim.ascendancy.ability.DragonWingPhysics;
double rise = (mode == 2 ? .78 : grounded ? .40 : .16);
motion(p, push.add(0, rise, 0));
a.glideOpenTicks = 0;
if (a.glideMode == 1) {
                a.glideOpenTicks = Math.min(8, a.glideOpenTicks + 1);
                if (velocity.y < -.14) {
DragonWingPhysics.advanceDeployed(true, !p.isShiftKeyDown(), false, a.glideOpenTicks, 0,0,0,0,0,0);
motion(p, new Vec3(controlled.x(), controlled.y(), controlled.z()));
if (result.stabilized()) p.fallDistance = 0;
}
} else if (velocity.y < -.14) {
                double limit = -.16;
a.glideEnd = 0;
                a.glideOpenTicks = 0;"""
    helper="Math.max(0,Math.min(1,ticks / 8.0)); openTicks>=8&&motion.y()>=-.22; Double.isFinite"
    progress=""
    build="""source = files(
        'src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java',
        'src/audit/java/com/bannerclaim/DragonWingPhysicsFuzzAudit.java')
['DragonWingLandingSweepAudit', 'DragonWingPhysicsFuzzAudit'].each { auditClass ->
    tasks.register("audit${auditClass}", JavaExec) {
        dependsOn tasks.named('compileDragonbornFoundationRulesAudits')
        mainClass = "com.bannerclaim.${auditClass}"
    }
}
tasks.named('check') {
    dependsOn tasks.named('auditDragonWingLandingSweepAudit'),
              tasks.named('auditDragonWingPhysicsFuzzAudit')
}"""
    results=checks_from(dragonborn,powers,helper,progress,build)
    if not all(ok for _,ok in results):
        raise SystemExit("SELF-TEST FAILED: "+", ".join(name for name,ok in results if not ok))
    negatives = [
        build.replace("'src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java',\\n        'src/audit/java/com/bannerclaim/DragonWingPhysicsFuzzAudit.java'",
                     "'src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java'\\n        'src/audit/java/com/bannerclaim/DragonWingPhysicsFuzzAudit.java'"),
        build.replace("'DragonWingLandingSweepAudit', 'DragonWingPhysicsFuzzAudit'].each",
                     "'DragonWingLandingSweepAudit'].each"),
        build.replace("dependsOn tasks.named('compileDragonbornFoundationRulesAudits')", "dependsOn tasks.named('compileMissingTask')"),
        build.replace("tasks.named('auditDragonWingPhysicsFuzzAudit')\\n}", "tasks.named('missingAudit')\\n}"),
    ]
    for fixture_index, fixture in enumerate(negatives):
        negative = checks_from(dragonborn,powers,helper,progress,fixture)
        if negative[16+fixture_index][1]:
            raise SystemExit(f"SELF-TEST FAILED: negative Gradle fixture {fixture_index} was not rejected")
    print(f"Controlled glide source-contract self-test passed: {len(results)} assertions + 4 negative wiring fixtures")

def main():
    if "--self-test" in sys.argv:
        self_test()
        return
    results=checks_from(DRAGONBORN.read_text(),POWERS.read_text(),HELPER.read_text(),PROGRESS.read_text(),BUILD.read_text())
    for name,ok in results:
        print(("PASS" if ok else "FAIL")+": "+name)
    if not all(ok for _,ok in results):
        raise SystemExit(1)
    print(f"Controlled glide source-contract audit passed: {len(results)} assertions (including Gradle wiring)")

if __name__=="__main__":
    main()

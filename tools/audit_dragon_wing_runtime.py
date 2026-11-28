#!/usr/bin/env python3
"""Static source-contract audit for the current-main controlled Dragonborn glide port."""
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
        ("landing sweep source is in shared compile", "src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java" in build),
        ("landing sweep audit is in JavaExec runner list", "['DragonbornFoundationAudit', 'DragonBreathRulesAudit', 'DragonWingPhysicsAudit', 'DragonWingLandingSweepAudit'].each" in build),
        ("JavaExec audits depend on shared compile", "dependsOn tasks.named('compileDragonbornFoundationRulesAudits')" in build),
        ("check includes landing sweep audit", "tasks.named('auditDragonWingLandingSweepAudit')" in build),
        ("existing wing fuzz audit remains separately wired", "tasks.register('compileDragonWingPhysicsFuzzAudit', JavaCompile)" in build and "tasks.named('auditDragonWingPhysicsFuzzAudit')" in build),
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
        'src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java')
['DragonbornFoundationAudit', 'DragonBreathRulesAudit', 'DragonWingPhysicsAudit', 'DragonWingLandingSweepAudit'].each { auditClass ->
    tasks.register('auditDragonWingLandingSweepAudit', JavaExec) {
        dependsOn tasks.named('compileDragonbornFoundationRulesAudits')
    }
}
tasks.named('check') {
    dependsOn tasks.named('auditDragonWingLandingSweepAudit')
}
tasks.register('compileDragonWingPhysicsFuzzAudit', JavaCompile) {
}
tasks.register('auditDragonWingPhysicsFuzzAudit', JavaExec) {
}
tasks.named('check') { dependsOn tasks.named('auditDragonWingPhysicsFuzzAudit') }"""
    results=checks_from(dragonborn,powers,helper,progress,build)
    if not all(ok for _,ok in results):
        raise SystemExit("SELF-TEST FAILED: "+", ".join(name for name,ok in results if not ok))
    negatives=[
        build.replace("src/audit/java/com/bannerclaim/DragonWingLandingSweepAudit.java","src/audit/java/com/bannerclaim/Other.java"),
        build.replace("['DragonbornFoundationAudit', 'DragonBreathRulesAudit', 'DragonWingPhysicsAudit', 'DragonWingLandingSweepAudit'].each","['OtherAudit'].each"),
        build.replace("dependsOn tasks.named('compileDragonbornFoundationRulesAudits')","dependsOn tasks.named('missingCompile')"),
        build.replace("tasks.named('auditDragonWingLandingSweepAudit')","tasks.named('missingAudit')"),
    ]
    for i,fixture in enumerate(negatives):
        changed=checks_from(dragonborn,powers,helper,progress,fixture)
        if changed[17+i][1]:
            raise SystemExit("SELF-TEST FAILED: negative fixture "+str(i)+" not rejected")
    print(f"Controlled-glide source-contract self-test passed: {len(results)} predicates + 4 negative wiring fixtures")

def main():
    if "--self-test" in sys.argv:
        self_test()
        return
    results=checks_from(DRAGONBORN.read_text(encoding="utf-8"),POWERS.read_text(encoding="utf-8"),
        HELPER.read_text(encoding="utf-8"),PROGRESS.read_text(encoding="utf-8"),BUILD.read_text(encoding="utf-8"))
    for name,ok in results:
        print(("PASS" if ok else "FAIL")+": "+name)
    if not all(ok for _,ok in results):
        raise SystemExit(1)
    print(f"Controlled-glide source-contract audit passed: {len(results)} predicates")

if __name__=="__main__":
    main()

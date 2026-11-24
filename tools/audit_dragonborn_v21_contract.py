#!/usr/bin/env python3
"""Static contract audit for the recovered Dragonborn V21 gameplay source."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
V21 = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonGameplayV21.java"
COMPANION = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCompanion.java"
ORDERS = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonWarOrders.java"
DRAGONBORN = ROOT / "src/main/java/com/bannerclaim/ascendancy/dragonborn/Dragonborn.java"

CHECKS = [
    ("interact", r"owned\(var0, var1\) && var0\.stage\(\) == 3 && !var0\.isVehicle\(\)", "owner/stage-3/not-mounted gate"),
    ("interact", r"var3\.is\(Items\.SADDLE\)", "saddle interaction"),
    ("interact", r"var0\.rfSaddled = true", "saddle state"),
    ("interact", r"var3\.shrink\(1\)", "noncreative saddle consumption"),
    ("interact", r"var3\.isEmpty\(\) && !var1\.isShiftKeyDown\(\)", "empty-hand non-sneak mount"),
    ("interact", r"!var0\.orders\.airborne && var0\.onGround\(\)", "mount only when grounded"),
    ("order", r"var3\.distanceToSqr\(var0\) > 1024\.0", "32-block order range"),
    ("order", r"!owned\(var3, var0\)", "owner check"),
    ("order", r"!var3\.isAlive\(\)", "alive check"),
    ("order", r"var2 == CompanionAction\.HUNT_ENEMIES", "neutral-policy toggle action"),
    ("order", r"var3\.rfTargetNeutral\(var10\)", "toggle neutral target policy"),
    ("order", r"var2 != CompanionAction\.HUNT_BOTH && var2 != CompanionAction\.HUNT_NEUTRAL && var2 != CompanionAction\.STAY && var2 != CompanionAction\.FOLLOW", "supported orders whitelist"),
    ("allies", r"var1\.getUUID\(\)\.equals\(var0\.getOwnerUUID\(\)\)", "owner ally"),
    ("allies", r"var1 instanceof DragonCompanion var3 && Objects\.equals\(var3\.getOwnerUUID\(\), var0\.getOwnerUUID\(\)", "same-owner companion ally"),
    ("allies", r"var1 instanceof OwnableEntity var4 && Objects\.equals\(var4\.getOwnerUUID\(\), var0\.getOwnerUUID\(\)", "owned entity ally"),
    ("allies", r"KingdomMobAllegiance\.allied\(var2\.getServer\(\), var0, var1\)", "kingdom alliance"),
    ("target", r"UnifiedWheelServer\.dragonAggressionAllowed\(var0\)", "wheel aggression gate"),
    ("target", r"allies\(var0, var1, var2\)", "ally exclusion"),
    ("target", r"if \(var1 instanceof Player\)\s*\{\s*return V254TargetRules\.dragonGate\(false, var0, var1\);", "player targets are gated"),
    ("target", r"if \(var1 instanceof OwnableEntity var5 && var5\.getOwnerUUID\(\) != null\)\s*\{\s*return V254TargetRules\.dragonGate\(false, var0, var1\);", "owned targets are gated"),
    ("target", r"var1 instanceof Enemy", "hostile entity policy"),
    ("target", r"UnifiedWheelServer\.dragonNeutral\(var0\)", "neutral target policy"),
    ("target", r"KingdomMobAllegiance\.kingdom\(var2\.getServer\(\), var0\)", "dragon kingdom identity"),
    ("target", r"DiplomacyManager\.kingdomStatus\(var2\.getServer\(\), var6, var7\)", "diplomacy hostility check"),
    ("defense", r"var10\.getLastHurtByMob\(\)", "companion/guard defensive target"),
    ("defense", r"var3\.getLastHurtMob\(\)", "owner defensive target"),
    ("defense", r"!allies\(var0, var7, var1\)", "defensive target ally filter"),
    ("special", r"!\"stay\"\.equals\(var3\) && !\"guard\"\.equals\(var3\) && !\"hunt\"\.equals\(var3\)", "special-order mode gate"),
    ("special", r"var1\.getNavigation\(\)\.stop\(\)", "stay navigation stop"),
    ("special", r"new Vec3\(0\.0, var0\.airborne \? 0\.0 : var9\.y, 0\.0\)", "stay horizontal movement suppression"),
    ("special", r"var1\.tickCount % 10 == 0", "periodic targeting"),
    ("special", r"new Vec3\(0\.0, 9\.0, 0\.0\)", "airborne target offset"),
    ("special", r"var1\.getRandom\(\)\.nextInt\(81\) - 40", "bounded aerial patrol"),
    ("special", r"var1\.getRandom\(\)\.nextInt\(101\) - 50", "bounded ground patrol"),
    ("tick", r"var0\.tickCount % 10 == 0 && \"follow\"\.equals\(var0\.orders\.mode\)", "follow targeting cadence"),
    ("tick", r"16\.0 \* Math\.sin", "16-block follow offset"),
    ("tick", r"1\.15", "follow speed"),
    ("audio", r"CompanionBreath\.kind\(var0\.combatAnimation\(\)\) != null", "breath animation sound trigger"),
    ("audio", r"BREATH_ACTIVE\.put\(var0, var1\)", "breath transition state"),
    ("audio", r"var3\.contains\(\"sea\"\)", "sea breath audio"),
    ("audio", r"var3\.contains\(\"cave\"\)", "cave breath audio"),
    ("audio", r"var0\.getTarget\(\) == null && !var0\.isVehicle\(\)", "idle sound gating"),
    ("audio", r"var0\.tickCount % 22 == 5", "wing flap cadence"),
    ("call1", r"DragonGameplayV21\.tick\(this\)", "companion tick integration"),
    ("call2", r"DragonGameplayV21\.interact\(this, var1, var2\)", "interaction integration"),
    ("call3", r"DragonGameplayV21\.specialTick\(this, var1, var2\)", "orders tick integration"),
    ("call4", r"DragonGameplayV21\.targetAllowed\(dragon, target, level\)", "target policy callsite"),
    ("call5", r"DragonGameplayV21\.order\(player, entityId, action\)", "server order integration"),
]

def extract_method(source: str, signature: str) -> str:
    start = source.find(signature)
    if start < 0:
        raise AssertionError(f"Missing method signature: {signature}")
    opening = source.find("{", start)
    if opening < 0:
        raise AssertionError(f"Missing method body: {signature}")
    depth = 0
    state = "code"
    escaped = False
    i = opening
    while i < len(source):
        c = source[i]
        nxt = source[i + 1] if i + 1 < len(source) else ""
        if state == "code":
            if c == '"':
                state = "string"
            elif c == "'":
                state = "char"
            elif c == "/" and nxt == "/":
                state = "line_comment"
                i += 1
            elif c == "/" and nxt == "*":
                state = "block_comment"
                i += 1
            elif c == "{":
                depth += 1
            elif c == "}":
                depth -= 1
                if depth == 0:
                    return source[start:i + 1]
        elif state in ("string", "char"):
            if escaped:
                escaped = False
            elif c == "\\":
                escaped = True
            elif (state == "string" and c == '"') or (state == "char" and c == "'"):
                state = "code"
        elif state == "line_comment":
            if c == "\n":
                state = "code"
        elif state == "block_comment":
            if c == "*" and nxt == "/":
                state = "code"
                i += 1
        i += 1
    raise AssertionError(f"Unclosed method body: {signature}")

def require(text: str, pattern: str, label: str, counter: list[int]) -> None:
    counter[0] += 1
    if not re.search(pattern, text, re.DOTALL):
        raise AssertionError(f"Contract failed: {label} ({pattern})")

def require_count(text: str, pattern: str, expected: int, label: str, counter: list[int]) -> None:
    counter[0] += 1
    actual = len(re.findall(pattern, text, re.DOTALL))
    if actual != expected:
        raise AssertionError(f"Contract failed: {label}; expected {expected}, found {actual}")

def self_test() -> None:
    fixture = 'public static void sample() { String s = "{ not a block }"; /* } */ if (true) { } }'
    extracted = extract_method(fixture, "public static void sample(")
    assert extracted.endswith("}") and re.search(r"if\s*\(true\)", extracted)
    for _, pattern, _ in CHECKS:
        re.compile(pattern)
    count_pattern = r"DragonGameplayV21\\.targetAllowed\\(dragon, target, level\\)"
    re.compile(count_pattern)
    print(f"PASS: parser self-test and {len(CHECKS) + 1} regex compilations")

def main() -> int:
    if "--self-test" in sys.argv:
        self_test()
        return 0
    files = {p: p.read_text(encoding="utf-8") for p in (V21, COMPANION, ORDERS, DRAGONBORN)}
    v21, companion, orders, dragonborn = (files[p] for p in (V21, COMPANION, ORDERS, DRAGONBORN))
    m = {
        "interact": extract_method(v21, "public static InteractionResult interact("),
        "order": extract_method(v21, "public static boolean order("),
        "allies": extract_method(v21, "private static boolean allies("),
        "target": extract_method(v21, "public static boolean targetAllowed("),
        "defense": extract_method(v21, "private static LivingEntity defensiveTarget("),
        "special": extract_method(v21, "public static boolean specialTick("),
        "tick": extract_method(v21, "public static void tick("),
        "audio": extract_method(v21, "private static void audio("),
        "call1": companion,
        "call2": companion,
        "call3": orders,
        "call4": orders,
        "call5": dragonborn,
    }
    counter = [0]
    for key, pattern, label in CHECKS:
        require(m[key], pattern, label, counter)
    require_count(m["call4"], r"DragonGameplayV21\\.targetAllowed\\(dragon, target, level\\)", 2, "both target-policy callsites", counter)
    print(f"PASS: {counter[0]} Dragonborn V21 source-contract assertions")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())

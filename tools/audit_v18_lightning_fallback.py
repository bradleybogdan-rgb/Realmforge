#!/usr/bin/env python3
"""Audit the recovered V18 immediate sea-lightning fallback contract."""
from pathlib import Path

SOURCE_PATH = Path("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonBreathLightningV16.java")

def extract_block(source: str, signature: str) -> str:
    start = source.find(signature)
    if start < 0:
        raise AssertionError(f"missing signature: {signature}")
    brace = source.find("{", start)
    if brace < 0:
        raise AssertionError(f"missing block: {signature}")
    depth = 0
    for pos in range(brace, len(source)):
        if source[pos] == "{":
            depth += 1
        elif source[pos] == "}":
            depth -= 1
            if depth == 0:
                return source[start:pos + 1]
    raise AssertionError(f"unbalanced block: {signature}")

def main() -> int:
    source = SOURCE_PATH.read_text(encoding="utf-8")
    emit = extract_block(source, "public static void emit")
    fallback = extract_block(source, "private static void pulseVisibleTrunk")
    spark = extract_block(source, "static final class TrunkSparkV18")
    checks = [
        ("emitter calls fallback", "pulseVisibleTrunk(" in emit),
        ("short-strike guard", "if(length<.2) return;" in fallback),
        ("bounded segment count", "Math.min(112" in fallback and "Math.ceil(length/.52)" in fallback),
        ("mouth and endpoint included", "for(int i=0;i<=steps;i++)" in fallback),
        ("instantaneous path envelope", "Math.sin(Math.PI*t)" in fallback),
        ("deterministic phase", "level.getGameTime()*1.37 + ticks*.21" in fallback),
        ("crosswind basis", "CompanionBreath.crosswind(axis)" in fallback),
        ("both fallback sprites", "sprites.get(20,ATLAS_LAST)" in fallback and "sprites.get(19,ATLAS_LAST)" in fallback),
        ("two particle additions", fallback.count("Minecraft.getInstance().particleEngine.add") == 2),
        ("two renamed V18 trunk spark additions", fallback.count("new TrunkSparkV18") == 2),
        ("legacy ground spark class preserved", "static final class TrunkSpark extends TextureSheetParticle" in source),
        ("spark lifetime", "setLifetime(3)" in spark),
        ("spark fullbright", "15728880" in spark),
        ("spark fades after first tick", "age>1" in spark or "age > 1" in spark),
        ("no gameplay damage path", "hurt(" not in fallback and "damage(" not in fallback),
    ]
    failed = [name for name, ok in checks if not ok]
    for name, ok in checks:
        print(("PASS " if ok else "FAIL ") + name)
    print(f"{len(checks)-len(failed)}/{len(checks)} source-contract assertions passed")
    return 1 if failed else 0

if __name__ == "__main__":
    raise SystemExit(main())

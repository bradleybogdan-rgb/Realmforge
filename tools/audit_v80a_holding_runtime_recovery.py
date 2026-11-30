#!/usr/bin/env python3
"""Source contract + compatibility simulation for recovered holding footprint/tower APIs.

This is not a NeoForge runtime or save-world test. It verifies the exact source
contract and exercises a small model of the old/new NBT default mapping.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TERRITORY_PATH = ROOT / "src/main/java/com/bannerclaim/NpcKingdomManager.java"
TOWER_PATH = ROOT / "src/main/java/com/bannerclaim/NpcHoldTower.java"
checks = 0

def check(condition, label):
    global checks
    checks += 1
    if not condition:
        raise AssertionError(label)

def extract_block(source, marker):
    idx = source.find(marker)
    if idx < 0:
        raise AssertionError(f"missing source marker: {marker}")
    start = source.find("{", idx)
    if start < 0:
        raise AssertionError(f"missing opening brace: {marker}")
    depth = 0
    for i in range(start, len(source)):
        if source[i] == "{": depth += 1
        elif source[i] == "}":
            depth -= 1
            if depth == 0:
                return source[start+1:i]
    raise AssertionError(f"unterminated source block: {marker}")

territory_src = TERRITORY_PATH.read_text(encoding="utf-8")
tower_src = TOWER_PATH.read_text(encoding="utf-8")
territory = extract_block(territory_src, "static class Territory {")
save = extract_block(territory, "CompoundTag save(){")
load = extract_block(territory, "static Territory load(CompoundTag t){")

check("boolean legacyFootprint=false, bufferedFootprint=true" in territory, "new-holding defaults")
check('t.putBoolean("legacyFootprint",legacyFootprint)' in save, "persist legacy footprint")
check('t.putBoolean("bufferedFootprint",bufferedFootprint)' in save, "persist buffered footprint")
check('v.legacyFootprint=!t.contains("legacyFootprint")||t.getBoolean("legacyFootprint")' in load, "old-save legacy default")
check('v.bufferedFootprint=t.getBoolean("bufferedFootprint")' in load, "old-save buffered default")
check('v.sizeChunks=t.contains("sizeChunks")?Math.max(3,Math.min(12,t.getInt("sizeChunks"))):3' in load or 'v.sizeChunks=t.contains("sizeChunks")?Math.max(3,Math.min(HoldingFootprintPolicy.MAX,t.getInt("sizeChunks"))):3' in load, "existing size bound retained")

# NBT default simulation: old records absent keys; explicit values; round-trip.
def simulated_load(tag):
    legacy = (not tag.get("legacyFootprint_present", False)) or tag.get("legacyFootprint", False)
    buffered = tag.get("bufferedFootprint", False)
    return legacy, buffered

def simulated_save(state):
    return {"legacyFootprint_present": True, "legacyFootprint": state[0], "bufferedFootprint": state[1]}

cases = [
    ({}, (True, False), "pre-feature saved holding"),
    ({"legacyFootprint_present": True, "legacyFootprint": False, "bufferedFootprint": True}, (False, True), "new buffered holding"),
    ({"legacyFootprint_present": True, "legacyFootprint": True, "bufferedFootprint": False}, (True, False), "explicit legacy holding"),
    ({"legacyFootprint_present": True, "legacyFootprint": False, "bufferedFootprint": False}, (False, False), "unbuffered modern holding"),
]
for tag, expected, label in cases:
    check(simulated_load(tag) == expected, label + " load mapping")
    check(simulated_load(simulated_save(expected)) == expected, label + " save/load round-trip")

revision = extract_block(tower_src, "static int revisionFor(NpcKingdomManager.Territory t){")
check("HoldingCatalogue.get(t.towerTemplate)" in revision, "revision resolves catalogue fixture")
check("?12:11" in revision or "?REVISION+1:REVISION" in revision, "catalogue/legacy revision mapping")

can_replace = extract_block(tower_src, "static boolean canReplace(ServerLevel level,NpcKingdomManager.Territory old,String name){")
for token, label in [
    ("footprintLoadedFor", "replacement footprint loaded"),
    ("footprintLoaded(level,old)", "old footprint loaded"),
    ("next==null||previous==null", "both templates readable"),
    ("bounds[0]<minX", "replacement chunk bounds"),
    ("level.players()", "player occupancy guard"),
    ("getBlockEntity", "block-entity inspection"),
    ("net.minecraft.world.Container", "container safety"),
    ("!container.isEmpty()", "non-empty container rejection"),
    ("previous.cell(x,y,z)", "old-template state comparison"),
]: check(token in can_replace, label)
check("setBlock(" not in can_replace and "place(" not in can_replace, "replacement guard is read-only")

print(f"PASS: holding footprint/tower API source contract — {checks} checks; 4 NBT compatibility cases (source contract only, no Minecraft runtime/save test)")

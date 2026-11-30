#!/usr/bin/env python3
"""Source-contract audit for the opt-in V80a ArchitectureLab (not a runtime test)."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
LAB = ROOT / "src/main/java/com/bannerclaim/ArchitectureLab.java"
CLAIMS = ROOT / "src/main/java/com/bannerclaim/ClaimEvents.java"
PLAN = ROOT / "src/main/java/com/bannerclaim/ArchitectureLabPlan.java"
DIM = ROOT / "src/main/resources/data/bannerclaim/dimension/architecture_lab.json"
checks = 0

def require(name: str, ok: bool) -> None:
    global checks
    checks += 1
    if not ok:
        raise AssertionError(name)

lab = LAB.read_text(encoding="utf-8")
claims = CLAIMS.read_text(encoding="utf-8")
plan = PLAN.read_text(encoding="utf-8")
dim = json.loads(DIM.read_text(encoding="utf-8"))

require("mod event subscriber", "@EventBusSubscriber(modid=BannerClaim.MODID)" in lab)
require("JVM opt-in", "realmforge.architectureLab" in lab)
require("permission-4 command", ".requires(s->s.hasPermission(4)&&enabled())" in lab)
require("test dimension ID", 'bannerclaim:architecture_lab' in lab)
require("scan and placement commands", '.then(action("scan",false)).then(action("place",true))' in lab)
require("dimension and opt-in rechecked at start", "!enabled()||!lab(src.getLevel())" in lab)
require("single active-job guard", "if(active!=null)throw new IllegalArgumentException" in lab)
require("bounded fixture ID", 'id.matches("[a-z0-9_-]{1,160}")' in lab)
require("symlink fixture directory refused", "Files.isSymbolicLink(dir)" in lab)
require("bounded RFH1 reader used", 'ArchitectureLabPlan.read(dir.resolve(id+".rfhold"))' in lab)
require("package-visible resolver for LedgerV94Ext", "static BlockState resolve(String text)" in lab and "private static BlockState resolve(String text)" not in lab)
require("claim guard invoked", "ClaimEvents.architectureLabHasClaims(level)" in lab)
require("build height and world border", "getMinBuildHeight()" in lab and "getMaxBuildHeight()" in lab and "getWorldBorder().isWithinBounds" in lab)
require("loaded chunks only, no force-load API", "level.hasChunk(x,z)" in lab and "level.getChunk(" not in lab and "forceChunk" not in lab)
require("entity-free fixture volume", "level.getEntities((Entity)null" in lab)
require("preflight checks empty cells", "if(phase==0){empty(p);remaining--;" in lab)
require("placement rechecks emptiness", "else if(phase==1" in lab and "empty(p);" in lab)
require("scan and write budgets", "SCAN_BUDGET=8192" in lab and "WRITE_BUDGET=256" in lab)
require("state readback verification", "if(phase==2" in lab and "actual.equals(palette[code])" in lab)
require("block-entity type readback", "plan.entities.get(i)" in lab and "getType()" in lab)
require("no claim registration", "No claim registered." in lab)
require("partial-write warning", "partial blocks may remain" in lab and "No automatic rollback." in lab)
require("claim guard helper reads matching dimension", "static boolean architectureLabHasClaims(ServerLevel level)" in claims and "dimension.equals(c.dimension)" in claims and "data(level).claims" in claims)
require("bounded RFH1 file and volume", "MAX_FILE=16_000_000" in plan and "MAX_VOLUME=4_000_000" in plan and "readNBytes(MAX_FILE+1)" in plan)
require("flat empty lab dimension", dim["generator"]["type"] == "minecraft:flat" and dim["generator"]["settings"]["layers"] == [{"height":1,"block":"minecraft:air"}])
require("lab dimension has no features/lakes/structures", dim["generator"]["settings"]["features"] is False and dim["generator"]["settings"]["lakes"] is False and dim["generator"]["settings"]["structure_overrides"] == [])
print(f"PASS: ArchitectureLab source contract — {checks} assertions (source only; no Minecraft runtime or save test)")

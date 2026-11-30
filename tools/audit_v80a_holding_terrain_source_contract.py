#!/usr/bin/env python3
"""Source-contract audit for the recovered V80a transactional terrain planner."""
from pathlib import Path
import hashlib
ROOT=Path(__file__).resolve().parents[1]
SOURCE=ROOT/"src/main/java/com/bannerclaim/HoldingTerrain.java"
checks=0
def require(label,ok):
    global checks
    checks+=1
    if not ok: raise AssertionError(label)
def extract(marker):
    s=SOURCE.read_text(encoding="utf-8")
    i=s.find(marker)
    if i<0: raise AssertionError("missing method "+marker)
    start=s.find("{",i); depth=0
    for j in range(start,len(s)):
        if s[j]=="{": depth+=1
        elif s[j]=="}":
            depth-=1
            if depth==0: return s[i:j+1]
    raise AssertionError("unterminated "+marker)
s=SOURCE.read_bytes()
require("exact archived source SHA-256",hashlib.sha256(s).hexdigest()=="f949593041fa74fb1f0a2a8adc15fabc0a8b466e1afe353c1627d8bc78325177")
src=s.decode("utf-8")
loaded=extract("static boolean loaded(ServerLevel level,int x,int z,int w,int d){")
plan=extract("static Plan plan(ServerLevel l,View v,int x,int z,int claim,Shape s,Integer fixedBase,ListTag oldSupports){")
safe=extract("static boolean safe(View v,BlockPos p,BlockState s){")
add=extract("private static void add(View v,List<Edit> edits,BlockPos p,BlockState after){")
apply=extract("static boolean apply(ServerLevel l,Plan p){")
journal=extract("static CompoundTag journal(Plan p){")
restore=extract("static boolean restore(ServerLevel l,CompoundTag tag){")
column=extract("private static void column(ServerLevel l,View v,List<Edit> edits,int x,int z,Surface from,int target,boolean road,BlockState roadBlock){")
require("bounded edit count","MAX_EDITS=750_000" in src)
require("loaded-chunk gate checks existing chunks only","level.hasChunk(cx,cz)" in loaded and "getChunk(" not in loaded and "forceChunk" not in loaded)
require("plan checks protected claim geometry","HoldingTerrainMath.insideClaim" in plan)
require("plan rejects unloaded landscape","if(!loaded(l,x,z,w,d))" in plan)
require("plan is read-only","setBlock(" not in plan and "apply(" not in plan)
require("plan uses safe block predicate","safe(v,p,natural)" in plan and "safe(v,p" in plan)
require("safe rejects block entities, entities, fluids","!s.hasBlockEntity()" in safe and "!v.entity(p)" in safe and "s.getFluidState().isEmpty()" in safe)
require("safe limits materials to earth/vegetation","(earth(s)||vegetation(s))" in safe)
require("edit budget enforced","edits.size()>MAX_EDITS" in add)
require("edit checks original block safety","if(!safe(v,p,before))" in add)
require("grade depth and build bounds","Math.abs(target-y)>DEPTH" in column and "getMinBuildHeight()" in column and "getMaxBuildHeight()" in column)
require("preserves trunks","BlockTags.LOGS" in column)
require("apply preflight validates before state and BE","getBlockState(e.at).equals(e.before)" in apply and "getBlockEntity(e.at)!=null" in apply)
require("apply rollback reverses writes","for(int i=done-1;i>=0;i--)" in apply and "setBlock(a.at,a.before" in apply)
require("journal records positions and state palette","putLongArray(\"positions\"" in journal and "putIntArray(\"before\"" in journal and "putIntArray(\"after\"" in journal)
require("restore bounded and shape-checked","pos.length>MAX_EDITS" in restore and "pos.length!=a.length" in restore and "a.length!=b.length" in restore)
require("restore checks palette and loaded chunks","!l.hasChunkAt(BlockPos.of(pos[i]))" in restore and "a[i]<0" in restore and "b[i]<0" in restore)
require("restore is conditional on exact current state","getBlockState(p).equals(palette.get(b[i]))" in restore)
require("restore refuses block entity overwrite","l.getBlockEntity(p)==null" in restore)
print(f"PASS: HoldingTerrain source contract — {checks} assertions (static contract; no live world test)")

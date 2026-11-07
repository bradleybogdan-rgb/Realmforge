#!/usr/bin/env python3
"""Audit that two independent REAL NeoForge quickstarts have the same factual initial kingdoms.

The SHA excludes source commit, tick timestamps and random soldier UUIDs.
All eight identities, cultures, government types, personality, capital labels
and capital coordinates must be identical across compared runs.
"""
from __future__ import annotations
import hashlib
import json
import re
import uuid
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
REQUEST=ROOT/"ci/realmforge/test_request.json"
OUTPUT=ROOT/"ci-results/strategic-simulation/INITIAL_STATE_FINGERPRINT.json"
TRACE=ROOT/"ci-results/strategic-simulation/realmforge-trace"

def field(s,name):
    m=re.search(r"(?:^|,)"+re.escape(name)+r':"([^"]*)"',s)
    if not m:
        raise AssertionError(f"Missing {name} in real kingdom NBT")
    return m.group(1)

def stable_uuid(seed,name):
    raw=bytearray(hashlib.md5(f"realmforge:ci:pairedworld:v1:{seed}:{name}".encode("utf-8")).digest())
    raw[6]=(raw[6]&0x0f)|0x30
    raw[8]=(raw[8]&0x3f)|0x80
    return str(uuid.UUID(bytes=bytes(raw)))

def snapshot_manifest(snapshot,seed):
    rows=[]
    kingdoms=snapshot["kingdomNbtSnbt"]
    if len(kingdoms)!=8:
        raise AssertionError(f"Expected 8 actual initialized kingdoms, got {len(kingdoms)}")
    for kingdom_id,snbt in kingdoms.items():
        name=field(snbt,"name")
        match=re.search(r'Quickstart established ([^"]+?) at (-?\d+), (-?\d+)',snbt)
        if match is None:
            raise AssertionError(f"Missing real quickstart capital evidence for {name}")
        holding,x,z=match.group(1),int(match.group(2)),int(match.group(3))
        if holding!=f"{name} Founding Hold":
            raise AssertionError(f"Non-repeatable capital name for {name}: {holding}")
        if kingdom_id!=stable_uuid(seed,name):
            raise AssertionError(f"Non-repeatable kingdom UUID for {name}: {kingdom_id}")
        rows.append({
            "id":kingdom_id,
            "name":name,
            "culture":field(snbt,"culture"),
            "primary_type":field(snbt,"primaryType"),
            "secondary_type":field(snbt,"secondaryType"),
            "personality":field(snbt,"personality"),
            "capital_name":holding,
            "capital_x":x,
            "capital_z":z
        })
    return sorted(rows,key=lambda r:r["name"].lower())

def main():
    req=json.loads(REQUEST.read_text())
    if req.get("deterministic_start") is not True:
        raise AssertionError("Refuse fingerprinting an uncontrolled, random-identity quickstart")
    seeds=int(req["seed"])
    starts=list(TRACE.glob("SNAPSHOT_*_START.json"))
    if len(starts)!=1:
        raise AssertionError(f"Expected exactly one authentic recorder START snapshot, got {len(starts)}")
    rows=snapshot_manifest(json.loads(starts[0].read_text()),seeds)
    fingerprint_input={"kind":"realmforge_initial_8_kingdom_state_v1","seed":seeds,"kingdoms":rows}
    payload=json.dumps(fingerprint_input,sort_keys=True,separators=(",",":"),ensure_ascii=True)
    digest=hashlib.sha256(payload.encode("utf-8")).hexdigest()
    OUTPUT.parent.mkdir(parents=True,exist_ok=True)
    OUTPUT.write_text(json.dumps({**fingerprint_input,"sha256":digest,
        "source_commit":req["source_sha"]},indent=2,sort_keys=True)+"\n")
    print(f"CI FIXED INITIAL START: {digest}, eight kingdoms, source {req['source_sha']}",flush=True)
    return 0

if __name__=="__main__":
    raise SystemExit(main())

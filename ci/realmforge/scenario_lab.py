#!/usr/bin/env python3
"""Validated, replayable *real Minecraft* scenario setup on a disposable CI world.

This is not a Python kingdom simulator. Every command mutates the authoritative
saved realm state via the injected, CI-only server commands; the normal mod AI
then runs on the same real NeoForge server used by benchmark Quickstart runs.

Default eight-kingdom Quickstart remains unchanged when scenario_file is absent.
"""
from __future__ import annotations
import hashlib
import json
import re
from pathlib import Path

from server_smoke import ROOT, rcon_command

NAMES = ("Saharim", "Greenwarden", "Eastfold", "Grukmar",
         "Khazrad", "Aeloria", "Mournhollow", "Ashenreach")
NAME_LOOKUP = {name.lower(): name for name in NAMES}
SCENARIO_ROOT = (ROOT / "ci" / "realmforge" / "scenarios").resolve()
REPORT = ROOT / "ci-results" / "strategic-simulation" / "SCENARIO_APPLIED.json"
FIELD_KINDS = {"treasury":(0,1000000), "growth":(0,1000000),
               "growthmilli":(0,1000000), "weariness":(0,100),
               "garrison":(0,1000), "reserve":(0,10000), "army":(0,12)}
CATEGORIES = {"FARMS":{"granaries","exports","tenants"},
              "MARKET":{"exchange","bazaar","caravanserai"},
              "WORKSHOP":{"armories","guilds","foundry"},
              "BARRACKS":{"muster","quarters","academy"},
              "FORT":{"citadel","outworks","stores"},
              "ADMIN":{"chancery","treasury","civic"},
              "INTELLIGENCE":{"spies","counter","informants"},
              "ROADS":{"merchant","military","frontier"}}

def integer(value,low,high,label):
    if type(value) is not int or not low <= value <= high:
        raise ValueError(f"{label} must be integer {low}..{high}")
    return value

def kingdom(value):
    if type(value) is not str or value.lower() not in NAME_LOOKUP:
        raise ValueError(f"Unknown eight-kingdom fixture identity {value!r}")
    return NAME_LOOKUP[value.lower()]

def coord(value):
    integer(value,-10000000,10000000,"coordinate")
    if value % 16 != 8:
        raise ValueError(f"Coordinate must be centre of a chunk (16n+8): {value}")
    return value

def valid_action(op):
    if not isinstance(op,list) or len(op)<3 or any(isinstance(x,(dict,list,bool)) for x in op):
        raise ValueError(f"Operation must be simple safe token list: {op!r}")
    name=op[0]
    if name not in FIELD_KINDS and name not in ("move","hold","infra","war","peace","relation","subject"):
        raise ValueError("Unknown scenario operation "+str(name))
    if name in ("war","peace","relation","subject"):
        if len(op)!=(4 if name=="relation" else 3):
            raise ValueError("Bad diplomacy operation "+str(op))
        a,b=kingdom(op[1]),kingdom(op[2])
        if a==b:raise ValueError("Cannot change diplomacy with self")
        if name=="relation":integer(op[3],-100,100,"relation")
    elif name in ("move","hold"):
        if len(op)!=4:raise ValueError("move/hold kingdom x z")
        kingdom(op[1]);coord(op[2]);coord(op[3])
    elif name=="infra":
        if len(op)!=6:raise ValueError("infra kingdom index CATEGORY tier charter")
        kingdom(op[1]);integer(op[2],0,31,"hold index")
        cat=op[3]
        if cat not in CATEGORIES:raise ValueError("Unknown real infrastructure category")
        tier=integer(op[4],1,3,"infrastructure tier")
        if (tier==1 and op[5]!="-") or (tier>1 and op[5] not in CATEGORIES[cat]):
            raise ValueError(f"Invalid charter {op[5]} for {cat} tier {tier}")
    else:
        if len(op)!=(4 if name in ("garrison","reserve","army") else 3):
            raise ValueError("Bad numeric kingdom operation "+str(op))
        kingdom(op[1])
        if len(op)==4:integer(op[2],0,31,"hold index")
        integer(op[-1],*FIELD_KINDS[name],name)
    # Prevent the fixed-format RCON command from ever receiving shell-like tokens.
    for token in op:
        if not re.fullmatch(r"[A-Za-z0-9_+\-]{1,64}",str(token)):
            raise ValueError("Untrusted scenario token "+repr(token))
    return op

def scenario_path(filename):
    if type(filename) is not str or not re.fullmatch(
            r"ci/realmforge/scenarios/[a-z0-9_][a-z0-9_-]*\.json",filename):
        raise ValueError("scenario_file must refer to a bundled scenario JSON fixture")
    file=(ROOT / filename).resolve()
    if file.parent != SCENARIO_ROOT:
        raise ValueError("Scenario path escapes the test-only fixture directory")
    return file

def expand(spec):
    if not isinstance(spec,dict) or spec.get("schema_version")!=1:
        raise ValueError("Scenario must specify schema_version: 1")
    template=spec.get("template")
    result=[]
    if template=="operations":
        ops=spec.get("operations",[])
        if not isinstance(ops,list) or len(ops)>600:
            raise ValueError("At most 600 scenario operations")
        result.extend(ops)
    elif template=="cluster_grid":
        n=integer(spec.get("holdings_per_kingdom"),1,32,"holdings_per_kingdom")
        spacing=integer(spec.get("spacing_blocks",768),640,8192,"spacing_blocks")
        if spacing%16:raise ValueError("Grid spacing must be chunk aligned")
        cols=integer(spec.get("hold_columns",4),1,8,"hold_columns")
        groups=integer(spec.get("kingdoms_per_row",4),1,8,"kingdoms_per_row")
        origin=spec.get("origin",[20008,20008])
        if not isinstance(origin,list) or len(origin)!=2:raise ValueError("origin [x,z]")
        ox,oz=coord(origin[0]),coord(origin[1])
        rows=(n+cols-1)//cols
        for i,name in enumerate(NAMES):
            bx=ox+(i%groups)*cols*spacing
            bz=oz+(i//groups)*rows*spacing
            result.append(["move",name,bx,bz])
        for j in range(1,n):
            for i,name in enumerate(NAMES):
                bx=ox+(i%groups)*cols*spacing
                bz=oz+(i//groups)*rows*spacing
                result.append(["hold",name,bx+(j%cols)*spacing,bz+(j//cols)*spacing])
        economy=spec.get("economy_template","bare")
        if economy not in ("bare","productive"):
            raise ValueError("Only real bare/productive infrastructure fixture templates supported")
        if economy=="productive":
            for name in NAMES:
                for j in range(n):
                    result.extend([
                        ["infra",name,j,"FARMS",2,"tenants"],
                        ["infra",name,j,"MARKET",2,"bazaar"]])
        if "starting_treasury" in spec:
            for name in NAMES:result.append(["treasury",name,spec["starting_treasury"]])
        if "starting_growth" in spec:
            for name in NAMES:result.append(["growth",name,spec["starting_growth"]])
        companies=spec.get("companies_per_capital",0)
        integer(companies,0,3,"companies_per_capital")
        if companies:
            for name in NAMES:result.append(["army",name,0,companies])
    else:raise ValueError("Unsupported template "+repr(template))
    # Optional focused overrides after creating actual claims.
    settings=spec.get("settings",{})
    if not isinstance(settings,dict):raise ValueError("settings must be object")
    for name,values in settings.items():
        name=kingdom(name)
        if not isinstance(values,dict):raise ValueError("Kingdom settings must be object")
        for key,value in values.items():
            if key not in ("treasury","growth","growthmilli","weariness"):
                raise ValueError("Unsupported economic override "+key)
            result.append([key,name,value])
    for op in spec.get("after_setup",[]):
        result.append(op)
    if len(result)>600:raise ValueError("Excessive scenario size")
    return [valid_action(op) for op in result]

def expected_state(steps):
    counts={name:1 for name in NAMES}
    changes={name:{} for name in NAMES}
    for op in steps:
        name=kingdom(op[1]) if op[0] not in ("war","peace","relation") else None
        if op[0]=="hold":counts[name]+=1
        elif op[0] in ("treasury","growth","growthmilli","weariness"):
            changes[name][op[0]]=op[2]
    if any(n>32 for n in counts.values()):
        raise ValueError("Scenario exceeds actual 32-hold cap")
    return counts,changes

def apply(request, password):
    filename=request.get("scenario_file")
    if filename is None:return None
    source=scenario_path(filename)
    spec=json.loads(source.read_text(encoding="utf-8"))
    steps=expand(spec)
    expected,overrides=expected_state(steps)
    for i,op in enumerate(steps):
        query="npckingdom ci scenario "+" ".join(map(str,op))
        reply=rcon_command(password,query)
        if "CI_SCENARIO_OK " not in reply:
            raise RuntimeError(f"Scenario action {i}/{len(steps)} rejected: {op!r}: {reply[:350]}")
        if (i+1)%32==0:
            print(f"[REALMFORGE-SCENARIO] Applied {i+1}/{len(steps)} fixture commands",flush=True)
    actual={}
    for name in NAMES:
        reply=rcon_command(password,f"npckingdom ci scenario inspect {name}")
        match=re.search(r"CI_SCENARIO_INSPECT kingdom=(\w+) holdings=(\d+) treasury=(\d+) growth=(\d+) growthmilli=(\d+) weariness=(\d+) companies=(\d+)",reply)
        if not match:
            raise RuntimeError("Could not independently inspect real server state: "+reply[:250])
        _,holds,money,growth,growthmilli,weariness,companies=match.groups()
        state={"holdings":int(holds),"treasury":int(money),"growth":int(growth),
               "growthmilli":int(growthmilli),"weariness":int(weariness),
               "companies":int(companies)}
        if state["holdings"]!=expected[name]:
            raise AssertionError(f"Wrong actual {name} holding count: {state['holdings']} vs {expected[name]}")
        for key,expected_value in overrides[name].items():
            if state[key]!=expected_value:
                raise AssertionError(f"{name} {key} {state[key]} != requested {expected_value}")
        actual[name]=state
    # The scenario's identity MUST be source-independent so a fixed fixture
    # can be compared across gameplay revisions. Preserve a separate execution
    # hash incorporating the pinned source and actual observed starting state.
    plan={"schema_version":1,"scenario":spec.get("name",source.stem),
          "scenario_file":filename,"world_seed":request["seed"],"steps":steps}
    plan_digest=hashlib.sha256(json.dumps(plan,sort_keys=True,separators=(",",":"))
                               .encode()).hexdigest()
    payload={**plan,"source_sha":request["source_sha"],"observed_state":actual,
             "scenario_sha256":plan_digest}
    canonical=json.dumps(payload,sort_keys=True,separators=(",",":"))
    payload["execution_sha256"]=hashlib.sha256(canonical.encode()).hexdigest()
    REPORT.parent.mkdir(parents=True,exist_ok=True)
    REPORT.write_text(json.dumps(payload,indent=2,sort_keys=True)+"\n",encoding="utf-8")
    print(f"[REALMFORGE-SCENARIO] VERIFIED {len(steps)} real mod commands, "
          f"{sum(expected.values())} claimed holdings, eight kingdoms, SHA {payload['scenario_sha256']}",
          flush=True)
    return payload

if __name__=="__main__":
    import argparse
    p=argparse.ArgumentParser(description="Validate a scenario JSON without launching Minecraft")
    p.add_argument("fixture")
    args=p.parse_args()
    source=scenario_path(args.fixture)
    steps=expand(json.loads(source.read_text(encoding="utf-8")))
    counts,_=expected_state(steps)
    print(json.dumps({"fixture":str(source),"operations":len(steps),
                      "expected_holdings":counts},indent=2))

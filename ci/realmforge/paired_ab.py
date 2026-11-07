#!/usr/bin/env python3
"""Matched-world A/B: real NeoForge server, same saved kingdom world per mode.

Initial world and 8 kingdom UUIDs are captured once. Each test restores those
exact bytes before launching a distinct real Minecraft server process.
"""
import argparse
import hashlib
import json
import os
import platform
import secrets
import shutil
import subprocess
import sys
import threading
import time
from datetime import datetime, timezone
from pathlib import Path

from server_smoke import BOOT_PATTERN, ROOT, rcon_command, stop_process_tree

BASE = ROOT / "ci-results" / "paired-ab"
WORLD = ROOT / "run" / "realmforge-ci-flat"
FIXTURE = BASE / "original-world"
RUNTIME_LOGS = BASE / "logs"
BASE.mkdir(parents=True,exist_ok=True)
RUNTIME_LOGS.mkdir(exist_ok=True)
RCON_PASSWORD = secrets.token_urlsafe(32)

def trace(message):
    print("[REALMFORGE-PAIRED]",message,flush=True)

def hash_world(path):
    sha=hashlib.sha256()
    for file in sorted(path.rglob("*")):
        if file.is_file() and file.name!="session.lock":
            sha.update(str(file.relative_to(path)).encode("utf-8"))
            sha.update(file.read_bytes())
    return sha.hexdigest()

def configure():
    run=ROOT/"run"
    run.mkdir(exist_ok=True)
    (run/"eula.txt").write_text("eula=true\n",encoding="utf-8")
    (run/"server.properties").write_text(
        "level-name=realmforge-ci-flat\n"
        "level-type=minecraft:flat\n"
        "level-seed=424242\n"
        "online-mode=false\n"
        "server-ip=127.0.0.1\n"
        "server-port=25565\n"
        "view-distance=3\n"
        "simulation-distance=3\n"
        "spawn-protection=0\n"
        "max-players=1\n"
        "difficulty=peaceful\n"
        "enable-rcon=true\n"
        "rcon.port=25575\n"
        "rcon.password="+RCON_PASSWORD+"\n",
        encoding="utf-8")

def launch(label,async_enabled):
    env=dict(os.environ)
    env["REALMFORGE_CI_TESTMODE"]="true"
    env["REALMFORGE_ASYNC_SNAPSHOT_IO"]="true" if async_enabled else "false"
    command=["bash","./gradlew","--no-daemon","runServer"]
    process=subprocess.Popen(command,cwd=ROOT,env=env,stdin=subprocess.DEVNULL,
        stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,
        errors="replace",bufsize=1,start_new_session=True)
    ready=threading.Event()
    lines=[]
    def read():
        with (RUNTIME_LOGS/(label+".log")).open("w",encoding="utf-8") as output:
            for line in process.stdout:
                output.write(line)
                output.flush()
                lines.append(line.rstrip())
                if len(lines)>60:del lines[0]
                if BOOT_PATTERN.search(line):ready.set()
    thread=threading.Thread(target=read,daemon=True)
    thread.start()
    deadline=time.monotonic()+270
    while time.monotonic()<deadline and not ready.is_set() and process.poll() is None:
        time.sleep(1)
    if not ready.is_set():
        stop_process_tree(process)
        thread.join(timeout=5)
        raise RuntimeError(label+" never became ready: "+" | ".join(lines[-12:]))
    return process,thread,lines

def stop(process,thread):
    if process.poll() is None:
        try:rcon_command(RCON_PASSWORD,"stop")
        except Exception:pass
        try:process.wait(timeout=85)
        except subprocess.TimeoutExpired:
            stop_process_tree(process)
    thread.join(timeout=5)
    if process.returncode!=0:
        raise RuntimeError("NeoForge shutdown failed with exit "+str(process.returncode))

def scenario(mode,cycles):
    if WORLD.exists():shutil.rmtree(WORLD)
    shutil.copytree(FIXTURE,WORLD)
    orig=hash_world(FIXTURE)
    assert hash_world(WORLD)==orig,"Fixture copy mismatch"
    p,t,lines=launch(mode,mode=="async")
    result={"mode":mode,"requestedCycles":cycles,"fixtureSha256":orig,
            "status":"FAILED","sourceCommit":os.environ.get("GITHUB_SHA"),
            "runnerCpuCount":os.cpu_count(),"booted":True}
    try:
        status=rcon_command(RCON_PASSWORD,"npckingdom status")
        if "kingdoms: 8" not in status:raise RuntimeError(mode+" has wrong initial kingdoms: "+status)
        reply=rcon_command(RCON_PASSWORD,"npckingdom ci start "+str(cycles))
        if "Fast-forward started:" not in reply:raise RuntimeError("Start rejected: "+reply)
        deadline=time.monotonic()+max(500,cycles*6)
        last=""
        while time.monotonic()<deadline:
            if p.poll() is not None:raise RuntimeError("Server stopped while simulating")
            time.sleep(2)
            last=rcon_command(RCON_PASSWORD,"npckingdom ci status")
            if "CI_SIM status=COMPLETED completedCycles="+str(cycles) in last:
                break
        else:raise TimeoutError("Simulation did not finish: "+last)
        report_candidates=list(WORLD.glob("bannerclaim-simulations/*/PERFORMANCE_REPORT.json"))
        if not report_candidates:raise RuntimeError("Missing game performance report")
        latest=max(report_candidates,key=lambda q:q.stat().st_mtime)
        folder=latest.parent
        perf=json.loads(latest.read_text())
        if perf.get("status")!="COMPLETED" or int(perf.get("completedCycles",-1))!=cycles:
            raise RuntimeError("Incomplete game report "+repr(perf.get("status")))
        if int(perf.get("movementSteps",-1))!=cycles*180:
            raise RuntimeError("Wrong real movement-step count")
        snaps=list(folder.glob("SNAPSHOT_*.json"))
        if len(snaps)<cycles+2:
            raise RuntimeError("Missing full kingdom snapshots: "+str(len(snaps)))
        final=list(folder.glob("SNAPSHOT_*_SIMULATION_COMPLETED.json"))
        if not final:raise RuntimeError("Missing final state")
        final_data=json.loads(final[-1].read_text())
        kingdoms=final_data.get("kingdomNbtSnbt",{})
        if len(kingdoms)!=8:raise RuntimeError("Wrong final kingdom count")
        io=perf.get("snapshotIo",{})
        expected="async_one_worker" if mode=="async" else "sync_main_thread"
        if io.get("mode")!=expected or io.get("outstanding")!=0 or io.get("error"):
            raise RuntimeError("Snapshot writer invalid: "+repr(io))
        if mode=="async" and io.get("backgroundCompleted",0)<cycles+1:
            raise RuntimeError("Worker did not process snapshots")
        if mode=="sync" and io.get("backgroundCompleted",-1)!=0:
            raise RuntimeError("Sequential baseline used a worker")
        if not (folder/"EVENT_TIMELINE.jsonl").exists():
            raise RuntimeError("Missing actual event timeline")
        reconciliation=json.loads((folder/"TREASURY_RECONCILIATION.json").read_text())
        unreconciled={k:v for k,v in reconciliation.items() if v.get("unexplained")!=0}
        if unreconciled:raise RuntimeError("Treasury conservation failed: "+repr(unreconciled))
        output=BASE/mode
        output.mkdir(exist_ok=True)
        shutil.copytree(folder,output/"realmforge-trace",dirs_exist_ok=True)
        result.update({
            "status":"COMPLETED","snapshots":len(snaps),"kingdoms":len(kingdoms),
            "performance":perf,"io":io,
            "finalKingdomIds":sorted(kingdoms.keys()),
            "finalStateSha256":hashlib.sha256(json.dumps(kingdoms,sort_keys=True).encode()).hexdigest(),
            "initialKingdomStateSha256":hashlib.sha256(json.dumps(
                json.loads(min(folder.glob("SNAPSHOT_*_START.json")).read_text()).get("kingdomNbtSnbt",{}),
                sort_keys=True).encode()).hexdigest()
        })
        trace(mode+" COMPLETED cycles="+str(cycles)+" CPUms="+str(perf.get("serverThreadCpuMs"))+
            " snapshotSubmissionMs="+str(perf.get("subsystems",{}).get("LOGGER_SNAPSHOT_SUBMIT",{}).get("totalMs")))
    finally:
        try:
            stop(p,t)
            result["shutdown"]="CLEAN"
        except Exception as ex:
            result["shutdown"]=repr(ex)
        (BASE/(mode+"-result.json")).write_text(json.dumps(result,indent=2)+"\n")
    if result.get("shutdown")!="CLEAN":raise RuntimeError("Shutdown did not complete: "+repr(result))
    return result

def run(cycles):
    configure()
    report={"startedUtc":datetime.now(timezone.utc).isoformat(),
        "sourceSha":os.environ.get("GITHUB_SHA"),
        "cyclesPerMode":cycles,"runnerCpuCount":os.cpu_count(),
        "note":"Both modes use byte-identical saved world fixture; gameplay RNG may still differ after the split.",
        "result":"FAILED"}
    try:
        if WORLD.exists():shutil.rmtree(WORLD)
        p,t,lines=launch("prepare-world",False)
        try:
            status=rcon_command(RCON_PASSWORD,"npckingdom status")
            if "kingdoms: 0" not in status:raise RuntimeError("World is not empty: "+status)
            reply=rcon_command(RCON_PASSWORD,"npckingdom ci quickstart")
            if "Quickstart: 8 kingdoms created" not in reply:raise RuntimeError("Quickstart failed: "+reply)
            if "kingdoms: 8" not in rcon_command(RCON_PASSWORD,"npckingdom status"):
                raise RuntimeError("Failed to initialize eight NPC kingdoms")
            rcon_command(RCON_PASSWORD,"save-all flush")
        finally:
            stop(p,t)
        if FIXTURE.exists():shutil.rmtree(FIXTURE)
        shutil.copytree(WORLD,FIXTURE)
        report["fixtureSha256"]=hash_world(FIXTURE)
        trace("Prepared one persisted eight-kingdom Minecraft world: "+report["fixtureSha256"])
        results=[]
        for mode in ["sync","sync_repeat","async"]:
            results.append(scenario(mode,cycles))
        report["modes"]={v["mode"]:v for v in results}
        report["identicalStartKingdoms"]=(len({v["initialKingdomStateSha256"] for v in results})==1)
        report["identicalEndKingdoms"]=(results[0]["finalStateSha256"]==results[2]["finalStateSha256"])
        report["baselineSyncRepeatFinalEqual"]=(results[0]["finalStateSha256"]==results[1]["finalStateSha256"])
        report["result"]="PASSED"
        trace("MATCHED WORLD A/B PASSED; identical initial snapshot = "+str(report["identicalStartKingdoms"]))
    except Exception as error:
        report["error"]=repr(error)
        trace("FAILED: "+repr(error))
    finally:
        report["finishedUtc"]=datetime.now(timezone.utc).isoformat()
        (BASE/"paired-ab-summary.json").write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    return 0 if report["result"]=="PASSED" else 1

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--cycles",type=int,default=100)
    a=p.parse_args()
    if not 1<=a.cycles<=1000:p.error("cycles must be 1..1000")
    sys.exit(run(a.cycles))

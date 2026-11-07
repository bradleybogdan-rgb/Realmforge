#!/usr/bin/env python3
"""Verify production Realmforge kingdom war-opening SavedData survives REAL server restart."""
import json
import os
import platform
import secrets
import shutil
import subprocess
import threading
import time
from datetime import datetime, timezone
from pathlib import Path

from server_smoke import ROOT, BOOT_PATTERN, rcon_command, stop_process_tree
from run_simulation import setup_world

OUT = ROOT / "ci-results" / "war-memory-persistence"
OUT.mkdir(parents=True,exist_ok=True)

def utc():
    return datetime.now(timezone.utc).isoformat()

def start_server(iteration):
    ready=threading.Event()
    lines=[]
    log_path=OUT/f"server-{iteration}.log"
    env={**os.environ,"REALMFORGE_CI_TESTMODE":"true"}
    process=subprocess.Popen(["bash","./gradlew","--no-daemon","runServer"],
        cwd=ROOT,env=env,stdin=subprocess.DEVNULL,stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,text=True,errors="replace",
        bufsize=1,start_new_session=True)
    def consume():
        with log_path.open("w",encoding="utf-8") as stream:
            for line in process.stdout:
                stream.write(line)
                stream.flush()
                lines.append(line.rstrip())
                if len(lines)>40:
                    del lines[0]
                if BOOT_PATTERN.search(line):
                    ready.set()
    thread=threading.Thread(target=consume,daemon=True)
    thread.start()
    deadline=time.monotonic()+240
    while time.monotonic()<deadline and process.poll() is None:
        if ready.wait(timeout=1):
            break
    if not ready.is_set():
        raise RuntimeError("World boot failed: "+" | ".join(lines[-15:]))
    time.sleep(2)
    return process,thread

def shutdown(process,thread,password):
    try:
        reply=rcon_command(password,"save-all flush")
        if not reply or "error" in reply.lower():
            raise RuntimeError("World save refused: "+str(reply))
        rcon_command(password,"stop")
        process.wait(timeout=90)
        if process.returncode != 0:
            raise RuntimeError("Server exited nonzero: "+str(process.returncode))
    finally:
        if process.poll() is None:
            try:
                rcon_command(password,"stop")
                process.wait(timeout=20)
            except Exception:
                stop_process_tree(process)
        thread.join(timeout=8)

def main():
    request=json.loads((ROOT/"ci"/"realmforge"/"persistence_request.json").read_text())
    seed=int(request["seed"])
    cycles=int(request["cycles"])
    if not 1 <= cycles <= 40:
        raise RuntimeError("Use 1..40 economic cycles in the persistence fixture")
    password=secrets.token_urlsafe(32)
    result={"kind":"real_neoforge_war_opening_memory_world_save_restart",
        "source_sha":os.environ.get("REALMFORGE_TARGET_SHA"),
        "seed":seed,"cycles":cycles,"started_utc":utc(),"status":"NOT_STARTED",
        "first_boot":False,"second_boot":False,"save_verified":False,
        "reload_verified":False,"simulation_verified":False,
        "clean_shutdown":False,"os":platform.platform()}
    setup_world(password,seed)
    process=thread=None
    try:
        process,thread=start_server(1)
        result["first_boot"]=True
        initial=rcon_command(password,"npckingdom status")
        if "kingdoms: 0" not in initial:
            raise AssertionError("World must begin empty: "+initial)
        quickstart=rcon_command(password,"npckingdom ci quickstart")
        if "Quickstart: 8 kingdoms created" not in quickstart:
            raise AssertionError("Actual quickstart failed: "+quickstart)
        prepared=rcon_command(password,"npckingdom ci war-memory-write")
        result["write_result"]=prepared
        if "CI_WAR_MEMORY_PREPARED PASS" not in prepared:
            raise AssertionError("Real-state fixture write failed: "+prepared)
        shutdown(process,thread,password)
        process=thread=None
        result["save_verified"]=True
        print("REAL WORLD SAVED; RESTARTING NEOFORGE",flush=True)

        # New Java process: all static fields cleared. Only serialized disk
        # SavedData can preserve the previous H failed-war opening memory.
        process,thread=start_server(2)
        result["second_boot"]=True
        status=rcon_command(password,"npckingdom status")
        if "kingdoms: 8" not in status:
            raise AssertionError("Reloaded kingdom count incorrect: "+status)
        loaded=rcon_command(password,"npckingdom ci war-memory-read")
        result["reload_result"]=loaded
        if "CI_WAR_MEMORY_RELOADED PASS" not in loaded:
            raise AssertionError("Saved failed-war opening did not persist: "+loaded)
        result["reload_verified"]=True
        print("REAL WORLD RELOAD PASS",loaded,flush=True)
        started=rcon_command(password,f"npckingdom ci start {cycles}")
        if "Fast-forward started:" not in started:
            raise AssertionError("Simulation refused after save/reload: "+started)
        deadline=time.monotonic()+900
        while time.monotonic()<deadline:
            time.sleep(2)
            polled=rcon_command(password,"npckingdom ci status")
            if f"CI_SIM status=COMPLETED completedCycles={cycles} " in polled:
                break
            if "CI_SIM status=CANCELED" in polled:
                raise AssertionError("In-game simulation canceled: "+polled)
        else:
            raise TimeoutError("Reloaded world real cycles incomplete: "+polled)
        candidates=list((ROOT/"run"/"realmforge-ci-flat").glob(
            "bannerclaim-simulations/*/PERFORMANCE_REPORT.json"))
        if not candidates:
            raise AssertionError("Real recorder missing after resumed simulation")
        last=max(candidates,key=lambda p:p.stat().st_mtime)
        perf=json.loads(last.read_text())
        if perf.get("status")!="COMPLETED" or int(perf.get("completedCycles",-1))!=cycles:
            raise AssertionError("Reloaded world did not complete true economic cycles")
        end=list(last.parent.glob("SNAPSHOT_*_SIMULATION_COMPLETED.json"))
        if not end:
            raise AssertionError("Real world final snapshot missing")
        world=json.loads(end[-1].read_text())
        kingdoms=world.get("kingdomNbtSnbt",{})
        if len(kingdoms)!=8:
            raise AssertionError("Post-restart snapshot lost kingdoms")
        if not any("test:unchanged-siege" in snbt for snbt in kingdoms.values()):
            raise AssertionError("War opening fixture not preserved in actual final NBT")
        result["performance"]=perf
        result["final_kingdoms"]=len(kingdoms)
        shutil.copytree(last.parent,OUT/"realmforge-trace",dirs_exist_ok=True)
        result["simulation_verified"]=True
        shutdown(process,thread,password)
        process=thread=None
        result["clean_shutdown"]=True
        result["status"]="PASSED"
    except Exception as exc:
        result["status"]="FAILED"
        result["error"]=repr(exc)
        print("FAILED",repr(exc),flush=True)
    finally:
        if process is not None and process.poll() is None:
            try:
                rcon_command(password,"stop")
                process.wait(timeout=20)
            except Exception:
                stop_process_tree(process)
            if thread is not None:
                thread.join(timeout=5)
        result["finished_utc"]=utc()
        (OUT/"test-result.json").write_text(json.dumps(result,indent=2,sort_keys=True)+"\n")
        print("RESULT",result["status"],flush=True)
    return 0 if result["status"]=="PASSED" else 1

if __name__=="__main__":
    raise SystemExit(main())

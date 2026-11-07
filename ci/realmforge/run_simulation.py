#!/usr/bin/env python3
"""Execute real Realmforge strategic fast-forward on a headless NeoForge server.

Commands call the *existing* NpcKingdomManager quickstart/fast-forward engine.
Assertions read the game's original KingdomSimulationDebugger artifacts, not a
Python reimplementation of the kingdom logic.
"""
import argparse
import hashlib
import json
import os
import platform
import re
import secrets
import shutil
import subprocess
import sys
import threading
import time
from datetime import datetime, timezone
from pathlib import Path

from server_smoke import BOOT_PATTERN, ROOT, rcon_command, stop_process_tree

OUT = ROOT / "ci-results" / "strategic-simulation"
OUT.mkdir(parents=True, exist_ok=True)
WORLD = ROOT / "run" / "realmforge-ci-flat"
SERVER_LOG = OUT / "server-console.log"

def utc():
    return datetime.now(timezone.utc).isoformat()

def log(*args):
    print("[REALMFORGE-20-CYCLE]", *args, flush=True)

def write_report(data):
    (OUT / "test-result.json").write_text(json.dumps(data, indent=2, sort_keys=True)+"\n", encoding="utf-8")

def setup_world(password, seed):
    run = ROOT / "run"
    run.mkdir(exist_ok=True)
    (run / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (run / "server.properties").write_text(
        "level-name=realmforge-ci-flat\n"
        "level-type=minecraft:flat\n"
        "level-seed="+str(seed)+"\n"
        "online-mode=false\n"
        "server-ip=127.0.0.1\n"
        "server-port=25565\n"
        "view-distance=3\n"
        "simulation-distance=3\n"
        "spawn-protection=0\n"
        "max-players=1\n"
        "enable-command-block=false\n"
        "difficulty=peaceful\n"
        "enable-rcon=true\n"
        "rcon.port=25575\n"
        "rcon.password="+password+"\n",
        encoding="utf-8")

def run(cycles, timeout, seed, scenario):
    started=time.monotonic()
    now=utc()
    password=secrets.token_urlsafe(32)
    result={
        "kind":"real_neoforge_realmforge_strategic_cycle_simulation",
        "started_utc":now,
        "git_sha":os.environ.get("REALMFORGE_TARGET_SHA",os.environ.get("GITHUB_SHA","local_unverified")),
        "harness_sha":os.environ.get("GITHUB_SHA","local_unverified"),
        "requested_cycles":cycles,
        "expected_kingdoms":8,
        "seed":seed,
        "scenario":scenario,
        "mc_version":"1.21.1",
        "logical_cpu_count":os.cpu_count(),
        "os":platform.platform(),
        "server_ready":False,
        "quickstart_verified":False,
        "fast_forward_started":False,
        "simulation_report_verified":False,
        "clean_shutdown":False,
        "status":"NOT_STARTED",
        "note":"Real mod code executes on the NeoForge dedicated server. This does not test multicore speedup."
    }
    setup_world(password, seed)
    ready=threading.Event()
    lines=[]
    env={**os.environ,"REALMFORGE_CI_TESTMODE":"true"}
    if scenario=="recovery_isolated":env["REALMFORGE_CI_ISOLATED_RECOVERY"]="true"
    process=None
    thread=None
    trace_dir=None
    command=["bash","./gradlew","--no-daemon","runServer"]
    try:
        log("Starting real NeoForge 1.21.1 server with mod from commit",result["git_sha"])
        process=subprocess.Popen(command,cwd=ROOT,env=env,stdin=subprocess.DEVNULL,
                                 stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
                                 text=True,errors="replace",bufsize=1,start_new_session=True)
        def consume():
            with SERVER_LOG.open("w",encoding="utf-8") as output:
                for line in process.stdout:
                    output.write(line)
                    output.flush()
                    lines.append(line.rstrip())
                    if len(lines)>100:
                        del lines[0]
                    if BOOT_PATTERN.search(line):
                        ready.set()
        thread=threading.Thread(target=consume,daemon=True,name="neo-log-reader")
        thread.start()
        deadline=time.monotonic()+240
        while time.monotonic()<deadline and not ready.is_set() and process.poll() is None:
            time.sleep(1)
        if not ready.is_set():
            raise RuntimeError("Server did not become ready. Tail: " + " | ".join(lines[-10:]))
        result["server_ready"]=True
        log("Real NeoForge server ready")
        time.sleep(2)
        status=rcon_command(password,"npckingdom status")
        result["initial_status"]=status
        if "kingdoms: 0" not in status:
            raise AssertionError("Fresh world does not contain zero kingdoms: "+status)
        reply=rcon_command(password,"npckingdom ci quickstart")
        result["quickstart_response"]=reply[:1000]
        log("Quickstart response:",reply[:240])
        if "Quickstart: 8 kingdoms created" not in reply:
            raise AssertionError("Quickstart did not create 8 kingdoms: "+reply)
        status=rcon_command(password,"npckingdom status")
        result["after_quickstart_status"]=status
        if "kingdoms: 8" not in status:
            raise AssertionError("World did not report 8 kingdoms: "+status)
        result["quickstart_verified"]=True
        if scenario in ("recovery_stress","recovery_isolated"):
            stress=rcon_command(password,"npckingdom ci stress")
            result["recovery_setup_response"]=stress
            if "Recovery fixtures armed:" not in stress:
                raise AssertionError("Real CI recovery fixture did not initialize: "+stress)
            result["recovery_fixture_verified"]=True
            log("Recovery fixtures initialized:",stress[:240])
        response=rcon_command(password,f"npckingdom ci start {cycles}")
        result["start_response"]=response
        log("Simulation start:",response[:200])
        if "Fast-forward started:" not in response:
            raise AssertionError("Real fast-forward did not start: "+response)
        result["fast_forward_started"]=True
        deadline=time.monotonic()+timeout
        polls=0
        last_status=""
        while time.monotonic()<deadline:
            if process.poll() is not None:
                raise RuntimeError(f"Server stopped during test: exit={process.returncode}")
            time.sleep(2)
            response=rcon_command(password,"npckingdom ci status")
            polls+=1
            last_status=response
            if polls % 10 == 0:
                log("Poll",polls,response[:160])
            if re.search(r"CI_SIM status=COMPLETED completedCycles="+str(cycles)+r"\b",response):
                result["completed_status"]=response
                break
            if "CI_SIM status=CANCELED" in response or "CI_SIM status=NONE" in response:
                raise AssertionError("Simulation stopped before completion: "+response)
        else:
            result["last_status"]=last_status
            raise TimeoutError(f"Simulation not completed within {timeout}s: {last_status}")
        log("Real strategic fast-forward completed",cycles,"cycles")
        result["status_response_verified"]=True
        candidate=list(WORLD.glob("bannerclaim-simulations/*/PERFORMANCE_REPORT.json"))
        if not candidate:
            raise AssertionError("No KingdomSimulationDebugger performance report found in world save")
        performance=max(candidate,key=lambda p:p.stat().st_mtime)
        trace_dir=performance.parent
        stats=json.loads(performance.read_text(encoding="utf-8"))
        result["mod_performance_report"]=stats
        if stats.get("status")!="COMPLETED":
            raise AssertionError("Performance report not COMPLETED: "+repr(stats.get("status")))
        if int(stats.get("requestedCycles",-1))!=cycles or int(stats.get("completedCycles",-1))!=cycles:
            raise AssertionError("Cycle count mismatch in real mod report: "+repr(stats))
        if int(stats.get("movementSteps",-1))!=cycles*180:
            raise AssertionError("Movement step mismatch: "+repr(stats.get("movementSteps")))
        end_snapshots=list(trace_dir.glob("SNAPSHOT_*_SIMULATION_COMPLETED.json"))
        if not end_snapshots:
            raise AssertionError("No full end-of-simulation kingdom state snapshot")
        final=json.loads(end_snapshots[-1].read_text(encoding="utf-8"))
        kingdom_data=final.get("kingdomNbtSnbt")
        if not isinstance(kingdom_data,dict) or len(kingdom_data)!=8:
            raise AssertionError("Final game snapshot does not have 8 real kingdoms")
        all_snaps=list(trace_dir.glob("SNAPSHOT_*.json"))
        if len(all_snaps)<cycles+2:
            raise AssertionError(f"Expected one snapshot per real economic cycle and bookends, got {len(all_snaps)}")
        event_path=trace_dir/"EVENT_TIMELINE.jsonl"
        if not event_path.is_file() or event_path.stat().st_size<300:
            raise AssertionError("Actual game event timeline missing/empty")
        dest=OUT/"realmforge-trace"
        shutil.copytree(trace_dir,dest,dirs_exist_ok=True)
        result["trace_dir_relative"]=str(dest.relative_to(ROOT))
        result["trace_snapshots"]=len(all_snaps)
        result["final_kingdoms"]=len(kingdom_data)
        result["trace_size_bytes"]=sum(p.stat().st_size for p in dest.rglob("*") if p.is_file())
        result["simulation_report_verified"]=True
        result["status"]="SIMULATION_COMPLETED"
        log("Verified official game report, full snapshots and event timeline; trace:",result["trace_size_bytes"],"bytes")
        response=rcon_command(password,"stop")
        result["stop_response"]=response
        try:
            process.wait(timeout=90)
        except subprocess.TimeoutExpired:
            raise TimeoutError("Minecraft server did not shut down normally")
        result["clean_shutdown"]=process.returncode==0
        if not result["clean_shutdown"]:
            raise AssertionError(f"Gradle runServer exit after stop was {process.returncode}")
        result["status"]="PASSED"
    except Exception as exc:
        result["status"]="FAILED"
        result["error"]=repr(exc)
        log("FAILED",repr(exc))
    finally:
        if process is not None and process.poll() is None:
            try:
                rcon_command(password,"stop")
                process.wait(timeout=15)
            except Exception:
                stop_process_tree(process)
        if thread is not None:
            thread.join(timeout=8)
        result["finished_utc"]=utc()
        result["elapsed_total_seconds"]=round(time.monotonic()-started,3)
        result["process_exit_code"]=None if process is None else process.returncode
        result["last_console_lines"]=lines[-30:]
        write_report(result)
        log("RESULT:",result["status"],"server_exit=",result["process_exit_code"])
    return 0 if result["status"]=="PASSED" else 1

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--cycles",type=int,default=20)
    p.add_argument("--timeout",type=int,default=900)
    p.add_argument("--seed",type=int,default=424242)
    p.add_argument("--scenario",choices=["eight_kingdom_quickstart_flat_world","recovery_stress","recovery_isolated"],default="eight_kingdom_quickstart_flat_world")
    args=p.parse_args()
    if not (1<=args.cycles<=1000):
        p.error("--cycles must be in 1..1000")
    sys.exit(run(args.cycles,args.timeout,args.seed,args.scenario))

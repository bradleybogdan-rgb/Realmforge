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
from adaptive_monitor import AdaptiveMonitor
from outcome_probe import summarize as outcome_scorecard
from scenario_lab import apply as apply_scenario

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

def run(cycles, timeout, seed):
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
    # The test request may declare an evidence trigger; 1000 is a hard ceiling,
    # not a requirement to exhaust the entire budget after a regression appears.
    request_path = ROOT / "ci" / "realmforge" / "test_request.json"
    request = json.loads(request_path.read_text(encoding="utf-8"))
    stop_on = request.get("stop_on")
    monitor = AdaptiveMonitor(stop_on) if stop_on else None
    result["adaptive_stop_policy"] = stop_on
    result["early_stop"] = False
    result["scenario_file"] = request.get("scenario_file")
    result["scenario_verified"] = False
    result["scenario_sha256"] = None
    setup_world(password, seed)
    ready=threading.Event()
    lines=[]
    env={**os.environ,"REALMFORGE_CI_TESTMODE":"true"}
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
        # The ordinary eight-kingdom quickstart is still the default benchmark.
        # A scenario is a separate explicit fixture applied to this *fresh*
        # server's real authoritative claims, economies, armies and diplomacy.
        # It is never silently injected into a benchmark run.
        if request.get("scenario_file"):
            configured=apply_scenario(request,password)
            result["scenario_verified"]=True
            result["scenario_sha256"]=configured["scenario_sha256"]
            result["scenario_name"]=configured["scenario"]
            result["scenario_applied_commands"]=len(configured["steps"])
            result["scenario_initial_holdings"]=sum(
                k["holdings"] for k in configured["observed_state"].values())
            log("Custom scenario verified:",result["scenario_name"],
                "holds=",result["scenario_initial_holdings"],
                "commands=",result["scenario_applied_commands"])
        if os.environ.get("REALMFORGE_CI_SCENARIO") == "home_withdraw_recovery":
            fixture=rcon_command(password,"npckingdom ci home-withdraw-fixture")
            result["fixture_response"]=fixture
            log("Home WITHDRAW fixture:",fixture[:300])
            if "CI_HOME_WITHDRAW PASS" not in fixture:
                raise AssertionError("Real AI home MUSTER fixture failed: "+fixture)
            result["fixture_verified"]=True
        response=rcon_command(password,f"npckingdom ci start {cycles}")
        result["start_response"]=response
        log("Simulation start:",response[:200])
        if "Fast-forward started:" not in response:
            raise AssertionError("Real fast-forward did not start: "+response)
        result["fast_forward_started"]=True
        deadline=time.monotonic()+timeout
        polls=0
        last_status=""
        last_checkpoint_cycle = 0
        last_profile_cycle = -1
        result["progress_samples"] = []
        early_stop = False
        time_budget_exhausted = False
        while time.monotonic()<deadline:
            if process.poll() is not None:
                raise RuntimeError(f"Server stopped during test: exit={process.returncode}")
            time.sleep(2)
            response=rcon_command(password,"npckingdom ci status")
            polls+=1
            last_status=response
            progress_match=re.search(r"completedCycles=(\d+)",response)
            observed_cycle=int(progress_match.group(1)) if progress_match else 0
            if observed_cycle>=0 and (last_profile_cycle<0 or observed_cycle>=last_profile_cycle+25):
                sample={"cycle":observed_cycle,"simulation_elapsed_s":round(timeout-(deadline-time.monotonic()),2)}
                result["progress_samples"].append(sample)
                last_profile_cycle=observed_cycle
            if polls % 10 == 0:
                log("Poll",polls,response[:160])
            if re.search(r"CI_SIM status=COMPLETED completedCycles="+str(cycles)+r"\b",response):
                result["completed_status"]=response
                break
            if monitor and "CI_SIM status=RUNNING" in response:
                match=re.search(r"completedCycles=(\d+)",response)
                progress=int(match.group(1)) if match else 0
                if progress>=monitor.min_cycles and progress-last_checkpoint_cycle>=monitor.check_every_cycles:
                    checkpoint=rcon_command(password,"npckingdom ci checkpoint")
                    if "Dump saved to" not in checkpoint:
                        raise AssertionError("Could not flush live Minecraft trace: "+checkpoint)
                    monitor.ingest(WORLD)
                    last_checkpoint_cycle=progress
                    log("Evidence checkpoint",progress,"/",cycles,
                        monitor.kind,"matches",monitor.count)
                    if monitor.triggered(progress):
                        evidence=monitor.evidence()
                        stopped=rcon_command(password,"npckingdom ci cancel")
                        if "Fast-forward canceled:" not in stopped:
                            raise AssertionError("Live evidence triggered but safe cancellation failed: "+stopped)
                        early_stop=True
                        result["early_stop"]=True
                        result["trigger_evidence"]=evidence
                        result["stop_response"]=stopped
                        log("Early stop: evidence captured at cycle",progress,
                            "of",cycles,"trigger",evidence["kind"])
                        break
            if "CI_SIM status=CANCELED" in response or "CI_SIM status=NONE" in response:
                raise AssertionError("Simulation stopped before completion: "+response)
        else:
            result["last_status"]=last_status
            # A hard timeout used to destroy the game's evidence by stopping the
            # server before the recorder finalized. Force a game-native CANCEL
            # so the full 8-kingdom snapshot, timeline and metrics are retained.
            if "CI_SIM status=RUNNING" not in last_status:
                raise TimeoutError("Simulation stalled before a safe timeout: "+last_status)
            checkpoint=rcon_command(password,"npckingdom ci checkpoint")
            if "Dump saved to" not in checkpoint:
                raise TimeoutError("Could not preserve partial game state: "+checkpoint)
            stopped=rcon_command(password,"npckingdom ci cancel")
            if "Fast-forward canceled:" not in stopped:
                raise TimeoutError("Could not finalize partial game report: "+stopped)
            time_budget_exhausted=True
            result["time_budget_exhausted"]=True
            result["timeout_cancel_response"]=stopped
            log("Time budget exhausted: real game snapshot and performance report finalized")
        log("Real strategic fast-forward",
            "time-budget-exhausted" if time_budget_exhausted else
            "early-stopped" if early_stop else "completed",
            last_status[:160] if time_budget_exhausted else
            last_checkpoint_cycle if early_stop else cycles,"of",cycles,"cycles")
        result["status_response_verified"]=not time_budget_exhausted
        result["partial_status_verified"]=time_budget_exhausted
        candidate=list(WORLD.glob("bannerclaim-simulations/*/PERFORMANCE_REPORT.json"))
        if not candidate:
            raise AssertionError("No KingdomSimulationDebugger performance report found in world save")
        performance=max(candidate,key=lambda p:p.stat().st_mtime)
        trace_dir=performance.parent
        stats=json.loads(performance.read_text(encoding="utf-8"))
        result["mod_performance_report"]=stats
        expected_status="CANCELED" if (early_stop or time_budget_exhausted) else "COMPLETED"
        if stats.get("status")!=expected_status:
            raise AssertionError("Performance report has unexpected status: "+repr(stats.get("status")))
        completed=int(stats.get("completedCycles",-1))
        if int(stats.get("requestedCycles",-1))!=cycles:
            raise AssertionError("Original cycle budget was not preserved")
        if early_stop and not (monitor.min_cycles<=completed<cycles):
            raise AssertionError("Early stop did not save actual partial cycle count: "+repr(completed))
        if time_budget_exhausted and not (0<=completed<cycles):
            raise AssertionError("Time-budget cancellation did not preserve partial cycle count: "+repr(completed))
        if not early_stop and not time_budget_exhausted and completed!=cycles:
            raise AssertionError("Full test cycle count mismatch: "+repr(completed))
        steps=int(stats.get("movementSteps",-1))
        if not completed*180<=steps<=(completed*180+179):
            raise AssertionError("Movement step mismatch: "+repr(steps))
        result["completed_cycles"]=completed
        end_snapshots=list(trace_dir.glob("SNAPSHOT_*_SIMULATION_"+expected_status+".json"))
        if not end_snapshots:
            raise AssertionError("No full end-of-simulation kingdom state snapshot")
        final=json.loads(end_snapshots[-1].read_text(encoding="utf-8"))
        kingdom_data=final.get("kingdomNbtSnbt")
        if not isinstance(kingdom_data,dict) or len(kingdom_data)!=8:
            raise AssertionError("Final game snapshot does not have 8 real kingdoms")
        all_snaps=list(trace_dir.glob("SNAPSHOT_*.json"))
        if len(all_snaps)<completed+2:
            raise AssertionError(f"Expected one snapshot per completed real economic cycle and bookends, got {len(all_snaps)}")
        event_path=trace_dir/"EVENT_TIMELINE.jsonl"
        if not event_path.is_file() or event_path.stat().st_size<300:
            raise AssertionError("Actual game event timeline missing/empty")
        # Real outcomes, not synthetic scoring: no extra simulation or AI work.
        with event_path.open("r",encoding="utf-8") as stream:
            scorecard=outcome_scorecard(stream,stats)
        (OUT/"OUTCOME_SCORECARD.json").write_text(
            json.dumps(scorecard,indent=2,sort_keys=True)+"\n",encoding="utf-8")
        result["outcome_metrics"]=scorecard["metrics"]
        log("Player-relevant simulation consequences:",result["outcome_metrics"])
        # Scenario-specific acceptance criteria are assertions against events
        # emitted by the production Minecraft recorder, not a surrogate AI.
        # A clean server exit alone cannot prove an intended siege occurred.
        event_minimums=request.get("min_event_counts",{})
        if not isinstance(event_minimums,dict) or len(event_minimums)>20:
            raise AssertionError("min_event_counts must be a small phase/count object")
        observed={}
        for phase,minimum in event_minimums.items():
            if not isinstance(phase,str) or not phase or len(phase)>100 or type(minimum) is not int or minimum<1:
                raise AssertionError("Invalid min_event_counts phase or minimum")
            count=0
            with event_path.open("r",encoding="utf-8") as events:
                for row in events:
                    event=json.loads(row)
                    if event.get("type")=="DECISION_EVALUATION" and event.get("phase")==phase:
                        count+=1
            observed[phase]=count
            if count<minimum:
                raise AssertionError(f"Real Minecraft scenario missed {phase}: observed {count}, required {minimum}")
        result["required_event_counts_observed"]=observed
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
        if time_budget_exhausted:
            result["status"]="INCOMPLETE_TIME_BUDGET"
            result["error"]=f"Safely preserved {completed}/{cycles} real economic cycles after {timeout}s; original budget not completed"
        else:
            result["status"]="PASSED_EARLY_STOP" if early_stop else "PASSED"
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
    return 0 if result["status"] in ("PASSED", "PASSED_EARLY_STOP") else 1

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--cycles",type=int,default=20)
    p.add_argument("--timeout",type=int,default=900)
    p.add_argument("--seed",type=int,default=424242)
    args=p.parse_args()
    if not (1<=args.cycles<=1000):
        p.error("--cycles must be in 1..1000")
    sys.exit(run(args.cycles,args.timeout,args.seed))

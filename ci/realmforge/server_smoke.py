#!/usr/bin/env python3
"""Boot the real NeoForge development server, record evidence, and stop it.
This is NOT a strategic-cycle simulator and does not claim to benchmark multicore.
"""
import argparse
import hashlib
import json
import os
import platform
import re
import signal
import subprocess
import sys
import threading
import time
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "ci-results"
OUT.mkdir(parents=True, exist_ok=True)
BOOT_PATTERN = re.compile(r"Done \\([0-9.,]+s\\)! For help, type", re.IGNORECASE)

def utc_now():
    return datetime.now(timezone.utc).isoformat()

def write_json(name, obj):
    (OUT / name).write_text(json.dumps(obj, indent=2, sort_keys=True) + "\n", encoding="utf-8")

def stop_process_tree(proc):
    try:
        if os.name == "posix":
            os.killpg(proc.pid, signal.SIGTERM)
        else:
            proc.terminate()
    except ProcessLookupError:
        pass
    except OSError:
        pass
    try:
        proc.wait(timeout=15)
    except subprocess.TimeoutExpired:
        try:
            if os.name == "posix":
                os.killpg(proc.pid, signal.SIGKILL)
            else:
                proc.kill()
        except OSError:
            pass
        proc.wait(timeout=15)

def run(timeout, grace):
    started_at = utc_now()
    start = time.monotonic()
    ready = threading.Event()
    mod_mentioned = threading.Event()
    last_lines = []
    log_path = OUT / "server-console.log"
    command = ["bash", "./gradlew", "--no-daemon", "runServer"]
    result = {
        "kind": "headless_neoforge_boot_smoke",
        "started_utc": started_at,
        "source_sha": os.environ.get("GITHUB_SHA", "local-unverified"),
        "java_command": command,
        "expected_mod_id": "bannerclaim",
        "boot_detected": False,
        "clean_shutdown": False,
        "mod_id_mentioned_in_console": False,
        "did_not_run_strategic_cycles": True,
        "status": "not_started",
        "timeout_seconds": timeout,
        "shutdown_grace_seconds": grace,
        "runner": {"os": platform.platform(), "logical_cpus": os.cpu_count()},
    }
    try:
        proc = subprocess.Popen(command, cwd=ROOT, stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                text=True, errors="replace", bufsize=1,
                                start_new_session=(os.name == "posix"))
    except Exception as exc:
        result["status"] = "launch_failed"
        result["error"] = repr(exc)
        write_json("headless-smoke.json", result)
        return 1

    def read_output():
        try:
            with log_path.open("w", encoding="utf-8") as out:
                for line in proc.stdout:
                    out.write(line)
                    out.flush()
                    if len(last_lines) >= 70:
                        del last_lines[:1]
                    last_lines.append(line.rstrip())
                    if BOOT_PATTERN.search(line):
                        ready.set()
                    if "bannerclaim" in line.lower() or "realmforge" in line.lower():
                        mod_mentioned.set()
        except Exception as exc:
            last_lines.append("LOG_READER_ERROR: " + repr(exc))

    reader = threading.Thread(target=read_output, name="realmforge-ci-server-log-reader", daemon=True)
    reader.start()
    stop_sent = False
    was_terminated = False
    try:
        while time.monotonic() - start < timeout:
            if ready.is_set():
                # Give the server a moment to finish post-startup hooks.
                time.sleep(4)
                if proc.poll() is None and proc.stdin:
                    try:
                        proc.stdin.write("stop\n")
                        proc.stdin.flush()
                        stop_sent = True
                    except (OSError, ValueError):
                        pass
                break
            if proc.poll() is not None:
                break
            time.sleep(1)
        if proc.poll() is None and stop_sent:
            try:
                proc.wait(timeout=grace)
            except subprocess.TimeoutExpired:
                was_terminated = True
                stop_process_tree(proc)
        elif proc.poll() is None:
            was_terminated = True
            stop_process_tree(proc)
        reader.join(timeout=5)
    finally:
        if proc.poll() is None:
            was_terminated = True
            stop_process_tree(proc)

    result.update({
        "finished_utc": utc_now(),
        "elapsed_seconds": round(time.monotonic() - start, 3),
        "boot_detected": ready.is_set(),
        "mod_id_mentioned_in_console": mod_mentioned.is_set(),
        "stop_command_sent": stop_sent,
        "process_exit_code": proc.returncode,
        "force_terminated": was_terminated,
        "clean_shutdown": ready.is_set() and stop_sent and not was_terminated and proc.returncode == 0,
        "console_tail": last_lines[-20:],
    })
    if not ready.is_set():
        result["status"] = "failed_to_boot"
    elif not result["clean_shutdown"]:
        result["status"] = "booted_but_shutdown_unverified"
    else:
        result["status"] = "passed"
    write_json("headless-smoke.json", result)
    print(json.dumps({k: result[k] for k in ("status", "boot_detected", "clean_shutdown", "elapsed_seconds", "process_exit_code")}, indent=2))
    return 0 if result["status"] == "passed" else 1

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--timeout", type=int, default=600)
    p.add_argument("--shutdown-grace", type=int, default=70)
    args = p.parse_args()
    sys.exit(run(args.timeout, args.shutdown_grace))

#!/usr/bin/env python3
"""Real NeoForge server boot, mod-command check and controlled shutdown.
This is a smoke test, NOT a Realmforge strategic-cycle or multicore benchmark.
"""
import argparse
import json
import os
import platform
import re
import secrets
import signal
import socket
import struct
import subprocess
import sys
import threading
import time
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "ci-results"
OUT.mkdir(parents=True, exist_ok=True)
BOOT_PATTERN = re.compile(r"Done \([0-9.,]+s\)! For help, type", re.IGNORECASE)

def utc_now():
    return datetime.now(timezone.utc).isoformat()

def write_json(name, obj):
    (OUT / name).write_text(json.dumps(obj, indent=2, sort_keys=True) + "\n", encoding="utf-8")

def enable_ephemeral_local_rcon(password):
    """Configure the disposable CI world; never write password to any result/log."""
    path = ROOT / "run" / "server.properties"
    path.parent.mkdir(parents=True, exist_ok=True)
    old_lines = path.read_text(encoding="utf-8").splitlines() if path.exists() else []
    changes = {"enable-rcon": "true", "rcon.port": "25575", "rcon.password": password}
    clean = [line for line in old_lines
             if line.split("=", 1)[0].strip() not in changes]
    clean.extend(k + "=" + v for k, v in changes.items())
    path.write_text("\n".join(clean) + "\n", encoding="utf-8")

def recv_exact(sock, n):
    output = bytearray()
    while len(output) < n:
        chunk = sock.recv(n - len(output))
        if not chunk:
            raise ConnectionError("RCON connection closed")
        output.extend(chunk)
    return bytes(output)

def recv_packet(sock):
    size = struct.unpack("<i", recv_exact(sock, 4))[0]
    if size < 10 or size > 65536:
        raise ValueError("Invalid RCON packet length " + str(size))
    frame = recv_exact(sock, size)
    request_id, kind = struct.unpack("<ii", frame[:8])
    return request_id, kind, frame[8:-2].decode("utf-8", "replace")

def send_packet(sock, request_id, kind, value):
    body = struct.pack("<ii", request_id, kind) + value.encode("utf-8") + b"\x00\x00"
    sock.sendall(struct.pack("<i", len(body)) + body)

def rcon_command(password, command):
    """Minecraft RCON protocol (localhost only); no third-party dependencies."""
    with socket.create_connection(("127.0.0.1", 25575), timeout=8) as sock:
        sock.settimeout(8)
        send_packet(sock, 41, 3, password)
        authenticated = False
        for _ in range(4):
            request_id, kind, _ = recv_packet(sock)
            if request_id == -1:
                raise PermissionError("RCON authentication denied")
            if request_id == 41 and kind == 2:
                authenticated = True
                break
        if not authenticated:
            raise RuntimeError("No RCON authentication response")
        send_packet(sock, 42, 2, command)
        if command == "stop":
            # The remote server may close RCON before responding to stop.
            return "stop dispatched"
        for _ in range(3):
            request_id, _, reply = recv_packet(sock)
            if request_id == 42:
                return reply
        raise RuntimeError("No response for RCON command " + command)

def stop_process_tree(proc):
    try:
        if os.name == "posix":
            os.killpg(proc.pid, signal.SIGTERM)
        else:
            proc.terminate()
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
    start = time.monotonic()
    ready = threading.Event()
    mod_mentioned = threading.Event()
    last_lines = []
    log_path = OUT / "server-console.log"
    command = ["bash", "./gradlew", "--no-daemon", "runServer"]
    result = {
        "kind": "headless_neoforge_boot_smoke",
        "started_utc": utc_now(),
        "source_sha": os.environ.get("GITHUB_SHA", "local-unverified"),
        "java_command": command,
        "expected_mod_id": "bannerclaim",
        "boot_detected": False,
        "clean_shutdown": False,
        "mod_id_mentioned_in_console": False,
        "mod_command_responded": False,
        "did_not_run_strategic_cycles": True,
        "status": "not_started",
        "timeout_seconds": timeout,
        "shutdown_grace_seconds": grace,
        "runner": {"os": platform.platform(), "logical_cpus": os.cpu_count()},
    }
    # Generated only for this disposable CI process, not from user credentials.
    password = secrets.token_urlsafe(32)
    enable_ephemeral_local_rcon(password)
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

    reader = threading.Thread(target=read_output, name="realmforge-ci-log-reader", daemon=True)
    reader.start()
    stop_sent = False
    clean_stop_method = None
    force_terminated = False
    errors = []
    mod_reply = ""
    try:
        while time.monotonic() - start < timeout:
            if ready.is_set() or proc.poll() is not None:
                break
            time.sleep(1)
        if ready.is_set() and proc.poll() is None:
            time.sleep(4)
            try:
                mod_reply = rcon_command(password, "npckingdom status")
                result["mod_command_responded"] = "NPC simulation" in mod_reply
                result["mod_command_reply"] = mod_reply[:500]
            except Exception as exc:
                errors.append("mod_status_command: " + repr(exc))
            try:
                rcon_command(password, "stop")
                stop_sent = True
                clean_stop_method = "rcon"
            except Exception as exc:
                errors.append("rcon_stop: " + repr(exc))
                if proc.stdin:
                    try:
                        proc.stdin.write("stop\n")
                        proc.stdin.flush()
                        stop_sent = True
                        clean_stop_method = "stdin_fallback"
                    except (OSError, ValueError) as stdin_exc:
                        errors.append("stdin_stop: " + repr(stdin_exc))
        if proc.poll() is None and stop_sent:
            try:
                proc.wait(timeout=grace)
            except subprocess.TimeoutExpired:
                force_terminated = True
                stop_process_tree(proc)
        elif proc.poll() is None:
            force_terminated = True
            stop_process_tree(proc)
        reader.join(timeout=5)
    finally:
        if proc.poll() is None:
            force_terminated = True
            stop_process_tree(proc)

    result.update({
        "finished_utc": utc_now(),
        "elapsed_seconds": round(time.monotonic() - start, 3),
        "boot_detected": ready.is_set(),
        "mod_id_mentioned_in_console": mod_mentioned.is_set(),
        "stop_command_sent": stop_sent,
        "stop_method": clean_stop_method,
        "process_exit_code": proc.returncode,
        "force_terminated": force_terminated,
        "clean_shutdown": ready.is_set() and stop_sent and not force_terminated and proc.returncode == 0,
        "errors": errors,
        "console_tail": last_lines[-20:],
    })
    if not ready.is_set():
        result["status"] = "failed_to_boot"
    elif not result["clean_shutdown"]:
        result["status"] = "booted_but_shutdown_unverified"
    elif not result["mod_command_responded"]:
        result["status"] = "booted_but_realmforge_command_unverified"
    else:
        result["status"] = "passed"
    write_json("headless-smoke.json", result)
    print(json.dumps({key: result[key] for key in
                      ("status", "boot_detected", "mod_command_responded",
                       "clean_shutdown", "stop_method", "elapsed_seconds", "process_exit_code")}, indent=2))
    return 0 if result["status"] == "passed" else 1

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--timeout", type=int, default=600)
    p.add_argument("--shutdown-grace", type=int, default=75)
    args = p.parse_args()
    sys.exit(run(args.timeout, args.shutdown_grace))

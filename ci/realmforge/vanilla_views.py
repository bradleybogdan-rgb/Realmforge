#!/usr/bin/env python3
"""Attempt authentic first-person screenshots from vanilla Minecraft 1.21.1.
All four images must be real rendered Minecraft client screenshots from one
fresh, unmodded server world at the original player spawn location.
"""
from __future__ import annotations
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

from server_smoke import rcon_command

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
RESULTS = ROOT / "ci-results" / "vanilla-views"
SERVER = ROOT / ".vanilla-ci-server"
MC_VERSION = "1.21.1"
PLAYER = "RealmCamera"
SEED = "424242"
DIRECTIONS = [("north", -180), ("east", -90), ("south", 0), ("west", 90)]
RESULTS.mkdir(parents=True, exist_ok=True)
SERVER.mkdir(parents=True, exist_ok=True)
CREDENTIAL = os.environ["VANILLA_TEST_RCON_PASS"]
record = {"test": "authentic_minecraft_vanilla_four_directions",
          "minecraft": MC_VERSION, "seed": SEED, "player": PLAYER,
          "world_type": "normal", "mods": [], "screenshots": {},
          "started_at": datetime.now(timezone.utc).isoformat(),
          "status": "not_started"}

def note(text):
    print("[VANILLA-CI] " + text, flush=True)

def get_json(url):
    with urllib.request.urlopen(url, timeout=40) as response:
        return json.load(response)

def install_server():
    manifest = get_json("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
    matches = [v for v in manifest["versions"] if v["id"] == MC_VERSION]
    if not matches:
        raise RuntimeError("Vanilla version not found in Mojang manifest")
    version = get_json(matches[0]["url"])
    meta = version["downloads"]["server"]
    target = SERVER / "server.jar"
    urllib.request.urlretrieve(meta["url"], target)
    digest = hashlib.sha1(target.read_bytes()).hexdigest()
    if digest != meta["sha1"]:
        raise RuntimeError("Vanilla server sha1 mismatch")
    record["official_server_sha1"] = digest
    (SERVER / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (SERVER / "server.properties").write_text(
        "level-name=vanilla-world\n"
        "level-seed=" + SEED + "\n"
        "level-type=minecraft:normal\n"
        "gamemode=survival\n"
        "difficulty=peaceful\n"
        "online-mode=false\n"
        "enforce-secure-profile=false\n"
        "server-ip=127.0.0.1\n"
        "server-port=25565\n"
        "view-distance=6\n"
        "simulation-distance=4\n"
        "spawn-protection=0\n"
        "max-players=1\n"
        "enable-rcon=true\n"
        "rcon.port=25575\n"
        "rcon.password=" + CREDENTIAL + "\n",
        encoding="utf-8")
    return target

def wait_for(predicate, timeout, reason):
    start = time.monotonic()
    while time.monotonic() - start < timeout:
        if predicate():
            return
        time.sleep(2)
    raise TimeoutError(reason)

def reader(proc, destination, tail):
    with destination.open("w", encoding="utf-8") as log:
        for line in proc.stdout:
            log.write(line)
            log.flush()
            tail.append(line.rstrip())
            if len(tail) > 80:
                del tail[:1]

def start_process(cmd, cwd, name, env=None):
    note(name + ": " + " ".join(cmd))
    p = subprocess.Popen(cmd, cwd=cwd, env=env, stdout=subprocess.PIPE,
                         stderr=subprocess.STDOUT, text=True, errors="replace",
                         bufsize=1, start_new_session=True)
    tail = []
    thread = threading.Thread(target=reader, args=(p, RESULTS / (name + ".log"), tail), daemon=True)
    thread.start()
    return p, tail

def run_cmd(args, check=True):
    return subprocess.run(args, check=check, capture_output=True, text=True, timeout=25)

def screenshot_files():
    return {p.resolve() for p in (Path.home()/".minecraft"/"screenshots").glob("*.png")}

def capture(label):
    before = screenshot_files()
    run_cmd(["xdotool", "key", "--clearmodifiers", "F2"])
    def has_new_file():
        return len(screenshot_files() - before) > 0
    wait_for(has_new_file, 25, "Minecraft F2 did not create screenshot for " + label)
    file = sorted(screenshot_files() - before)[-1]
    target = RESULTS / (label + ".png")
    shutil.copyfile(file, target)
    size = target.stat().st_size
    if size < 20000:
        raise ValueError("Unexpectedly small screenshot " + str(size))
    digest = hashlib.sha256(target.read_bytes()).hexdigest()
    record["screenshots"][label].update({"file": str(target.relative_to(ROOT)),
                                     "sha256": digest, "bytes": size})
    note(label + ": captured real vanilla F2 screenshot (" + str(size) + " bytes)")

def main():
    server_proc = None
    client_proc = None
    server_tail = []
    client_tail = []
    try:
        jar = install_server()
        server_proc, server_tail = start_process(["java", "-Xmx2G", "-jar", str(jar), "nogui"], SERVER, "vanilla-server")
        wait_for(lambda: any("Done (" in line for line in server_tail) or server_proc.poll() is not None,
                 160, "Official vanilla server did not reach ready state")
        if server_proc.poll() is not None:
            raise RuntimeError("Server exited: " + "\n".join(server_tail[-15:]))
        note("Official vanilla server ready")
        env = dict(os.environ)
        env["LIBGL_ALWAYS_SOFTWARE"] = "1"
        env["MESA_GL_VERSION_OVERRIDE"] = "4.5"
        env["MESA_GLSL_VERSION_OVERRIDE"] = "450"
        launcher = ["portablemc", "start", MC_VERSION, "-u", PLAYER, "-s", "127.0.0.1", "--jvm", shutil.which("java")]
        client_proc, client_tail = start_process(launcher, ROOT, "vanilla-client", env)
        def connected():
            try:
                return PLAYER in rcon_command(CREDENTIAL, "list")
            except Exception:
                return False
        wait_for(lambda: connected() or client_proc.poll() is not None,
                 300, "Vanilla client never joined server")
        if client_proc.poll() is not None and not connected():
            raise RuntimeError("Client exited before world join: " + "\n".join(client_tail[-25:]))
        note("Vanilla client joined freshly generated world")
        time.sleep(12)
        record["initial_player_position"] = rcon_command(CREDENTIAL, "data get entity " + PLAYER + " Pos")
        record["version_confirmed"] = "vanilla client 1.21.1 + official vanilla server 1.21.1"
        rcon_command(CREDENTIAL, "time set noon")
        rcon_command(CREDENTIAL, "gamerule doDaylightCycle false")
        rcon_command(CREDENTIAL, "weather clear")
        game_windows = run_cmd(["xdotool", "search", "--name", "Minecraft"], check=False).stdout.strip().splitlines()
        if not game_windows:
            raise RuntimeError("No Minecraft client window found in Xvfb")
        window_id = game_windows[-1]
        run_cmd(["xdotool", "windowfocus", "--sync", window_id])
        time.sleep(3)
        run_cmd(["xdotool", "mousemove", "--window", window_id, "640", "360"])
        run_cmd(["xdotool", "click", "--window", window_id, "1"])
        time.sleep(2)
        # F1 hides chat/hotbar for an unobstructed first-person image.
        run_cmd(["xdotool", "key", "--clearmodifiers", "F1"])
        time.sleep(2)
        for label, yaw in DIRECTIONS:
            command = "execute as " + PLAYER + " at @s run tp @s ~ ~ ~ " + str(yaw) + " 0"
            response = rcon_command(CREDENTIAL, command)
            note(label + " facing yaw " + str(yaw) + "; tp response " + response[:120])
            time.sleep(7)
            record["screenshots"][label] = {
                "server_pos": rcon_command(CREDENTIAL, "data get entity " + PLAYER + " Pos"),
                "server_rotation": rcon_command(CREDENTIAL, "data get entity " + PLAYER + " Rotation"),
            }
            capture(label)
        record["finished_at"] = datetime.now(timezone.utc).isoformat()
        record["status"] = "passed"
    except Exception as exc:
        record["status"] = "failed"
        record["error"] = repr(exc)
        record["server_log_tail"] = server_tail[-18:]
        record["client_log_tail"] = client_tail[-25:]
        note("FAILED " + repr(exc))
    finally:
        (RESULTS / "manifest.json").write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")
        if client_proc and client_proc.poll() is None:
            client_proc.terminate()
            try:
                client_proc.wait(timeout=12)
            except subprocess.TimeoutExpired:
                client_proc.kill()
        if server_proc and server_proc.poll() is None:
            try:
                rcon_command(CREDENTIAL, "stop")
                server_proc.wait(timeout=20)
            except Exception:
                server_proc.terminate()
        return 0 if record["status"] == "passed" else 1

if __name__ == "__main__":
    sys.exit(main())

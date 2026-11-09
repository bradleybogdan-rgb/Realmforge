#!/usr/bin/env python3
"""Package real HYW GameTest snapshots as an interactive standalone 2D overhead replay.

Reads *observed* soldier and artillery coordinates / wall block states only.
The viewer must not invent trajectories or battlefield features absent from the trace.
"""
import argparse
import json
from pathlib import Path


SCHEMA = "realmforge.siege.physical.replay.v1"
MARKER = "__PHYSICAL_TRACE_JSON__"


def validate(trace):
    if not isinstance(trace, dict) or trace.get("schema") != SCHEMA:
        raise ValueError("expected a real Realmforge physical replay trace")
    if not isinstance(trace.get("frames"), list) or not trace["frames"]:
        raise ValueError("missing physical observation frames")
    if not isinstance(trace.get("events"), list):
        raise ValueError("missing physical observation events")
    if not (1 <= trace.get("width", 0) <= 512 and 1 <= trace.get("depth", 0) <= 512):
        raise ValueError("invalid battlefield dimensions")
    if any(not isinstance(f, dict) or not isinstance(f.get("entities"), list)
           or (len(f.get("wall", [])) != trace["width"] and len(f.get("terrain", [])) != trace["width"] * trace["depth"] and not (trace.get("terrain_scan") and isinstance(f.get("terrain_updates"), list))) for f in trace["frames"]):
        raise ValueError("invalid entity/wall observation snapshots")
    return trace


def render(trace, template):
    validate(trace)
    if template.count(MARKER) != 1:
        raise ValueError("HTML viewer template marker missing/duplicated")
    data = json.dumps(trace, separators=(",", ":"), ensure_ascii=True).replace("<", "\\u003c")
    return template.replace(MARKER, data)


def discover():
    found = []
    for root in (Path("run"), Path("run-gametest"), Path("build"), Path("runs")):
        if root.exists():
            found.extend(root.rglob("realmforge-siege-replays/*.json"))
    return sorted(found, key=lambda p: p.stat().st_mtime, reverse=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("trace", type=Path, nargs="?", help="recorded HYW JSON; omit to discover latest GameTest output")
    parser.add_argument("--out", type=Path, default=Path("build/reports/siege-physical/physical_siege_replay.html"))
    parser.add_argument("--template", type=Path, default=Path(__file__).with_name("viewer_template.html"))
    args = parser.parse_args()
    candidates = [args.trace] if args.trace else discover()
    if not candidates:
        raise SystemExit("No physical traces found; run the HYW GameTest server first.")
    template = args.template.read_text(encoding="utf-8")
    args.out.parent.mkdir(parents=True, exist_ok=True)
    rendered = 0
    for path in candidates:
        try:
            trace = json.loads(path.read_text(encoding="utf-8"))
            html = render(trace, template)
        except (ValueError, KeyError, json.JSONDecodeError) as exc:
            print(f"Skipping invalid physical trace {path}: {exc}")
            continue
        target = args.out if rendered == 0 else args.out.with_name(args.out.stem + "_" + path.stem + ".html")
        target.write_text(html, encoding="utf-8")
        target.with_suffix(".json").write_text(json.dumps(trace, indent=2) + "\n", encoding="utf-8")
        print(f"Physical HYW replay: {target} ({len(trace['frames'])} actual samples, outcome={trace.get('outcome')}, source={path})")
        rendered += 1
    if rendered == 0:
        raise SystemExit("No valid physical HYW traces found; no replay was generated.")


if __name__ == "__main__":
    main()

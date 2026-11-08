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
    if trace.get("width") != 15 or trace.get("depth") != 24:
        raise ValueError("this viewer currently expects the fixed 15x24 HYW GameTest fixture")
    if any(not isinstance(f, dict) or not isinstance(f.get("entities"), list)
           or len(f.get("wall", [])) != 15 for f in trace["frames"]):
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
            found.extend(root.rglob("realmforge-siege-replays/hyw-cannon-breach-*.json"))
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
    path = candidates[0]
    trace = json.loads(path.read_text(encoding="utf-8"))
    html = render(trace, args.template.read_text(encoding="utf-8"))
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(html, encoding="utf-8")
    trace_out = args.out.with_suffix(".json")
    trace_out.write_text(json.dumps(trace, indent=2) + "\n", encoding="utf-8")
    print(f"Physical HYW replay: {args.out} ({len(trace['frames'])} actual samples, outcome={trace.get('outcome')}, source={path})")
    print(f"Machine-readable physical trace: {trace_out}")


if __name__ == "__main__":
    main()

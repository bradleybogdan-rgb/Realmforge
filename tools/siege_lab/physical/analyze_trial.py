#!/usr/bin/env python3
"""Analyze observations from an actual NeoForge /siegeprobe trial.

This does not turn block changes into evidence of HYW artillery causation.
"""
import argparse
import json
from pathlib import Path


def evaluate(report, *, min_arrived=.6, min_passage=0, max_stalled=1.0,
             require_opening=False, require_native_hyw_explosion=False):
    if report.get("schema") != "realmforge.siege.physical.observation.v1":
        raise ValueError("not a supported NeoForge physical-probe report")
    spawned = report.get("trial_soldiers_spawned", 0)
    regiment = report.get("trial_regiment", "")
    if not regiment or not isinstance(spawned, int) or spawned < 1:
        raise ValueError("no valid commanded physical-trial regiment in this report")
    for name, threshold in [("min_arrived", min_arrived), ("min_passage", min_passage),
                            ("max_stalled", max_stalled)]:
        if not isinstance(threshold, (int, float)) or not 0 <= threshold <= 1:
            raise ValueError(name + " must be between 0 and 1")
    reached = report.get("unique_soldiers_reached_goal", 0)
    crossed = report.get("unique_soldiers_crossed_midpoint_passage", 0)
    stalled = report.get("unique_soldiers_stalled", 0)
    if any(not isinstance(value, int) or value < 0 or value > spawned
           for value in (reached, crossed, stalled)):
        raise ValueError("physical-trial counters inconsistent with spawned units")
    changes = report.get("block_changes", [])
    if not isinstance(changes, list):
        raise ValueError("block_changes must be a list")
    openings = [
        b for b in changes if isinstance(b, dict)
        and "minecraft:air" in str(b.get("after", ""))
        and "minecraft:air" not in str(b.get("before", ""))
    ]
    native_explosions = report.get("native_hyw_source_explosions", 0)
    corroborated = report.get("native_hyw_explosion_correlated_block_changes", 0)
    if any(not isinstance(n, int) or n < 0 for n in (native_explosions, corroborated)):
        raise ValueError("invalid native HYW explosion evidence counters")
    if corroborated > len(changes):
        raise ValueError("cannot correlate more native-explosion edits than total block changes")
    failures = []
    if reached / spawned < min_arrived:
        failures.append("too_few_soldiers_reached_goal")
    if crossed / spawned < min_passage:
        failures.append("too_few_soldiers_crossed_test_passage")
    if stalled / spawned > max_stalled:
        failures.append("excessive_no_progress")
    if require_opening and not openings:
        failures.append("no_opened_block_observed")
    if require_native_hyw_explosion:
        if native_explosions < 1:
            failures.append("no_native_hyw_sourced_explosion_observed")
        if corroborated < 1:
            failures.append("no_post_explosion_native_hyw_block_change")
        if not openings:
            failures.append("no_breached_air_block_observed")
    return {
        "schema": "realmforge.siege.physical.verdict.v1",
        "status": "pass" if not failures else "fail",
        "failures": failures, "regiment": regiment,
        "spawned": spawned, "arrived": reached, "crossed": crossed, "stalled": stalled,
        "arrival_ratio": round(reached / spawned, 4),
        "passage_crossing_ratio": round(crossed / spawned, 4),
        "stalled_ratio": round(stalled / spawned, 4),
        "observed_opened_blocks": len(openings),
        "native_hyw_source_explosions": native_explosions,
        "native_hyw_explosion_correlated_block_changes": corroborated,
        "attribution": "Native HYW entity sourced explosion + diff is corroborated only, not exclusive proof of which siege weapon fired.",
        "physical_truth": "Real server Mob positions, not mock cohort positions.",
    }


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("report", type=Path)
    p.add_argument("--min-arrived", type=float, default=.6)
    p.add_argument("--min-passage", type=float, default=0)
    p.add_argument("--max-stalled", type=float, default=1.0)
    p.add_argument("--require-opening", action="store_true")
    p.add_argument("--require-native-hyw-explosion", action="store_true",
                   help="fail unless native HYW explosion, correlated changed block and air opening are all observed")
    p.add_argument("--out", type=Path)
    args = p.parse_args()
    verdict = evaluate(json.loads(args.report.read_text()), min_arrived=args.min_arrived,
                       min_passage=args.min_passage, max_stalled=args.max_stalled,
                       require_opening=args.require_opening,
                       require_native_hyw_explosion=args.require_native_hyw_explosion)
    if args.out:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(json.dumps(verdict, indent=2) + "\n")
    print(json.dumps(verdict, indent=2))
    raise SystemExit(0 if verdict["status"] == "pass" else 1)


if __name__ == "__main__":
    main()

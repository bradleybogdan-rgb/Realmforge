#!/usr/bin/env python3
"""Paired-seed siege scenario matrix: force composition, deployment, and terrain sweeps.

Uses the same abstract Siege Lab, not production Realmforge/HYW combat or physics.
"""
import argparse
import csv
import json
import re
import statistics
from collections import Counter
from copy import deepcopy
from pathlib import Path
from siege_lab import Scenario, simulate, write_reports

NAME = re.compile(r"^[A-Za-z0-9_-]{1,60}$")
CHANGES = {"name", "remove_groups", "move_groups", "roster_overrides",
           "terrain_add", "budget_overrides", "attack_edge"}


def apply_variant(original, variant):
    if not isinstance(variant, dict) or not NAME.fullmatch(str(variant.get("name", ""))):
        raise ValueError("variant must have a filesystem-safe unique name")
    unexpected = set(variant) - CHANGES
    if unexpected:
        raise ValueError("unknown variant fields: " + ", ".join(sorted(unexpected)))
    scene = deepcopy(original)
    scene["name"] = str(original.get("name", "siege")) + "__" + variant["name"]
    groups = scene.get("groups", [])
    original_ids = [g["id"] for g in groups]
    if len(set(original_ids)) != len(original_ids):
        raise ValueError("base scenario has duplicated group ids")
    removed = variant.get("remove_groups", [])
    if not isinstance(removed, list) or not set(removed).issubset(original_ids):
        raise ValueError("remove_groups contains unknown ids")
    scene["groups"] = groups = [g for g in groups if g["id"] not in removed]
    ids = {g["id"] for g in groups}
    moves = variant.get("move_groups", {})
    rosters = variant.get("roster_overrides", {})
    if not isinstance(moves, dict) or not isinstance(rosters, dict):
        raise ValueError("move_groups and roster_overrides must be objects")
    if not set(moves).issubset(ids) or not set(rosters).issubset(ids):
        raise ValueError("move/roster override references removed or unknown group")
    for group in groups:
        if group["id"] in moves:
            group["at"] = moves[group["id"]]
        if group["id"] in rosters:
            group["roster"] = rosters[group["id"]]
            group.pop("count", None)
    additions = variant.get("terrain_add", [])
    if not isinstance(additions, list):
        raise ValueError("terrain_add must be a list")
    scene.setdefault("terrain", []).extend(additions)
    budgets = variant.get("budget_overrides", {})
    if not isinstance(budgets, dict) or not set(budgets).issubset({"engineering_budget", "siege_weapon_budget"}):
        raise ValueError("invalid budget_overrides")
    scene.update(budgets)
    if "attack_edge" in variant:
        scene["attack_edge"] = variant["attack_edge"]
    # Eager validation catches out-of-bounds moves, missing unit profiles,
    # malformed terrain, empty attacking armies and invalid rosters.
    return Scenario(scene)


def compare(config, *, root, runs=None, start_seed=None, trace=False):
    if not isinstance(config, dict) or not isinstance(config.get("variants"), list) or not config["variants"]:
        raise ValueError("matrix needs at least one variant")
    base_path = (root / config["base_scenario"]).resolve()
    if not base_path.is_relative_to(root.resolve()):
        raise ValueError("base scenario must be inside matrix directory")
    base = json.loads(base_path.read_text())
    seeds = runs if runs is not None else int(config.get("runs_per_variant", 6))
    first = start_seed if start_seed is not None else int(config.get("first_seed", 42))
    if not 1 <= seeds <= 1000:
        raise ValueError("runs_per_variant must be 1..1000")
    names = [v.get("name") for v in config["variants"] if isinstance(v, dict)]
    if len(names) != len(config["variants"]) or len(set(names)) != len(names):
        raise ValueError("duplicate or malformed matrix variant names")
    summary = {"schema": "realmforge.siege_lab.matrix.v1", "first_seed": first,
               "runs_per_variant": seeds,
               "limitations": "Abstract, scenario-authored proxy mechanics; not true HYW combat or real Minecraft navigation.",
               "variants": []}
    for variant in config["variants"]:
        scene = apply_variant(base, variant)
        records = [simulate(scene, first + i, trace=trace and i == 0) for i in range(seeds)]
        outcome_counts = Counter(r["outcome"] for r in records)
        item = {
            "name": variant["name"], "scenario": scene.name,
            "win_rate": round(outcome_counts["attacker_victory"] / seeds, 4),
            "outcomes": dict(sorted(outcome_counts.items())),
            "mean_ticks": round(statistics.mean(r["ticks"] for r in records), 2),
            "mean_captured_chunks": round(statistics.mean(r["captured_chunks"] for r in records), 2),
            "mean_path_expansions": round(statistics.mean(r["nodes_expanded"] for r in records), 2),
            "mean_attacker_survivors": round(statistics.mean(r["attacker_survivors"] for r in records), 2),
            "seeds": [{"seed": r["seed"], "outcome": r["outcome"], "ticks": r["ticks"],
                       "captured_chunks": r["captured_chunks"]} for r in records],
        }
        summary["variants"].append(item)
    if summary["variants"]:
        benchmark = summary["variants"][0]
        for item in summary["variants"]:
            item["delta_win_rate_vs_first"] = round(item["win_rate"] - benchmark["win_rate"], 4)
            item["delta_mean_breaches_vs_first"] = round(item["mean_captured_chunks"] - benchmark["mean_captured_chunks"], 2)
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--matrix", type=Path, required=True)
    parser.add_argument("--runs", type=int)
    parser.add_argument("--seed", type=int)
    parser.add_argument("--out", type=Path, default=Path("build/siege-lab/matrix"))
    args = parser.parse_args()
    cfg = json.loads(args.matrix.read_text())
    result = compare(cfg, root=args.matrix.parent.resolve(), runs=args.runs, start_seed=args.seed)
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "comparison.json").write_text(json.dumps(result, indent=2) + "\n")
    fields = ["name", "win_rate", "mean_ticks", "mean_captured_chunks",
              "mean_path_expansions", "mean_attacker_survivors",
              "delta_win_rate_vs_first", "delta_mean_breaches_vs_first"]
    with (args.out / "comparison.csv").open("w", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fields)
        writer.writeheader()
        for item in result["variants"]:
            writer.writerow({k: item[k] for k in fields})
    print(json.dumps({k: v for k, v in result.items() if k != "limitations"}, indent=2))


if __name__ == "__main__":
    main()

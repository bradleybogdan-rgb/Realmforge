#!/usr/bin/env python3
"""Verify and compare the five exact Realmforge 360-cycle real-Minecraft runs.

Inputs are GitHub Actions artifact ZIP files or extracted artifact directories.
Never infer completion from the presence of a testing branch or a partial trace.
This tool reads the original NeoForge runner and outcome-probe reports, without
simulating or changing kingdom policy.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import zipfile
from pathlib import Path

EXPECTED = {
    "c02-583579": ("e33c5e4a330ccc6fc68f1bdfcab3be3ec74f60c5", 583579),
    "c02-713317": ("e33c5e4a330ccc6fc68f1bdfcab3be3ec74f60c5", 713317),
    "c02-713317-repeat": ("e33c5e4a330ccc6fc68f1bdfcab3be3ec74f60c5", 713317),
    "k3-583579": ("b6ce325aba8cb4039ba0e3684b1fbc66627ae832", 583579),
    "k3-713317": ("b6ce325aba8cb4039ba0e3684b1fbc66627ae832", 713317),
}
CYCLES = 360
METRICS = (
    "war_declarations", "conquests", "hold_construction_completions",
    "infrastructure_investments", "mobilizations", "demobilizations",
    "suspected_same_target_war_churn", "paid_foreign_reconnaissance_emeralds",
    "recent_occupation_protection_reviews", "occupation_garrison_target_soldier_delta",
)
PAIRS = (
    ("c02-583579", "k3-583579"),
    ("c02-713317", "k3-713317"),
    ("c02-713317", "c02-713317-repeat"),
)


class Evidence:
    """Read an unambiguous artifact member from an extracted folder or ZIP."""
    def __init__(self, path: Path):
        self.path = path
        if not path.exists():
            raise ValueError(f"artifact not found: {path}")
        if not (path.is_dir() or zipfile.is_zipfile(path)):
            raise ValueError(f"expected an artifact ZIP or directory: {path}")

    def read_json(self, name: str) -> dict:
        if self.path.is_dir():
            hits = [p for p in self.path.rglob(name) if p.is_file()]
            # A trace may include many snapshots, but these three reports
            # should occur exactly once per full artifact.
            if len(hits) != 1:
                raise ValueError(f"expected one {name}; found {len(hits)}")
            data = hits[0].read_text(encoding="utf-8")
        else:
            with zipfile.ZipFile(self.path) as archive:
                hits = [s for s in archive.namelist() if not s.endswith("/")
                        and Path(s).name == name]
                if len(hits) != 1:
                    raise ValueError(f"expected one {name}; found {len(hits)}")
                data = archive.read(hits[0]).decode("utf-8")
        result = json.loads(data)
        if not isinstance(result, dict):
            raise ValueError(f"expected a JSON object in {name}")
        return result


def verify_run(label: str, artifact: Path) -> dict:
    sha, seed = EXPECTED[label]
    result = {"label": label, "artifact": str(artifact), "expected_source_sha": sha,
              "seed": seed, "requested_cycles": CYCLES, "status": "UNVERIFIED",
              "issues": []}
    try:
        e = Evidence(artifact)
        manifest = e.read_json("test-result.json")
        scorecard = e.read_json("OUTCOME_SCORECARD.json")
        start = e.read_json("INITIAL_STATE_FINGERPRINT.json")
    except (ValueError, OSError, json.JSONDecodeError, UnicodeDecodeError, zipfile.BadZipFile) as ex:
        result["issues"].append(str(ex))
        return result

    def check(condition: bool, message: str) -> None:
        if not condition:
            result["issues"].append(message)

    result["runner_status"] = manifest.get("status")
    reported_cycles = manifest.get("completed_cycles")
    if reported_cycles is None:
        reported_cycles = (manifest.get("mod_performance_report") or {}).get("completedCycles")
    result["completed_cycles"] = reported_cycles
    result["source_sha"] = manifest.get("git_sha")
    result["harness_sha"] = manifest.get("harness_sha")
    result["fingerprint"] = start.get("sha256")
    check(manifest.get("status") == "PASSED", "runner did not report PASSED (full run)")
    check(manifest.get("git_sha") == sha, "gameplay source SHA mismatched")
    check(manifest.get("seed") == seed, "world seed mismatched")
    check(manifest.get("requested_cycles") == CYCLES, "requested cycles mismatched")
    check(reported_cycles == CYCLES, "runner did not finish 360 cycles")
    for key in ("server_ready", "quickstart_verified", "simulation_report_verified", "clean_shutdown"):
        check(manifest.get(key) is True, f"runner did not verify {key}")
    check(manifest.get("final_kingdoms") == 8, "missing a final kingdom")
    check(isinstance(manifest.get("trace_snapshots"), int)
          and manifest.get("trace_snapshots") >= CYCLES + 2,
          "missing per-cycle kingdom state snapshots")
    performance = manifest.get("mod_performance_report") or {}
    check(performance.get("status") == "COMPLETED", "game-native report not completed")
    check(performance.get("requestedCycles") == CYCLES, "game-native requested cycles mismatched")
    check(performance.get("completedCycles") == CYCLES, "game-native completed cycles mismatched")
    check(isinstance(performance.get("movementSteps"), int)
          and CYCLES * 180 <= performance.get("movementSteps", -1) < (CYCLES + 1) * 180,
          "game-native movement count inconsistent with economic cycles")
    check(scorecard.get("kind") == "realmforge-real-minecraft-outcome-probe-v1",
          "missing production-outcome probe identity")
    runtime = scorecard.get("runtime") or {}
    check(runtime.get("completedCycles") == CYCLES, "outcome probe not for complete 360 cycles")
    check(start.get("seed") == seed, "starting fingerprint seed mismatched")
    check(start.get("source_commit") == sha, "starting fingerprint source mismatched")
    check(re.fullmatch(r"[0-9a-f]{64}", str(start.get("sha256", ""))) is not None,
          "starting fingerprint missing or malformed")
    check(start.get("kind") == "realmforge_initial_8_kingdom_state_v1",
          "starting fingerprint schema mismatched")
    if isinstance(start.get("kingdoms"), list):
        payload = json.dumps({"kind": "realmforge_initial_8_kingdom_state_v1",
                              "seed": seed, "kingdoms": start["kingdoms"]},
                             sort_keys=True, separators=(",", ":"), ensure_ascii=True)
        check(hashlib.sha256(payload.encode("utf-8")).hexdigest() == start.get("sha256"),
              "starting fingerprint hash does not match captured kingdom state")
    check(isinstance(start.get("kingdoms"), list) and len(start.get("kingdoms")) == 8,
          "starting fingerprint did not include eight kingdoms")

    metrics = scorecard.get("metrics")
    if not isinstance(metrics, dict):
        check(False, "outcome metrics missing")
        metrics = {}
    for key in METRICS:
        check(type(metrics.get(key)) is int and metrics[key] >= 0,
              f"outcome metric unavailable: {key}")
    result["metrics"] = {key: metrics.get(key) for key in METRICS}
    kingdoms = scorecard.get("kingdoms") or {}
    check(isinstance(kingdoms, dict) and len(kingdoms) == 8,
          "outcome probe did not identify eight kingdoms")
    if isinstance(kingdoms, dict):
        treasuries = [v.get("treasury_end") for v in kingdoms.values()
                      if isinstance(v, dict)]
        check(len(treasuries) == 8 and all(type(v) in (int, float) for v in treasuries),
              "all eight ending treasuries must be measurable")
        if len(treasuries) == 8 and all(type(v) in (int, float) for v in treasuries):
            result["total_treasury_end"] = sum(treasuries)
            result["empty_treasuries_end"] = sum(v <= 0 for v in treasuries)
    result["status"] = "VERIFIED_COMPLETE" if not result["issues"] else "UNVERIFIED"
    return result


def comparison_report(inputs: dict[str, Path]) -> dict:
    runs = {label: verify_run(label, inputs[label]) if label in inputs else {
        "label": label, "status": "MISSING", "issues": ["no artifact provided"]}
        for label in EXPECTED}
    pairs = []
    for left, right in PAIRS:
        a, b = runs[left], runs[right]
        issues = []
        if a["status"] != "VERIFIED_COMPLETE" or b["status"] != "VERIFIED_COMPLETE":
            issues.append("one or both real NeoForge runs are unverified")
        if not issues and a["fingerprint"] != b["fingerprint"]:
            issues.append("initial world fingerprints differ: comparison is not controlled")
        metrics = {}
        if not issues:
            metrics = {name: b["metrics"][name] - a["metrics"][name] for name in METRICS}
            if "total_treasury_end" in a and "total_treasury_end" in b:
                metrics["total_treasury_end"] = b["total_treasury_end"] - a["total_treasury_end"]
        pairs.append({"left": left, "right": right, "comparable": not issues,
                      "issues": issues, "delta_right_minus_left": metrics})
    return {"kind": "realmforge-five-360-cycle-comparison-v1", "required_runs": 5,
            "verified_runs": sum(v["status"] == "VERIFIED_COMPLETE" for v in runs.values()),
            "all_five_verified": all(v["status"] == "VERIFIED_COMPLETE" for v in runs.values()),
            "all_three_pairs_comparable": all(p["comparable"] for p in pairs),
            "runs": runs, "pairs": pairs,
            "interpretation": "Per-run observed differences are descriptive, not proof of a causal AI improvement; the repeat run checks nondeterministic variance. No gameplay change is approved solely by this report."}


def markdown(report: dict) -> str:
    lines = ["# Realmforge five-run real-Minecraft comparison", "",
             f"**Complete:** {'yes' if report['all_five_verified'] else 'NO'}"
             f" ({report['verified_runs']}/5 fully verified)", "",
             "| Run | Seed | Cycles | Result | Wars | Conquests | Constructions | Infrastructure | Treasury end |",
             "|---|---:|---:|---|---:|---:|---:|---:|---:|"]
    for key, v in report["runs"].items():
        m = v.get("metrics", {})
        def fmt(k):
            return str(m[k]) if type(m.get(k)) is int else "—"
        lines.append(f"| {key} | {v.get('seed', EXPECTED[key][1])} | "
                     f"{v.get('completed_cycles', '—')} | {v['status']} | "
                     f"{fmt('war_declarations')} | {fmt('conquests')} | "
                     f"{fmt('hold_construction_completions')} | "
                     f"{fmt('infrastructure_investments')} | "
                     f"{v.get('total_treasury_end','—')} |")
        if v.get("issues"):
            lines.append(f"\n**{key} evidence problems:** {'; '.join(v['issues'])}\n")
    lines.extend(["", "## Controlled comparisons", ""])
    for p in report["pairs"]:
        lines.append(f"- **{p['left']} → {p['right']}:** "
                     + ("comparable; right-minus-left: "
                        + ", ".join(f"{k}={v:+}" for k, v in p["delta_right_minus_left"].items())
                        if p["comparable"] else "NOT COMPARABLE — " + "; ".join(p["issues"])))
    lines.extend(["", report["interpretation"], ""])
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run", action="append", default=[], metavar="LABEL=ARTIFACT",
                        help="exact label and ZIP/directory; may be repeated up to five times")
    parser.add_argument("--out", type=Path, default=Path("comparison-results"))
    args = parser.parse_args()
    paths = {}
    for item in args.run:
        label, sep, value = item.partition("=")
        if not sep or label not in EXPECTED or not value or label in paths:
            parser.error(f"invalid or duplicate run assignment: {item}")
        paths[label] = Path(value)
    report = comparison_report(paths)
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "comparison.json").write_text(json.dumps(report, indent=2, sort_keys=True) + "\n",
                                                encoding="utf-8")
    (args.out / "comparison.md").write_text(markdown(report), encoding="utf-8")
    print(markdown(report))
    return 0 if report["all_five_verified"] and report["all_three_pairs_comparable"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

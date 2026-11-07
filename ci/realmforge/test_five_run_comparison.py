"""Unit tests for five run evidence gates; synthetic fixtures are not game results."""
import json
import hashlib
import tempfile
import unittest
import zipfile
from pathlib import Path

from five_run_comparison import EXPECTED, comparison_report, verify_run


def fixture(folder, label, fingerprint=None, cycles=360, source=None, status="PASSED", treasury=10):
    folder.mkdir(parents=True, exist_ok=True)
    sha, seed = EXPECTED[label]
    (folder / "test-result.json").write_text(json.dumps({
        "status": status, "git_sha": source or sha, "seed": seed,
        "requested_cycles": 360, "completed_cycles": cycles,
        "server_ready": True, "quickstart_verified": True,
        "simulation_report_verified": True, "clean_shutdown": True,
        "final_kingdoms": 8, "trace_snapshots": cycles+3,
        "mod_performance_report": {"status": "COMPLETED", "requestedCycles": 360,
                                   "completedCycles": cycles,"movementSteps": cycles*180}
    }))
    (folder / "OUTCOME_SCORECARD.json").write_text(json.dumps({
        "kind": "realmforge-real-minecraft-outcome-probe-v1",
        "runtime": {"completedCycles": cycles},
        "metrics": {"war_declarations": 3, "conquests": 1,
                    "hold_construction_completions": 3,"infrastructure_investments": 7,
                    "mobilizations": 1,"demobilizations": 0,
                    "suspected_same_target_war_churn": 0,
                    "paid_foreign_reconnaissance_emeralds": 10,
                    "recent_occupation_protection_reviews": 0,
                    "occupation_garrison_target_soldier_delta": 0},
        "kingdoms": {str(i):{"treasury_end":treasury} for i in range(8)}
    }))
    start_kingdoms = [str(i) for i in range(8)]
    payload = json.dumps({"kind":"realmforge_initial_8_kingdom_state_v1",
                          "seed":seed, "kingdoms":start_kingdoms},
                         sort_keys=True, separators=(",", ":"), ensure_ascii=True)
    digest = hashlib.sha256(payload.encode("utf-8")).hexdigest()
    (folder / "INITIAL_STATE_FINGERPRINT.json").write_text(json.dumps({
        "seed": seed, "source_commit": sha,
        "sha256": fingerprint or digest, "kind": "realmforge_initial_8_kingdom_state_v1",
        "kingdoms": start_kingdoms
    }))
    return folder

class EvidenceTests(unittest.TestCase):
    def test_missing_evidence_is_not_complete(self):
        with tempfile.TemporaryDirectory() as tmp:
            report = comparison_report({})
            self.assertEqual(report["verified_runs"], 0)
            self.assertFalse(report["all_five_verified"])
            self.assertFalse(report["all_three_pairs_comparable"])

    def test_true_five_run_manifest_passes_all_gates(self):
        with tempfile.TemporaryDirectory() as tmp:
            inputs = {key: fixture(Path(tmp) / key, key) for key in EXPECTED}
            report = comparison_report(inputs)
            self.assertTrue(report["all_five_verified"])
            self.assertTrue(report["all_three_pairs_comparable"])
            self.assertEqual(report["pairs"][0]["delta_right_minus_left"]["conquests"], 0)

    def test_mismatched_start_invalidates_pair_not_run(self):
        with tempfile.TemporaryDirectory() as tmp:
            inputs = {key: fixture(Path(tmp) / key, key) for key in EXPECTED}
            path = inputs["k3-713317"] / "INITIAL_STATE_FINGERPRINT.json"
            start = json.loads(path.read_text())
            start["kingdoms"][0] = "different kingdom identity"
            payload = json.dumps({"kind":start["kind"], "seed":start["seed"],
                                  "kingdoms":start["kingdoms"]},
                                 sort_keys=True, separators=(",", ":"), ensure_ascii=True)
            start["sha256"] = hashlib.sha256(payload.encode("utf-8")).hexdigest()
            path.write_text(json.dumps(start))
            report = comparison_report(inputs)
            self.assertTrue(report["all_five_verified"])
            self.assertFalse(report["all_three_pairs_comparable"])
            self.assertFalse(report["pairs"][1]["comparable"])
            self.assertTrue(report["pairs"][0]["comparable"])

    def test_forged_initial_fingerprint_is_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = fixture(Path(tmp) / "forged", "c02-583579", fingerprint="f"*64)
            result = verify_run("c02-583579", folder)
            self.assertEqual(result["status"], "UNVERIFIED")
            self.assertTrue(any("fingerprint hash" in v for v in result["issues"]))

    def test_partial_run_never_passes(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = fixture(Path(tmp) / "partial", "c02-583579", cycles=243)
            result = verify_run("c02-583579", path)
            self.assertEqual(result["status"], "UNVERIFIED")
            self.assertTrue(any("360 cycles" in s for s in result["issues"]))

    def test_source_identity_cannot_be_swapped(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = fixture(Path(tmp) / "wrong", "c02-583579", source="0"*40)
            result = verify_run("c02-583579", path)
            self.assertEqual(result["status"], "UNVERIFIED")
            self.assertTrue(any("source SHA" in s for s in result["issues"]))

    def test_game_native_report_can_supply_legacy_missing_manifest_cycle_count(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = fixture(Path(tmp) / "legacy", "c02-583579")
            manifest_path = path / "test-result.json"
            manifest = json.loads(manifest_path.read_text())
            manifest.pop("completed_cycles")
            manifest_path.write_text(json.dumps(manifest))
            self.assertEqual(verify_run("c02-583579", path)["status"], "VERIFIED_COMPLETE")

    def test_artifact_zip_input(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = fixture(Path(tmp) / "art", "c02-583579")
            file = Path(tmp) / "art.zip"
            with zipfile.ZipFile(file, "w") as archive:
                for p in folder.iterdir():
                    archive.write(p, f"strategic-simulation/{p.name}")
            self.assertEqual(verify_run("c02-583579", file)["status"], "VERIFIED_COMPLETE")

    def test_missing_outcome_does_not_report_completion(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = fixture(Path(tmp) / "art", "c02-583579")
            (folder / "OUTCOME_SCORECARD.json").unlink()
            self.assertNotEqual(verify_run("c02-583579", folder)["status"], "VERIFIED_COMPLETE")

if __name__ == "__main__":
    unittest.main()

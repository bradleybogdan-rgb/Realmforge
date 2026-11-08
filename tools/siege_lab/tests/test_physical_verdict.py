import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "physical"))
from analyze_trial import evaluate


def report(**overrides):
    base = {
        "schema": "realmforge.siege.physical.observation.v1",
        "trial_regiment": "00000000-0000-0000-0000-000000000001",
        "trial_soldiers_spawned": 10,
        "unique_soldiers_reached_goal": 8,
        "unique_soldiers_crossed_midpoint_passage": 7,
        "unique_soldiers_stalled": 1,
        "block_changes": [{"before": "Block{minecraft:stone}", "after": "Block{minecraft:air}"}],
    }
    base.update(overrides)
    return base


class PhysicalVerdictTests(unittest.TestCase):
    def test_real_observation_passes_with_actual_mob_counters(self):
        item = evaluate(report(), min_arrived=.7, min_passage=.6, max_stalled=.3, require_opening=True)
        self.assertEqual(item["status"], "pass")
        self.assertEqual(item["observed_opened_blocks"], 1)
        self.assertIn("No weapon provenance verified", item["attribution"])

    def test_must_not_claim_passage_if_only_units_at_goal(self):
        item = evaluate(report(unique_soldiers_crossed_midpoint_passage=0), min_passage=.5)
        self.assertEqual(item["status"], "fail")
        self.assertIn("too_few_soldiers_crossed_test_passage", item["failures"])

    def test_missing_opening_does_not_prove_siege_weapon(self):
        item = evaluate(report(block_changes=[]), require_opening=True)
        self.assertEqual(item["status"], "fail")
        self.assertIn("no_opened_block_observed", item["failures"])

    def test_reject_uncontrolled_probe_and_impossible_counters(self):
        with self.assertRaises(ValueError):
            evaluate(report(trial_regiment=""))
        with self.assertRaises(ValueError):
            evaluate(report(unique_soldiers_reached_goal=12))
        with self.assertRaises(ValueError):
            evaluate(report(schema="realmforge.siege_lab.v1"))


if __name__ == "__main__":
    unittest.main()

import sys
import unittest
from copy import deepcopy
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(HERE))
from matrix import apply_variant, compare


class ForceMatrixTests(unittest.TestCase):
    def setUp(self):
        self.base = {
            "name": "matrix_unit", "claim_radius": 2, "cells_per_chunk": 2,
            "max_ticks": 120, "capture_ticks": 2,
            "groups": [
                {"id": "attack", "side": "attacker", "at": [5, 9], "count": 15},
                {"id": "defend", "side": "defender", "at": [5, 5], "count": 7},
            ],
        }

    def test_variant_is_isolated_and_placed_correctly(self):
        before = deepcopy(self.base)
        scene = apply_variant(self.base, {
            "name": "move", "move_groups": {"defend": [7, 7]},
            "terrain_add": [{"type": "trap", "at": [5, 7]}],
        })
        self.assertEqual(self.base, before)
        self.assertEqual(scene.groups[1]["pos"], (7, 7))
        self.assertEqual(scene.tiles[7][5], "trap")

    def test_invalid_and_duplicate_variant_are_rejected(self):
        with self.assertRaises(ValueError):
            apply_variant(self.base, {"name": "../escape"})
        with self.assertRaises(ValueError):
            apply_variant(self.base, {"name": "missing", "move_groups": {"ghost": [0, 0]}})
        with self.assertRaises(ValueError):
            apply_variant(self.base, {"name": "unknown_field", "magic": True})
        with self.assertRaises(ValueError):
            apply_variant(self.base, {"name": "invalid", "move_groups": {"defend": [99, 99]}})
        with self.assertRaises(ValueError):
            apply_variant(self.base, {"name": "no_attacker", "remove_groups": ["attack"]})

    def test_same_seeds_produce_identical_comparison(self):
        config = {
            "base_scenario": "open_field.json", "runs_per_variant": 2, "first_seed": 31,
            "variants": [{"name": "baseline"}, {"name": "no_engineer",
                         "budget_overrides": {"engineering_budget": 0}}],
        }
        root = HERE / "scenarios"
        a = compare(config, root=root)
        b = compare(config, root=root)
        self.assertEqual(a, b)
        self.assertEqual(a["variants"][0]["win_rate"], 1)
        self.assertEqual([x["seed"] for x in a["variants"][1]["seeds"]], [31, 32])


if __name__ == "__main__":
    unittest.main()

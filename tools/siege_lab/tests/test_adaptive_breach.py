"""Regression checks for the abstract adaptive-breach planner."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from adaptive_breach import AdaptiveBreachPlan, route, candidate_breaches


class AdaptiveBreachTests(unittest.TestCase):
    def setUp(self):
        self.tiles = [["ground"] * 9 for _ in range(7)]
        for x in range(9):
            self.tiles[3][x] = "wall"
        self.start, self.goal = (4, 6), (4, 0)

    def test_no_assault_through_intact_wall(self):
        plan = AdaptiveBreachPlan(self.tiles, self.start, self.goal)
        self.assertEqual(plan.update(), "BREACH_PRIMARY")
        self.assertFalse(route(self.tiles, self.start, self.goal))

    def test_real_opening_required_to_release(self):
        plan = AdaptiveBreachPlan(self.tiles, self.start, self.goal)
        plan.update()
        self.assertEqual(plan.shot_result(destroyed=True), "ASSAULT_READY")
        self.assertTrue(route(self.tiles, self.start, self.goal))

    def test_failed_target_switches_to_secondary(self):
        plan = AdaptiveBreachPlan(self.tiles, self.start, self.goal, failure_limit=2)
        plan.update()
        first = plan.target
        plan.shot_result(destroyed=False)
        self.assertEqual(plan.target, first)
        self.assertEqual(plan.shot_result(destroyed=False), "BREACH_SECONDARY")
        self.assertNotEqual(plan.target, first)
        self.assertFalse(route(self.tiles, self.start, self.goal))

    def test_unbreakable_barrier_cannot_be_demolished(self):
        self.tiles[3] = ["unbreakable"] * 9
        plan = AdaptiveBreachPlan(self.tiles, self.start, self.goal)
        self.assertEqual(plan.update(), "BLOCKED")
        self.assertIsNone(plan.target)

    def test_cannot_count_pit_as_artillery_breach(self):
        self.tiles[3] = ["pit"] * 9
        self.assertEqual(candidate_breaches(self.tiles, self.start, self.goal), [])

    def test_reproducible_choice(self):
        a = AdaptiveBreachPlan([row[:] for row in self.tiles], self.start, self.goal)
        b = AdaptiveBreachPlan([row[:] for row in self.tiles], self.start, self.goal)
        self.assertEqual(a.update(), b.update())
        self.assertEqual(a.target, b.target)


if __name__ == "__main__":
    unittest.main()

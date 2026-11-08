import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "physical"))
from render_trace import render, validate, SCHEMA


def sample():
    return {
        "schema": SCHEMA, "source": "real NeoForge GameTestServer",
        "width": 15, "depth": 24, "wall_height": 4, "wall_z": 19,
        "outcome": "passed", "elapsed_ticks": 6,
        "events": [{"tick": 0, "type": "test_started", "description": "<event>"}],
        "frames": [
            {"tick": 0, "wall": [15] * 15, "wall_blocks_remaining": 60,
             "two_high_open_columns": 0, "entities": [{"role": "artillery", "x": 7.5, "z": 3.5}]},
            {"tick": 4, "wall": [15] * 7 + [12] + [15] * 7,
             "wall_blocks_remaining": 58, "two_high_open_columns": 1,
             "entities": [{"role": "attacker", "x": 7.5, "z": 19.6}]}
        ],
    }


class PhysicalOverheadReplayTests(unittest.TestCase):
    def test_renders_real_observations_into_standalone_template(self):
        template = "<script>__PHYSICAL_TRACE_JSON__</script>"
        output = render(sample(), template)
        self.assertIn('"realmforge.siege.physical.replay.v1"', output)
        self.assertIn('"wall_blocks_remaining":58', output)
        self.assertIn(r"\\u003cevent>", output)
        self.assertNotIn("__PHYSICAL_TRACE_JSON__", output)

    def test_rejects_abstract_or_fabricated_empty_traces(self):
        with self.assertRaisesRegex(ValueError, "real Realmforge"):
            validate({"schema": "realmforge.siege_lab.v1"})
        broken = sample()
        broken["frames"] = []
        with self.assertRaisesRegex(ValueError, "observation frames"):
            render(broken, "X__PHYSICAL_TRACE_JSON__")
        broken = sample()
        broken["frames"][0]["wall"] = [0]
        with self.assertRaisesRegex(ValueError, "wall observation"):
            render(broken, "X__PHYSICAL_TRACE_JSON__")

    def test_missing_placeholder_fails_closed(self):
        with self.assertRaisesRegex(ValueError, "template marker"):
            render(sample(), "<script>no payload</script>")


if __name__ == "__main__":
    unittest.main()

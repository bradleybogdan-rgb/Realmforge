"""Regression tests for real cohort trace playback and standalone replay generation."""
import json
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from siege_lab import Scenario, simulate
from render_replay import build


class VisualReplayTests(unittest.TestCase):
    def _scenario(self):
        return Scenario({
            'name': 'trace_regression', 'claim_radius': 2, 'cells_per_chunk': 2,
            'capture_ticks': 2, 'max_ticks': 200,
            'groups': [
                {'id': 'test-attack', 'side': 'attacker', 'at': [5, 9], 'count': 15},
                {'id': 'test-defend', 'side': 'defender', 'at': [5, 5], 'count': 5, 'behavior': 'hold'},
            ],
        })

    def test_trace_is_deterministic_and_tracks_actual_group_positions(self):
        s = self._scenario()
        trace = simulate(s, 999, trace=True)
        self.assertEqual(trace, simulate(s, 999, trace=True))
        self.assertEqual(len(trace['frames']), trace['ticks'])
        self.assertEqual([f['tick'] for f in trace['frames']], list(range(trace['ticks'])))
        self.assertEqual(trace['frames'][0]['groups'][0]['id'], 'test-attack')
        self.assertTrue(any(f['groups'][0]['pos'] != [5, 9] for f in trace['frames']))
        self.assertEqual(trace['frames'][-1]['breaches'], trace['captured_chunks'])
        self.assertEqual(trace['frames'][-1]['groups'][0]['count'], trace['attacker_survivors'])
        self.assertNotIn('frames', simulate(s, 999))

    def test_portable_viewer_rejects_untraced_data(self):
        s = self._scenario()
        template=(ROOT/'viewer'/'replay_template.html').read_text()
        payload={'scenario':s.data,'result':simulate(s, 12, trace=True)}
        p=ROOT/'reports'/'viewer_test_replay.json'
        p.parent.mkdir(parents=True, exist_ok=True)
        try:
            p.write_text(json.dumps(payload))
            html=build([p],template)
            self.assertIn('trace_regression',html)
            self.assertIn('groupCells',html)
            self.assertNotIn('__REPLAYS_JSON__',html)
            p.write_text(json.dumps({'scenario':s.data,'result':simulate(s,12)}))
            with self.assertRaisesRegex(ValueError,'--trace'):
                build([p],template)
        finally:
            p.unlink(missing_ok=True)

if __name__=='__main__':
    unittest.main()

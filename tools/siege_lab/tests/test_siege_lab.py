import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from siege_lab import Scenario, candidates, koth_strength, pathfind, simulate


def basic(**kw):
    d = dict(name='test', claim_radius=2, cells_per_chunk=2,
             max_ticks=400, capture_ticks=2, engineering_budget=10,
             siege_weapon_budget=10,
             groups=[dict(side='attacker', count=10, at=[5, 9])])
    d.update(kw)
    return Scenario(d)


class SiegeLabTests(unittest.TestCase):
    def test_full_radius(self):
        s = Scenario({'claim_radius': 12, 'groups':[{'side':'attacker','at':[25,49]}]})
        self.assertEqual(s.side, 50)
        self.assertEqual(s.chunk((25, 25)), (12, 12))

    def test_capture_only_flag_chunk_and_adjacent_frontier(self):
        s = basic()
        b = [[False]*5 for _ in range(5)]
        b[4][2] = True
        self.assertIn((2, 3), candidates(s, b))
        self.assertNotIn((2, 2), candidates(s, b))

    def test_koth_3_by_3_not_three_captured_chunks(self):
        s = basic(groups=[
            dict(side='attacker', at=[5, 5], count=10),
            dict(side='defender', at=[7, 5], count=7),
            dict(side='defender', at=[9, 5], count=99),
        ])
        m = koth_strength(s, s.groups, (5, 5))
        self.assertEqual(m['defender'], 7)

    def test_breach_permissions_wall_vs_pit(self):
        s = basic(terrain=[{'type':'wall','at':[5, 8]}, {'type':'pit','at':[5, 7]}])
        b = [[False]*5 for _ in range(5)]
        route, acts, _ = pathfind(s, s.tiles, (5, 9), (5, 8), breached=b, allow_engineer=True, artillery=1, engineers=1)
        self.assertIn(((5, 8), 'demolish'), acts)
        # On an entirely blocked frontier, pits cannot be bridged until a chunk is breached.
        s2 = basic(terrain=[{'type':'pit','from':[0,8],'to':[9,8]}])
        route, _, _ = pathfind(s2, s2.tiles, (5,9),(5,7),breached=b,allow_engineer=True,artillery=1,engineers=2)
        self.assertFalse(route)
        b[4][2] = True
        route, acts, _ = pathfind(s2, s2.tiles,(5,9),(5,8),breached=b,allow_engineer=True,artillery=1,engineers=2)
        self.assertIn(((5,8),'engineer'),acts)

    def test_reproducible_replay_and_no_landscape_mutation(self):
        s = basic()
        original = json.dumps(s.tiles)
        a = simulate(s, 123)
        b = simulate(s, 123)
        self.assertEqual(a, b)
        self.assertEqual(json.dumps(s.tiles), original)
        self.assertEqual(a['outcome'], 'attacker_victory')
        self.assertTrue(a['breached'][2][2])

    def test_no_free_capture_when_unreachable(self):
        s = basic(artillery_budget=0) if False else basic(siege_weapon_budget=0, engineering_budget=0,
            terrain=[{'type':'wall','from':[0,8],'to':[9,8]}])
        r = simulate(s, 1)
        self.assertNotEqual(r['outcome'], 'attacker_victory')


if __name__ == '__main__':
    unittest.main()

# The tests below deliberately use plain unittest so the lab has no dependencies.
class SiegeSafetyRegressionTests(unittest.TestCase):
    def test_banner_must_be_physically_placed_before_a_breach(self):
        r = simulate(basic(), 15)
        placed = set()
        captured = []
        for event in r['events']:
            if event['event'] == 'red_banner_placed':
                placed.add(tuple(event['chunk']))
            elif event['event'] == 'chunk_breached':
                chunk = tuple(event['chunk'])
                self.assertIn(chunk, placed)
                captured.append(chunk)
        self.assertEqual(len(captured), r['captured_chunks'])
        self.assertGreater(len(captured), 0)

    def test_arbitrary_terrain_shapes_and_unbreakable(self):
        s = basic(terrain=[
            {'type':'wall','shape':'perimeter','from':[2,2],'to':[7,7]},
            {'type':'pit','shape':'circle','center':[5,5],'radius':2},
            {'type':'unbreakable','at':[6,6]}
        ])
        self.assertEqual(s.tiles[2][2], 'wall')
        self.assertEqual(s.tiles[5][5], 'pit')
        self.assertEqual(s.tiles[6][6], 'unbreakable')
        b = [[True]*5 for _ in range(5)]
        route, _, _ = pathfind(s, s.tiles, (6,5), (6,6), breached=b,
                               allow_engineer=True, artillery=99, engineers=99)
        self.assertFalse(route)

import json
import sys
import unittest
import random
from collections import Counter
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from siege_lab import Scenario, simulate
from troop_models import load_profiles, lose, refresh


class MixedRosterTests(unittest.TestCase):
    def basic(self, unit='hundred_years_war:infantry', profiles=None, terrain=None, siege=True):
        profiles = profiles or {
            'hundred_years_war:infantry': {'role':'infantry','power':1.0,'speed':1.0,'capture':1},
            'hundred_years_war:mounted_lancer': {'role':'cavalry','power':2.0,'speed':2.0,'capture':1.3},
            'hundred_years_war:springald': {'role':'artillery','power':2.0,'speed':0.5,'capture':0,'siege_damage':4},
            'hundred_years_war:nest_of_bees': {'role':'artillery','power':4.0,'speed':0.5,'capture':0,'siege_damage':0},
        }
        return Scenario({'claim_radius':2,'cells_per_chunk':2,'max_ticks':300,'capture_ticks':2,
            'unit_profiles':profiles,'terrain':terrain or [],'require_siege_team':siege,
            'engineering_budget':0,'siege_weapon_budget':20,
            'groups':[{'id':'test','side':'attacker','at':[5,9],'regiment_role':'custom',
                'roster':[{'unit':unit,'count':12}]}]})

    def test_any_namespaced_hyw_unit_with_explicit_profile(self):
        s=self.basic(profiles={'hundred_years_war:custom_elite_99':{'role':'special','power':4,'speed':.6,'capture':1.8}},
                     unit='hundred_years_war:custom_elite_99')
        self.assertEqual(s.groups[0]['count'],12)
        self.assertEqual(s.groups[0]['regiment_role'],'custom')
        self.assertAlmostEqual(s.groups[0]['capture_power'],21.6)

    def test_missing_hyw_stats_not_guessed(self):
        with self.assertRaisesRegex(ValueError,'missing explicit unit_profiles'):
            self.basic(unit='hundred_years_war:unknown_type')

    def test_malformed_stats_rejected(self):
        for item in ({'role':'artillery','speed':-1},{'role':'infantry','power':float('nan')},{'role':'infantry','mobility':'teleport'}):
            with self.subTest(item=item):
                with self.assertRaises(ValueError):
                    load_profiles({'hundred_years_war:example':item})

    def test_cavalry_traverses_faster_than_foot_in_open_field(self):
        foot=simulate(self.basic(),123)
        horse=simulate(self.basic(unit='hundred_years_war:mounted_lancer'),123)
        self.assertEqual(foot['outcome'],'attacker_victory')
        self.assertEqual(horse['outcome'],'attacker_victory')
        self.assertLess(horse['ticks'],foot['ticks'])

    def test_ungunned_infantry_cannot_demolish_wall(self):
        wall=[{'type':'wall','from':[0,7],'to':[9,7]}]
        foot=simulate(self.basic(terrain=wall),123)
        gun_scenario=self.basic(unit='hundred_years_war:springald',terrain=wall)
        # A battery alone has no capture presence; attach real infantry to the test company.
        gun_scenario.groups[0]['roster'].append(
            {**gun_scenario.profiles['hundred_years_war:infantry'], 'count':12})
        gun_scenario.groups[0]['block_damage_enabled'] = True
        refresh(gun_scenario.groups[0])
        gun=simulate(gun_scenario,123)
        self.assertEqual(foot['siege_demolitions'],0)
        self.assertGreater(gun['siege_demolitions'],0)

    def test_anti_personnel_artillery_cannot_breach_without_capability(self):
        wall=[{'type':'wall','from':[0,7],'to':[9,7]}]
        support = self.basic(unit='hundred_years_war:nest_of_bees',terrain=wall)
        group = support.groups[0]
        group['block_damage_enabled'] = True
        group['roster'].append({**support.profiles['hundred_years_war:infantry'], 'count':12})
        refresh(group)
        self.assertEqual(group['siege_damage'], 0)
        outcome = simulate(support,123)
        self.assertEqual(outcome['siege_demolitions'], 0)

    def test_terrain_damage_toggle_must_be_enabled_explicitly(self):
        scene=self.basic(unit='hundred_years_war:springald')
        group=scene.groups[0]
        self.assertEqual(group['siege_damage'], 0)
        group['block_damage_enabled'] = True
        refresh(group)
        self.assertGreater(group['siege_damage'], 0)
        group['block_damage_enabled'] = False
        refresh(group)
        self.assertEqual(group['siege_damage'], 0)
        with self.assertRaisesRegex(ValueError, 'block_damage_enabled must be a boolean'):
            Scenario({**scene.data,
                'groups':[{**scene.data['groups'][0], 'block_damage_enabled': 'yes'}]})

    def test_npc_kingdom_destruction_mode_is_automatic_and_player_mode_is_not(self):
        template=self.basic(unit='hundred_years_war:springald').data
        for controller, enabled in [('npc_kingdom', True), ('player', False), ('custom', False)]:
            with self.subTest(controller=controller):
                spec=json.loads(json.dumps(template))
                spec['groups'][0]['controller']=controller
                spec['groups'][0]['block_damage_enabled']=False
                group=Scenario(spec).groups[0]
                self.assertEqual(group['block_damage_enabled'], enabled)
                self.assertEqual(group['siege_damage'] > 0, enabled)
        # Ordinary player commands can still opt into terrain destruction.
        spec=json.loads(json.dumps(template))
        spec['groups'][0]['controller']='player'
        spec['groups'][0]['block_damage_enabled']=True
        self.assertGreater(Scenario(spec).groups[0]['siege_damage'],0)
        with self.assertRaisesRegex(ValueError,'controller must be'):
            spec['groups'][0]['controller']='incorrect'
            Scenario(spec)

    def test_roster_casualties_preserve_counts(self):
        s=self.basic()
        g=s.groups[0]
        ledger=Counter()
        self.assertEqual(lose(g,4,random.Random(123),ledger),4)
        self.assertEqual(g['count'],8)
        self.assertEqual(sum(ledger.values()),4)
        self.assertEqual(sum(u['count'] for u in g['roster']),8)

    def test_mixed_company_demo_runs_identically_with_same_seed(self):
        sample=ROOT/'scenarios'/'hyw_mixed_assault.json'
        s=Scenario(json.loads(sample.read_text()))
        self.assertEqual(len(s.groups),7)
        self.assertEqual(sum(g['count'] for g in s.groups if g['side']=='attacker'),138)
        r=simulate(s,40)
        self.assertEqual(r,simulate(s,40))
        self.assertIn('remaining_rosters',r)
        self.assertIn('unit_losses',r)
        self.assertIn('artillery-battery',r['remaining_rosters'])


if __name__ == '__main__':
    unittest.main()

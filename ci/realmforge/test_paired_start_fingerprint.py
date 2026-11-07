"""Regression checks for the opt-in, cross-source real-world starting-state manifest."""
import unittest
from paired_start_fingerprint import snapshot_manifest,stable_uuid

NAMES=("Saharim","Greenwarden","Eastfold","Grukmar",
       "Khazrad","Aeloria","Mournhollow","Ashenreach")

def build_fake(seed):
    result={}
    for i,name in enumerate(NAMES):
        uid=stable_uuid(seed,name)
        result[uid]=(f'{{ai:1b,culture:"test_{i}",'
            f'decisionHistory:["Quickstart established {name} Founding Hold at {100*i}, {-40*i}"],'
            f'name:"{name}",personality:"pragmatic",'
            f'primaryType:"militant_order",secondaryType:"conquerors"}}')
    return {"kingdomNbtSnbt":result}

class PairedStartAudit(unittest.TestCase):
    def test_exact_eight_real_world_identities_have_stable_fingerprint(self):
        first=snapshot_manifest(build_fake(713317),713317)
        other=snapshot_manifest(build_fake(713317),713317)
        self.assertEqual(first,other)
        self.assertEqual(len(first),8)

    def test_different_seeds_change_kingdom_identity(self):
        self.assertNotEqual(snapshot_manifest(build_fake(713317),713317),
                            snapshot_manifest(build_fake(901191),901191))

    def test_wrong_uuid_makes_counterfactual_invalid(self):
        x=build_fake(713317)
        name="Aeloria"
        x["kingdomNbtSnbt"][stable_uuid(123456,name)] = x["kingdomNbtSnbt"].pop(
            stable_uuid(713317,name))
        with self.assertRaisesRegex(AssertionError,"Non-repeatable kingdom UUID"):
            snapshot_manifest(x,713317)

    def test_random_holding_name_invalidates_paired_comparison(self):
        x=build_fake(713317)
        name="Khazrad"
        uid=stable_uuid(713317,name)
        x["kingdomNbtSnbt"][uid]=x["kingdomNbtSnbt"][uid].replace(
            f"{name} Founding Hold","Different randomly generated name")
        with self.assertRaisesRegex(AssertionError,"Non-repeatable capital name"):
            snapshot_manifest(x,713317)

if __name__=="__main__":
    unittest.main()

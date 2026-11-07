#!/usr/bin/env python3
"""Guard against interpreting a successful war as a strategic deadlock."""
import json
import unittest
from outcome_probe import summarize

def history(cycle,kingdom,entry):
    return json.dumps({"type":"HISTORY","category":"decisions","kingdom":kingdom,
        "npcVirtualTime":cycle*36000,"entry":entry})+"\n"

def war(cycle):
    return history(cycle,"Mournhollow",
        "POLITICS WAR DECLARED: Mournhollow attacked Ashenreach over reclaim founding holding Ruinoldgate Palisade (12 free vs 10 required; score 60)")

def peace(cycle):
    return history(cycle,"Mournhollow",
        "POLITICS STRATEGIC PEACE: no conquerable objective with Ashenreach; rebuilding")

def capture(cycle):
    return history(cycle,"Mournhollow",
        "CONQUEST Captured Ruinoldgate Palisade from Ashenreach; no minted conquest emeralds")

def score(lines,completed=80):
    return summarize(lines,{"completedCycles":completed})["metrics"]["suspected_same_target_war_churn"]

class WarConsequenceTests(unittest.TestCase):
    def test_successful_reconquest_after_one_redeclaration_is_not_deadlock(self):
        self.assertEqual(score([war(10),peace(15),war(21),capture(22)],35),0)

    def test_three_unproductive_redeclarations_are_suspect(self):
        sample=[war(10),peace(15),war(21),peace(25),war(32),
                peace(35),war(42)]
        self.assertGreaterEqual(score(sample,60),1)

    def test_capture_after_final_declaration_resolves_suspect_loop(self):
        sample=[war(10),peace(15),war(21),peace(25),war(32),
                peace(35),war(42),capture(43)]
        self.assertEqual(score(sample,60),0)

    def test_insufficient_followup_does_not_claim_deadlock(self):
        sample=[war(10),peace(15),war(21),peace(25),war(32)]
        self.assertEqual(score(sample,33),0)

if __name__=="__main__":
    unittest.main()

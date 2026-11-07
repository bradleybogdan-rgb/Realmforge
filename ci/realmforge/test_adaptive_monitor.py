#!/usr/bin/env python3
"""Regression assertions for independent live event-trigger policies."""
import json
import tempfile
import unittest
from pathlib import Path

from adaptive_monitor import AdaptiveMonitor

PEACE={"type":"HISTORY","category":"decisions","kingdom":"Saharim",
       "npcVirtualTime":360000,"entry":"POLITICS STRATEGIC PEACE: no conquerable objective for 6 diplomatic cycles with Ashenreach; recovery"}
WAR={"type":"HISTORY","category":"decisions","kingdom":"Saharim",
     "npcVirtualTime":180000,"entry":"POLITICS WAR DECLARED: Saharim attacked Ashenreach over exposed Ashenreach holding Watchfort (10 free vs 10 required)"}
WAR_RETURN=dict(WAR,npcVirtualTime=432000)
BLOCKER={"type":"DECISION_EVALUATION","phase":"WAR_DECLARATION_READINESS",
         "kingdom":"Saharim","defender":"Ashenreach","npcVirtualTime":468000,
         "blocker":"previous no-objective campaign unchanged: need improved siege and field advantage or new target",
         "ownFieldStrength":10,"enemyFieldStrength":30,"localFree":10,"localRequired":10}

class TriggerIsolationTests(unittest.TestCase):
    def test_decision_probe_rejects_diplomatic_redeclaration_history(self):
        m=AdaptiveMonitor({"kind":"decision_blocker_contains",
            "text":"previous no-objective campaign unchanged"})
        m._read_history(PEACE)
        m._read_history(WAR)
        self.assertEqual(m.count,0,"Other probe's event must never trigger this one")
        m._read_decision(dict(BLOCKER, phase="UNRELATED"))
        self.assertEqual(m.count,0)
        m._read_decision(BLOCKER)
        self.assertEqual(m.count,1)
        m._read_decision(BLOCKER)
        self.assertEqual(m.count,1,"Duplicate decision deduplicated")
        self.assertIn("need improved siege",m.matches[0]["entry"])

    def test_war_probe_only_reacts_to_same_aggressor_same_objective(self):
        m=AdaptiveMonitor({"kind":"war_redeclared_after_strategic_peace","min_occurrences":2})
        m._read_history(WAR)
        m._read_history(PEACE)
        m._read_history(WAR_RETURN)
        self.assertEqual(m.count,1)
        self.assertFalse(m.triggered(50),"Single return is evidence, not a confirmed loop")
        m._read_history(dict(WAR_RETURN,kingdom="Ashenreach"))
        m._read_history(dict(WAR_RETURN,entry="#74  "+WAR_RETURN["entry"]))
        self.assertEqual(m.count,1,"Enemy history and recaps must not count twice")
        m._read_history(dict(PEACE,npcVirtualTime=450000))
        m._read_history(dict(WAR_RETURN,npcVirtualTime=504000))
        self.assertEqual(m.count,2)
        self.assertTrue(m.triggered(60))

    def test_new_objective_and_other_pair_not_cumulative(self):
        m=AdaptiveMonitor({"kind":"war_redeclared_after_strategic_peace","min_occurrences":2})
        m._read_history(WAR)
        m._read_history(PEACE)
        m._read_history(dict(WAR_RETURN,entry=WAR_RETURN["entry"].replace("Watchfort","Different Fort")))
        self.assertEqual(m.count,0)
        m._read_history(dict(PEACE,npcVirtualTime=450000))
        m._read_history(dict(WAR_RETURN,entry=WAR_RETURN["entry"].replace("Watchfort","Different Fort"),
                             npcVirtualTime=504000))
        self.assertEqual(m.count,1)
        m._read_history(dict(WAR,entry=WAR["entry"].replace("Ashenreach","Mournhollow"),
                             npcVirtualTime=560000))
        m._read_history(dict(PEACE,entry=PEACE["entry"].replace("Ashenreach","Mournhollow"),
                             npcVirtualTime=580000))
        m._read_history(dict(WAR_RETURN,entry=WAR_RETURN["entry"].replace("Ashenreach","Mournhollow"),
                             npcVirtualTime=600000))
        self.assertEqual(m.count,2)
        self.assertFalse(m.triggered(100),"Two different pairs are not one repeated loop")

    def test_actual_conquest_breaks_failed_war_epoch(self):
        m=AdaptiveMonitor({"kind":"war_redeclared_after_strategic_peace","min_occurrences":2})
        m._read_history(WAR)
        m._read_history(PEACE)
        m._read_history(WAR_RETURN)
        self.assertEqual(m.count,1)
        self.assertFalse(m.triggered(60))
        m._read_history(dict(WAR_RETURN,kingdom="Saharim",
            npcVirtualTime=450000,entry="CONQUEST Captured Watchfort from Ashenreach; actual holding changed owner"))
        m._read_history(dict(PEACE,npcVirtualTime=470000))
        m._read_history(dict(WAR_RETURN,npcVirtualTime=504000))
        self.assertEqual(m.count,1,"A genuine conquest must reset the prior failed opening")
        self.assertFalse(m.triggered(100))
        m._read_history(dict(PEACE,npcVirtualTime=530000))
        m._read_history(dict(WAR_RETURN,npcVirtualTime=564000))
        self.assertEqual(m.count,2)
        self.assertFalse(m.triggered(100),"Only one repeat after conquest is not repeated deadlock")

    def test_defender_reclaim_does_not_trigger_old_aggressor_loop(self):
        m=AdaptiveMonitor({"kind":"war_redeclared_after_strategic_peace","min_occurrences":2})
        m._read_history(WAR)
        m._read_history(PEACE)
        m._read_history(dict(WAR_RETURN,entry="POLITICS WAR DECLARED: Ashenreach attacked Saharim over reclaim founding holding Watchfort (10 free vs 10 required)"))
        self.assertEqual(m.count,0)
        self.assertFalse(m.triggered(100))

    def test_history_probe_ignores_recap_category(self):
        m=AdaptiveMonitor({"kind":"history_contains","text":"WAR DECLARED"})
        m._read_history(dict(WAR,category="economy"))
        m._read_history(dict(WAR,entry="#74  "+WAR["entry"]))
        self.assertEqual(m.count,0)
        m._read_history(WAR)
        self.assertEqual(m.count,1)

    def test_real_jsonl_offset_and_trigger(self):
        m=AdaptiveMonitor({"kind":"decision_blocker_contains",
            "text":"previous no-objective campaign unchanged","min_cycles":10})
        with tempfile.TemporaryDirectory() as directory:
            p=Path(directory)/"bannerclaim-simulations"/"test"/"EVENT_TIMELINE.jsonl"
            p.parent.mkdir(parents=True)
            with p.open("w") as f:
                for event in [PEACE,WAR,BLOCKER]:
                    f.write(json.dumps(event)+"\n")
            m.ingest(directory)
            self.assertEqual(m.count,1)
            m.ingest(directory)
            self.assertEqual(m.count,1)
            self.assertTrue(m.triggered(10))
            self.assertFalse(m.triggered(9))

if __name__=="__main__":
    unittest.main()

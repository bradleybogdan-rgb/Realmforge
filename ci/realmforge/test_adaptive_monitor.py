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
     "npcVirtualTime":432000,"entry":"POLITICS WAR DECLARED: Saharim attacked Ashenreach over exposed Ashenreach holding Watchfort (10 free vs 10 required)"}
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

    def test_named_recon_decision_phase(self):
        m=AdaptiveMonitor({"kind":"decision_blocker_contains",
            "phase":"FOREIGN_RECON_FINANCIAL_REJECTION","text":"relations"})
        m._read_decision(dict(BLOCKER,phase="WAR_DECLARATION_READINESS"))
        self.assertEqual(m.count,0,"War policy cannot satisfy reconnaissance trigger")
        m._read_decision({"type":"DECISION_EVALUATION",
            "phase":"FOREIGN_RECON_FINANCIAL_REJECTION","kingdom":"Greenwarden",
            "defender":"Saharim","npcVirtualTime":360000,
            "reason":"relations too high for war declaration"})
        self.assertEqual(m.count,1,"Named real decision phase must be monitored")

    def test_war_probe_only_reacts_to_real_pair_reentry(self):
        m=AdaptiveMonitor({"kind":"war_redeclared_after_strategic_peace"})
        m._read_history(WAR)
        self.assertEqual(m.count,0)
        m._read_history(PEACE)
        m._read_history(WAR)
        self.assertEqual(m.count,1)
        m._read_history(WAR)
        self.assertEqual(m.count,1)

    def test_history_probe_ignores_recap_category(self):
        m=AdaptiveMonitor({"kind":"history_contains","text":"WAR DECLARED"})
        m._read_history(dict(WAR,category="economy"))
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

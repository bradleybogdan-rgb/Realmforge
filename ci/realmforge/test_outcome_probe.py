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

    def test_real_reconnaissance_spending_and_saved_money_evidence(self):
        purchase=history(5,"Aeloria",
            "FOREIGN RECONNAISSANCE of Mournhollow: paid 100 emeralds; observed 10 soldiers")
        rejected=json.dumps({"type":"DECISION_EVALUATION","phase":"FOREIGN_RECON_VALUE_REJECTION",
            "kingdom":"Aeloria","target":"Mournhollow","npcVirtualTime":6*36000})+"\n"
        result=summarize([purchase,purchase,rejected,rejected],{"completedCycles":10})
        metrics=result["metrics"]
        self.assertEqual(metrics["paid_foreign_reconnaissance_actions"],1)
        self.assertEqual(metrics["paid_foreign_reconnaissance_emeralds"],100)
        self.assertEqual(metrics["foreign_recon_value_rejection_evaluations"],1)
        self.assertEqual(result["foreign_reconnaissance_examples"][0]["target"],"Mournhollow")

    def test_real_paid_occupation_survivors_are_visible_as_target_increases(self):
        occupation=json.dumps({"type":"DECISION_EVALUATION",
            "phase":"RECENT_OCCUPATION_GARRISON_PROTECTED",
            "kingdom":"Aeloria","hold":"Greenscree Fortlet","npcVirtualTime":190*36000,
            "stationedRealSoldiers":10,"baseTarget":6,"protectedTarget":10})+"\n"
        result=summarize([occupation,occupation],{"completedCycles":200})
        self.assertEqual(result["metrics"]["recent_occupation_protection_reviews"],1)
        self.assertEqual(result["metrics"]["occupation_garrison_target_soldier_delta"],4)
        self.assertEqual(result["occupation_protection_examples"][0]["existingSoldiers"],10)

    def test_real_feudal_events_not_misreported_as_zero_conquest(self):
        def decision(phase, seq, **facts):
            return json.dumps(dict(type="DECISION_EVALUATION",phase=phase,seq=seq,
                npcVirtualTime=24*36000,**facts))+"\n"
        events=[
            decision("CONQUEST_OUTCOME_APPLIED",1,kingdom="Eastfold",
                defender="Khazrad",hold="Khazrad CI Hold 1",outcome="RAZE"),
            decision("VASSALIZATION_APPLIED",2,kingdom="Eastfold",
                subject="Khazrad",capital="Khazrad Founding Hold",
                capitalTransferred=False,cycle=24),
            decision("VASSAL_TRIBUTE_SETTLEMENT",3,kingdom="Khazrad",
                overlord="Eastfold",paid=1,unpaid=0),
            decision("VASSAL_TRIBUTE_SETTLEMENT",4,kingdom="Khazrad",
                overlord="Eastfold",paid=1,unpaid=0)]
        metrics=summarize(events,{"completedCycles":25})["metrics"]
        self.assertEqual(metrics["conquests"],0) # captures retain their original definition
        self.assertEqual(metrics["razed_holdings"],1)
        self.assertEqual(metrics["capital_vassalizations"],1)
        self.assertEqual(metrics["tribute_settlement_reviews"],2)
        self.assertEqual(metrics["tribute_emeralds_paid"],2)
        self.assertEqual(metrics["tribute_emeralds_unpaid"],0)

    def test_feudal_integrity_accepts_balanced_real_settlements(self):
        events=[
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":1,"cycle":3,"kingdom":"Eastfold","subject":"Khazrad",
             "capitalTransferred":False},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_TRIBUTE_SETTLEMENT",
             "seq":2,"kingdom":"Khazrad","overlord":"Eastfold","paid":2,"unpaid":0,
             "subjectTreasuryBefore":200,"subjectTreasuryAfter":198,
             "overlordTreasuryBefore":300,"overlordTreasuryAfter":302}]
        result=summarize([json.dumps(e)+"\n" for e in events],{"completedCycles":4})
        self.assertEqual(result["metrics"]["feudal_integrity_warnings"],0)

    def test_feudal_integrity_flags_duplicate_submission_and_minted_tribute(self):
        events=[
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":1,"cycle":3,"kingdom":"Eastfold","subject":"Khazrad",
             "capitalTransferred":False},
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":2,"cycle":4,"kingdom":"Saharim","subject":"Khazrad",
             "capitalTransferred":True},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_TRIBUTE_SETTLEMENT",
             "seq":3,"kingdom":"Khazrad","overlord":"Saharim","paid":5,"unpaid":0,
             "subjectTreasuryBefore":200,"subjectTreasuryAfter":200,
             "overlordTreasuryBefore":300,"overlordTreasuryAfter":305}]
        result=summarize([json.dumps(e)+"\n" for e in events],{"completedCycles":5})
        kinds={e["kind"] for e in result["feudal_integrity_warnings"]}
        self.assertTrue({"repeat_submission","capital_not_preserved",
                         "tribute_balance_mismatch","tribute_wrong_liege"}<=kinds)

    def test_rejected_submission_does_not_rewrite_liege_or_release_status(self):
        def event(seq, phase, **facts):
            return json.dumps(dict(type="DECISION_EVALUATION", seq=seq,
                phase=phase, npcVirtualTime=seq*36000, **facts))+"\\n"
        sample=[
            event(1,"VASSALIZATION_APPLIED",kingdom="Khazrad",
                  subject="Grukmar",capitalTransferred=False),
            event(2,"VASSALIZATION_APPLIED",kingdom="Eastfold",
                  subject="Grukmar",capitalTransferred=False),
            event(3,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
                  overlord="Eastfold",paid=2,unpaid=0,
                  subjectTreasuryBefore=20,subjectTreasuryAfter=18,
                  overlordTreasuryBefore=10,overlordTreasuryAfter=12)]
        result=summarize(sample,{"completedCycles":4})
        kinds=[row["kind"] for row in result["feudal_integrity_warnings"]]
        self.assertIn("repeat_submission",kinds)
        self.assertIn("tribute_wrong_liege",kinds)
        # Invalid submission cannot establish fealty after observed release.
        sample=[event(1,"VASSAL_INDEPENDENCE_NEGOTIATED",
                      kingdom="Grukmar",formerOverlord="Khazrad"),
                event(2,"VASSALIZATION_APPLIED",kingdom="Grukmar",
                      subject="Grukmar",capitalTransferred=False),
                event(3,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
                      overlord="Grukmar",paid=2,unpaid=0)]
        kinds=[row["kind"] for row in summarize(sample,{"completedCycles":4})
               ["feudal_integrity_warnings"]]
        self.assertIn("self_vassalization",kinds)
        self.assertIn("tribute_after_recorded_release",kinds)

    def test_lawful_independence_allows_repeat_submission_with_balanced_tribute(self):
        # Same kingdom legitimately submits twice, with a negotiated release
        # separating the obligations. Old tribute cannot be assessed against
        # the later liege; the real 80-cycle productive replay exercises this.
        events=[
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":1,"cycle":3,"kingdom":"Eastfold","subject":"Khazrad",
             "capitalTransferred":False},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_TRIBUTE_SETTLEMENT",
             "seq":2,"kingdom":"Khazrad","overlord":"Eastfold","paid":2,"unpaid":0,
             "subjectTreasuryBefore":200,"subjectTreasuryAfter":198,
             "overlordTreasuryBefore":300,"overlordTreasuryAfter":302},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_INDEPENDENCE_NEGOTIATED",
             "seq":3,"kingdom":"Khazrad","formerOverlord":"Eastfold"},
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":4,"cycle":8,"kingdom":"Saharim","subject":"Khazrad",
             "capitalTransferred":False},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_TRIBUTE_SETTLEMENT",
             "seq":5,"kingdom":"Khazrad","overlord":"Saharim","paid":3,"unpaid":0,
             "subjectTreasuryBefore":190,"subjectTreasuryAfter":187,
             "overlordTreasuryBefore":100,"overlordTreasuryAfter":103},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_REBELLION_DECLARED",
             "seq":6,"kingdom":"Khazrad","formerOverlord":"Saharim"},
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":7,"cycle":11,"kingdom":"Saharim","subject":"Khazrad",
             "capitalTransferred":False}]
        result=summarize([json.dumps(e)+"\n" for e in events],{"completedCycles":12})
        self.assertEqual(result["metrics"]["capital_vassalizations"],3)
        self.assertEqual(result["metrics"]["tribute_emeralds_paid"],5)
        self.assertEqual(result["metrics"]["feudal_integrity_warnings"],0)

    def test_wrong_liege_during_active_fealty_is_still_detected(self):
        events=[
            {"type":"DECISION_EVALUATION","phase":"VASSALIZATION_APPLIED",
             "seq":1,"cycle":3,"kingdom":"Eastfold","subject":"Khazrad",
             "capitalTransferred":False},
            {"type":"DECISION_EVALUATION","phase":"VASSAL_TRIBUTE_SETTLEMENT",
             "seq":2,"kingdom":"Khazrad","overlord":"Saharim","paid":1,"unpaid":0,
             "subjectTreasuryBefore":200,"subjectTreasuryAfter":199,
             "overlordTreasuryBefore":300,"overlordTreasuryAfter":301}]
        result=summarize([json.dumps(e)+"\n" for e in events],{"completedCycles":4})
        self.assertIn("tribute_wrong_liege",
            {warning["kind"] for warning in result["feudal_integrity_warnings"]})

    def test_legal_inherited_liege_succession_preserves_balanced_tribute(self):
        def event(seq,phase,**values):
            return json.dumps(dict(type="DECISION_EVALUATION",seq=seq,phase=phase,
                npcVirtualTime=seq*36000,**values))+"\n"
        sample=[
            event(1,"VASSALIZATION_APPLIED",kingdom="Khazrad",
                  subject="Grukmar",capitalTransferred=False,cycle=1),
            event(2,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
                  overlord="Khazrad",paid=5,unpaid=0,
                  subjectTreasuryBefore=200,subjectTreasuryAfter=195,
                  overlordTreasuryBefore=400,overlordTreasuryAfter=405),
            event(3,"VASSALIZATION_APPLIED",kingdom="Eastfold",
                  subject="Khazrad",capitalTransferred=False,cycle=3),
            event(4,"VASSAL_OVERLORD_SUCCESSION",kingdom="Grukmar",
                  formerOverlord="Khazrad",newOverlord="Eastfold",
                  oldLiegeId="11111111-1111-1111-1111-111111111111",
                  newLiegeId="22222222-2222-2222-2222-222222222222",
                  capitalTransferred=False,actualTroopsMinted=0,
                  emeraldsTransferred=0),
            event(5,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
                  overlord="Eastfold",paid=3,unpaid=0,
                  subjectTreasuryBefore=195,subjectTreasuryAfter=192,
                  overlordTreasuryBefore=405,overlordTreasuryAfter=408),
            event(6,"VASSAL_INDEPENDENCE_NEGOTIATED",kingdom="Grukmar",
                  formerOverlord="Eastfold")]
        result=summarize(sample,{"completedCycles":7})
        self.assertEqual(result["metrics"]["feudal_integrity_warnings"],0)
        self.assertEqual(result["metrics"]["capital_vassalizations"],2)
        self.assertEqual(result["metrics"]["tribute_emeralds_paid"],8)

    def test_illegal_succession_still_detected(self):
        sample=[json.dumps(dict(type="DECISION_EVALUATION",seq=i,
            npcVirtualTime=i*36000,**event))+"\n" for i,event in enumerate([
            dict(phase="VASSALIZATION_APPLIED",kingdom="Khazrad",
                 subject="Grukmar",capitalTransferred=False),
            dict(phase="VASSAL_OVERLORD_SUCCESSION",kingdom="Grukmar",
                 formerOverlord="Saharim",newOverlord="Eastfold",
                 capitalTransferred=True,actualTroopsMinted=1,
                 emeraldsTransferred=2)
        ],1)]
        result=summarize(sample,{"completedCycles":3})
        kinds={row["kind"] for row in result["feudal_integrity_warnings"]}
        self.assertTrue({"succession_wrong_former_liege",
            "succession_created_resources_or_transferred_capital"}<=kinds)

    def test_invalid_succession_does_not_poison_following_tribute_audit(self):
        def event(seq, phase, **facts):
            return json.dumps(dict(type="DECISION_EVALUATION", seq=seq,
                phase=phase, npcVirtualTime=seq*36000, **facts))+"\n"
        sample=[
            event(1,"VASSALIZATION_APPLIED",kingdom="Khazrad",
                  subject="Grukmar",capitalTransferred=False),
            event(2,"VASSAL_OVERLORD_SUCCESSION",kingdom="Grukmar",
                  formerOverlord="Saharim",newOverlord="Eastfold",
                  capitalTransferred=False,actualTroopsMinted=0,
                  emeraldsTransferred=0),
            event(3,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
                  overlord="Eastfold",paid=2,unpaid=0,
                  subjectTreasuryBefore=20,subjectTreasuryAfter=18,
                  overlordTreasuryBefore=10,overlordTreasuryAfter=12)]
        result=summarize(sample,{"completedCycles":4})
        kinds={row["kind"] for row in result["feudal_integrity_warnings"]}
        self.assertIn("succession_wrong_former_liege",kinds)
        self.assertIn("tribute_wrong_liege",kinds)
        # Legitimate original recipient remains recognized despite bad event.
        sample[-1]=event(3,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
            overlord="Khazrad",paid=2,unpaid=0,
            subjectTreasuryBefore=20,subjectTreasuryAfter=18,
            overlordTreasuryBefore=10,overlordTreasuryAfter=12)
        result=summarize(sample,{"completedCycles":4})
        self.assertEqual([w["kind"] for w in result["feudal_integrity_warnings"]],
                         ["succession_wrong_former_liege"])

    def test_succession_after_observed_release_is_not_inherited_fealty(self):
        def event(seq, phase, **facts):
            return json.dumps(dict(type="DECISION_EVALUATION",seq=seq,
                phase=phase,npcVirtualTime=seq*36000,**facts))+"\n"
        sample=[
            event(1,"VASSALIZATION_APPLIED",kingdom="Khazrad",
                  subject="Grukmar",capitalTransferred=False),
            event(2,"VASSAL_INDEPENDENCE_NEGOTIATED",kingdom="Grukmar",
                  formerOverlord="Khazrad"),
            event(3,"VASSAL_OVERLORD_SUCCESSION",kingdom="Grukmar",
                  formerOverlord="Khazrad",newOverlord="Eastfold",
                  capitalTransferred=False,actualTroopsMinted=0,
                  emeraldsTransferred=0)]
        result=summarize(sample,{"completedCycles":4})
        self.assertIn("succession_after_recorded_release",
            {row["kind"] for row in result["feudal_integrity_warnings"]})

    def test_tribute_after_observed_release_requires_renewed_fealty(self):
        def event(seq, phase, **facts):
            return json.dumps(dict(type="DECISION_EVALUATION", seq=seq,
                phase=phase, npcVirtualTime=seq*36000, **facts))+"\n"
        sample=[
            event(1,"VASSALIZATION_APPLIED",kingdom="Khazrad",
                  subject="Grukmar",capitalTransferred=False),
            event(2,"VASSAL_INDEPENDENCE_NEGOTIATED",kingdom="Grukmar",
                  formerOverlord="Khazrad"),
            event(3,"VASSAL_TRIBUTE_SETTLEMENT",kingdom="Grukmar",
                  overlord="Khazrad",paid=2,unpaid=0,
                  subjectTreasuryBefore=20,subjectTreasuryAfter=18,
                  overlordTreasuryBefore=10,overlordTreasuryAfter=12)]
        result=summarize(sample,{"completedCycles":4})
        self.assertIn("tribute_after_recorded_release",
            {row["kind"] for row in result["feudal_integrity_warnings"]})
        # The same recipient becomes lawful only after an actual new submission.
        sample.insert(2,event(4,"VASSALIZATION_APPLIED",kingdom="Khazrad",
            subject="Grukmar",capitalTransferred=False))
        result=summarize(sample,{"completedCycles":5})
        self.assertEqual(result["metrics"]["feudal_integrity_warnings"],0)

    def test_initially_unknown_fealty_is_not_assumed_independent(self):
        # A recording can begin after lawful subject creation.
        sample=[json.dumps(dict(type="DECISION_EVALUATION",seq=1,
            phase="VASSAL_OVERLORD_SUCCESSION",kingdom="Grukmar",
            formerOverlord="Khazrad",newOverlord="Eastfold",
            capitalTransferred=False,actualTroopsMinted=0,
            emeraldsTransferred=0))+"\n"]
        result=summarize(sample,{"completedCycles":2})
        self.assertEqual(result["metrics"]["feudal_integrity_warnings"],0)

    def test_insufficient_followup_does_not_claim_deadlock(self):
        sample=[war(10),peace(15),war(21),peace(25),war(32)]
        self.assertEqual(score(sample,33),0)

if __name__=="__main__":
    unittest.main()

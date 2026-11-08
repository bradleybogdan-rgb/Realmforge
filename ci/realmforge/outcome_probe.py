#!/usr/bin/env python3
"""Report player-relevant consequences from the REAL Minecraft recorder.

This never reimplements the game, creates artificial state or decides AI policy.
Potential churn is diagnostic only: a flag is not proof of a gameplay deadlock.
"""
import argparse
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

WAR=re.compile(r"^POLITICS WAR DECLARED: (.+?) attacked (.+?) over (.+?)(?: \(|;|$)")
PEACE=re.compile(r"^POLITICS STRATEGIC PEACE: .*? with ([^;]+)")
CAPTURE=re.compile(r"^CONQUEST Captured (.*?) from ([^;]+?)(?:;|$)")

def summarize(events, report=None):
    wars, peaces, captures = {}, {}, {}
    builds, infrastructure, recruits, disbands = {}, {}, {}, {}
    recon_purchases, recon_value_rejections = {}, set()
    submissions, razes, tribute = {}, {}, {}
    # Preserve actual recorder order across submissions, legal releases and tribute.
    # Checking all tributes against the *last* liege invents false mismatches.
    feudal_events, seen_feudal_events = [], set()
    occupation_protection = {}
    first, last, holds = {}, {}, {}
    for line in events:
        if not line.strip():
            continue
        event=json.loads(line)
        kind=event.get("type")
        if kind=="DECISION_EVALUATION":
            phase=event.get("phase")
            seq=event.get("seq")
            if phase in ("VASSALIZATION_APPLIED","VASSAL_TRIBUTE_SETTLEMENT",
                         "VASSAL_INDEPENDENCE_NEGOTIATED","VASSAL_REBELLION_DECLARED",
                         "VASSAL_OVERLORD_SUCCESSION"):
                identity=(phase,seq) if seq is not None else (
                    phase,event.get("npcVirtualTime"),event.get("kingdom"),
                    event.get("subject"),event.get("formerOverlord"),
                    event.get("overlord"),event.get("paid"))
                if identity not in seen_feudal_events:
                    seen_feudal_events.add(identity)
                    feudal_events.append(event)
            if phase=="VASSALIZATION_APPLIED":
                submissions.setdefault(seq if seq is not None else (event.get("kingdom"),event.get("subject"),event.get("npcVirtualTime")), {
                    "cycle":event.get("cycle"),"liege":event.get("kingdom"),
                    "subject":event.get("subject"),"capitalTransferred":event.get("capitalTransferred")})
            elif phase=="CONQUEST_OUTCOME_APPLIED" and event.get("outcome")=="RAZE":
                razes.setdefault(seq if seq is not None else (event.get("kingdom"),event.get("hold"),event.get("npcVirtualTime")),{
                    "cycle":event.get("cycle"),"attacker":event.get("kingdom"),
                    "defender":event.get("defender"),"holding":event.get("hold")})
            elif phase=="VASSAL_TRIBUTE_SETTLEMENT":
                tribute.setdefault(seq if seq is not None else (event.get("kingdom"),event.get("npcVirtualTime")),event)
        if kind=="DECISION_EVALUATION" and event.get("phase")=="FOREIGN_RECON_VALUE_REJECTION":
            recon_value_rejections.add((event.get("kingdom"),event.get("target"),
                                        event.get("npcVirtualTime")))
        if kind=="DECISION_EVALUATION" and event.get("phase")=="RECENT_OCCUPATION_GARRISON_PROTECTED":
            target=int(event.get("protectedTarget",0))
            baseline=int(event.get("baseTarget",0))
            if target>baseline:
                identity=(event.get("kingdom"),event.get("hold"),event.get("npcVirtualTime"))
                occupation_protection.setdefault(identity,{
                    "kingdom":event.get("kingdom"),"holding":event.get("hold"),
                    "cycle":int(event.get("npcVirtualTime",0))//36000,
                    "existingSoldiers":int(event.get("stationedRealSoldiers",0)),
                    "targetIncrease":target-baseline})
        if kind=="KINGDOM_CHANGE":
            kingdom=event.get("kingdom","")
            state=event.get("state",{})
            if kingdom and isinstance(state,dict):
                first.setdefault(kingdom,state)
                last[kingdom]=state
        elif kind=="HOLD_CHANGE":
            holds[(event.get("kingdom"),event.get("holdIndex"))]=event.get("state",{})
        if kind!="HISTORY" or event.get("category")!="decisions":
            continue
        entry=event.get("entry","")
        owner=event.get("kingdom","")
        tick=int(event.get("npcVirtualTime",0))
        cycle=tick//36000
        if entry.startswith("FOREIGN RECONNAISSANCE of "):
            amount=re.search(r"paid (\d+) emeralds",entry)
            target=re.search(r"^FOREIGN RECONNAISSANCE of (.*?): paid",entry)
            if amount is not None:
                recon_purchases.setdefault((owner,tick,entry),{
                    "cycle":cycle,"kingdom":owner,
                    "target":target.group(1) if target else "",
                    "paid_emeralds":int(amount.group(1))})
            continue
        m=WAR.match(entry)
        if m:
            attacker,defender,objective=m.groups()
            pair=tuple(sorted((attacker.lower(),defender.lower())))
            local=re.search(r"\((\d+) free vs (\d+) required",entry)
            wars.setdefault((pair,tick),{"cycle":cycle,"attacker":attacker,
                "defender":defender,"pair":pair,"objective":objective,
                "local_margin":int(local.group(1))-int(local.group(2)) if local else None})
            continue
        m=PEACE.match(entry)
        if m:
            pair=tuple(sorted((owner.lower(),m.group(1).strip().lower())))
            peaces.setdefault((pair,tick),{"cycle":cycle,"pair":pair})
            continue
        m=CAPTURE.match(entry)
        if m:
            target,previous=m.groups()
            key=(owner.lower(),target.strip().lower(),previous.strip().lower(),tick)
            captures.setdefault(key,{"cycle":cycle,"new_owner":owner,
                "old_owner":previous.strip(),"holding":target.strip()})
            continue
        for prefix,destination in (
            ("CONSTRUCTION COMPLETE:",builds),
            ("ECONOMY INFRASTRUCTURE:",infrastructure),
            ("ECONOMY MOBILIZATION:",recruits),
            ("ECONOMY DEMOBILIZATION:",disbands)):
            if entry.startswith(prefix):
                destination.setdefault((owner,tick,entry),
                    {"cycle":cycle,"kingdom":owner,"entry":entry[:350]})
                break

    by_pair=defaultdict(list)
    for item in wars.values():
        by_pair[item["pair"]].append(("war",item["cycle"],item))
    for item in peaces.values():
        by_pair[item["pair"]].append(("peace",item["cycle"],item))
    for item in captures.values():
        pair=tuple(sorted((item["old_owner"].lower(),item["new_owner"].lower())))
        by_pair[pair].append(("capture",item["cycle"],item))
    suspect=[]
    for pair,timeline in by_pair.items():
        timeline.sort(key=lambda row:(row[1],{"capture":0,"peace":1,"war":2}[row[0]]))
        earlier=None
        peace_cycle=None
        captured=False
        for kind,cycle,item in timeline:
            if kind=="capture":
                captured=True
            elif kind=="peace":
                peace_cycle=cycle
                captured=False
            elif kind=="war":
                if peace_cycle is not None and earlier is not None and not captured:
                    old_margin=earlier["local_margin"]
                    new_margin=item["local_margin"]
                    if (item["objective"]==earlier["objective"]
                            and (old_margin is None or new_margin is None
                                 or new_margin<old_margin+10)):
                        suspect.append({"pair":pair,"attacker":item["attacker"],
                            "peace_cycle":peace_cycle,
                            "redeclaration_cycle":cycle,"objective":item["objective"],
                            "local_margin_before":old_margin,
                            "local_margin_after":new_margin,
                            "warning":"Repeated no-conquest war declarations with little local opportunity improvement; inspect real campaign margin and net losses"})
                earlier=item
                peace_cycle=None
                captured=False
    # An individual redeclaration is not a failure: a legitimate ancestral
    # reconquest may succeed on the next cycle. Require a repeated pattern
    # (three declarations), six complete subsequent cycles and no intervening
    # or shortly-following conquest before flagging probable churn.
    # Count only successive, completed *repeat* attempts. A 2nd war is not
    # evidence of a loop; wait for the 3rd attempt and observe its aftermath.
    # A real conquest resets the streak even when the political border remains.
    captured_by_pair=defaultdict(list)
    for event in captures.values():
        pair=tuple(sorted((event["old_owner"].lower(),event["new_owner"].lower())))
        captured_by_pair[pair].append(event["cycle"])
    repeats=Counter()
    for item in sorted(suspect,key=lambda x:x["redeclaration_cycle"]):
        pair=tuple(item["pair"])
        epoch=max((c for c in captured_by_pair[pair] if c < item["peace_cycle"]),default=-1)
        key=(pair,item["attacker"],item["objective"],epoch)
        repeats[key]+=1
        item["same_target_redeclarations_without_capture"]=repeats[key]
    completed=(int(report.get("completedCycles",0))
               if isinstance(report,dict) else 0)
    if completed==0:
        completed=max((int(e.get("cycle",0)) for e in
            list(wars.values())+list(peaces.values())+list(captures.values())),default=0)
    suspect=[item for item in suspect
        if item["same_target_redeclarations_without_capture"]>=2
        and completed>=item["redeclaration_cycle"]+6
        and not any(cycle>=item["peace_cycle"]
            for cycle in captured_by_pair[tuple(item["pair"])] )]
    # Feudal integrity checks use only recorded applied events, never predicted
    # policy. Pre-existing subjects can have tribute without a submission event
    # in this recording, so their absence is not treated as an error.
    feudal_warnings=[]
    known_lieges={}
    # Unknown at recording start is not proof of independence: initial
    # subjects may predate the trace. An observed release, however, is proof.
    explicitly_released=set()
    # EVENT_TIMELINE is written in applied/sequence order. Replay changes in
    # that exact order: a lawful autonomy event ends the old obligation before
    # the same subject can submit again to an old or a different liege.
    for event in feudal_events:
        phase=event.get("phase")
        if phase in ("VASSAL_INDEPENDENCE_NEGOTIATED","VASSAL_REBELLION_DECLARED"):
            subject=event.get("kingdom")
            former=event.get("formerOverlord")
            if subject in known_lieges and former and known_lieges[subject]!=former:
                feudal_warnings.append({"kind":"release_wrong_liege",
                    "subject":subject,"recorded_former_liege":former,
                    "expected_liege":known_lieges[subject]})
            known_lieges.pop(subject,None)
            if subject:
                explicitly_released.add(subject)
            continue
        if phase=="VASSAL_OVERLORD_SUCCESSION":
            # When an independent liege submits its own last capital, all its
            # existing one-hop subjects inherit the conqueror. This is a legal
            # change of beneficiary, not a new subject capital submission.
            subject=event.get("kingdom")
            former=event.get("formerOverlord")
            successor=event.get("newOverlord")
            valid_succession=True
            if not subject or not former or not successor or subject==successor or former==successor:
                valid_succession=False
                feudal_warnings.append({"kind":"invalid_liege_succession",
                    "subject":subject,"former":former,"new":successor})
            if (event.get("capitalTransferred") is not False
                or event.get("actualTroopsMinted")!=0
                or event.get("emeraldsTransferred")!=0):
                valid_succession=False
                feudal_warnings.append({"kind":"succession_created_resources_or_transferred_capital",
                    "subject":subject})
            if subject in explicitly_released and subject not in known_lieges:
                valid_succession=False
                feudal_warnings.append({"kind":"succession_after_recorded_release",
                    "subject":subject,"recorded_former_liege":former})
            if subject in known_lieges and known_lieges[subject]!=former:
                valid_succession=False
                feudal_warnings.append({"kind":"succession_wrong_former_liege",
                    "subject":subject,"recorded":former,
                    "expected":known_lieges[subject]})
            # An invalid event must not rewrite the audit's relationship
            # baseline or conceal a subsequent wrong-recipient tribute.
            if valid_succession:
                known_lieges[subject]=successor
                explicitly_released.discard(subject)
            continue
        if phase=="VASSALIZATION_APPLIED":
            item={"cycle":event.get("cycle"),"liege":event.get("kingdom"),
                  "subject":event.get("subject"),
                  "capitalTransferred":event.get("capitalTransferred")}
            subject=item["subject"]
            liege=item["liege"]
            valid_submission=True
            if not subject or not liege:
                valid_submission=False
                feudal_warnings.append({"kind":"missing_identity","submission":item})
            elif subject==liege:
                valid_submission=False
                feudal_warnings.append({"kind":"self_vassalization","submission":item})
            if item["capitalTransferred"] is not False:
                valid_submission=False
                feudal_warnings.append({"kind":"capital_not_preserved","submission":item})
            if subject in known_lieges:
                valid_submission=False
                feudal_warnings.append({"kind":"repeat_submission","submission":item,
                    "previous_liege":known_lieges[subject]})
            # A rejected submission cannot legitimize later tribute or erase
            # evidence of independence in the reconstructed relationship.
            if valid_submission:
                known_lieges[subject]=liege
                explicitly_released.discard(subject)
            continue
        if phase!="VASSAL_TRIBUTE_SETTLEMENT":
            continue
        item=event
        subject=item.get("kingdom")
        liege=item.get("overlord")
        paid=int(item.get("paid",0))
        if subject==liege or paid<0 or int(item.get("unpaid",0))<0:
            feudal_warnings.append({"kind":"invalid_tribute","cycle":item.get("npcVirtualTime"),
                "subject":subject,"liege":liege,"paid":paid})
        for prefix,expected in (("subject",-paid),("overlord",paid)):
            before=item.get(prefix+"TreasuryBefore")
            after=item.get(prefix+"TreasuryAfter")
            if before is not None and after is not None and int(after)-int(before)!=expected:
                feudal_warnings.append({"kind":"tribute_balance_mismatch",
                    "cycle":item.get("npcVirtualTime"),"subject":subject,"liege":liege,
                    "side":prefix,"expected_delta":expected,"actual_delta":int(after)-int(before)})
        if subject in explicitly_released and subject not in known_lieges:
            feudal_warnings.append({"kind":"tribute_after_recorded_release",
                "subject":subject,"recorded_liege":liege})
        if subject in known_lieges and liege!=known_lieges[subject]:
            feudal_warnings.append({"kind":"tribute_wrong_liege",
                "subject":subject,"recorded_liege":liege,"expected_liege":known_lieges[subject]})
    kingdoms={}
    for name in sorted(set(first)|set(last)):
        a=first.get(name,{})
        b=last.get(name,{})
        kingdoms[name]={
            "treasury_start":a.get("treasury"),"treasury_end":b.get("treasury"),
            "growth_start":a.get("growth"),"growth_end":b.get("growth"),
            "posture_end":b.get("posture"),
            "latest_claimed_holdings":sum(bool(v.get("claimed"))
                for (holder,_),v in holds.items() if holder==name)}
    return {
        "kind":"realmforge-real-minecraft-outcome-probe-v1",
        "source":"production KingdomSimulationDebugger EVENT_TIMELINE.jsonl",
        "metrics":{
            "war_declarations":len(wars),"strategic_peaces":len(peaces),
            "conquests":len(captures),
            "capital_vassalizations":len(submissions),
            "feudal_integrity_warnings":len(feudal_warnings),
            "razed_holdings":len(razes),
            "tribute_settlement_reviews":len(tribute),
            "tribute_emeralds_paid":sum(int(e.get("paid",0)) for e in tribute.values()),
            "tribute_emeralds_unpaid":sum(int(e.get("unpaid",0)) for e in tribute.values()),
            "hold_construction_completions":len(builds),
            "infrastructure_investments":len(infrastructure),
            "mobilizations":len(recruits),"demobilizations":len(disbands),
            "paid_foreign_reconnaissance_actions":len(recon_purchases),
            "paid_foreign_reconnaissance_emeralds":sum(e["paid_emeralds"] for e in recon_purchases.values()),
            "foreign_recon_value_rejection_evaluations":len(recon_value_rejections),
            "recent_occupation_protection_reviews":len(occupation_protection),
            "occupation_garrison_target_soldier_delta":sum(
                row["targetIncrease"] for row in occupation_protection.values()),
            "suspected_same_target_war_churn":len(suspect)},
        "feudal_integrity_warnings":feudal_warnings[:100],
        "feudal_integrity_scope":"Recorded submission and tribute event consistency; does not independently prove saved-NBT subject graph or protect-war behavior.",
        "foreign_reconnaissance_examples":list(recon_purchases.values())[:20],
        "occupation_protection_examples":list(occupation_protection.values())[:30],
        "suspected_war_churn_evidence":suspect[:40],
        "kingdoms":kingdoms,
        "runtime":{key:report.get(key) for key in (
            "status","requestedCycles","completedCycles","cyclesPerRealSecond",
            "movementSteps")} if isinstance(report,dict) else None,
        "client_ui_verified":False,
        "player_visibility_note":"Territorial and army consequences use real game state; a headless server cannot prove HUD, map, LOD, dialogue, UI discoverability or player interaction."
    }

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("timeline",type=Path)
    parser.add_argument("--performance",type=Path)
    parser.add_argument("--output",type=Path)
    args=parser.parse_args()
    performance=json.loads(args.performance.read_text()) if args.performance else None
    with args.timeline.open("r",encoding="utf-8") as stream:
        data=summarize(stream,performance)
    output=args.output or args.timeline.parent/"OUTCOME_SCORECARD.json"
    output.write_text(json.dumps(data,indent=2,sort_keys=True)+"\n",encoding="utf-8")
    print(json.dumps(data["metrics"],indent=2))
    print("Saved",output)

if __name__=="__main__":
    main()

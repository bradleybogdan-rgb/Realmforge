#!/usr/bin/env python3
"""Fast, dependency-free check of Phase 16.2 event traces.

Usage: python tools/analyze_phase16_2_sim.py path/to/EVENT_TIMELINE.jsonl
Input is the JSONL file from a Banner Claims simulation export. Values are
raw counts, not adjusted for starting kingdom sizes or repeat history entries.
"""
import collections
import json
import re
import sys


def analyze(filename):
    transitions = collections.Counter()
    by_order = collections.Counter()
    prev_by_company = {}
    reversals = 0
    history = collections.Counter()
    wars = set()
    peace_pairs = set()
    buys = 0
    policy_cuts = 0
    transfers = 0
    decision = collections.Counter()
    before = {}
    after = {}
    recording_started = False
    with open(filename, encoding="utf-8") as f:
        for line in f:
            if not line.strip():
                continue
            event = json.loads(line)
            kind = event.get("type")
            if kind == "FAST_FORWARD_START":
                recording_started = True
            if kind not in ("KINGDOM_CHANGE", "FAST_FORWARD_START") and not recording_started:
                continue  # Startup history is a copy of earlier cycles, not new activity.
            kingdom = event.get("kingdom", "")
            tick = event.get("npcVirtualTime")
            if kind == "KINGDOM_CHANGE":
                data = event.get("state") or {}
                if kingdom:
                    before.setdefault(kingdom, data)
                    after[kingdom] = data
            elif kind == "COMPANY_ORDER_TRANSITION":
                old = event.get("oldOrder")
                new = event.get("newOrder")
                name = (kingdom, event.get("companyId"))
                transitions[(old, new)] += 1
                by_order[new] += 1
                previous = prev_by_company.get(name)
                if (previous and previous[0] == tick and previous[1:] == ("WITHDRAW", "TERRITORY")
                        and (old, new) == ("TERRITORY", "WITHDRAW")):
                    reversals += 1
                prev_by_company[name] = (tick, old, new)
            elif kind == "HISTORY":
                # Each game event is mirrored into several history tabs.
                # Count only its canonical decisions history to avoid 2–3x inflation.
                if event.get("category") != "decisions":
                    continue
                entry = event.get("entry", "")
                if "GARRISON DOWNSIZING" in entry:
                    policy_cuts += 1
                if "GARRISON TRANSFER" in entry:
                    transfers += 1
                if "garrisons +" in entry:
                    match = re.search(r"garrisons \+(\d+) soldiers", entry)
                    if match:
                        buys += int(match.group(1))
                if "CONQUEST Captured" in entry:
                    history["captures"] += 1
                if "MILITARY REORGANIZED" in entry:
                    history["reorganized"] += 1
                if "Bankruptcy" in entry:
                    history["bankruptcy_messages"] += 1
                match = re.search(r"POLITICS WAR DECLARED: (.+?) attacked (.+?) over ", entry)
                if match:
                    wars.add((tick, match.group(1).casefold(), match.group(2).casefold()))
                match = re.search(r"POLITICS (?:WAR SUSTAINABILITY PEACE|STRATEGIC PEACE|WAR FATIGUE PEACE):? .*? with (.+?);", entry)
                if match:
                    peace_pairs.add((tick, tuple(sorted([kingdom.casefold(), match.group(1).casefold()]))))
            elif kind == "DECISION_EVALUATION":
                phase = event.get("phase", "")
                if phase in ("GARRISON_PORTFOLIO", "KINGDOM_FINANCIAL_PLAN",
                             "GARRISON_RECRUITMENT_BUDGET", "OCCUPATION_CONTEST"):
                    decision[phase] += 1
    kingdoms = sorted(set(before) | set(after))
    print("=== Banner Claims 16.2 regression summary ===")
    print("Kingdoms:", len(kingdoms))
    print("Total starting treasury:", sum(before[k].get("treasury", 0) for k in kingdoms))
    print("Total ending treasury:", sum(after[k].get("treasury", 0) for k in kingdoms))
    print("Initiating war declarations (mirrored history removed):", len(wars))
    print("Distinct pair/time peace entries:", len(peace_pairs))
    print("Holding captures:", history["captures"])
    print("Withdrawal → territory → withdrawal at same tick:", reversals)
    print("Disorganized regiment reorganizations:", history["reorganized"])
    print("Bankruptcy history messages (not unique episodes):", history["bankruptcy_messages"])
    print("Paid garrison purchases seen in economy histories:", buys)
    print("Garrison-downsizing history entries:", policy_cuts)
    print("Roster-preserving garrison-transfer history entries:", transfers)
    print("New policy decision counts:", dict(decision))
    print("Order transitions:", transitions.most_common(12))
    print("NOTE: Use identical-world forks for causal version comparisons.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python tools/analyze_phase16_2_sim.py EVENT_TIMELINE.jsonl")
    analyze(sys.argv[1])

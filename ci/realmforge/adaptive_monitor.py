"""Read checkpointed production Realmforge HISTORY events and decide whether a long run can stop.

This module does not simulate any game rule. It watches the actual in-game
KingdomSimulationDebugger timeline, and only provides CI run-control decisions.
"""
import json
import re
from pathlib import Path


class AdaptiveMonitor:
    def __init__(self, config):
        if not isinstance(config, dict):
            raise ValueError("stop_on must be an object")
        self.kind = config.get("kind")
        if self.kind not in ("history_contains", "war_redeclared_after_strategic_peace", "decision_blocker_contains"):
            raise ValueError("unsupported adaptive stop condition: " + repr(self.kind))
        self.text = config.get("text", "")
        if self.kind in ("history_contains", "decision_blocker_contains") and (not isinstance(self.text, str) or not 1 <= len(self.text) <= 160):
            raise ValueError("history_contains requires a nonempty text (up to 160 characters)")
        self.min_occurrences = config.get("min_occurrences", 1)
        self.min_cycles = config.get("min_cycles", 1)
        self.check_every_cycles = config.get("check_every_cycles", 10)
        if any(type(v) is not int or not 1 <= v <= 1000 for v in
               (self.min_occurrences, self.min_cycles, self.check_every_cycles)):
            raise ValueError("adaptive thresholds must be integers from 1 through 1000")
        self.offset = 0
        self.path = None
        self.seen = set()
        self.peace_at = {}
        self.last_opening = {}
        self.repeat_by_objective = {}
        self.count = 0
        self.matches = []

    def ingest(self, world):
        traces = list(Path(world).glob("bannerclaim-simulations/*/EVENT_TIMELINE.jsonl"))
        if not traces:
            raise RuntimeError("Checkpoint did not create a real game event timeline")
        path = max(traces, key=lambda p: p.stat().st_mtime)
        if self.path != path:
            self.path, self.offset = path, 0
        with path.open("r", encoding="utf-8") as stream:
            stream.seek(self.offset)
            while True:
                before = stream.tell()
                raw = stream.readline()
                if not raw:
                    break
                if not raw.endswith("\n"):
                    stream.seek(before)
                    break
                event = json.loads(raw)
                if event.get("type") == "HISTORY":
                    self._read_history(event)
                elif event.get("type") == "DECISION_EVALUATION" and self.kind == "decision_blocker_contains":
                    self._read_decision(event)
            self.offset = stream.tell()

    def _read_decision(self, event):
        if event.get("phase") != "WAR_DECLARATION_READINESS":
            return
        blocker = event.get("blocker", "")
        if isinstance(blocker, str) and self.text.lower() in blocker.lower():
            tick = int(event.get("npcVirtualTime", 0))
            kingdom = event.get("kingdom", "")
            opponent = event.get("defender", "")
            details = f"{kingdom} -> {opponent}: {blocker}; local={event.get('localFree')}/{event.get('localRequired')}; field={event.get('ownFieldStrength')}/{event.get('enemyFieldStrength')}"
            self._record(("blocker", kingdom, opponent, tick, blocker),
                         kingdom, tick, details)

    @staticmethod
    def _opening_key(cause):
        """Identify an actual target holding, ignoring cosmetic scores and prose."""
        cause = cause.lower().split(";", 1)[0]
        if " holding " in cause:
            return "holding:" + cause.split(" holding ", 1)[1].split(" (", 1)[0].strip()
        if cause.startswith("reclaim founding holding "):
            return "holding:" + cause[len("reclaim founding holding "):].split(" (", 1)[0].strip()
        return cause.split(" (", 1)[0].strip()

    def _read_history(self, event):
        if event.get("category") != "decisions":
            return
        entry = event.get("entry", "")
        if re.match(r"^#\d+\s+", entry):
            return  # recap history is not another real decision
        tick = int(event.get("npcVirtualTime", 0))
        kingdom = event.get("kingdom", "")
        if self.kind == "history_contains":
            if self.text.lower() in entry.lower():
                self._record(("history", tick, entry), kingdom, tick, entry)
            return
        if self.kind != "war_redeclared_after_strategic_peace":
            return
        capture = re.search(r"^CONQUEST Captured .*? from ([^;]+)", entry)
        if capture:
            # A real conquest is a strategically meaningful consequence.
            # It breaks the prior failed-war epoch for the two participants,
            # even if the frontier remains contested afterwards.
            pair = tuple(sorted((kingdom.lower(), capture.group(1).strip().lower())))
            self.last_opening.pop(pair, None)
            self.peace_at.pop(pair, None)
            for key in list(self.repeat_by_objective):
                if key[0] == pair:
                    del self.repeat_by_objective[key]
            return
        peace = re.search(r"^POLITICS STRATEGIC PEACE:.*?with ([^;]+)", entry)
        if peace:
            pair = tuple(sorted((kingdom.lower(), peace.group(1).strip().lower())))
            self.peace_at[pair] = max(tick, self.peace_at.get(pair, -1))
            return
        war = re.search(r"^POLITICS WAR DECLARED:\s+(.+?) attacked (.+?) over (.*)", entry)
        if not war:
            return
        pair = tuple(sorted((war.group(1).strip().lower(), war.group(2).strip().lower())))
        aggressor = war.group(1).strip().lower()
        target = self._opening_key(war.group(3))
        war_key = ("war", pair, aggressor, target, tick)
        if war_key in self.seen:
            return  # both parties record the same war declaration
        self.seen.add(war_key)
        previous = self.last_opening.get(pair)
        last_peace = self.peace_at.get(pair, -1)
        if (previous is not None and previous[:2] == (aggressor, target) and
                previous[2] <= last_peace < tick):
            track = (pair, aggressor, target)
            self.repeat_by_objective[track] = self.repeat_by_objective.get(track, 0) + 1
            self._record(("repeat_opening", pair, aggressor, target, tick),
                         kingdom, tick, entry)
        self.last_opening[pair] = (aggressor, target, tick)

    def _record(self, key, kingdom, tick, entry):
        if key in self.seen:
            return
        self.seen.add(key)
        self.count += 1
        if len(self.matches) < 12:
            self.matches.append({"kingdom": kingdom, "virtual_tick": tick, "entry": entry[:420]})

    def triggered(self, completed_cycles):
        if completed_cycles < self.min_cycles:
            return False
        if self.kind == "war_redeclared_after_strategic_peace":
            return any(count >= self.min_occurrences
                       for count in self.repeat_by_objective.values())
        return self.count >= self.min_occurrences

    def evidence(self):
        return {"kind": self.kind, "occurrences": self.count,
                "required_occurrences": self.min_occurrences,
                "repeat_by_objective": [
                    {"kingdom_pair": list(pair), "aggressor": aggressor,
                     "objective": objective, "returns": count}
                    for (pair, aggressor, objective), count
                    in sorted(self.repeat_by_objective.items())],
                "matched_events": self.matches,
                "timeline_file": str(self.path) if self.path else None}

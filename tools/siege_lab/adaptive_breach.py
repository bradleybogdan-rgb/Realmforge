"""Deterministic adaptive breach planning for the *abstract* Siege Lab.

This is a planning prototype, not a claim of physical Minecraft navigation.
The physical general must revalidate the proposed corridor against real blocks
and entity dimensions before releasing any infantry.
"""
from collections import deque

DIRECTIONS = ((0, -1), (-1, 0), (1, 0), (0, 1))
IMPASSABLE = frozenset(("wall", "pit", "lava", "water", "unbreakable"))


def route(tiles, start, goal, cleared=()):
    """Find a four-connected, currently walkable route, without hypothetical demolition."""
    cleared = set(map(tuple, cleared))
    height, width = len(tiles), len(tiles[0])
    q = deque([tuple(start)])
    parents = {tuple(start): None}
    while q:
        p = q.popleft()
        if p == tuple(goal):
            path = []
            while p is not None:
                path.append(p)
                p = parents[p]
            return path[::-1]
        for dx, dz in DIRECTIONS:
            nxt = (p[0] + dx, p[1] + dz)
            x, z = nxt
            if not (0 <= x < width and 0 <= z < height) or nxt in parents:
                continue
            if tiles[z][x] in IMPASSABLE and nxt not in cleared:
                continue
            parents[nxt] = p
            q.append(nxt)
    return []


def candidate_breaches(tiles, start, goal, *, max_demolitions=3, exclude=()):
    """Rank bounded ground-plan demolition options, never treating pits as cannon targets."""
    exclude = set(map(tuple, exclude))
    height, width = len(tiles), len(tiles[0])
    queue = [(0, 0, tuple(start), ())]
    best = {}
    candidates = []
    from heapq import heappop, heappush
    while queue:
        cost, steps, p, demolition = heappop(queue)
        if best.get((p, demolition), float('inf')) <= cost:
            continue
        best[(p, demolition)] = cost
        if p == tuple(goal):
            candidates.append((cost, list(demolition)))
            if len(candidates) >= 8:
                break
            continue
        for dx, dz in DIRECTIONS:
            nxt = (p[0] + dx, p[1] + dz)
            x, z = nxt
            if not (0 <= x < width and 0 <= z < height):
                continue
            kind = tiles[z][x]
            if kind in ("pit", "lava", "water", "unbreakable"):
                continue
            changes = demolition
            if kind == "wall":
                if nxt in exclude or nxt in demolition or len(demolition) >= max_demolitions:
                    continue
                changes = demolition + (nxt,)
            newcost = cost + 1 + (12 if kind == "wall" else 0)
            if steps < width * height:
                heappush(queue, (newcost, steps + 1, nxt, changes))
    return sorted(candidates, key=lambda item: (item[0], len(item[1]), item[1]))


class AdaptiveBreachPlan:
    def __init__(self, tiles, start, goal, *, max_demolitions=3, failure_limit=3):
        self.tiles = tiles
        self.start, self.goal = tuple(start), tuple(goal)
        self.max_demolitions = max_demolitions
        self.failure_limit = failure_limit
        self.failures = 0
        self.excluded = set()
        self.target = None
        self.phase = "STAGE"
        self.events = []

    def update(self):
        if route(self.tiles, self.start, self.goal):
            self.phase = "ASSAULT_READY"
            self.target = None
        else:
            choices = candidate_breaches(self.tiles, self.start, self.goal,
                                          max_demolitions=self.max_demolitions,
                                          exclude=self.excluded)
            if not choices:
                self.phase, self.target = "BLOCKED", None
            else:
                self.target = choices[0][1][0] if choices[0][1] else None
                self.phase = "BREACH_PRIMARY" if not self.excluded else "BREACH_SECONDARY"
        self.events.append({"phase": self.phase, "target": self.target,
                            "excluded": sorted(self.excluded)})
        return self.phase

    def shot_result(self, *, destroyed):
        if self.target is None:
            return self.update()
        if destroyed:
            x, z = self.target
            self.tiles[z][x] = "ground"
            self.failures = 0
        else:
            self.failures += 1
            if self.failures >= self.failure_limit:
                self.excluded.add(self.target)
                self.failures = 0
        return self.update()

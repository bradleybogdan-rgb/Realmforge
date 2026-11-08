#!/usr/bin/env python3
"""Realmforge Siege Lab v0.1: deterministic, scenario-driven *abstract* siege test bed.

NOT Minecraft physics, production BannerPath, or proof that real entities behave correctly.
Coordinates for terrain and units are navigation cells, default 2 per chunk (8 blocks/cell).
"""
import argparse
import csv
import heapq
import json
import math
import random
import statistics
from collections import Counter
from copy import deepcopy
from pathlib import Path
from troop_models import load_profiles, populate_group, refresh, lose, control_strength, effective_range, effective_firepower

TERRAINS = {'ground', 'wall', 'pit', 'lava', 'water', 'trap', 'rubble', 'unbreakable'}
SOLID = {'wall', 'pit', 'lava', 'water', 'unbreakable'}
NEIGHBORS = ((0, 1), (0, -1), (1, 0), (-1, 0))


def rectangle(a, b):
    x1, z1 = a
    x2, z2 = b
    for z in range(min(z1, z2), max(z1, z2) + 1):
        for x in range(min(x1, x2), max(x1, x2) + 1):
            yield (x, z)


def terrain_cells(item):
    if 'at' in item:
        return [tuple(item['at'])]
    if 'from' in item and 'to' in item:
        if item.get('shape') == 'perimeter':
            x1, z1 = item['from']; x2, z2 = item['to']
            return [(x, z) for x, z in rectangle(item['from'], item['to'])
                    if x in (min(x1, x2), max(x1, x2)) or z in (min(z1, z2), max(z1, z2))]
        return rectangle(item['from'], item['to'])
    if item.get('shape') == 'circle':
        x, z = item['center']; r = int(item['radius'])
        if r < 0: raise ValueError('negative terrain radius')
        return [(xx, zz) for zz in range(z-r, z+r+1) for xx in range(x-r, x+r+1)
                if (xx-x)**2 + (zz-z)**2 <= r*r]
    raise ValueError('terrain requires at, from/to, or circle center/radius')


class Scenario:
    def __init__(self, data):
        self.data = deepcopy(data)
        self.name = data.get('name', 'unnamed')
        self.radius = int(data.get('claim_radius', 12))
        self.scale = int(data.get('cells_per_chunk', 2))
        self.side = (2 * self.radius + 1) * self.scale
        self.core = self.radius
        self.max_ticks = int(data.get('max_ticks', 1600))
        self.capture_ticks = int(data.get('capture_ticks', 12))
        self.attack_edge = data.get('attack_edge', 'south')
        if self.radius < 1 or self.radius > 50 or self.scale < 1 or self.scale > 8:
            raise ValueError('claim_radius must be 1..50, cells_per_chunk 1..8')
        if self.max_ticks < 1 or self.capture_ticks < 1 or self.attack_edge not in {'north', 'south', 'east', 'west'}:
            raise ValueError('invalid tick count or attack edge')
        self.tiles = [['ground'] * self.side for _ in range(self.side)]
        for item in data.get('terrain', []):
            kind = item['type']
            if kind not in TERRAINS:
                raise ValueError('unknown terrain: ' + str(kind))
            cells = terrain_cells(item)
            for x, z in cells:
                if not self.inside(x, z):
                    raise ValueError(f'terrain outside map: {x},{z}')
                self.tiles[z][x] = kind
        self.profiles = load_profiles(data.get('unit_profiles', {}))
        self.roster_mode = any('roster' in g for g in data.get('groups', []))
        self.require_siege_team = bool(data.get('require_siege_team', self.roster_mode))
        self.require_engineer_team = bool(data.get('require_engineer_team', False))
        self.groups = []
        for spec in data.get('groups', []):
            side = spec.get('side')
            if side not in ('attacker', 'defender', 'hostile', 'neutral'):
                raise ValueError('group side must be attacker/defender/hostile/neutral')
            x, z = spec['at']
            if not self.inside(x, z):
                raise ValueError('group outside map')
            n = sum(item.get('count', 0) for item in spec['roster']) if 'roster' in spec else int(spec.get('count', 1))
            if n < 1:
                raise ValueError('group count must be positive')
            self.groups.append({'id': str(spec.get('id', f'{side}-{len(self.groups)}')),
                                'side': side, 'type': str(spec.get('type', 'infantry')),
                                'count': n, 'power': float(spec.get('power', 1)),
                                'mobility': str(spec.get('mobility', 'ground')),
                                'behavior': str(spec.get('behavior', 'hold')),
                                'pos': (int(x), int(z)), 'losses': 0,
                                'speed': 1.0, 'move_credit': 0.0})
            populate_group(self.groups[-1], spec, self.profiles)
        if len({g['id'] for g in self.groups}) != len(self.groups):
            raise ValueError('duplicate group id')
        if not any(g['side'] == 'attacker' for g in self.groups):
            raise ValueError('need at least one attacker group')
        self.engineers = int(data.get('engineering_budget', 200))
        self.artillery = int(data.get('siege_weapon_budget', 40))
        if self.engineers < 0 or self.artillery < 0:
            raise ValueError('negative engineering budget')

    def inside(self, x, z):
        return 0 <= x < self.side and 0 <= z < self.side

    def chunk(self, p):
        return (p[0] // self.scale, p[1] // self.scale)

    def chunk_center(self, c):
        return (c[0] * self.scale + self.scale // 2, c[1] * self.scale + self.scale // 2)


def pathfind(s, tiles, start, goal, *, breached, allow_engineer, artillery, engineers, mobility='ground'):
    """Deterministic weighted A*. Costed modifications are proposed, never applied here.
    Unbreached WALL may be demolished only using siege-weapon budget.
    PIT/LAVA/WATER may be bridged only inside already breached chunks.
    """
    def entry(p):
        x, z = p
        k = tiles[z][x]
        if mobility == 'flying':
            return 1, None
        if mobility == 'aquatic' and k == 'water':
            return 1, None
        if k not in SOLID:
            return (3 if k == 'trap' else 1), None
        c = s.chunk(p)
        if k == 'wall' and artillery > 0 and not breached[c[1]][c[0]]:
            return 16, 'demolish'
        if allow_engineer and k != 'unbreakable' and breached[c[1]][c[0]] and engineers > 0:
            return (7 if k == 'wall' else 10), 'engineer'
        return math.inf, None

    q = [(0, 0, start)]
    costs = {start: 0}
    parents = {}
    modifications = {}
    seq = 0
    expansions = 0
    while q:
        _, dist, p = heapq.heappop(q)
        if dist != costs[p]:
            continue
        expansions += 1
        if p == goal:
            out = [p]
            actions = []
            while p in parents:
                if modifications.get(p):
                    actions.append((p, modifications[p]))
                p = parents[p]
                out.append(p)
            out.reverse()
            actions.reverse()
            if sum(a == 'demolish' for _, a in actions) > artillery or sum(a == 'engineer' for _, a in actions) > engineers:
                return [], [], expansions
            return out, actions, expansions
        for dx, dz in NEIGHBORS:
            nxt = (p[0] + dx, p[1] + dz)
            if not s.inside(*nxt):
                continue
            weight, change = entry(nxt)
            if not math.isfinite(weight):
                continue
            nd = dist + weight
            if nd >= costs.get(nxt, math.inf):
                continue
            costs[nxt] = nd
            parents[nxt] = p
            modifications[nxt] = change
            seq += 1
            heuristic = abs(nxt[0] - goal[0]) + abs(nxt[1] - goal[1])
            heapq.heappush(q, (nd + heuristic, nd, nxt))
    return [], [], expansions



def reach_costs(s, tiles, start, breached, artillery, engineers, mobility):
    """One Dijkstra sweep per cohort: avoids A* for every possible flag cell."""
    distances = {start: 0}
    queue = [(0, start)]
    expanded = 0
    while queue:
        cost, p = heapq.heappop(queue)
        if cost != distances[p]:
            continue
        expanded += 1
        for dx, dz in NEIGHBORS:
            nxt = (p[0] + dx, p[1] + dz)
            if not s.inside(*nxt):
                continue
            kind = tiles[nxt[1]][nxt[0]]
            if mobility == 'flying' or (mobility == 'aquatic' and kind == 'water'):
                weight = 1
            elif kind not in SOLID:
                weight = 3 if kind == 'trap' else 1
            elif kind == 'wall' and artillery > 0 and not breached[s.chunk(nxt)[1]][s.chunk(nxt)[0]]:
                weight = 16
            elif kind != 'unbreakable' and breached[s.chunk(nxt)[1]][s.chunk(nxt)[0]] and engineers > 0:
                weight = 7 if kind == 'wall' else 10
            else:
                continue
            nd = cost + weight
            if nd < distances.get(nxt, math.inf):
                distances[nxt] = nd
                heapq.heappush(queue, (nd, nxt))
    return distances, expanded


def border_chunks(s):
    n = 2 * s.radius + 1
    if s.attack_edge == 'south':
        return [(x, n - 1) for x in range(n)]
    if s.attack_edge == 'north':
        return [(x, 0) for x in range(n)]
    if s.attack_edge == 'west':
        return [(0, z) for z in range(n)]
    return [(n - 1, z) for z in range(n)]


def candidates(s, breached):
    if not any(any(row) for row in breached):
        return border_chunks(s)
    n = len(breached)
    opts = set()
    for z in range(n):
        for x in range(n):
            if not breached[z][x]:
                continue
            for dx, dz in NEIGHBORS:
                u, v = x + dx, z + dz
                if 0 <= u < n and 0 <= v < n and not breached[v][u]:
                    opts.add((u, v))
    return sorted(opts, key=lambda p: (abs(p[0] - s.core) + abs(p[1] - s.core), p[1], p[0]))


def koth_strength(s, groups, flag):
    cx, cz = s.chunk(flag)
    total = Counter()
    for g in groups:
        if g['count'] <= 0:
            continue
        gx, gz = s.chunk(g['pos'])
        # 3x3-chunk KOTH centered on flag chunk; height is deliberately ignored.
        if abs(gx - cx) <= 1 and abs(gz - cz) <= 1:
            total[g['side']] += control_strength(g)
    return total


def simulate(s, seed, trace=False):
    rng = random.Random(seed)
    tiles = [r[:] for r in s.tiles]
    units = deepcopy(s.groups)
    n = 2 * s.radius + 1
    breached = [[False] * n for _ in range(n)]
    events = []
    frames = [] if trace else None
    stats = Counter()
    unit_losses = Counter()
    progress = 0
    focus = None
    flag = None
    flag_planted = False
    engineering = s.engineers
    artillery = s.artillery
    stuck = 0
    winner = None
    route_cache = {}
    terrain_version = 0

    def emit(t, kind, **details):
        events.append({'tick': t, 'event': kind, **details})

    def attackers():
        return [g for g in units if g['side'] == 'attacker' and g['count'] > 0]

    def record_frame(tick):
        if frames is None:
            return
        frames.append({
            'tick': tick,
            'groups': [{'id': g['id'], 'side': g['side'], 'type': g['type'],
                        'regiment_role': g.get('regiment_role', g['type']),
                        'pos': list(g['pos']), 'count': g['count']}
                       for g in units],
            'focus': list(focus) if focus is not None else None,
            'flag': list(flag) if flag is not None else None,
            'flag_planted': flag_planted,
            'meter': progress,
            'breaches': stats['captured_chunks'],
            'engineering_remaining': engineering,
            'siege_weapons_remaining': artillery,
        })

    def support_budgets():
        has_artillery = any(g['side'] == 'attacker' and g['count'] > 0 and g.get('siege_damage', 0) > 0 for g in units)
        has_engineer = any(g['side'] == 'attacker' and g['count'] > 0 and any(u['role'] == 'engineer' for u in g.get('roster', [])) for g in units)
        return (artillery if (not s.require_siege_team or has_artillery) else 0,
                engineering if (not s.require_engineer_team or has_engineer) else 0)

    def has_sight(a, b):
        # 2D terrain occlusion proxy; walls block shots. Real projectiles need real-server testing.
        x0, z0 = a; x1, z1 = b
        steps = max(abs(x1-x0), abs(z1-z0))
        if steps <= 1: return True
        for i in range(1, steps):
            x = round(x0 + (x1-x0) * i / steps)
            z = round(z0 + (z1-z0) * i / steps)
            if tiles[z][x] in ('wall', 'unbreakable'): return False
        return True

    def projected_threat(target, combatants):
        total = 0.0
        for unit in combatants:
            if unit['count'] <= 0 or unit['side'] == target['side']:
                continue
            if unit['side'] == 'neutral' or (target['side'] in ('defender','hostile') and unit['side'] != 'attacker'):
                continue
            d = abs(unit['pos'][0]-target['pos'][0]) + abs(unit['pos'][1]-target['pos'][1])
            if d <= effective_range(unit) and has_sight(unit['pos'], target['pos']):
                power = effective_firepower(unit)
                if target.get('is_cavalry', False):
                    power += unit.get('anti_cavalry', 0)
                total += power
        return total

    for tick in range(s.max_ticks):
        stats['ticks'] = tick + 1
        if not attackers():
            winner = 'defender_survived'
            emit(tick, 'attacker_eliminated')
            record_frame(tick)
            break
        if focus is None:
            # One distance map per cohort, then score all eligible frontier cells.
            options = []
            distance_maps = []
            budget_artillery, budget_engineers = support_budgets()
            for g in attackers():
                reach, expanded = reach_costs(s, tiles, g['pos'], breached,
                                             budget_artillery, budget_engineers, g['mobility'])
                stats['nodes_expanded'] += expanded
                distance_maps.append(reach)
            for cx, cz in candidates(s, breached):
                for iz in range(cz * s.scale, (cz + 1) * s.scale):
                    for ix in range(cx * s.scale, (cx + 1) * s.scale):
                        goal = (ix, iz)
                        dist = min((reach.get(goal, math.inf) for reach in distance_maps), default=math.inf)
                        if math.isfinite(dist):
                            score = dist + 10 * (abs(cx - s.core) + abs(cz - s.core))
                            options.append((score, cx, cz, ix, iz))
            if not options:
                stuck += 1
                emit(tick, 'no_reachable_frontier', artillery=artillery, engineers=engineering)
                winner = 'unreachable_frontier'
                record_frame(tick)
                break
            _, cx, cz, ix, iz = min(options)
            focus = (cx, cz)
            flag = (ix, iz)
            progress = 0
            flag_planted = False
            emit(tick, 'target_selected', chunk=list(focus), flag=list(flag))
        # Drive attacking cohorts to the flag using group paths; never teleport through obstacles.
        in_range = False
        movement = False
        budget_artillery, budget_engineers = support_budgets()
        for g in units:
            if g['count'] <= 0:
                continue
            if g['side'] == 'attacker':
                goal = flag
            elif g['side'] in ('defender', 'hostile') and g['behavior'] in ('intercept', 'pursue'):
                goal = flag
            else:
                continue
            gx, gz = s.chunk(g['pos'])
            if flag_planted and abs(gx - focus[0]) <= 1 and abs(gz - focus[1]) <= 1:
                continue
            g['move_credit'] += g.get('speed', 1.0)
            for step_index in range(min(3, int(g['move_credit']))):
                cached = route_cache.get(g['id'])
                if cached and cached[0] == goal and cached[1] == terrain_version and cached[2] == g['pos']:
                    route, actions, expanded = cached[3], cached[4], 0
                else:
                    route, actions, expanded = pathfind(s, tiles, g['pos'], goal,
                        breached=breached, allow_engineer=g['side'] == 'attacker',
                        artillery=budget_artillery if g['side'] == 'attacker' else 0,
                        engineers=budget_engineers if g['side'] == 'attacker' else 0,
                        mobility=g['mobility'])
                    route_cache[g['id']] = (goal, terrain_version, g['pos'], route, actions)
                stats['nodes_expanded'] += expanded
                if len(route) < 2:
                    break
                nxt = route[1]
                block = tiles[nxt[1]][nxt[0]]
                if block in SOLID and g['mobility'] not in ('flying',) and not (g['mobility'] == 'aquatic' and block == 'water'):
                    action = next((a for p, a in actions if p == nxt), None)
                    if action == 'demolish' and artillery > 0 and budget_artillery > 0:
                        artillery -= 1
                        budget_artillery -= 1
                        tiles[nxt[1]][nxt[0]] = 'rubble'
                        terrain_version += 1
                        route_cache.clear()
                        stats['siege_demolitions'] += 1
                        emit(tick, 'siege_weapon_demolition', at=list(nxt), former=block)
                    elif action == 'engineer' and engineering > 0 and budget_engineers > 0:
                        engineering -= 1
                        budget_engineers -= 1
                        tiles[nxt[1]][nxt[0]] = 'ground'
                        terrain_version += 1
                        route_cache.clear()
                        stats['engineered_cells'] += 1
                        emit(tick, 'engineer_route', at=list(nxt), former=block)
                    else:
                        break
                g['pos'] = nxt
                g['move_credit'] -= 1
                route_cache[g['id']] = (goal, terrain_version, nxt, route[1:], [(p,a) for p,a in actions if p != nxt])
                movement = True
                if block == 'trap' or tiles[nxt[1]][nxt[0]] == 'trap':
                    lost = min(g['count'], max(1, int(g['count'] * .03)))
                    lose(g, lost, rng, unit_losses)
                    emit(tick, 'trap_losses', group=g['id'], losses=lost, at=list(nxt))
                if g['pos'] == goal:
                    break
        if not flag_planted and any(g['pos'] == flag for g in attackers()) and tiles[flag[1]][flag[0]] not in SOLID:
            flag_planted = True
            emit(tick, 'red_banner_placed', at=list(flag), chunk=list(focus))
        strengths = koth_strength(s, units, flag) if flag_planted else Counter()
        att = strengths['attacker']
        deff = strengths['defender'] + strengths['hostile']
        if att > 0:
            in_range = True
            if deff == 0:
                progress += 1
            elif att > deff * 1.10:
                progress += 1
            elif deff > att * 1.10:
                progress = max(0, progress - 1)
            # Under contest, legacy scenarios retain their original generic strength model.
            # Explicit mixed HYW rosters use ranged / melee / anti-cavalry / line-of-sight proxies.
            if deff:
                combatants = [g for g in units if g['count'] > 0 and g['side'] in ('attacker','defender','hostile')
                              and abs(s.chunk(g['pos'])[0]-focus[0]) <= 1 and abs(s.chunk(g['pos'])[1]-focus[1]) <= 1]
                for g in combatants:
                    if s.roster_mode:
                        opponent = projected_threat(g, combatants)
                        probability = min(.18, .00045 * opponent / max(.25, g.get('resilience', 1.0)))
                    else:
                        opponent = deff if g['side'] == 'attacker' else att
                        probability = min(.18, .00045 * opponent / max(.25, g['power']))
                    lost = sum(rng.random() < probability for _ in range(g['count']))
                    stats['combat_losses'] += lose(g, lost, rng, unit_losses)
        if tick % 15 == 0:
            emit(tick, 'capture_status', chunk=list(focus), meter=progress,
                 attackers=round(att, 2), defenders=round(deff, 2))
        if progress >= s.capture_ticks:
            breached[focus[1]][focus[0]] = True
            stats['captured_chunks'] += 1
            emit(tick, 'chunk_breached', chunk=list(focus))
            if focus == (s.core, s.core):
                winner = 'attacker_victory'
                record_frame(tick)
                break
            focus, flag = None, None
            flag_planted = False
            progress = 0
            stuck = 0
        elif not movement and not in_range:
            stuck += 1
            if stuck >= 20:
                emit(tick, 'stalled_no_progress')
                winner = 'stalled'
                record_frame(tick)
                break
        else:
            stuck = 0
        record_frame(tick)
    if winner is None:
        winner = 'timeout'
    return {
        **({'frames': frames} if frames is not None else {}),
        'scenario': s.name, 'seed': seed, 'outcome': winner, 'ticks': stats['ticks'],
        'captured_chunks': stats['captured_chunks'], 'placed_flags': sum(e['event'] == 'red_banner_placed' for e in events), 'engineered_cells': stats['engineered_cells'],
        'siege_demolitions': stats['siege_demolitions'], 'combat_losses': stats['combat_losses'],
        'nodes_expanded': stats['nodes_expanded'], 'attacker_survivors': sum(g['count'] for g in units if g['side'] == 'attacker'),
        'defender_survivors': sum(g['count'] for g in units if g['side'] == 'defender'),
        'group_losses': {g['id']: g['losses'] for g in units},
        'unit_losses': dict(sorted(unit_losses.items())),
        'remaining_rosters': {g['id']: [{'unit': u['unit'], 'role': u['role'], 'count': u['count']} for u in g.get('roster', [])]
                              for g in units if 'roster' in g},
        'regiment_roles': {g['id']: g.get('regiment_role', g['type']) for g in units},
        'events': events, 'final_terrain': tiles, 'breached': breached,
    }


def write_reports(s, results, output):
    output.mkdir(parents=True, exist_ok=True)
    columns = ['scenario', 'seed', 'outcome', 'ticks', 'captured_chunks', 'engineered_cells',
               'siege_demolitions', 'combat_losses', 'nodes_expanded', 'attacker_survivors', 'defender_survivors']
    with (output / 'runs.csv').open('w', newline='') as f:
        writer = csv.DictWriter(f, fieldnames=columns)
        writer.writeheader()
        writer.writerows({k: r[k] for k in columns} for r in results)
    counts = Counter(r['outcome'] for r in results)
    summary = {'schema': 'realmforge.siege_lab.v1', 'scenario': s.name, 'runs': len(results),
               'outcomes': dict(counts), 'mean_ticks': round(statistics.mean(r['ticks'] for r in results), 2),
               'mean_captured_chunks': round(statistics.mean(r['captured_chunks'] for r in results), 2),
               'mean_nodes_expanded': round(statistics.mean(r['nodes_expanded'] for r in results), 2),
               'mean_excess_breaches': round(statistics.mean(r['captured_chunks'] - s.radius - 1 for r in results), 2),
               'initial_force_compositions': [{'id': g['id'], 'side': g['side'], 'regiment_role': g.get('regiment_role', g['type']),
                                               'count': g['count'], 'roster': [{'unit': u['unit'], 'count': u['count']} for u in g.get('roster', [])]}
                                              for g in s.groups],
               'mean_losses_per_unit': {unit: round(statistics.mean(r['unit_losses'].get(unit, 0) for r in results), 2)
                                        for unit in sorted({key for r in results for key in r['unit_losses']})},
               'limitations': 'Scenario-authored illustrative troop stats; abstract cohorts, not Minecraft physics, real HYW combat attributes, production siege logic or BannerPath.'}
    (output / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    with (output / 'events.jsonl').open('w') as f:
        for r in results:
            for evt in r['events']:
                f.write(json.dumps({'seed': r['seed'], **evt}) + '\n')
    # Full replay of first run (including original scenario) for reproducibility.
    replay = {'scenario': s.data, 'result': results[0]}
    (output / 'replay.json').write_text(json.dumps(replay, indent=2) + '\n')
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--scenario', type=Path, required=True)
    parser.add_argument('--runs', type=int, default=1)
    parser.add_argument('--seed', type=int, default=42)
    parser.add_argument('--out', type=Path, default=Path('build/siege-lab'))
    parser.add_argument('--trace', action='store_true', help='record actual abstract cohort positions for replay (first run only)')
    args = parser.parse_args()
    if not 1 <= args.runs <= 100000:
        parser.error('runs must be 1..100000')
    s = Scenario(json.loads(args.scenario.read_text()))
    results = [simulate(s, args.seed + i, trace=args.trace and i == 0) for i in range(args.runs)]
    summary = write_reports(s, results, args.out)
    print(json.dumps(summary, indent=2))


if __name__ == '__main__':
    main()

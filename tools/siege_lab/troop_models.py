"""Editable mixed HYW/modded rosters for *abstract* strategic testing.

No stats in this module claim to reflect Hundred Years' War's real entity attributes.
A scenario author must supply the attributes for each distinct entity id.
"""
from __future__ import annotations
from collections import Counter
from copy import deepcopy
import math
import re

REGISTRY_ID = re.compile(r'^[a-z0-9_.-]+:[a-z0-9_./-]+$')
VALID_MOBILITY = {'ground', 'aquatic', 'flying'}

def number(obj, key, default, *, minimum=0, maximum=100000):
    value = obj.get(key, default)
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value) or not minimum <= value <= maximum:
        raise ValueError(f'Invalid {key}: {value}; expected finite number {minimum}..{maximum}')
    return float(value)

def load_profiles(raw):
    if not isinstance(raw, dict):
        raise ValueError('unit_profiles must be an object keyed by namespaced entity IDs')
    profiles = {}
    for name, item in raw.items():
        if not REGISTRY_ID.fullmatch(name) or not isinstance(item, dict):
            raise ValueError('invalid unit profile id or fields: ' + str(name))
        mobility = item.get('mobility', 'ground')
        if mobility not in VALID_MOBILITY:
            raise ValueError(f'{name}: invalid mobility')
        if 'role' not in item or not str(item['role']).strip():
            raise ValueError(f'{name}: role required; no guessed HYW stats')
        p = {'unit': name, 'role': str(item['role']), 'mobility': mobility}
        for key, fallback in [('power', 1), ('resilience', 1), ('speed', 1), ('capture', 1),
                              ('range_cells', 1), ('siege_damage', 0), ('anti_cavalry', 0)]:
            p[key] = number(item, key, fallback, minimum=(0.1 if key in ('resilience', 'speed') else 0))
        profiles[name] = p
    return profiles

def populate_group(group, spec, profiles):
    """Optional mixed roster format. Legacy count/power groups remain untouched."""
    if 'roster' not in spec:
        return
    if 'count' in spec:
        raise ValueError(f"{group['id']}: count must not accompany roster (it is calculated)")
    roster = spec['roster']
    if not isinstance(roster, list) or not roster:
        raise ValueError(f"{group['id']}: nonempty roster required")
    merged = Counter()
    for item in roster:
        if not isinstance(item, dict) or not REGISTRY_ID.fullmatch(str(item.get('unit', ''))):
            raise ValueError(f"{group['id']}: roster entries require namespaced unit ID")
        unit = item['unit']
        if unit not in profiles:
            raise ValueError(f'{group["id"]}: missing explicit unit_profiles entry for {unit}')
        count = item.get('count')
        if isinstance(count, bool) or not isinstance(count, int) or not 1 <= count <= 100000:
            raise ValueError(f'{group["id"]}: count must be integer 1..100000')
        merged[unit] += count
    group['roster'] = [{**deepcopy(profiles[unit]), 'count': n} for unit, n in sorted(merged.items())]
    group['regiment_role'] = spec.get('regiment_role', 'mixed')
    controller = spec.get('controller', 'custom')
    if controller not in ('npc_kingdom', 'player', 'custom'):
        raise ValueError(f"{group['id']}: controller must be npc_kingdom/player/custom")
    group['controller'] = controller
    damage_mode = spec.get('block_damage_enabled', False)
    if not isinstance(damage_mode, bool):
        raise ValueError(f"{group['id']}: block_damage_enabled must be a boolean")
    # NPC kingdoms always use native HYW demolition mode on capable weapons;
    # a custom or player-controlled regiment must opt in separately.
    group['block_damage_enabled'] = controller == 'npc_kingdom' or damage_mode
    refresh(group)

def refresh(group):
    if 'roster' not in group:
        return
    alive = [u for u in group['roster'] if u['count'] > 0]
    total = sum(u['count'] for u in alive)
    group['count'] = total
    if total == 0:
        group['power'] = 0
        return
    group['power'] = sum(u['count'] * u['power'] for u in alive) / total
    group['resilience'] = sum(u['count'] * u['resilience'] for u in alive) / total
    group['speed'] = min(u['speed'] for u in alive)
    group['mobility'] = 'ground' if any(u['mobility'] == 'ground' for u in alive) else alive[0]['mobility']
    group['capture_power'] = sum(u['count'] * u['capture'] for u in alive)
    # F4 V is a distinct terrain-damage mode; an artillery piece can fire at
    # troops while its block destruction is disabled. Do not infer block damage
    # from the artillery role or ordinary anti-personnel firepower.
    group['siege_damage'] = (sum(u['count'] * u['siege_damage'] for u in alive)
                             if group.get('block_damage_enabled', False) else 0)
    group['range_cells'] = max(u['range_cells'] for u in alive)
    group['firepower'] = sum(u['count'] * u['power'] for u in alive)
    group['anti_cavalry'] = sum(u['count'] * u['anti_cavalry'] for u in alive)
    group['is_cavalry'] = total > 0 and sum(u['count'] for u in alive if u['role'].lower() in ('cavalry', 'lancer', 'mounted_archer', 'mounted_gunner')) >= total / 2

def lose(group, losses, rng, ledger):
    """Apply deterministic weighted casualties to an actual mixed cohort roster."""
    if losses <= 0 or group['count'] <= 0:
        return 0
    target = min(group['count'], int(losses))
    if 'roster' not in group:
        group['count'] -= target
    else:
        for _ in range(target):
            weighted = [(u, u['count'] / u['resilience']) for u in group['roster'] if u['count']]
            total = sum(w for _, w in weighted)
            shot = rng.random() * total
            selected = weighted[-1][0]
            for unit, weight in weighted:
                shot -= weight
                if shot < 0:
                    selected = unit
                    break
            selected['count'] -= 1
            ledger[selected['unit']] += 1
        refresh(group)
    group['losses'] += target
    return target

def control_strength(group):
    return group.get('capture_power', group['count'] * group['power'])

def effective_range(group):
    return group.get('range_cells', 1)

def effective_firepower(group):
    return group.get('firepower', group['count'] * group['power'])

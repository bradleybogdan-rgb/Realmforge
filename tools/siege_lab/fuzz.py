#!/usr/bin/env python3
"""Generate deterministic adversarial siege scenes, then run the same replayable lab."""
import argparse
import json
import random
from pathlib import Path
from siege_lab import Scenario, simulate, write_reports


def generate(seed, radius=12, scale=2):
    rng = random.Random(seed)
    side = (2 * radius + 1) * scale
    center = side // 2
    terrain = []
    styles = ['maze', 'ring', 'crossfire', 'moat', 'broken_ground', 'scatter', 'sealed']
    style = styles[seed % len(styles)]
    if style in ('ring', 'crossfire', 'sealed'):
        for radius_cells in (7, 13):
            if radius_cells >= center - 2:
                continue
            terrain.append({'type':'wall', 'shape':'perimeter',
                            'from':[center-radius_cells, center-radius_cells],
                            'to':[center+radius_cells, center+radius_cells]})
    if style == 'moat':
        r = min(8, center-2)
        terrain.append({'type':'lava', 'shape':'perimeter',
                        'from':[center-r, center-r], 'to':[center+r, center+r]})
    if style == 'sealed':
        r = min(4, center-2)
        terrain.append({'type':'unbreakable', 'shape':'perimeter',
                        'from':[center-r, center-r], 'to':[center+r, center+r]})
    if style in ('maze', 'broken_ground'):
        for i in range(4):
            z = rng.randint(5, side-6)
            x1 = rng.randint(1, side//3)
            x2 = rng.randint(2*side//3, side-2)
            terrain.append({'type':rng.choice(['wall','pit','lava']), 'from':[x1,z], 'to':[x2,z+1]})
    for i in range(8):
        x = rng.randint(4, side - 5); z = rng.randint(4, side - 5)
        k = rng.choices(['wall','pit','lava','water','trap','ground'], [3,2,1,1,2,1])[0]
        terrain.append({'type':k,'shape':'circle','center':[x,z],'radius':rng.randint(1,3)})
    for i in range(3):
        x = rng.randint(0, side-1); z = rng.randint(0, side-1)
        terrain.append({'type':'ground','at':[x,z]})
    units = [
        {'id':'assault','side':'attacker','type':rng.choice(['infantry','undead','cavalry']),
         'count':rng.randint(50,160),'power':rng.uniform(0.8,1.5),'at':[center,side-1]},
        {'id':'attack-support','side':'attacker','type':'archer',
         'count':rng.randint(10,90),'power':rng.uniform(0.6,1.3),'at':[min(side-1,center+4),side-1]},
        {'id':'garrison','side':'defender','type':rng.choice(['knight','archer','militia']),
         'count':rng.randint(20,90),'power':rng.uniform(0.6,1.7),
         'behavior':rng.choice(['hold','intercept']), 'at':[center,center]},
        {'id':'patrol','side':'defender','type':'patrol',
         'count':rng.randint(10,80),'power':rng.uniform(0.6,1.3),
         'behavior':'intercept','at':[center//2,center//2]},
        {'id':'wild-mobs','side':'hostile','type':rng.choice(['zombie','spider','pillager']),
         'count':rng.randint(1,30),'power':rng.uniform(0.4,1.1),
         'at':[rng.randint(0,side-1),rng.randint(0,side-1)]},
    ]
    return {'name':f'fuzz_{style}_{seed}', 'claim_radius':radius,'cells_per_chunk':scale,
            'max_ticks':1000,'capture_ticks':8, 'terrain':terrain,
            'engineering_budget':rng.randint(10,90),
            'siege_weapon_budget':rng.randint(0,50),'groups':units}


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--seeds',type=int,default=20)
    ap.add_argument('--start-seed',type=int,default=1)
    ap.add_argument('--radius',type=int,default=12)
    ap.add_argument('--scale',type=int,default=2)
    ap.add_argument('--out',type=Path,default=Path('build/siege-lab/fuzz'))
    args = ap.parse_args()
    args.out.mkdir(parents=True,exist_ok=True)
    all_results=[]
    for seed in range(args.start_seed,args.start_seed+args.seeds):
        scene=generate(seed,args.radius,args.scale)
        s=Scenario(scene)
        r=simulate(s,seed)
        all_results.append({k:v for k,v in r.items() if k not in ('events','final_terrain','breached')})
        if r['outcome'] != 'attacker_victory':
            failure=args.out/'failures'/str(seed)
            write_reports(s,[r],failure)
    from collections import Counter
    summary={'schema':'realmforge.siege_lab.fuzz.v1','seeds':args.seeds,
             'outcomes':dict(Counter(r['outcome'] for r in all_results)),
             'failures_saved':sum(r['outcome']!='attacker_victory' for r in all_results)}
    (args.out/'summary.json').write_text(json.dumps(summary,indent=2)+'\n')
    (args.out/'runs.json').write_text(json.dumps(all_results,indent=2)+'\n')
    print(json.dumps(summary,indent=2))

if __name__=='__main__':
    main()

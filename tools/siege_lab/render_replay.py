#!/usr/bin/env python3
"""Produce a portable standalone HTML visualizer for siege-lab --trace replays."""
import argparse
import json
from pathlib import Path
from siege_lab import Scenario


def build(paths, template):
    data = []
    for path in paths:
        replay = json.loads(Path(path).read_text())
        scenario, result = replay['scenario'], replay['result']
        if not result.get('frames'):
            raise ValueError(f'{path}: no tick-by-tick frames; rerun with --trace')
        replay['initial_terrain'] = Scenario(scenario).tiles
        data.append(replay)
    payload = json.dumps(data, separators=(',', ':'), ensure_ascii=True).replace('<', '\\u003c')
    if template.count('__REPLAYS_JSON__') != 1:
        raise ValueError('template marker mismatch')
    return template.replace('__REPLAYS_JSON__', payload)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('replays', type=Path, nargs='+', help='one or more replay.json files generated with --trace')
    parser.add_argument('--out', type=Path, required=True)
    args = parser.parse_args()
    template = (Path(__file__).parent / 'viewer' / 'replay_template.html').read_text()
    html = build(args.replays, template)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(html)
    print(f'Created {args.out} ({len(args.replays)} scenarios)')

if __name__ == '__main__':
    main()

#!/usr/bin/env python3
"""Byte-accurate, dependency-free validation for the bundled Riverstone NBT holds.

Run from anywhere: python tools/audit_riverstone_holds.py [repository-root]
"""
from __future__ import annotations

import gzip
import hashlib
import struct
import sys
from pathlib import Path

STRUCTURES = Path('src/main/resources/data/bannerclaim/structure')
# Dimensions are [X,Y,Z]. Level 3 has 24 basement layers; Level 4 has none.
EXPECTED = {
    'bannerclaim_riverstone_tier1_outpost.nbt': ((41, 24, 41), (14, 7, 13), 6728,
        '90fbf305a9bd3e96db1402d7aa02eb315a19c1ac11c56e0d96db917f3a499fb6'),
    'bannerclaim_riverstone_tier2_fort.nbt': ((129, 56, 129), (59, 3, 40), 82082,
        'ba53db4438ba288af6857dd4f8dc1418f30c34f6853aafb00a13229ad75ea85c'),
    'bannerclaim_riverstone_tier3_keep.nbt': ((149, 96, 149), (74, 25, 74), 180441,
        '083d38215ca2a4f893ed8adaa4fa0e68124bbccbc9e8b45b3231a839dd518ef9'),
    'bannerclaim_riverstone_tier4_castle.nbt': ((209, 104, 209), (104, 1, 104), 396940,
        '9bf17f2cd09a40bbad6618c9594f16e6baefb7347fe6e21cd5875fa0c2e4677a'),
}

def int_array(data: bytes, name: str) -> tuple[int, ...]:
    label = name.encode('ascii')
    needle = b'\x0b' + struct.pack('>H', len(label)) + label
    pos = data.find(needle)
    if pos < 0:
        raise ValueError(f'Missing NBT int-array {name}')
    start = pos + len(needle)
    length = struct.unpack_from('>I', data, start)[0]
    if length != 3:
        raise ValueError(f'Unexpected {name} array length {length}')
    return struct.unpack_from('>iii', data, start + 4)

def compound_list_size(data: bytes, name: str) -> int:
    label = name.encode('ascii')
    needle = b'\x09' + struct.pack('>H', len(label)) + label + b'\x0a'
    pos = data.find(needle)
    if pos < 0:
        raise ValueError(f'Missing compound list {name}')
    return struct.unpack_from('>I', data, pos + len(needle))[0]

def audit(root: Path) -> int:
    failed = False
    for filename, (size, core, blocks, checksum) in EXPECTED.items():
        path = root / STRUCTURES / filename
        try:
            raw = path.read_bytes()
            actual_sha = hashlib.sha256(raw).hexdigest()
            if actual_sha != checksum:
                raise ValueError(f'SHA-256 mismatch: {actual_sha}')
            decoded = gzip.decompress(raw)
            observed_size = int_array(decoded, 'size')
            observed_core = int_array(decoded, 'bannerclaimCore')
            observed_count = compound_list_size(decoded, 'blocks')
            if (observed_size, observed_core, observed_count) != (size, core, blocks):
                raise ValueError(f'Metadata mismatch: {observed_size}, {observed_core}, {observed_count}')
            print(f'PASS {filename}: {size} core={core} storedBlocks={blocks}')
        except (OSError, EOFError, ValueError, struct.error) as exc:
            print(f'FAIL {filename}: {exc}', file=sys.stderr)
            failed = True
    return 1 if failed else 0

if __name__ == '__main__':
    repo = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent
    sys.exit(audit(repo))
#!/usr/bin/env python3
"""Bundle captured Banner Claims regiment LODs into this mod's JAR resources.

Usage:
  python tools/package_regiment_lods.py "C:/.../Minecraft/Instances/Test/bannerclaim-lod-export"
  python tools/package_regiment_lods.py "C:/.../Minecraft/Instances/Test/config/bannerclaim-regiment-lods"

After import, run ./gradlew build. The bundled files will survive version updates
when copied into the corresponding resources path of a future source tree.
"""
from pathlib import Path
import argparse, shutil, sys

root=Path(__file__).resolve().parent.parent
assets=root/'src/main/resources/assets/bannerclaim/regiment_lod_library'
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('cache',type=Path,help='Export folder or config/bannerclaim-regiment-lods directory')
args=parser.parse_args()
src=args.cache
if (src/'assets/bannerclaim/regiment_lod_library').is_dir():
    src=src/'assets/bannerclaim/regiment_lod_library'
if not (src/'index.properties').is_file():
    parser.error(f'Missing sprite manifest: {src / "index.properties"}')
assets.mkdir(parents=True,exist_ok=True)
count=0
for f in src.glob('*.png'):
    if not f.is_file():continue
    shutil.copy2(f,assets/f.name);count+=1
# One export folder contains the complete merged index (bundled + local).
# Imported PNG files are merged with the existing asset directory.
if (src/'index.properties').resolve() != (assets/'index.properties').resolve():
    shutil.copy2(src/'index.properties',assets/'index.properties')
print(f'Bundled {count} PNG captures into {assets}')
print('Build with gradlew build. Keep these assets in future source versions.')

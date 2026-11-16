#!/usr/bin/env python3
"""Fetch the optional compile APIs pinned for the Realmforge v25.4 build."""

from hashlib import sha256
from io import BytesIO
from pathlib import Path
from urllib.parse import quote
from urllib.request import urlopen
from zipfile import ZipFile


DEPENDENCIES = (
    ("9539/454", "DragonSurvival-1.21.1-v2.0.74-09.11.2026-all.jar",
     "a9acbb500a98087cbaf2ad545eeecc4f0fdc6d33f893bd564374a183bfbc75a2"),
    ("8893/490", "geckolib-neoforge-1.21.1-4.9.3.jar",
     "20a1995e4074f387ff549e2c57ea79dd7d41ee83c6afb9dd6a6e840e592d1c47"),
    ("8780/227", "lambdynamiclights-4.8.11+1.21.1.jar",
     "913b0358b1031828f1e060ea0ee361232dc2a1c82464f488a0a920739ce7c763"),
)
LIGHTING_WRAPPER = "META-INF/jars/lambdynamiclights-4.8.11+1.21.1-neoforge.jar"
LIGHTING_API = "lambdynamiclights-api-4.8.11+1.21.1-mojmap.jar"
LIGHTING_API_SHA256 = "b5f2224f1c0a5dd3d94009bd4d559e7560b5acc80d68525f10482d1b2dd25c18"


def main() -> None:
    destination = Path(__file__).resolve().parents[1] / "libs"
    destination.mkdir(exist_ok=True)
    for file_id, name, expected in DEPENDENCIES:
        path = destination / name
        if path.is_file() and sha256(path.read_bytes()).hexdigest() == expected:
            continue
        with urlopen(f"https://edge.forgecdn.net/files/{file_id}/{quote(name)}", timeout=60) as response:
            content = response.read()
        if sha256(content).hexdigest() != expected:
            raise SystemExit(f"Checksum mismatch for {name}")
        path.write_bytes(content)
        print(f"Verified {name}")

    with ZipFile(destination / DEPENDENCIES[-1][1]) as lighting:
        with ZipFile(BytesIO(lighting.read(LIGHTING_WRAPPER))) as neoforge:
            api = neoforge.read(f"META-INF/jars/{LIGHTING_API}")
    if sha256(api).hexdigest() != LIGHTING_API_SHA256:
        raise SystemExit(f"Checksum mismatch for {LIGHTING_API}")
    (destination / LIGHTING_API).write_bytes(api)
    print(f"Verified {LIGHTING_API}")


if __name__ == "__main__":
    main()

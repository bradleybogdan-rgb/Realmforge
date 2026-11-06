#!/usr/bin/env python3
"""Embed an in-game Banner Claims UI Studio export in a NEW distributable mod JAR.

Usage:
  python tools/embed_ui_pack_into_mod.py \
      build/libs/bannerclaim-VERSION.jar \
      /path/to/BannerClaims-UI-Studio-1.21.1.zip \
      /path/to/bannerclaim-custom-ui.jar

The mod must be closed when replacing the installed JAR. This script never
rewrites the running JAR. Layout stays client-side and gameplay code unchanged.
"""
from __future__ import annotations
import sys
import zipfile
from pathlib import Path


def embed(original: Path, pack: Path, out: Path) -> None:
    original, pack, out = map(Path, (original, pack, out))
    if original.resolve() == out.resolve():
        raise ValueError("Choose a different output JAR; never overwrite your existing build")
    with zipfile.ZipFile(original) as jar, zipfile.ZipFile(pack) as assets:
        if jar.testzip() is not None or assets.testzip() is not None:
            raise ValueError("One of the input ZIP/JAR files failed its checksum check")
        jar_names = set(jar.namelist())
        if "META-INF/neoforge.mods.toml" not in jar_names and "META-INF/mods.toml" not in jar_names:
            raise ValueError("Input does not look like a NeoForge mod JAR")
        manifest = next((jar.read(m) for m in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml") if m in jar_names), b"")
        if b"bannerclaim" not in manifest.lower():
            raise ValueError("Input JAR is not Banner Claims")
        signatures = [p for p in jar_names if p.startswith("META-INF/") and p.upper().endswith((".RSA", ".DSA", ".SF"))]
        if signatures:
            raise ValueError("This JAR is signed; resource replacement would invalidate its signature")
        staged = {}
        for name in assets.namelist():
            if name.startswith("assets/bannerclaim/") and not name.endswith("/"):
                if ".." in Path(name).parts:
                    raise ValueError("Unsafe path inside UI export")
                staged[name] = assets.read(name)
        if "assets/bannerclaim/ui/default-layout.json" not in staged:
            raise ValueError("The export has no default-layout.json")
        out.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(out, "w") as result:
            for item in jar.infolist():
                if item.filename not in staged:
                    result.writestr(item, jar.read(item.filename))
            for name, payload in staged.items():
                result.writestr(name, payload, compress_type=zipfile.ZIP_DEFLATED)
    print(f"Wrote Banner Claims custom UI JAR: {out}")

if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit("Usage: python embed_ui_pack_into_mod.py input-bannerclaim.jar exported-ui.zip output-custom-bannerclaim.jar")
    embed(Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]))

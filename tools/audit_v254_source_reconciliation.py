#!/usr/bin/env python3
"""Read-only inventory gate: compare a Realmforge compiled JAR with its Java source.

Usage:
  python tools/audit_v254_source_reconciliation.py path/to/Realmforge-v25.4.jar . --strict
  python tools/audit_v254_source_reconciliation.py path/to/Realmforge-v25.4.jar . --json report.json

Matching file names and resources is necessary, NOT proof of binary equivalence.
Requires only Python 3.10+ standard library. Does not modify world saves or code.
"""
import argparse
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

PAIRS = {
    1: ("bannerclaim_demon_tier1_outpost.nbt", "bannerclaim_riverstone_tier1_outpost.nbt"),
    2: ("bannerclaim_demon_tier2_fort.nbt", "bannerclaim_riverstone_tier2_fort.nbt"),
    3: ("bannerclaim_demon_tier3_castle.nbt", "bannerclaim_riverstone_tier3_keep.nbt"),
    4: ("bannerclaim_demon_tier4_citadel.nbt", "bannerclaim_riverstone_tier4_castle.nbt"),
}
CULTURES = ("demon", "desert_sultanate", "dwarven", "elvish",
            "orcish", "rohan", "undead", "woodland_ranger")

def extract_version(toml):
    found = re.search(r'^version\s*=\s*"([^"]+)"', toml, re.MULTILINE)
    return found.group(1) if found else "UNKNOWN"

def source_version(root):
    props = root / "gradle.properties"
    if not props.exists():
        return "UNKNOWN"
    found = re.search(r'^mod_version\s*=\s*(\S+)',
                      props.read_text(encoding="utf-8"), re.MULTILINE)
    return found.group(1) if found else "UNKNOWN"

def compare(jar_path, root):
    java = root / "src/main/java"
    resources = root / "src/main/resources"
    if not java.is_dir() or not resources.is_dir():
        raise ValueError("Expected Realmforge root with src/main/java and src/main/resources")
    with jar_path.open("rb") as f:
        jar_hash = hashlib.file_digest(f, "sha256").hexdigest()
    with zipfile.ZipFile(jar_path) as jar:
        names = set(jar.namelist())
        classes = {n[:-6] for n in names if n.endswith(".class") and "$" not in n
                   and (n.startswith("com/bannerclaim/") or n.startswith("dev/bannerpath/"))}
        source = {p.relative_to(java).as_posix()[:-5] for p in java.rglob("*.java")}
        binary_version = extract_version(
            jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        holds = []
        for tier, (jar_name, src_name) in PAIRS.items():
            jar_key = "data/bannerclaim/structure/" + jar_name
            src_path = resources / "data/bannerclaim/structure" / src_name
            jar_bytes = jar.read(jar_key) if jar_key in names else None
            src_bytes = src_path.read_bytes() if src_path.is_file() else None
            family = []
            if jar_bytes is not None:
                suffix = jar_name[len("bannerclaim_demon_"):]
                for culture in CULTURES:
                    path = "data/bannerclaim/structure/bannerclaim_" + culture + "_" + suffix
                    family.append(path in names and jar.read(path) == jar_bytes)
            holds.append({
                "tier": tier, "binary_resource": jar_key,
                "source_resource": src_path.relative_to(root).as_posix(),
                "binary_sha256": hashlib.sha256(jar_bytes).hexdigest() if jar_bytes else None,
                "source_sha256": hashlib.sha256(src_bytes).hexdigest() if src_bytes else None,
                "byte_identical": jar_bytes is not None and src_bytes is not None
                                  and jar_bytes == src_bytes,
                "eight_cultures_identical": len(family) == 8 and all(family),
            })
        missing = sorted(classes - source)
        extra = sorted(source - classes)
        version = source_version(root)
        gate = not missing and not extra and binary_version == version and all(
            h["byte_identical"] and h["eight_cultures_identical"] for h in holds)
        return {
            "jar": str(jar_path), "jar_sha256": jar_hash,
            "jar_mod_version": binary_version, "source_mod_version": version,
            "compiled_top_level_classes": len(classes), "authored_java_paths": len(source),
            "missing_java_sources": [p + ".java" for p in missing],
            "source_classes_absent_in_jar": [p + ".java" for p in extra],
            "riverstone": holds, "inventory_gate_passes": gate,
            "caveats": [
                "Matching Java filenames does not prove method behavior or bytecode parity.",
                "Source-only classes can be intentional; never delete them automatically.",
                "This gate does not run Gradle, validate saves, or test in-game features."
            ],
        }

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("source", type=Path)
    parser.add_argument("--json", dest="json_path", type=Path)
    parser.add_argument("--strict", action="store_true")
    args = parser.parse_args()
    try:
        result = compare(args.jar, args.source)
    except (OSError, ValueError, KeyError, zipfile.BadZipFile) as err:
        parser.exit(2, "Cannot audit: " + str(err) + "\n")
    if args.json_path:
        args.json_path.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print("Realmforge JAR SHA256:", result["jar_sha256"])
    print("Binary/source versions:", result["jar_mod_version"], "/", result["source_mod_version"])
    print("Compiled top-level classes:", result["compiled_top_level_classes"])
    print("Missing source files:", len(result["missing_java_sources"]))
    for name in result["missing_java_sources"]:
        print("  BINARY ONLY:", name)
    print("Source-only classes:", len(result["source_classes_absent_in_jar"]))
    for name in result["source_classes_absent_in_jar"]:
        print("  SOURCE ONLY:", name)
    for hold in result["riverstone"]:
        print("Riverstone tier", hold["tier"],
              "EXACT MATCH" if hold["byte_identical"] else "MISMATCH",
              "eight-culture parity:", hold["eight_cultures_identical"])
    print("Inventory release gate:", "PASS" if result["inventory_gate_passes"] else "BLOCKED")
    if args.strict and not result["inventory_gate_passes"]:
        sys.exit(1)

if __name__ == "__main__":
    main()

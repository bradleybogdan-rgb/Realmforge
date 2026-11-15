#!/usr/bin/env python3
"""Require a per-change record whenever a pull request changes the actual mod.

Usage: python3 tools/verify_source_change_record.py --base origin/main
Does not substitute for review, NeoForge compilation, or in-game testing.
"""
from __future__ import annotations
import argparse
from pathlib import Path
import re
import subprocess
import sys

CORE_PREFIXES = (
    "src/main/",
    "src/generated/",
    "src/audit/",
    "src/test/",
)
CORE_FILES = {"build.gradle", "gradle.properties", "settings.gradle", "gradlew", "gradlew.bat"}
REQUIRED_SECTIONS = (
    "Intent / requested behavior",
    "Before and after",
    "Files and systems touched",
    "Save and network compatibility",
    "Tests and results",
    "Artifact provenance",
    "Rollback / removal",
)


def changed_files(base: str) -> list[str]:
    command = ["git", "diff", "--name-only", "--diff-filter=ACMR", "-z", base + "...HEAD"]
    result = subprocess.run(command, check=True, capture_output=True)
    return [path.decode("utf-8", errors="replace") for path in result.stdout.split(b"\0") if path]


def check(base: str) -> int:
    try:
        changed = changed_files(base)
    except subprocess.CalledProcessError as error:
        print("FAIL: unable to examine Git diff against", base, file=sys.stderr)
        print(error.stderr.decode("utf-8", errors="replace"), file=sys.stderr)
        return 2
    production = [p for p in changed if p.startswith(CORE_PREFIXES) or p in CORE_FILES]
    if not production:
        print("PASS: no production source/build files changed; archival or docs-only PR")
        return 0
    records = [p for p in changed if re.fullmatch(r"docs/change-records/\d{4}-\d{2}-\d{2}-[a-z0-9-]+\.md", p)]
    if not records:
        print("FAIL: production changes have no dated docs/change-records/YYYY-MM-DD-feature.md")
        for p in production: print("  source:", p)
        return 1
    for record in records:
        body = Path(record)
        if not body.is_file():
            print("FAIL: missing change record", record)
            return 1
        headings = {m.strip().casefold() for m in re.findall(r"^##\s+(.+)$", body.read_text(encoding="utf-8"), re.M)}
        missing = [m for m in REQUIRED_SECTIONS if m.casefold() not in headings]
        if missing:
            print("FAIL:", record, "lacks sections:", ", ".join(missing))
            return 1
    print(f"PASS: {len(production)} production files covered by {len(records)} dated change record(s)")
    return 0


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", required=True, help="Git merge-base ref (e.g. origin/main)")
    options = parser.parse_args()
    raise SystemExit(check(options.base))

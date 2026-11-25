#!/usr/bin/env python3
import re
import sys
from pathlib import Path

source_path = Path("src/main/java/com/bannerclaim/PatrolManager.java")
if not source_path.is_file():
    print(f"missing source: {source_path}", file=sys.stderr)
    raise SystemExit(2)
source = source_path.read_text(encoding="utf-8")
mutation = re.compile(r"(?P<state>\\b[A-Za-z_]\\w*)\\.patrols\\.(?:add|remove)\\([^;\\n]*\\);")
matches = list(mutation.finditer(source))
if not matches:
    print("no patrol roster mutations found", file=sys.stderr)
    raise SystemExit(2)
errors = []
for match in matches:
    expected = f"{match.group('state')}.targetIndex.invalidate();"
    tail = source[match.end():match.end() + 120]
    if not tail.lstrip().startswith(expected):
        errors.append(f"line {source.count(chr(10), 0, match.start()) + 1}: expected {expected} immediately after roster mutation")
if errors:
    print("\\n".join(errors), file=sys.stderr)
    raise SystemExit(1)
print(f"Target-index roster invalidation audit passed: {len(matches)} mutation sites")

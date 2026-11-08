#!/usr/bin/env python3
"""Check the standalone physical replay viewer's executable JavaScript syntax.

The trace JSON is injected only by render_trace.py. This check operates on the
source template; it cannot manufacture data or claim a real HYW GameTest ran.
"""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

template = Path(__file__).with_name("viewer_template.html")
source = template.read_text(encoding="utf-8")
scripts = re.findall(r"<script(?:\\s[^>]*)?>(.*?)</script>", source, re.S | re.I)
executable = [script for script in scripts if "'use strict';" in script]
if len(executable) != 1:
    raise SystemExit(f"expected one executable viewer script, found {len(executable)}")
script = executable[0]
for required in (
    "regiment_id",
    "regiment_name",
    "groupRoster(",
    "renderEntities(",
    "expandedGroups",
    'aria-expanded',
    "regimentTroops",
):
    if required not in source:
        raise SystemExit(f"missing physical viewer accordion/roster feature: {required}")
with tempfile.TemporaryDirectory() as directory:
    program = Path(directory) / "physical_viewer.js"
    program.write_text(script, encoding="utf-8")
    result = subprocess.run(["node", "--check", str(program)], text=True, capture_output=True)
    if result.returncode:
        print(result.stdout + result.stderr, file=sys.stderr)
        raise SystemExit(result.returncode)
print("Physical viewer JavaScript syntax passed; verified regiment accordion hooks present.")

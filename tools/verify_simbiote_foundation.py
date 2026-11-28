#!/usr/bin/env python3
"""Bounded source consistency audit for the initial Simbiote integration.

Static only: it is NOT a substitute for Java 21 NeoForge compilation or in-world tests.
"""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "src/main"
JAVA = SRC / "java/com/bannerclaim"
WEB = SRC / "resources/assets/bannerclaim/web-ledger"

def read(path: Path) -> str:
    assert path.is_file(), f"Missing file: {path}"
    return path.read_text(encoding="utf-8")

design = read(JAVA / "ascendancy/simbiote/SimbioteDesign.java")
runtime = read(JAVA / "ascendancy/simbiote/Simbiote.java")
ledger = read(WEB / "simbiote-ledger.js")
css = read(WEB / "simbiote-ledger.css")
page = read(WEB / "index.html")
script = read(WEB / "ledger.js")
bridge = read(JAVA / "LedgerWebBridge.java")
wheel = read(JAVA / "ascendancy/client/WheelModel.java")
command = read(JAVA / "ascendancy/command/AscendancyCommands.java")
integration = read(JAVA / "ascendancy/Ascendancy.java")
progress = read(JAVA / "ascendancy/progression/Progress.java")
catalog = read(JAVA / "ascendancy/ClassCatalog.java")
callings = read(WEB / "callings.js")

assert len(re.findall(r'\bnew Path\(', design)) == 5, "Require exactly five Ascendancies"
assert len(re.findall(r'\bskill\("[a-z_]+"', design)) == 25, "Require 25 authored future skill concepts"
for path in ("chimera", "skinthief", "virophage", "the_extruded", "the_unbound"):
    assert f'new Path("{path}"' in design, f"Missing Simbiote specialization: {path}"
for ability in ("carapace", "talons", "tendril", "creep", "retract", "recover"):
    assert f'"simbiote_{ability}"' in wheel, f"Wheel missing {ability}"
    assert f"'{ability}'" in ledger or f'"{ability}"' in ledger, f"Ledger action missing {ability}"
    assert f'"{ability}"' in runtime, f"Server operation missing {ability}"
assert "renderSimbioteLedger()" in script and "renderSimbioteLedger()" in ledger
assert '"/simbiote-ledger.js"' in bridge and '"/simbiote-ledger.css"' in bridge
assert 'href="simbiote-ledger.css"' in page and 'src="simbiote-ledger.js"' in page
assert 'state.add("simbiote"' in bridge and 'operation.equals("simbiote")' in bridge
assert '"simbiote".equals(primary)' in progress, "Prevent phantom generic unlocks"
assert 'SKILLS.put("simbiote",List.of())' in catalog, "No purchasable placeholders"
assert "Simbiote.tick(player);" in integration
assert "Simbiote.mitigate(" in integration and "Simbiote.strike(" in integration
assert "Simbiote.clearTransient(player);" in integration
assert "Simbiote.manage(" in command
assert "id:'simbiote'" in callings and "one will" in callings
for forbidden in (".setBlock(", ".destroyBlock(", ".setBlockAndUpdate(", "TicketType."):
    assert forbidden not in runtime, f"No world edit / chunk ticket permitted: {forbidden}"
assert "12 second duration" in ledger, "Surface creep timer must be disclosed"
assert "not implemented" in ledger, "Unimplemented features must be labelled"
assert "prefers-reduced-motion" in css, "Support motion accessibility"
print("Simbiote foundation source consistency: PASS (5 paths, 25 concepts, 6 starter abilities, authenticated Ledger routing).")
print("Reminder: Java compilation and actual Minecraft gameplay remain UNVERIFIED by this static audit.")

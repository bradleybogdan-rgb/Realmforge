#!/usr/bin/env python3
"""Static verification for the Simbiote evolutionary milestone II.

Do not mistake source consistency for a successful Java 21 build or in-game test.
"""
from pathlib import Path
import re

ROOT=Path(__file__).resolve().parents[1]
JAVA=ROOT/"src/main/java/com/bannerclaim"
WEB=ROOT/"src/main/resources/assets/bannerclaim/web-ledger"

def source(path):
    assert path.exists(), f"Missing Simbiote source: {path}"
    return path.read_text(encoding="utf-8")

rules=source(JAVA/"ascendancy/simbiote/SimbioteSkillRules.java")
research=source(JAVA/"ascendancy/simbiote/SimbioteResearch.java")
runtime=source(JAVA/"ascendancy/simbiote/SimbioteSkillsRuntime.java")
tertiaries=source(JAVA/"ascendancy/simbiote/SimbioteTertiaryDesign.java")
caller=source(JAVA/"ascendancy/simbiote/Simbiote.java")
asc=source(JAVA/"ascendancy/Ascendancy.java")
wheel=source(JAVA/"ascendancy/client/WheelModel.java")
cmd=source(JAVA/"ascendancy/command/AscendancyCommands.java")
bridge=source(JAVA/"LedgerWebBridge.java")
ui=source(WEB/"simbiote-ledger.js")
css=source(WEB/"simbiote-ledger.css")

skills=re.findall(r'new Skill\("([a-z_]+)","[^"]+","([a-z_]+)"',rules)
assert len(skills)==5 and len(set(skills))==5,"Exactly five first-path skills required"
paths={"chimera","skinthief","virophage","the_extruded","the_unbound"}
assert set(path for _,path in skills)==paths
modes=re.findall(r'\bmode\("([a-z_]+)","[^"]+","[^"]+"\)',rules)
assert len(modes)==15,"Expected three distinct behavioral modes per first skill"
assert len(set(modes))==15, "Use distinct names for first-skill modes"
tracks=re.findall(r'new Family\("([a-z_]+)","([a-z_]+)",List\.of\(',tertiaries)
assert len(tracks)==15 and len(set(tracks))==15,"Expected 15 unique tertiary families"
assert len(re.findall(r'\bt\("[a-z_]+"',tertiaries))==90,"Expected 90 individually authored tertiary designs"
for skill,_ in skills:
    assert f'case "{skill}"' in runtime, f"Skill has no gameplay runtime: {skill}"
    assert f'"simbiote_{skill}"' in wheel,f"Skill missing from unified wheel: {skill}"
    assert f'operation:\x27integrate\x27' in ui
for op in ("observe","weave_begin","weave_rotate","weave_seal","evolve","integrate"):
    assert f'"{op}".equals(operation)' in caller, f"Missing server action: {op}"
    assert f"operation:'{op}'" in ui, f"Missing Ledger action: {op}"
assert 'completed.contains(sample)' in research and 'completed.add(sample)' in research
assert 'strings(tag(player),"completed").size()>=2' in research
assert '!SimbioteResearch.canEvolve(player)' in caller
assert 'player.hasLineOfSight(entity)' in research and 'entity instanceof Enemy' in runtime
assert 'if(!(target instanceof Enemy)' in runtime,"Do not apply invasive effects to players or passive wildlife"
assert 'player.teleportTo(' not in runtime,"Slipform must remain on normal movement collision"
assert 'state.add("simbioteSkillNodes"' in bridge
assert 'state.add("simbioteTertiaryDesign"' in bridge
assert 'state.add("simbioteResearch"' in bridge
assert 'SimbioteSkillsRuntime.onMelee(attacker,victim)' in asc
assert 'SimbioteSkillsRuntime.tick(player)' in asc
assert 'getString(ctx,"value")' in cmd or 'StringArgumentType.getString(ctx,"value")' in cmd
assert 'DESIGN ONLY · NOT PURCHASABLE' in ui
assert 'prefers-reduced-motion' in css
print("Simbiote milestone II static audit: PASS.")
print("Verified: five initial skills, 15 modes, 90 authored tertiary concepts, one real research minigame, server-side choice and purchase gates.")
print("Not verified: Java compilation, in-game mechanics, custom models, the other 20 skills or any tertiary runtime.")

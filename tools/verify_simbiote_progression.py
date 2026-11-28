#!/usr/bin/env python3
"""Static verification for the Simbiote evolutionary milestones II–VI.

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
second=source(JAVA/"ascendancy/simbiote/SimbioteSecondSkills.java")
third=source(JAVA/"ascendancy/simbiote/SimbioteThirdSkills.java")
fourth=source(JAVA/"ascendancy/simbiote/SimbioteFourthSkills.java")
ultimate=source(JAVA/"ascendancy/simbiote/SimbioteUltimateSkills.java")
mimic=source(JAVA/"ascendancy/simbiote/SimbioteMimicryCalibration.java")
invasion=source(JAVA/"ascendancy/simbiote/SimbioteInvasion.java")
recon=source(JAVA/"ascendancy/simbiote/SimbioteReconstruction.java")
stabilization=source(JAVA/"ascendancy/simbiote/SimbioteStabilization.java")
tertiaries=source(JAVA/"ascendancy/simbiote/SimbioteTertiaryDesign.java")
caller=source(JAVA/"ascendancy/simbiote/Simbiote.java")
asc=source(JAVA/"ascendancy/Ascendancy.java")
wheel=source(JAVA/"ascendancy/client/WheelModel.java")
cmd=source(JAVA/"ascendancy/command/AscendancyCommands.java")
bridge=source(JAVA/"LedgerWebBridge.java")
ui=source(WEB/"simbiote-ledger.js")
css=source(WEB/"simbiote-ledger.css")

skills=re.findall(r'new Skill\("([a-z_]+)","[^"]+","([a-z_]+)"',rules)
assert len(skills)==25 and len(set(skills))==25,"Require 25 unique implemented skills"
paths={"chimera","skinthief","virophage","the_extruded","the_unbound"}
assert set(path for _,path in skills)==paths
assert all(sum(1 for _,given in skills if given==p)==5 for p in paths), "Exactly five implemented skills per path"
modes=re.findall(r'\bmode\("([a-z_]+)","[^"]+","[^"]+"\)',rules)
assert len(modes)==75,"Expected 75 behavioral modes across twenty-five implemented skills"
assert len(set(modes))==75, "Use distinct names for implemented skill modes"
tracks=re.findall(r'new Family\("([a-z_]+)","([a-z_]+)",List\.of\(',tertiaries)
assert len(tracks)==75 and len(set(tracks))==75,"Expected 75 unique tertiary families"
assert len(re.findall(r'\bt\("[a-z_]+"',tertiaries))==450,"Expected 450 individually authored tertiary designs"
for skill,_ in skills:
    assert any(f'case "{skill}"' in body for body in (runtime,second,third,fourth,ultimate)), f"Skill has no gameplay runtime: {skill}"
    assert f'"simbiote_{skill}"' in wheel,f"Skill missing from unified wheel: {skill}"
    assert "operation:\x27integrate\x27" in ui
for op in ("observe","weave_begin","weave_rotate","weave_seal","evolve","integrate"):
    assert f'"{op}".equals(operation)' in caller, f"Missing server action: {op}"
    assert f"operation:'{op}'" in ui, f"Missing Ledger action: {op}"
assert 'completed.contains(sample)' in research and 'completed.add(sample)' in research
assert 'strings(tag(player),"completed").size()>=2' in research
assert '!SimbioteResearch.canEvolve(player)' in caller
assert 'player.hasLineOfSight(entity)' in research and 'e instanceof Enemy' in runtime
assert 'if(!(target instanceof Enemy)' in runtime,"Do not apply invasive effects to players or passive wildlife"
assert 'other instanceof Enemy' in second and 'target instanceof Enemy' in second,"Second-tier infection and AI must be hostile-only"
assert "SimbioteSkillRules.SECOND_SKILLS.contains(skill)" in caller, "Second skill cast dispatch missing"
assert "SimbioteSkillRules.THIRD_SKILLS.contains(skill)" in caller, "Third skill cast dispatch missing"
assert "SimbioteThirdSkills.cast(player,operation)" in caller, "Third skill server cast missing"
assert "SimbioteSkillRules.FOURTH_SKILLS.contains(skill)" in caller, "Fourth skill cast dispatch missing"
assert "SimbioteFourthSkills.cast(player,operation)" in caller, "Fourth skill server cast missing"
assert "SimbioteSkillRules.ULTIMATE_SKILLS.contains(skill)" in caller, "Final skill cast dispatch missing"
assert "SimbioteUltimateSkills.cast(player,operation)" in caller, "Final skill server cast missing"
assert "Integrate your first evolutionary skill" in rules, "Second skill prerequisite missing"
assert "Integrate your second biological skill" in rules, "Third skill prerequisite missing"
assert "Stabilize two distinct Morphogenesis body plans" in rules, "Third skill must require advanced research"
assert "Stabilize three distinct Morphogenesis body plans" in rules
assert "sim_stability_" in rules, "Fourth skill requires three-stage biological stabilization"
assert "Archive four different Morphogenesis body plans" in rules, "Ultimate requires four different body plans"
assert "Survive two different Mutation Stabilization challenges" in rules, "Ultimate requires two completed trials"
assert 'SimbioteSecondSkills.tick(player)' in asc and 'SimbioteSecondSkills.defend(player' in asc
assert 'SimbioteThirdSkills.tick(player)' in asc and 'SimbioteThirdSkills.defend(player' in asc
assert 'SimbioteFourthSkills.tick(player)' in asc and 'SimbioteFourthSkills.defend(player' in asc
assert 'SimbioteUltimateSkills.tick(player)' in asc and 'SimbioteUltimateSkills.defend(player' in asc
assert 'SimbioteUltimateSkills.strike(attacker,' in asc
assert 'player.teleportTo(' not in second, "Second-tier traversal must respect movement collisions"
assert 'player.teleportTo(' not in third, "Third-tier movement must respect real collision"
assert 'player.teleportTo(' not in fourth, "Fourth-tier movement must not bypass terrain"
assert 'player.teleportTo(' not in ultimate, "Ultimate skills must respect collision"
assert 'entity instanceof Enemy' in fourth, "Fourth-tier infections and influence are hostile-only"
assert 'SimbioteFourthSkills.clearTransient(tag)' in caller
assert 'SimbioteUltimateSkills.clearTransient(tag)' in caller
assert 'if(!(target instanceof Enemy)' in runtime and 'entity instanceof Enemy' in third
assert 'SimbioteThirdSkills.clearTransient(tag)' in caller
for forbidden in (".setBlock(", ".destroyBlock(", "TicketType."):
    assert all(forbidden not in body for body in (second,third,fourth,ultimate)), f"Skills must not edit or ticket terrain: {forbidden}"
assert "simSelectedSkill" in ui and "n.id.startsWith(" in ui, "Ledger must scope modifiers to the selected skill"
for key in ("seedUntil","scentUntil","splitUntil","tendonUntil","marrowGuardUntil"):
    assert f'tag.putLong("{key}",0)' in caller, f"Temporary {key} missing lifecycle cleanup"
assert 'player.teleportTo(' not in runtime,"Slipform must remain on normal movement collision"
assert 'state.add("simbioteSkillNodes"' in bridge
assert 'state.add("simbioteTertiaryDesign"' in bridge
assert 'state.add("simbioteResearch"' in bridge
assert 'state.add("simbioteStabilization"' in bridge
for name in ("simbioteMimicry","simbioteInvasion","simbioteReconstruction"):
    assert f'state.add("{name}"' in bridge
assert 'progress.awardOnce("sim_stability_"+sample,1)' in stabilization
assert 'SimbioteSkillsRuntime.onMelee(attacker,victim)' in asc
assert 'SimbioteSkillsRuntime.tick(player)' in asc
assert 'getString(ctx,"value")' in cmd or 'StringArgumentType.getString(ctx,"value")' in cmd
assert 'DESIGN ONLY · NOT PURCHASABLE' in ui
assert 'prefers-reduced-motion' in css
print("Simbiote milestones II–VI static audit: PASS.")
print("Verified: twenty-five skills, 75 behavioral modes, 450 authored tertiary concepts, six research systems, server-side choice and purchase gates.")
print("Not verified: Java compilation, in-game mechanics, custom models, the 450 tertiary gameplay implementations, bespoke 3D models and live Minecraft behavior.")

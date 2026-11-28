#!/usr/bin/env python3
"""Static contract + puzzle-solver checks for the full Simbiote Calling.

This cannot replace Java 21 NeoForge compilation or in-world playtesting.
"""
from collections import deque
from pathlib import Path
import re

root=Path(__file__).resolve().parents[1]
java=root/"src/main/java/com/bannerclaim"
web=root/"src/main/resources/assets/bannerclaim/web-ledger"
def read(p):
    assert p.is_file(),f"Missing expected source: {p}"
    return p.read_text(encoding="utf-8")

rules=read(java/"ascendancy/simbiote/SimbioteSkillRules.java")
design=read(java/"ascendancy/simbiote/SimbioteTertiaryDesign.java")
wheel=read(java/"ascendancy/client/WheelModel.java")
caller=read(java/"ascendancy/simbiote/Simbiote.java")
events=read(java/"ascendancy/Ascendancy.java")
bridge=read(java/"LedgerWebBridge.java")
ledger=read(web/"simbiote-ledger.js")
advanced=read(web/"simbiote-advanced-labs.js")
index=read(web/"index.html")
ultimate=read(java/"ascendancy/simbiote/SimbioteUltimateSkills.java")
mimic=read(java/"ascendancy/simbiote/SimbioteMimicryCalibration.java")
invasion=read(java/"ascendancy/simbiote/SimbioteInvasion.java")
recon=read(java/"ascendancy/simbiote/SimbioteReconstruction.java")
sequences=[(m.start(1),m.group(1)) for m in re.finditer(r'new Skill\("([a-z_]+)"',rules)]
families=[(m.start(),m.group(1),m.group(2)) for m in
          re.finditer(r'new Family\("([a-z_]+)","([a-z_]+)",List\.of\(',design)]
assert len(sequences)==25,"Missing signature skills"
assert len(families)==75,"Missing mode families"
expected=set()
for i,(start,skill) in enumerate(sequences):
    end=sequences[i+1][0] if i+1<len(sequences) else rules.index("public static final List<Skill> IMPLEMENTED_SKILLS")
    modes=re.findall(r'\bmode\("([a-z_]+)"',rules[start:end])
    assert len(modes)==3, f"{skill}: expected exactly three behaviors; got {modes}"
    for mode in modes: expected.add((skill,mode))
actual={(skill,mode) for _,skill,mode in families}
assert expected==actual,f"Missing genomic families: {expected-actual}; orphans: {actual-expected}"
all_tertiaries=set()
for i,(start,skill,mode) in enumerate(families):
    end=families[i+1][0] if i+1<len(families) else design.index("    static {")
    names=re.findall(r'\bt\("([a-z_]+)"',design[start:end])
    assert len(names)==6,f"{skill}/{mode}: expected exactly 6 authored tertiaries"
    assert len(set(names))==6,f"Duplicate tertiary within {skill}/{mode}"
    for name in names:
        key=(skill,mode,name)
        assert key not in all_tertiaries,key
        all_tertiaries.add(key)
assert len(all_tertiaries)==450
for skill in (name for _,name in sequences):
    assert f'"simbiote_{skill}"' in wheel, f"Wheel missing {skill}"
    assert f'case "{skill}"' in "".join(
        read(java/f"ascendancy/simbiote/{name}.java") for name in
        ("SimbioteSkillsRuntime","SimbioteSecondSkills","SimbioteThirdSkills","SimbioteFourthSkills","SimbioteUltimateSkills")
    ),f"Gameplay runtime missing {skill}"
assert 'SimbioteUltimateSkills.cast(player,operation)' in caller
assert 'SimbioteUltimateSkills.clearTransient(tag)' in caller
assert 'SimbioteUltimateSkills.tick(player)' in events
assert 'SimbioteUltimateSkills.defend(player,' in events
assert 'SimbioteUltimateSkills.strike(attacker,' in events
assert 'player.teleportTo(' not in ultimate
for forbidden in ('.setBlock(','.destroyBlock(','TicketType.'):
    assert forbidden not in ultimate
# Purchasing is handled only through the server-owned skill/mode whitelist.
assert 'ULTIMATE_SKILLS.contains(skill)' in caller
for key in ('simbioteMimicry','simbioteInvasion','simbioteReconstruction'):
    assert f'state.add("{key}"' in bridge
assert '"simbiote-advanced-labs.js"' in index
assert '"/simbiote-advanced-labs.js"' in bridge
for action in ('mimic_begin','mimic_cancel','invasion_begin','invasion_choose',
               'invasion_cancel','recon_begin','recon_intervene','recon_seal','recon_cancel'):
    assert f'"{action}".equals(operation)' in caller
    assert f"operation:'{action}'" in advanced
assert 'awardOnce("sim_mimic_"+sample,1)' in mimic
assert 'awardOnce("sim_invasion_"+sample,1)' in invasion
assert 'awardOnce("sim_recon_"+sample,1)' in recon
assert 'if(!p.onGround()||p.getHealth()>p.getMaxHealth()-2f)' in recon
assert 'if(strategy!=defense(state))' in invasion and 'health<=0' in invasion
assert '"mimicStage"' in mimic and 'p.isSwimming()' in mimic
assert 'DESIGN ONLY · NOT PURCHASABLE' in ledger
assert "operation:'integrate_tertiary'" not in ledger

# Reconstruction: six interventions, each strengthening one system while
# weakening another. Prove there are feasible full-body repair sequences.
seen=set();q=deque([(1,1,1,6,())]);solutions=[]
while q:
    i,m,n,left,sequence=q.popleft()
    if len(sequence)>6:continue
    if i>=3 and m>=3 and n>=3:
        solutions.append(sequence)
        continue
    if left==0:continue
    next_states=((min(10,i+2),max(0,m-1),n),
                 (i,min(10,m+2),max(0,n-1)),
                 (max(0,i-1),m,min(10,n+2)))
    for a,(ii,mm,nn) in enumerate(next_states):
        new=(ii,mm,nn,left-1,sequence+(a,))
        if new not in seen:
            seen.add(new);q.append(new)
assert solutions and min(map(len,solutions))<=6
print("Full Simbiote audit: PASS.")
print("25 skills × 3 modes × 6 uniquely mapped tertiary designs = 450 specified nodes.")
print("6 server-owned research systems, complete wheel/command/Ledger routes and viable Host Reconstruction.")
print("TERTIARY GAMEPLAY + JAVA BUILD + IN-GAME POLISH REMAIN UNVERIFIED/UNIMPLEMENTED.")

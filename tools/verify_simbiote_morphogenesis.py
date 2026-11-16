#!/usr/bin/env python3
"""Check that each Simbiote Morphogenesis sample is solvable and source-bound.

Static audit only. Run a Java 21 NeoForge build and real in-game tests separately.
"""
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
JAVA=ROOT/"src/main/java/com/bannerclaim"
WEB=ROOT/"src/main/resources/assets/bannerclaim/web-ledger"

def load(path):
    assert path.exists(),f"Missing: {path}"
    return path.read_text(encoding="utf-8")

morph=load(JAVA/"ascendancy/simbiote/SimbioteMorphogenesis.java")
rules=load(JAVA/"ascendancy/simbiote/SimbioteSkillRules.java")
caller=load(JAVA/"ascendancy/simbiote/Simbiote.java")
bridge=load(JAVA/"LedgerWebBridge.java")
ledger=load(WEB/"simbiote-ledger.js")

targets={
    "arthropod":(5,8,6,lambda f,t,m:m==2),
    "aquatic":(3,10,5,lambda f,t,m:m==1),
    "predator":(5,9,7,lambda f,t,m:t<=1),
    "wildlife":(3,9,4,lambda f,t,m:m<=1),
    "other":(5,8,7,lambda f,t,m:f>=2),
}

for sample,(required_support,required_mobility,max_strain,special) in targets.items():
    solutions=[]
    for frame in range(4):
        for tendon in range(4):
            for membrane in range(4):
                support=1+frame*2+(2 if tendon==2 else 0)+(1 if membrane==3 else 0)
                mobility=9-frame+(3 if tendon==0 else 2 if tendon==1 else 0 if tendon==2 else -1)+(1 if membrane==1 else 0)
                strain=frame*2+(2 if tendon==3 else 0)+(1 if membrane==3 else 0)+(1 if membrane==2 else 0)
                if support>=required_support and mobility>=required_mobility and strain<=max_strain and special(frame,tendon,membrane):
                    solutions.append((frame,tendon,membrane))
    assert len(solutions)>=1,f"Sample {sample} has no valid anatomy"
    assert f'case "{sample}"' in morph or sample=="other",f"Missing sample rule: {sample}"
    print(f"{sample}: {len(solutions)} valid configurations, e.g. {solutions[0]}")
assert 'progress.awardOnce("sim_morph_"+sample,1)' in morph
assert 'done.contains(sample)' in morph and 'done.add(sample)' in morph
assert '"morphCompleted"' in morph and '"completed"' in morph
assert 'p.achievements.stream().noneMatch(flag->flag.startsWith("sim_morph_"))' in rules
for action in ("morph_begin","morph_change","morph_test","morph_seal"):
    assert f'"{action}".equals(operation)' in caller
    assert f"operation:'{action}'" in ledger
assert 'state.add("simbioteMorphogenesis"' in bridge
assert 'morph.stable' in ledger and 'morph.choices' in ledger
assert 'The server checks and archives' in ledger
print("Morphogenesis: PASS · five solvable biological profiles, server-owned state, single-award research and prereq gating.")

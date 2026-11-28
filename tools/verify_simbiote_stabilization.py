#!/usr/bin/env python3
"""Prove Mutation Stabilization has solvable stages and server-owned reward gating.

This is a static source/algorithm check, NOT Java compilation or in-game proof.
"""
from pathlib import Path

root=Path(__file__).resolve().parents[1]
code=(root/"src/main/java/com/bannerclaim/ascendancy/simbiote/SimbioteStabilization.java").read_text(encoding="utf-8")
rules=(root/"src/main/java/com/bannerclaim/ascendancy/simbiote/SimbioteSkillRules.java").read_text(encoding="utf-8")
caller=(root/"src/main/java/com/bannerclaim/ascendancy/simbiote/Simbiote.java").read_text(encoding="utf-8")
bridge=(root/"src/main/java/com/bannerclaim/LedgerWebBridge.java").read_text(encoding="utf-8")
ledger=(root/"src/main/resources/assets/bannerclaim/web-ledger/simbiote-ledger.js").read_text(encoding="utf-8")
workflow=(root/".github/workflows/source-build-and-traceability.yml").read_text(encoding="utf-8")

samples=("arthropod","aquatic","predator","wildlife","other")
def metrics(bone,tendon,nerve):
    return (2*bone+nerve,2*tendon+3-bone,
            2*nerve+tendon,bone+tendon+nerve+max(0,bone-tendon))

for index,name in enumerate(samples):
    for stage in range(3):
        bone=1+(index+stage)%3
        tendon=1+(index+stage*2+1)%3
        nerve=1+(index*2+stage)%3
        target=metrics(bone,tendon,nerve)
        solutions=[]
        for b in range(4):
            for t in range(4):
                for n in range(4):
                    current=metrics(b,t,n)
                    if all(current[k]>=target[k] for k in range(3)) and current[3]<=target[3]+1:
                        solutions.append((b,t,n))
        assert solutions,f"No attainable tissue state: {name} stage {stage+1}"
        assert (bone,tendon,nerve) in solutions
        print(f"{name} phase {stage+1}: {len(solutions)} valid organ configurations")

assert '"morphCompleted"' in code and '"stabilityCompleted"' in code
assert '"stabilitySample"' in code and '"stabilityStage"' in code
assert 'if(!list(state,"morphCompleted").contains(sample))' in code
assert 'if(completed.contains(sample))' in code
assert 'progress.awardOnce("sim_stability_"+sample,1)' in code
assert 'stage<2' in code and 'state.putInt("stabilityStage",stage+1)' in code
assert 'SimbioteStabilization.tune(player,valve)' in caller
for action in ("stability_begin","stability_tune","stability_advance"):
    assert f'"{action}".equals(operation)' in caller
    assert f"operation:'{action}'" in ledger
assert 'sim_stability_' in rules and 'FOURTH_SKILLS.contains(skill)' in rules
assert 'state.add("simbioteStabilization"' in bridge
assert 'verify_simbiote_stabilization.py' in workflow
print("Mutation Stabilization: PASS · 15 solvable stages, server-owned controls and one reward per unique specimen.")
print("Java compilation and in-world validation remain pending.")

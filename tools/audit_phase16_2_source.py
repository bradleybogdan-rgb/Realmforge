"""Cheap source integration guard for Phase 16.2; run without Minecraft or Gradle."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
m=(root/'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()
h=(root/'src/main/java/com/bannerclaim/NpcKingdomStability.java').read_text()
checks={
    'target persisted': 't.putInt("garrisonPolicyTarget",garrisonPolicyTarget)' in m and 'v.garrisonPolicyTarget=t.contains("garrisonPolicyTarget")' in m,
    'early portfolio review': m.index('rebalanceGarrisons(server,state,k,atWar,strained)')<m.index('applyEdictInvestments(server,state,k,reserve)'),
    'recruit to policy target': 't.garrisonSoldiers<t.garrisonPolicyTarget' in m,
    'no premature withdraw resume': 'if(!NpcKingdomStability.canResumeTerritory(p.disorganizedStacks,p.battlefieldRetreating))return;' in m,
    'no early tactical withdraw resume': 'if(!NpcKingdomStability.canResumeTerritory(p.disorganizedStacks,p.battlefieldRetreating))continue;' in m,
    'net upgrade appraisal': 'NpcKingdomStability.developmentNetGain' in m,
    'administrative cost consistent': 'return NpcKingdomStability.administration(holdings,development,holdingIncome(k));' in m,
    'siege actual local control': 'recentOccupationControl(server,defender,target,p.strength)' in m,
    'peace reconstruction': 'attacker.peaceUntil.getOrDefault' in m and 'NpcKingdomStability.warReadinessBlocked' in m,
    'physical and virtual garrison roster preserved': 'need.garrisonRoster.add(' in m and 'donor.garrisonRoster.remove(' in m,
    'not a free recruitment code path': 'garrisonPurchaseAllowance' in m and 'k.treasury-=amount*soldierPrice' in m,
    'progress guard': 'deficit=Math.max(0,projectedUpkeep-income);' in m,
    'legacy registry free': 'ItemStack.EMPTY' not in (root/'src/main/java/com/bannerclaim/MilitaryGarrisonRoster.java').read_text(),
}
for k,ok in checks.items():
    print(('PASS' if ok else 'FAIL')+': '+k)
if not all(checks.values()):raise SystemExit(1)
print('Phase 16.2 source audit passed:',len(checks),'integration invariants')

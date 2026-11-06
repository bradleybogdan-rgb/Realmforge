#!/usr/bin/env python3
"""Bounded source integration audit. Static checks, not a Minecraft runtime test."""
from pathlib import Path
p=Path(__file__).resolve().parents[1]
npc=(p/'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()
player=(p/'src/main/java/com/bannerclaim/PatrolManager.java').read_text()
bridge=(p/'src/main/java/com/bannerclaim/LedgerWebBridge.java').read_text()
web=(p/'src/main/resources/assets/bannerclaim/web-ledger/ledger.js').read_text()
infra=(p/'src/main/java/com/bannerclaim/HoldingInfrastructure.java').read_text()
checks={
  'NPC economic replacement considered': '"replace"' in npc and 'safeInfrastructureReplacement(t,obsolete,built)' in npc,
  'NPC specialization rebuild considered': '"recharter"' in npc and 'apply(best.hold().sizeChunks,\n                            best.category(),"specialize",best.charter())' in npc,
  'NPC paid demolition+construction in one decision': 'apply(best.hold().sizeChunks,best.remove(),"demolish","")' in npc and 'apply(best.hold().sizeChunks,best.category(),"build","")' in npc,
  'NPC zero-cash rescue before insolvency': npc.index('trimUnsustainableInfrastructure(server,state,k,atWar,trueIncome)') < npc.index('demobilize(server,k,Math.max(0,trueIncome-otherObligations))'),
  'NPC keeps footprint and garrison capacity': 'safeInfrastructureReplacement' in npc and 't.sizeChunks>3+3*fort' in npc and '>=t.garrisonSoldiers' in npc,
  'NPC nearby regiment rebalancing': npc.count('reinforceNearbyRegiments(server,s);')==2 and 'donor.soldierIds.remove(from)' in npc,
  'Player saved-roster field transfers': 'transferBetweenRegiments(ServerPlayer' in player and 'recipient.soldierIds.set(to,donor.soldierIds.get(from))' in player,
  'Player proximity/hostile combat validation': 'dx*dx+dz*dz>32L*32L' in player and 'MilitaryHoldingSecurity.isBlockaded(player.server' in player,
  'Ledger server route': 'operation.equals("regiment_transfer")' in bridge and 'PatrolManager.transferBetweenRegiments(player' in bridge,
  'Ledger near-pair interface': "action('regiment_transfer'" in web and 'fieldPairs' in web,
  'Retain managed garrison transfers': 'transferWithGarrison(ServerPlayer' in player and 'operation.equals("garrison_transfer")' in bridge,
  'No refund from demolition': 'case "demolish" -> buildings.remove(kind)' in infra,
}
for name,ok in checks.items():print(('PASS' if ok else 'FAIL')+': '+name)
if not all(checks.values()):raise SystemExit(1)
print('PASS: 12 source integration assertions (not an in-game simulation)')

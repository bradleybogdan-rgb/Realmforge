#!/usr/bin/env python3
"""Validate interdependent source wiring and preservation; not a Minecraft runtime test."""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()
p=(root/'src/main/java/com/bannerclaim/KingdomBudgetPolicy.java').read_text()
h=(root/'src/main/java/com/bannerclaim/HoldingInfrastructure.java').read_text()
t=(root/'src/main/java/com/bannerclaim/ProductiveFrontierMath.java').read_text()
a=(root/'src/main/java/com/bannerclaim/InfrastructureAdaptationMath.java').read_text()
checks={
 'Tier I farms +10 income': 'case FARMS -> choose(key,"income",10' in h,
 'Tier I markets +10 income': 'case MARKET -> choose(key,"income",10' in h,
 'Tier I upkeep remains real': 'case 1->4' in h,
 'Farm cost remains 200 and growth 5': 'case "build"->200' in h and 'case "build"->5' in h,
 'No invented passive frontier revenue': 'int immediateNet=-immediateUpkeep;' in s,
 'New stage policy called': 'ProductiveFrontierMath.stagedJustified(k.treasury,reserve,' in s,
 'Stage cost 100+200': 'int openingPhase=foundationPrice+200;' in s,
 'Full eventual project cost retains 1860': 'int totalProjectCost=foundationPrice+businessPrice;' in s and 'int businessPrice=2*(200+680);' in s,
 'Full project payback retained': 'paybackCycles(totalProjectCost,futureNet,growthWait)' in s,
 'Funding and runway enforced': 'immediateExtraUpkeep)*6L' in t,
 'No free construction': 'k.treasury=KingdomSimulationDebugger.emeraldChange(k,k.treasury-price.emeralds()' in s,
 'Budget policy used for every normal investment': 'KingdomBudgetPolicy.invest(threatened,net,netRevenue' in s,
 'Budget policy used for both replacement forms': s.count('KingdomBudgetPolicy.replace(threatened,net,deltaNet')==2,
 'Recovery reserve is honored': 'k.treasury,price.emeralds(),protectedCash)' in s,
 'Budget execution rechecks after investment': 'int liveDelta=projectedInfrastructureNet(s,k,best.hold(),oldBuilding,newBuilding);' in s,
 'Level III preserves installed charter on execution': '&&oldBuilding.tier()>=2?oldBuilding.charter():best.charter()' in s,
 'Marginal trade forecast included': '+projectedTradeDelta(state,k,t,before,after,futureIncome)' in s,
 'Trade forecast checks actual routes': 'for(TradeRoute r:s.tradeRoutes.values()){' in s,
 'Trade forecast handles tariff': 'ForeignCommitment tariff=foreign(s,k,partner),foreignTariff=foreign(s,partner,k);' in s,
 'Trade forecasts include maintenance': 'projected+=TradeRouteEconomics.net(ours)' in s,
 'Trade route settlement unchanged': 'TradeRouteEconomics.maintenance(profitA)' in s,
 'Tier I distress demolition enabled': 'tier>=1&&shortfall>0' in a,
 'No refund on emergency demolition': 'target.infrastructure.apply(target.sizeChunks,scrap.category(),"demolish","");' in s,
 'Demolition safety checks preserved': 'safeInfrastructureRemoval(t,b)' in s,
 'Protect imminent defensive work': '(atWar||holdingThreat(server,state,k,t).imminent())' in s,
 'Demolition actual marginal net': 'int delta=-projectedInfrastructureNet(state,k,t,b,null);' in s,
 'Demolished building must wait to rebuild': 'KingdomBudgetPolicy.rebuildAllowed(simulationNow(server)' in s,
 'Garrison rehire requires sustainable economy': 'net>=8&&treasury>=Math.max(0,reserve)+200' in p,
 'Normal and edict recruitment both gated': s.count('KingdomBudgetPolicy.garrisonRehire(simulationNow(server)')==2,
 'Garrison emergency override': 'if(imminent)return true;' in p,
 'Garrison cut timestamp persisted': 't.putLong("lastGarrisonDownsizeTick",lastGarrisonDownsizeTick)' in s and 'v.lastGarrisonDownsizeTick=t.contains("lastGarrisonDownsizeTick")' in s,
 'Demolition timestamp persisted': 't.putLong("lastInfrastructureDemolitionTick",lastInfrastructureDemolitionTick)' in s and 'v.lastInfrastructureDemolitionTick=t.contains("lastInfrastructureDemolitionTick")' in s,
 'Demolition category persisted': 't.putString("lastInfrastructureDemolishedCategory",lastInfrastructureDemolishedCategory)' in s,
 'Poverty no longer means confinement': 'boolean broke=k.treasury<100;' not in s,
 'Relations require actual frontier failure': 'KingdomBudgetPolicy.territorialGrievance(k.blockedExpansionCycles' in s,
 'Real war feasibility still required': 'launchableOpeningCampaign(server,s,attacker,defender)' in s,
 'Pending capitals can develop': 'KingdomBootstrapPolicy.canDevelopVirtualHolding(' in s,
 'Insolvency logging bounded': 'k.lastInsolvencyNoticeAt=now;' in s and 't.putLong("lastInsolvencyNoticeAt",lastInsolvencyNoticeAt)' in s,
 'Troop transfer API preserved': 'PatrolManager.transferBetweenRegiments' in (root/'src/main/java/com/bannerclaim/LedgerWebBridge.java').read_text(),
 'NPC roster transfer API preserved': 'donor.soldierIds.remove(from)' in s,
 'Siege stages preserved': (root/'src/main/java/com/bannerclaim/NpcSiegeStages.java').exists(),
 'Battlefield center easing preserved': 'CENTER_EASING' in (root/'src/main/java/com/bannerclaim/BattlefieldMath.java').read_text(),
 'Java 21 Gradle audit registered': 'auditRealmforgeStabilization' in (root/'build.gradle').read_text(),
}
for label,ok in checks.items(): print(('PASS' if ok else 'FAIL')+': '+label)
print(f'{sum(checks.values())}/{len(checks)} source integration assertions passed')
if not all(checks.values()): raise SystemExit(1)

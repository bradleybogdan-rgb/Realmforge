#!/usr/bin/env python3
"""Source-level cross-system wiring assertions, not NeoForge or gameplay simulation."""
from pathlib import Path
p=Path(__file__).resolve().parents[1]
s=(p/'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()
checks={
 'save counter': 't.putInt("economicStagnationCycles",economicStagnationCycles)' in s and 'k.economicStagnationCycles=Math.max(0' in s,
 'peaceful stall threshold': 'EconomicRecoveryPolicy.nextStalledCycles(' in s and 'EconomicRecoveryPolicy.recoveryActive(' in s,
 'counter sees REAL rebalanced expenses': s.index('int garrisonCuts=rebalanceGarrisons(')<s.index('EconomicRecoveryPolicy.nextStalledCycles('),
 'post-demob expense does not cancel': '(expenses-baseExpenses)' in s and '(expenses-netEconomicUpkeep(k))' not in s,
 'bankruptcy budgets FIXED costs': 'otherObligations=administrativeUpkeep(k)+infrastructureUpkeep(k)' in s,
 'recovery edicts paused': 'if(!recovery)applyEdictInvestments(server,state,k,reserve)' in s,
 'recovery military recruitment paused': 'if(allowGrowth&&!atWar&&!recovery)' in s,
 'stalled company can release final unaffordable company safely': '&&k.treasury<520&&activeCompanies(k)>0' in s and 'Math.max(0,activeCompanies(k)-1)' in s and 'if(!war&&!recovery&&!k.opportunityTarget.isBlank()' in s,
 'demob cooldown maintained': 'k.demobilizationCooldownUntil=now+72000L;' in s,
 'economic purchase reserve is NOT blanket': 'best.protectedCash()+price.emeralds()' in s and 'EconomicRecoveryPolicy.investmentReserve' in s,
 'economic review projects administration': 'projectedInfrastructureNet(s,k,t,before,after)' in s and 'futureAdmin=HoldingInfrastructure.administration(' in s,
 'replacement values real economic benefit': 'projectedInfrastructureNet(s,k,t,obsolete,built)' in s and s.count('projectedInfrastructureNet(s,k,t,obsolete,built)')==2,
 'single safe demolition under insolvency': 'safeInfrastructureRemoval(t,b)' in s and 'trimUnsustainableInfrastructure(server,state,k,false,trueIncome)' in s,
 'no free funding': 'k.treasury=KingdomSimulationDebugger.emeraldChange(k,k.treasury-price.emeralds()' in s,
 'founded holding initially empty': 'int futureRawIncome=HoldingInfrastructure.effect(farms,"income")+' in s and 'int foundationPrice=100;' in s,
 'funded expansion accounts for building packages': 'ProductiveFrontierMath.stagedJustified(k.treasury,reserve,' in s and 'totalProjectCost=foundationPrice+businessPrice' in s,
 'founding site still validates terrain': 'if(!siteSeparated(server,origin.dimension,x,z,ClaimEvents.npcOwnerId(k.name)))continue;' in s and 'if(!dryExpansionSite(server,origin.dimension,x,z))continue;' in s,
 'war readiness requires executable target': 'launchableOpeningCampaign(server,s,attacker,defender)' in s and 'if(blocker==null&&opening==null)' in s,
 'trade setup and settlement share upkeep': 'TradeRouteEconomics.justifiesSetup(' in s and 'TradeRouteEconomics.maintenance(profitA)' in s,
 'trade forecast same net policy': 'total+=TradeRouteEconomics.net(ours)' in s,
 'trade forecast includes tariffs': 'ForeignCommitment setupTariffA=foreign(state,a,b)' in s,
 'trade existing-route continuity': '(route!=null||(a.treasury>=150&&b.treasury>=150))' in s,
 'player roster transfers preserved': 'PatrolManager.transferBetweenRegiments' in (p/'src/main/java/com/bannerclaim/LedgerWebBridge.java').read_text(),
 'full NPC roster transfers preserved': 'donor.soldierIds.remove(from)' in s,
 'battlefield and siege systems preserved': (p/'src/main/java/com/bannerclaim/BattlefieldMath.java').exists() and (p/'src/main/java/com/bannerclaim/NpcSiegeStages.java').exists(),
 'economic Chronicle includes real building overhead': 'static int chronicleUpkeep(Kingdom k) { return netEconomicUpkeep(k); }' in s,
 'admin snapshot and trends count infrastructure': 'int upkeep=netEconomicUpkeep(k)+foreignUpkeep(state(server),k)+edictUpkeep(k);' in s and 'expenses=netEconomicUpkeep(k)+edictUpkeep(k);' in s,
 'war evaluations use real whole-kingdom expenses': 'int defenderNet=holdingIncome(defender)+activeTradeIncome(s,defender)\n            -netEconomicUpkeep(defender)' in s and 'int netA=holdingIncome(k)+activeTradeIncome(s,k)\n                    -netEconomicUpkeep(k)' in s,
 'foreign trade attraction uses net route margin': 'projectedGain=TradeRouteEconomics.net(tradeProfit(owner,target.name,projectedBase))' in s,
 'low-surplus garrisons have no endless drain': 'if (net < unitPrice && !imminent) return 0;' in (p/'src/main/java/com/bannerclaim/NpcKingdomStability.java').read_text(),
}
for name,okay in checks.items():print(('PASS' if okay else 'FAIL')+': '+name)
if not all(checks.values()):raise SystemExit(1)
print(f'PASS: {len(checks)} cross-system source integration assertions')

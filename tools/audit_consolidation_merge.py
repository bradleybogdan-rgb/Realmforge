#!/usr/bin/env python3
"""Static integration checks against the combined source, not gameplay proof."""
from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]
root=p/'src/main/java/com/bannerclaim'
npc=(root/'NpcKingdomManager.java').read_text()
player=(root/'PatrolManager.java').read_text()
hero=(root/'HeroRecovery.java').read_text()
vet=(root/'RegimentVeterancy.java').read_text()
analytics=(root/'KingdomAnalytics.java').read_text()
coherence=(root/'StrategicCoherenceMath.java').read_text()
ledger=(root/'LedgerWebBridge.java').read_text()
baseline_checks={'BattlefieldMath.java': 'f5c804c196afe91395632dc3cf22388f43915c4b1986ac6d022f043d6858b8fc', 'NpcSiegeStages.java': '21bea1cbbbc905323539d3a2e2e0758789c1f7269caa8a4b51b482a6960d1e02', 'RegimentTacticalController.java': '9bef414d03029894fe9b2457d30f4f7a3d8ba44be26ad92d2d9b9ca348b4a391', 'MilitaryGarrisonRoster.java': '9dc26da3728e3f470d9ffbef5fd303a02d7726a2d7e60e115353fccb9d9acb07', 'LedgerWebBridge.java': 'a0cbfb7e81dc9a34bffa279b15b1102a36c38e0d1bdf0bef1ea11b60452c6723', 'HoldingInfrastructure.java': 'e190d22292704947cf3b710c3a19bcff8857db7f9576ca249ad6d021e9afaeed', 'EconomicRecoveryPolicy.java': '825515dadd39c856dab87bf12d8a9b43eead1550bf7b32fa89642c9c6fcfa4f2', 'ProductiveFrontierMath.java': '8d10aa4249964a272d26cb5874d435794236a7f014960793454b07500d281e6a', 'TradeRouteEconomics.java': '8b7b33218bf4cc729bc23645549e4f00c8c85030f1e0d4f0684637f5d60bf0d1', 'PlayerHoldingConstruction.java': '01c79612aaafc75c62a76bd467baaaaac2bcb7a67ace3c986eadf2ed98e60972'}
checks={
    'registered capitals may develop while towers remain pending': 'canDevelopVirtualHolding(t.claimed,t.pending' in npc,
    'no remote chunkload created by economic virtual holding': 'canSpawnPhysicalHoldingUnits(true,true)' not in npc,
    'physical siege still requires completed physical claim': 'if(!t.claimed||t.pending)' in npc or 'if(t.pending)' in npc,
    'starter treasury safeguarded against peace-time recruitment': 'KingdomBootstrapPolicy.canRecruitInPeace(' in npc,
    'recover from stalled insolvency with last-company stand-down': 'Math.max(0,activeCompanies(k)-1)' in npc,
    'bankruptcy anti-remobilization cooldown': 'k.demobilizationCooldownUntil=now+72000L;' in npc,
    'npc adaptive replacement retains full cost': 'InfrastructureAdaptationMath.replacementScore' in npc,
    'no passive chunk income reintroduced': 'return percent(rawHoldingIncome(k),mod(k,"income"))' in npc,
    'new productive frontier considers financed build package': 'ProductiveFrontierMath.justified(' in npc,
    'recurring economy includes administration and buildings': 'netEconomicUpkeep(k)' in npc,
    'treaty fallback requires independent eligibility': 'StrategicCoherenceMath.chooseEligibleTreaty(' in npc,
    'treaty score and capacity reread after fallback': 'treatyScoreRequired(proposed)' in npc and 'treatyCapacitySatisfied(proposed,allianceCapacity)' in npc,
    'army target protected against peaceful oscillation': npc.count('StrategicCoherenceMath.stableFieldTarget(')>=2,
    'garrison target protected against oscillation': 'StrategicCoherenceMath.stableGarrisonTarget(' in npc,
    'kingdom analytics use original 1.6 save key': 'DATA="bannerclaim_analytics"' in analytics,
    'kingdom event counters persisted across loads': 'analyticsTotals.merge(' in npc and 't.put("analyticsTotals",analyticsTotals.copy())' in npc,
    'analytics samples captured once per economic cycle': 'KingdomAnalytics.sample(server);' in npc,
    'hero recovery uses original persistent saved data key': 'DATA="bannerclaim_hero_recovery"' in hero,
    'fallen hero remembers one original soldier UUID': 'entry.putUUID("soldier",' in hero,
    'hero recovery never returns on the death result': 'if(outcome.equals("Death"))return;' in hero,
    'hero recovery uses game cycle time not wall-clock': 'simulationNow(server)' in hero and 'cycles*36_000L' in hero,
    'hero recovery preserves original scroll NBT': 'entry.put("stack",originalScroll.save' in hero and 'ItemStack.parseOptional' in player,
    'hero recovery requires secure completed player holding': 'project.complete' in player and 'MilitaryHoldingSecurity.requireSecure' in player,
    'npc hero recovery requires original kingdom UUID': 'kingdom.kingdomId.equals(entry.getUUID("owner"))' in npc,
    'player hero recovery enforces existing company limit': 'if(owned>=64)return false;' in player,
    'npc hero recovery enforces company capacity': 'kingdom.patrols.size()>=companyCap(kingdom)' in npc,
    'all player casualty branches preserve named heroes': player.count('heroCasualty(')>=6,
    'npc physical and virtual casualties preserve named heroes': npc.count('heroCasualty(')>=3,
    'hero progression has bounded modifiers not exponential stats': 'Math.scalb' not in vet and 'heroHealthAdvances' in vet and 'heroDamageAdvances' in vet,
    'player ledger regiment transfers remain': 'transferBetweenRegiments' in ledger,
    'player garrison transfer path remains': 'transferWithGarrison(' in player and 'stationRegiment(' in player,
    'npc regiment roster transfer retains identity': 'donor.soldierIds.remove(from)' in npc,
    'war engagement machinery not rewritten': (root/'BattlefieldMath.java').exists() and (root/'NpcSiegeStages.java').exists(),
    'old jar-only recovery policy not duplicated': 'StrategicRecoveryPolicy' not in npc,
}
for filename,expected_sha in baseline_checks.items():
    checks['original preserved: '+filename]=sha256((root/filename).read_bytes()).hexdigest()==expected_sha
for label,passed in checks.items():
    print(('PASS' if passed else 'FAIL')+': '+label)
if not all(checks.values()):raise SystemExit(1)
print(f'PASS: {len(checks)} source integration assertions (not a NeoForge compilation)')

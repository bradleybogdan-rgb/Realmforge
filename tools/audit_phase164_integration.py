#!/usr/bin/env python3
"""Phase 16.4 source integration smoke checks, not a substitute for Gradle/game tests."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
code=root/'src/main/java/com/bannerclaim'
expect={
 'HoldingInfrastructure.java':['enum Category','class Site','rejection(','miasmaCasualties(','catalog()'],
 'NpcKingdomManager.java':['reviewInfrastructure(','infrastructureUpkeep(','applyNpcMiasma(','realmHoldingAt(','GreatWorks164.complete(','INFRASTRUCTURE_INVESTMENT'],
 'ClaimEvents.java':['changeInfrastructure(','constructGreatWork(','infrastructureGrowth','sabotageResist','PlayerHoldingConstruction.stationedStrength(','NpcKingdomManager.realmHoldingAt(','HoldingMapVisibility.Observer'],
 'PlayerHoldingConstruction.java':['stationedStrength(','NpcHoldTower.build(level,p.tower,','NpcHoldTower.revertConstruction(level,p.site,'],
 'NpcHoldTower.java':['static boolean build('],
 'PatrolManager.java':['applyGreatWorkExposure(','movementPercent','heroExperience','recruitDiscount'],
 'SpyManager.java':['spyDiscount'],
 'GreatWorks164.java':['class GreatWorks164','State extends SavedData','activeFor(','HoldingInfrastructure.miasmaCasualties('],
 'InfrastructureActionPayload.java':['record InfrastructureActionPayload','implements CustomPacketPayload'],
 'ClaimMapNetwork.java':['InfrastructureActionPayload.TYPE','ClaimEvents.changeInfrastructure(','ClaimEvents.constructGreatWork('],
 'LedgerPayload.java':['String infrastructure,int growth,int capacity'],
 'LedgerWebBridge.java':['infrastructureCatalog','worldStandings164'],
 'InfrastructureLedgerScreen.java':['class InfrastructureLedgerScreen','send("specialize"','GreatWorks164.CRUCIBLE'],
 'LedgerScreen.java':['new InfrastructureLedgerScreen('],
}
for name,keys in expect.items():
    text=(code/name).read_text(encoding='utf-8')
    for key in keys:
        if key not in text:
            raise AssertionError(f'Missing integration {name}: {key}')
# Regression checks for the original Phase 16.4 NeoForge compilation errors.
# Confirm NPC patrols declare their exposure field rather than only saving it.
npc=(code/'NpcKingdomManager.java').read_text(encoding='utf-8')
patrol=npc.split('static class NpcPatrol {',1)[1].split('static NpcPatrol load(',1)[0]
if 'int miasmaExposureCycles;' not in patrol:
    raise AssertionError('NpcPatrol needs a declared, persistable miasma exposure field')
recruit=npc.split('private static String mobilizeToStrategy(',1)[1].split('KingdomSimulationDebugger.decision(server,"WARTIME_RECRUITMENT_AUDIT"',1)[0]
if recruit.count('Territory t=k.territories.get(home);')!=1 or recruit.index('Territory t=k.territories.get(home);')>recruit.index('t.infrastructure.effect("recruitDiscount")'):
    raise AssertionError('Recruitment must resolve the chosen holding before discount calculation')
web=(root/'src/main/resources/assets/bannerclaim/web-ledger/ledger.js').read_text(encoding='utf-8')
for key in ('renderInfrastructure','infrastructureCatalog','worldStandings164'):
    if key not in web:raise AssertionError(f'Missing web integration: {key}')
print(f'Phase 16.4 source integration smoke checks passed: {sum(map(len,expect.values()))+5} connections across {len(expect)+1} files')

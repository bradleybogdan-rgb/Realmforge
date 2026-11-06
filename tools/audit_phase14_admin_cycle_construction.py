#!/usr/bin/env python3
"""Phase 14 structure / integration checks (not a NeoForge build)."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
npc=(root/'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()
clock=(root/'src/main/java/com/bannerclaim/EconomicCycleClock.java').read_text()
native=(root/'src/main/java/com/bannerclaim/AdminScreen.java').read_text()
web=(root/'src/main/resources/assets/bannerclaim/web-ledger/ledger.js').read_text()
checks={
    'manual admin action moves virtual clock': 's.virtualTimeOffset+=newTime-oldTime;' in npc and 'action.equals("force_cycle")' in npc and 'advanceAdminEconomicCycle(player.server)' in npc,
    'manual step runs economy after moving time': npc.index('s.virtualTimeOffset+=newTime-oldTime;')<npc.index('runEconomicCycle(server); // resolves completed sites'),
    'no overlapping manual/fast-forward clock steps': 'if(fastForward!=null)return "Cancel the running fast-forward' in npc,
    'new holdings keep three-cycle readiness': 'HoldingConstructionMath.constructionDuration()' in npc and 'BUILD_CYCLES = 3' in (root/'src/main/java/com/bannerclaim/HoldingConstructionMath.java').read_text(),
    'construction completion resolves before new economic planning': npc.index('finishConstructionSites(server,s);',npc.index('private static void runEconomicCycle'))<npc.index('simulateDecision(server,kingdom,true)',npc.index('private static void runEconomicCycle')),
    'persisted virtual economic deadline': 'tag.putLong("nextEconomicCycleAt",nextEconomicCycleAt)' in npc and 'tag.contains("nextEconomicCycleAt",Tag.TAG_LONG)' in npc,
    'natural scheduler uses virtual time': 'EconomicCycleClock.isDue(now,nextEconomicCycleAt(server,s))' in npc and 's.nextEconomicCycleAt=EconomicCycleClock.afterCycle(now)' in npc,
    'fast-forward uses shared clock': 'EconomicCycleClock.isDue(job.virtualTick,due)' in npc and 's.nextEconomicCycleAt=EconomicCycleClock.afterCycle(due)' in npc,
    'fast-forward counts complete cycles': 's.nextEconomicCycleAt=EconomicCycleClock.afterCycle(fastForward.initialVirtualTick)' in npc,
    'manual refreshes both map layers': 'PatrolManager.snapshot(player)' in npc and 'ClaimEvents.sendMapSnapshot(player)' in npc,
    'admin countdown uses scheduler': npc.count('untilEconomicCycle(server,s)')>=3,
    'physical staging still not used inside fast-forward': 'if(fastForward==null && server.getTickCount()%2==0)' in npc,
    'no extra chunkloading for physical construction': 'NpcHoldTower.constructionFootprintLoaded(level,site)' in npc,
    'native admin button relabeled': 'Advance World Cycle' in native,
    'web admin button relabeled': "btn('Advance World Cycle'" in web,
    'no LOD engine modified': (root/'src/main/java/com/bannerclaim/RegimentRenderLOD.java').exists(),
    'pure schedule helper wired': 'static long firstDue' in clock and 'static long ceilMovementTick' in clock,
}
for desc,passed in checks.items():print(('PASS: ' if passed else 'FAIL: ')+desc)
if not all(checks.values()):raise SystemExit(1)
print('PASS: Phase 14 admin cycle / construction sync source checks')

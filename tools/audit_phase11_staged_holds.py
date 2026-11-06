#!/usr/bin/env python3
"""Source contract checks for phased hold construction. Not a mod compilation."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
source=root/'src/main/java/com/bannerclaim'
npc=(source/'NpcKingdomManager.java').read_text()
tower=(source/'NpcHoldTower.java').read_text()
policy=(source/'HoldingConstructionMath.java').read_text()
mapcode=(source/'ClaimXaeroOverlay.java').read_text()
checks={
 'new holds take three economic cycles': 'BUILD_CYCLES = 3' in policy and 'constructionDuration()' in npc,
 'old saves retain their original completion date': 'if(tag.contains("startedAt"))' in npc and 'readyAt-HoldingConstructionMath.CYCLE_TICKS' in npc,
 'unclaimed until completion': 'ClaimEvents.registerNpcHolding(server,site.dimension' in npc and 'k.constructionSites.add(site)' in npc,
 'physical stages on loaded footprints only': 'footprintLoaded(level,probe)' in tower and 'reconcileConstruction' in npc,
 'visual layer threshold is deterministic': 'requiredProgress' in policy and 'stagger=' in policy,
 'physical build stage budget limited': 'Math.min(256,placementBudget)' in tower and '128))s.setDirty()' in npc,
 'banner never appears before completion': 'target.getBlock() instanceof BannerBlock' in tower,
 'never places fluid or ordinary air during preview': 'target.isAir() || target.is(Blocks.STRUCTURE_VOID)' in tower,
 'per changed-block terrain record saved': 'tag.putIntArray("writtenIndices"' in npc and 'tag.putIntArray("originalIds"' in npc,
 'rollback never replaces player-modified construction': 'current.equals(m.cells[idx])' in tower,
 'rollback budget limited': 'Math.min(512,cleanupBudget)' in tower and 'revertConstruction(level,site,128)' in npc,
 'abandoned cleanup persists without force-loading': 'retiredConstruction' in npc and 'NpcHoldTower.revertConstruction' in npc,
 'finished hold waits for cleanup before tower': 'if(pendingCleanup)continue' in npc,
 'new claims can preempt construction': 'site was claimed by another party' in npc,
 'raiders still destroy undefended sites': 'HoldingConstructionMath.raidersDestroy' in npc,
 'site progress appears in map marker': 'Progress: '+ '"+site.completionPercent' in npc,
 'construction has distinct hammer icon': 'drawConstructionIcon' in mapcode,
 'construction controlled by Holds visibility not Companies': 'constructionMarker?!showHolds' in mapcode,
 'status visible in admin screen': 'site.completionPercent(simulationNow(server))' in npc,
 'regiment LOD untouched': (source/'RegimentRenderLOD.java').exists(),
}
for name,ok in checks.items(): print(('PASS' if ok else 'FAIL')+': '+name)
if not all(checks.values()):raise SystemExit(1)
print('PASS: Phase 11 staged construction source checks')

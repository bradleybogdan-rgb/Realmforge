#!/usr/bin/env python3
"""Phase 12 source integration checks; not equivalent to NeoForge compilation."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]/'src/main/java/com/bannerclaim'
claim=(root/'ClaimEvents.java').read_text()
npc=(root/'NpcKingdomManager.java').read_text()
patrol=(root/'PatrolManager.java').read_text()
discovery=(root/'HoldingDiscoveryData.java').read_text()
vision=(root/'HoldingMapVisibility.java').read_text()
checks={
 'completed holdings filtered server-side before serialization': 'if (!own && !publicPoi && !reveal && !discoveries.knowsOrDetects(' in claim and 'mapClaims.add(mapClaimForOverlay(' in claim,
 'same-kingdom holdings remain visible': 'DiplomacyManager.ownsHolding(server,player.getUUID(),c.owner)' in claim,
 'vassal-linked holdings remain visible': 'c.liege!=null && DiplomacyManager.ownsHolding' in claim,
 'unowned admin POIs stay publicly visible': 'boolean publicPoi=c.adminPoi && UNOWNED_ADMIN_UUID.equals(c.owner);' in claim,
 'construction marker uses actual sight range': 'HoldingMapVisibility.detectsCurrentDimension(observers,site.x,site.z)' in npc,
 'construction marker remembered once discovered': 'knownHoldings.knowsOrDetects(viewer.getUUID(),site.dimension,site.x,site.z,detected)' in npc,
 'no unconditional 512-block construction reveal': 'distSq(observer[0],observer[1],site.x,site.z)<=512L*512L' not in npc,
 'legacy pending-holding overlays also filtered': 'if(!reveal && !known.knowsOrDetects(viewer.getUUID(),t.dimension,t.x,t.z,' in npc,
 'same reveal command toggles map reveal': 'ClaimEvents.sendMapSnapshot(player)' in patrol and 'then(Commands.literal("revealall")' in patrol,
 'reveal all always operator-only': 'player.hasPermissions(2) && REVEAL_ALL.contains' in patrol,
 'discovery persists per player': 'bannerclaim_known_holding_locations' in discovery and 'player.putUUID("uuid", viewer)' in discovery and 'setDirty()' in discovery,
 'reveal does not write permanent sightings': 'if (!own && !publicPoi && !reveal && !discoveries.knowsOrDetects(' in claim and '(revealAll || knownHoldings.knowsOrDetects(' in npc,
 'owned regiments participate in detection': 'effectiveSightChunks(patrol) * 16' in patrol and 'patrol.owner.equals(player.getUUID())' in patrol,
 'dimension separated with squared-radius test': 'dimension.equals(observer.dimension())' in vision and 'dx * dx + dz * dz <= radius * radius' in vision,
 'large holdings detect by area, not only center': 'HoldingMapVisibility.detectsArea(observers,c.dimension' in claim and 'static boolean detectsArea(' in vision,
 'no secret siege overlays sent': 'visibleSiegeChunks.add(chunk)' in claim and 'new ClaimMapSyncPayload(mapClaims,visibleSiegeChunks)' in claim,
 'no client-side only filtering': 'ClaimMapNetwork.sendSnapshot(player,new ClaimMapSyncPayload(mapClaims,visibleSiegeChunks))' in claim,
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL')+': '+name)
assert all(checks.values())
print('PASS: Phase 12 holding discovery & Reveal All integration assertions')

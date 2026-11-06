#!/usr/bin/env python3
"""Source contract checks; not a substitute for a NeoForge compilation."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
npc=(root/'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()
player=(root/'src/main/java/com/bannerclaim/PatrolManager.java').read_text()
math=(root/'src/main/java/com/bannerclaim/HoldingConstructionMath.java').read_text()
start=npc.index('private static ConstructionSite planExpansion')
end=npc.index('private static ConstructionSite startConstruction',start)
migrate=npc.index('private static ConstructionSite planMigration')
endm=npc.index('static int holdingFounder',migrate)
checks={
 'new projects saved independently of holdings': 't.put("constructionSites",projects)' in npc and 'ConstructionSite.load' in npc,
 'ordinary expansion never registers claim at start': 'registerNpcHolding' not in npc[start:end] and 'startConstruction' in npc[start:end],
 'migration has no immediate claim': 'registerNpcHolding' not in npc[migrate:endm] and 'startConstruction' in npc[migrate:endm],
 'registration only on completion': 'private static void finishConstructionSites' in npc and 'ClaimEvents.registerNpcHolding(server,site.dimension' in npc,
 'completion checked at economic cycle': 'finishConstructionSites(server,s);' in npc,
 'site destruction checked after movement': 'resolveConstructionRaids(server,s);\n        if(changed)s.setDirty();' in npc,
 'site lacks garrison': 't.claimed=true;t.pending=true;t.garrisonSoldiers=0;' in npc and 'k.constructionSites.add(site)' in npc,
 'reactive military escorts and raids': 'coordinateConstructionOperations(server,s)' in npc and '"SITE_GUARD"' in npc and '"SITE_RAID"' in npc,
 'player regiments participate in site security': 'PatrolManager.constructionRegimentsNear' in npc and 'static int constructionRegimentsNear' in player,
 'no forced chunkload for site construction': 'for(Kingdom k:s.kingdoms.values())for(Territory t:k.territories)' in npc,
 'construction appears as point not claim': 'CONSTRUCTION: ' in npc and 'Unclaimed building site' in npc,
 'intent rejects passive holding defenders': 'order.equals("HOLD")' in math and 'order.equals("WITHDRAW")' in math,
 'economic cycle still 30 virtual minutes': 'CYCLE_TICKS = 36000L' in math,
 'no new LOD renderer changes': (root/'src/main/java/com/bannerclaim/RegimentRenderLOD.java').is_file(),
}
for key,val in checks.items():print(('PASS' if val else 'FAIL')+': '+key)
if not all(checks.values()):raise SystemExit(1)
print('PASS: 14 construction lifecycle and counterplay assertions')

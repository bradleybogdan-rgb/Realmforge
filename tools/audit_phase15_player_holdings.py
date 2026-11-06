#!/usr/bin/env python3
"""Phase 15 source-path checks; not a full NeoForge compilation or play test."""
from pathlib import Path
r=Path(__file__).resolve().parents[1]
j=lambda name:(r/'src/main/java/com/bannerclaim'/f'{name}.java').read_text()
ui=(r/'src/main/resources/assets/bannerclaim/web-ledger/ledger.js').read_text()
editor=(r/'src/main/resources/assets/bannerclaim/faction-editor/app.js').read_text()
player=j('PlayerHoldingConstruction');crew=j('ConstructionCrew');npc=j('NpcKingdomManager');claim=j('ClaimEvents');bridge=j('LedgerWebBridge');net=j('ClaimMapNetwork');patrol=j('PatrolManager');click=j('PatrolMapClick')
tests={
'No new white-banner claims on manual placement': 'White banners remain legal decorations. They do NOT create holdings.' in claim and 'Player holdings are established in Kingdom Ledger' not in claim,
'Claim registration called only after simulated construction': 'HoldingConstructionMath.cycleCompleted(now,p.site.readyAt)' in player and 'ClaimEvents.registerPlayerHolding(server,p.owner' in player,
'Player construction shares economic loop': 'PlayerHoldingConstruction.finishCycle(server)' in npc,
'Admin economic cycles advance virtual time': 's.virtualTimeOffset+=newTime-oldTime;' in npc,
'Saved NBT projects, garrisons and workers': 'bannerclaim_player_hold_construction' in player and 'n.put("detachments",detachments)' in player and 'SITE_TAG' in crew,
'Founding garrison ten soldiers': 'STARTING_GUARDS=10;' in player and 'new Detachment(1,true)' in player,
'Initial guard charged into founding': 'STARTING_GUARDS*GUARD_COST' in player,
'NPC construction has ten protective guards': 'site.garrisonSoldiers=10;' in npc and 'site.garrisonSoldiers-=losses' in npc,
'NPC site survivors transfer to finished hold': 't.garrisonSoldiers=site.garrisonSoldiers' in npc,
'Player construction can be overrun': 'hostileConstructionCompaniesForPlayer' in player and 'removeProject(server,s,p,' in player,
'Worker HYW entity registered and bounded': '"hundred_years_war","craftsman"' in crew and 'countFor(String id)' in crew and 'Math.floorMod(id.hashCode(),5)' in crew,
'Worker cleanup on completion/destruction': 'ConstructionCrew.retire(server,p.id())' in player and 'ConstructionCrew.retire(server,' in npc and 'entity.discard();return;' in crew,
'Worker chunks load naturally': 'level.hasChunk(site.x()>>4,site.z()>>4)' in crew,
'Worker tracking prevents duplicate slots': 'occupied[slot]' in crew and 'worker.discard()' in crew,
'Ledger exposes construction progress': '"construction", PlayerHoldingConstruction.forWeb(player)' in bridge and 'p.site.completionPercent' in player,
'Kingdom Manager supports hold founding': "['holdings','Establish Holds']" in ui and "action('establish_hold'" in ui,
'Xaero map selection packet': 'HoldSelectionPayload.TYPE' in net and 'PatrolMapClick.beginHolding' in net and 'new PatrolPacket(order' in click,
'Server validates map location and payment': 'checkLocation(player.server,player.getUUID(),dim,x,z)' in player and 'ClaimEvents.consumeEmeralds(player,cost)' in player,
'Operator instant claim command': 'Commands.literal("bannerclaimhold")' in player and 'Commands.literal("instant")' in player,
'Garrisons can upgrade to five 10-slot tiers': 'if(level>=5)' in player and 'p.garrisons.add(new Detachment(level+1,false))' in player,
'Independent garrison casualties persist': 'BannerClaimPlayerGarrisonSite' in claim and 'soldierDeath(LivingDeathEvent event)' in player,
'Garrisons recruit through server validated purchases': 'static String recruit(ServerPlayer player' in player and 'ClaimEvents.consumeEmeralds(player,charge)' in player,
'Garrison roster configured from saved HYW doctrines': 'companyPlanForMuster(player,doctrine)' in player and 'HywTroopItems.isUnit' in player,
'World Map fog and reveal all respected': 'HoldingDiscoveryData.get(viewer.server).knowsOrDetects' in player and 'if(!owner&&!revealAll' in player,
'Legacy regiments remain saved': 'NPC_COMPANY_SOLDIERS=10' in npc and 'mustered=new java.util.ArrayList<>()' in patrol and 'roster.size()!=10&&roster.size()!=50' in j('DiplomacyManager'),
'New player doctrines 10 slots': 'Array.from({length:existing?.length?existing.length:10}' in editor and 'New regimental doctrines have exactly ten slots' in j('DiplomacyManager'),
'Regiment renamed in interfaces': 'Regiment Manager' in ui and 'Regiment Manager' in editor,
'Admin completed holding appears in Xaero': 'for(ServerPlayer viewer:server.getPlayerList().getPlayers())' in player and 'ClaimEvents.sendMapSnapshot(viewer)' in player,
}
failed=[k for k,v in tests.items() if not v]
for k,v in tests.items():print(('PASS: ' if v else 'FAIL: ')+k)
if failed:raise SystemExit(f'FAILED {len(failed)} of {len(tests)} source path checks')
print(f'PASS: {len(tests)} Phase 15 integration assertions (source-level only)')

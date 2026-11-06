#!/usr/bin/env python3
"""Static integration checks for the personal-deed and standings update.
This is deliberately not a substitute for compiling NeoForge or testing in game.
"""
from pathlib import Path
p=Path(__file__).resolve().parents[1]
j=lambda n:(p/'src/main/java/com/bannerclaim'/n).read_text(encoding='utf-8')
web=(p/'src/main/resources/assets/bannerclaim/web-ledger/ledger.js').read_text(encoding='utf-8')
checks={
 'personal direct damage': 'PersonalCombatDeeds.directKiller(event.getSource())' in j('RenownManager.java'),
 'no broad renown ownership attribution': 'EnvironmentalResponsibility.responsible(mob,event.getSource())' not in j('RenownManager.java'),
 'direct source checks projectile owner': 'projectile.getOwner() instanceof ServerPlayer' in j('PersonalCombatDeeds.java'),
 'indirect village crimes lack personal deeds': 'personal?1:0' in j('WorldChronicle.java'),
 'indirect pet crime deeds separated': 'd.deedCount' in j('EnvironmentalResponsibility.java'),
 'diplomacy source responsibility retained': 'EnvironmentalResponsibility.responsible(event.getEntity(),event.getSource())' in j('TerritoryConduct.java'),
 'npc conquest history hook': '"HOLD_GAIN"' in j('NpcKingdomManager.java') and '"HOLD_LOSS"' in j('NpcKingdomManager.java'),
 'npc battle history hook': '"BATTLE_WIN"' in j('NpcKingdomManager.java'),
 'player raid history hook': '"VASSAL_GAIN"' in j('ClaimEvents.java'),
 'player army score from real rosters': 'kingdomStandingArmy' in j('PatrolManager.java'),
 'persistent metadata': 'bannerclaim_kingdom_distinctions_v1' in j('KingdomDistinctions.java'),
 'stable titles': 'HOLD_DAYS=3' in j('KingdomDistinctions.java'),
 'native standings UI': 'World Standings' in j('DiplomacyScreen.java'),
 'web standings UI': "['standings','World Standings']" in web,
 'new server/client packet': 'myStandings' in j('DiplomacySnapshotPayload.java'),
 'maintenance audit snapshot includes kingdom standings': 'new DiplomacySnapshotPayload.Kingdom("other","Other","red","WAR","azure_lion",List.of("The Great Host"))' in (p/'src/audit/java/com/bannerclaim/MaintenanceAudit.java').read_text(encoding='utf-8'),
 'maintenance audit snapshot includes player standings': '"azure_lion",List.of("The Golden Crown"));' in (p/'src/audit/java/com/bannerclaim/MaintenanceAudit.java').read_text(encoding='utf-8'),
 'no renderer changes': all((p/'src/main/java/com/bannerclaim'/name).exists() for name in ['RegimentRenderLOD.java','RegimentLODSettingsScreen.java']),
}
for name,ok in checks.items():print(('PASS' if ok else 'FAIL')+': '+name)
if not all(checks.values()):raise SystemExit(1)
print(f"PASS: all {len(checks)} kingdom distinction integration assertions")

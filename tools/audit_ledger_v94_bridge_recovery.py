#!/usr/bin/env python3
"""Source contract for the recovered Ledger V94 callsite reconciliation."""
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
bridge=(ROOT/"src/main/java/com/bannerclaim/LedgerWebBridge.java").read_text()
service=(ROOT/"src/main/java/com/bannerclaim/LedgerV2EconomyDiplomacyService.java").read_text()
ext=(ROOT/"src/main/java/com/bannerclaim/LedgerV94Ext.java").read_text()
checks=[
("player culture uses existing V94 extension", 'LedgerV94Ext.playerCulture(player)' in bridge),
("player color uses existing V94 extension", 'LedgerV94Ext.playerRgbColor(player)' in bridge),
("legacy culture lookup removed", 'DiplomacyManager.cultureForTeam' not in bridge),
("legacy color lookup removed", 'DiplomacyManager.rgbHexForTeam' not in bridge),
("kingdom creation routes to V94 extension", 'LedgerV94Ext.establishKingdom(player,name,colorHex,culture,primary,secondary,heraldryEncoded)' in bridge),
("nonexistent legacy establishment call removed", 'DiplomacyManager.establishKingdom' not in bridge),
("extension culture API exists", 'public static String playerCulture(ServerPlayer player)' in ext),
("extension RGB API exists", 'public static String playerRgbColor(ServerPlayer player)' in ext),
("extension creation accepts hex color", 'public static String establishKingdom(ServerPlayer player, String name, String colorHex' in ext),
("missing vassalization handler is not referenced", 'FeudalIndependenceV94' not in service),
("vassalization is explicitly gated", 'Player vassalization is not source-recovered yet; no action was applied.' in service),
]
for label,ok in checks:
 print(("PASS" if ok else "FAIL")+": "+label)
if not all(ok for _,ok in checks):
 raise SystemExit(1)
print(f"PASS: {len(checks)} source-contract checks")

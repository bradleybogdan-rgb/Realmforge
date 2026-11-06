#!/usr/bin/env python3
"""Regression checks for the WebGUI Quickstart empty-index failure."""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
js = (root / 'src/main/resources/assets/bannerclaim/web-ledger/ledger.js').read_text()
bridge = (root / 'src/main/java/com/bannerclaim/LedgerWebBridge.java').read_text()
manager = (root / 'src/main/java/com/bannerclaim/NpcKingdomManager.java').read_text()

checks = {
    'Quickstart explicitly passes numeric index 0':
        "sendAdmin('quickstart','',0,'','Generate eight NPC kingdoms in this world?')" in js,
    'Web dispatch accepts Quickstart': '"quickstart", "debug_record_start"' in bridge,
    'Missing or null integer defaults to zero':
        'if (!data.has(key) || data.get(key).isJsonNull()) return 0;' in bridge,
    'Empty optional index defaults to zero':
        'if (value.isEmpty()) return 0;' in bridge,
    'Malformed nonempty indexes are rejected with field name':
        'throw new IllegalArgumentException("Invalid numeric field: " + key, ex);' in bridge,
    'Web Quickstart calls real command and reports result':
        'NpcKingdomManager.quickstart(player.createCommandSourceStack());' in bridge,
    'Generic admin actions remain supported':
        'NpcKingdomManager.adminWebAction(player,new AdminActionPayload(command,kingdom,index,argument));' in bridge,
    'Existing Quickstart still validates location and sites':
        'static int quickstart(CommandSourceStack src)' in manager and
        'No safe separated dry-land site' in manager,
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ': ' + label)
if not all(checks.values()):
    raise SystemExit(1)

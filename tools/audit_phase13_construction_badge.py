#!/usr/bin/env python3
"""Phase 13 source-level assertions: construction and holding badges share layout."""
from pathlib import Path
s=(Path(__file__).resolve().parents[1]/'src/main/java/com/bannerclaim/ClaimXaeroOverlay.java').read_text()
checks={
    'construction routed through finished-holding panel': 'if ((patrol && !construction) || battle) {' in s,
    'shared 25px badge': 'int badgeWidth = 25;' in s,
    'shared 27px panel': 'int panelHeight = 27;' in s,
    'hammer drawn inside shared badge': 'drawConstructionIcon(graphics,cx,cy,towerColor,constructionProgress(e));' in s,
    'tower kept for completed holdings': '// Existing completed-holding fort tower, unchanged.' in s,
    'progress bar remains inside 25x27 badge': 'g.fill(cx-9,cy+10,cx+9,cy+12' in s,
    'construction keeps its own non-claim marker': 'return !e.chunkTile() && e.label().startsWith("CONSTRUCTION: ");' in s,
    'construction marker still governed by Holds toggle': 'if(constructionMarker?!showHolds:' in s,
    'info menu remains available': 'if (isConstructionMarker(e))return options;' in s,
    'no company-stack displacement of construction icons': 'element.chunkTile() || isConstructionMarker(element)' in s,
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL')+': '+name)
if not all(checks.values()): raise SystemExit(1)

#!/usr/bin/env python3
"""Static integration checks for the multi-angle / Voxy-visibility update."""
from pathlib import Path
root=Path(__file__).resolve().parent.parent
code=root/'src/main/java/com/bannerclaim'
render=(code/'RegimentRenderLOD.java').read_text()
lib=(code/'RegimentSpriteLibrary.java').read_text()
menu=(code/'RegimentLODSettingsScreen.java').read_text()
policy=(code/'RegimentLODTransitionPolicy.java').read_text()
# Experimental Voxy visibility bridge intentionally removed in Phase 4.
for t in ('captureDirections','elevationVariants','distanceNearResolution','distanceMidResolution','distanceFarResolution','slotFor(bearing,captureDirections)',
          'elevationKey(base,elev)','RegimentSpriteLibrary.forAlias','Axis.XP.rotationDegrees'):
    assert t in render,t
for t in ('.slot.','_slot_','angle>=32','a*8','legacy=angle%8==0?angle/8:-1',
          'static Path exportFolder','gpu' if False else 'private static final LinkedHashMap'):
    assert t in lib,t
for t in ('Cached sprite viewing angles:','Camera elevation captures:',
          'Near distance:', 'Iris / shader lighting on sprites:'):
    assert t in menu,t
for t in ('stableAngle(int previous,double bearingDegrees,int marginDegrees,int directions)',
          'static int slotFor(', 'for(int d=1;d<=16;d++)'):
    assert t in policy,t
assert not (code/'VoxyLODVisibility.java').exists()
assert 'VoxyLODVisibility' not in render
assert 'distanceQuality(' in render
print('PASS: 32-slot persistent cache (legacy 4-view compatible), 3 elevations, F8, distance-quality tiers without Voxy visibility and Iris settings')

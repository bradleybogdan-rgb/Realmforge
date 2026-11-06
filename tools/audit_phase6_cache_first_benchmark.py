#!/usr/bin/env python3
"""Source-level Phase 6 integration audit; NOT a NeoForge build."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
p=root/'src/main/java/com/bannerclaim'
r=(p/'RegimentRenderLOD.java').read_text()
b=(p/'RegimentBenchmarkRunner.java').read_text()
u=(p/'RegimentLODSettingsScreen.java').read_text()
policy=(p/'RegimentCapturePolicy.java').read_text()
assert 'autoCaptureRoster=false' in r
assert 'autoCaptureExplicitOptIn' in r
assert 'manualCaptureSession=false' in r
assert 'RegimentCapturePolicy.mayQueue' in r
assert 'RegimentCapturePolicy.mayProcess' in r
assert 'if((manualCaptureSession || (regimentMember && autoCaptureRoster)) && !isIrisShadowPass())' in r
assert 'if(capturePermitted() && (mask&(1<<wanted))==0' in r
assert 'ViewCone cone=viewCone(event.getCamera(),mc);' in r
assert 'visibleAhead(cone,dx,dy,dz,48)' in r
assert 'F8' not in policy
assert 'page==6' in u and 'Capture loaded mobs (all types)' in u and 'Background auto-capture (advanced)' in u
assert 'Far capture-saving from ' in u and u.index('Far capture-saving from ')>u.index('if(page==6)')
assert b.count('new Plan(')==14
for term in ('Distant FOV ON','Distant FOV OFF','Far grouping ON','Far grouping OFF',
             'Remote physical stream only','Virtual formations only','phase6-cache-first-fov-group-isolation',
             'RegimentRenderLOD.frontFovOnly=saved.fovEnabled();','RegimentRenderLOD.farGroupEnabled=saved.farGroupEnabled();',
             'RegimentRenderLOD.setCaptureSession(saved.manualCapture());',
             'RegimentRenderLOD.benchmarkFovRejected()', 'drawn_remote_sprites', 'remote_grouping_saved'):
    assert term in b,term
assert 'case 1,4 -> true' in b and 'case 2,4 -> true' in b
for old in ('VoxyLODVisibility','voxyTerrainOcclusion','temporalOcclusionFrames'):
    assert old not in r
print('PASS: cache-first behavior, manual workflow, 14 stages, FOV/group/stream isolation, restore and no Voxy checks')

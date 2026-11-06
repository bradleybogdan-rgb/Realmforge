#!/usr/bin/env python3
from pathlib import Path
p=Path(__file__).resolve().parent.parent/'src/main/java/com/bannerclaim'
r=(p/'RegimentRenderLOD.java').read_text()
u=(p/'RegimentLODSettingsScreen.java').read_text()
n=(p/'RegimentChunkloadTest.java').read_text()
b=(p/'RegimentBenchmarkRunner.java').read_text()
assert not (p/'VoxyLODVisibility.java').exists()
for term in ('VoxyLODVisibility','voxyTerrainOcclusion','temporalOcclusionFrames'):
    assert term not in r, f'lingering visibility work: {term}'
    assert term not in u, f'lingering F8 setting: {term}'
assert 'RegimentLODInterest.wants(viewer,1)' in n
assert 'RegimentLODInterest.wants(viewer,2)' in n
assert 'distanceQuality(physicalResolution' in r
assert 'distanceQuality(remoteResolution' in r
assert 'distanceQuality(virtualResolution' in r
assert 'LOD ON local regiments only' in b
assert 'loaded_regiment_members' in b
assert 'physical_regiment_ab_valid' in b
assert 'Near distance:' in u and 'Middle distance:' in u and 'Far distance:' in u
assert 'playToServer(RegimentLODInterestPayload.TYPE' in (p/'ClaimMapNetwork.java').read_text()
print('PASS: no Voxy occlusion workload, distance-band settings, client interest gating, and benchmark validity checks')

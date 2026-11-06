#!/usr/bin/env python3
"""Structural regression audit for Phase 3 profiler source. Does not compile NeoForge."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]/'src/main/java/com/bannerclaim'
check={
    'RegimentBenchmarkRunner.java': ['BenchmarkProbePayload','tick()','frame()','start(boolean quickMode)','cancel()','restore()','ZipOutputStream',
        'report.json','stages.csv','perTick(0)','perTick(1)','perTick(2)','perTick(3)',
        'LOD OFF (3D baseline)','LOD ON (saved settings)','LOD ON 32px','LOD ON 64px','LOD ON 128px',
        'LOD ON 16px all distances','LOD ON adaptive 128/64/32px','LOD ON local regiments only',
        'RegimentRenderLOD.distanceNearResolution', 'loaded_mobs','server_avg_ms', 'max_player_drift_blocks'],
    'RegimentBenchmarkServer.java':['ServerTickEvent.Pre','ServerTickEvent.Post','finishTask','tickSequence','RegimentBenchmarkSamplePayload'],
    'RegimentBenchmarkProbePayload.java':['CustomPacketPayload','STREAM_CODEC'],
    'RegimentBenchmarkSamplePayload.java':['CustomPacketPayload','STREAM_CODEC','aiNanos','kingdomNanos'],
    'RegimentLODSettingsScreen.java':['Benchmark','Quick A/B benchmark','Full A/B benchmark','Stop benchmark'],
    'RegimentRenderLOD.java':['RegimentBenchmarkRunner.frame();'],
    'BannerClaimClient.java':['RegimentBenchmarkRunner.tick();','RegimentBenchmarkRunner.cancel();'],
    'ClaimMapNetwork.java':['RegimentBenchmarkProbePayload.TYPE','RegimentBenchmarkSamplePayload.TYPE'],
    'BannerClaim.java':['RegimentBenchmarkServer.class'],
    'BannerAI.java':['finishTask("ai",benchmarkStart)'],
    'PatrolManager.java':['finishTask("patrol",benchmarkStart)'],
    'NpcKingdomManager.java':['finishTask("kingdom",benchmarkStart)'],
    'RegimentCommandBridge.java':['finishTask("roster",benchmarkStart)'],
}
for filename,terms in check.items():
    src=(root/filename).read_text()
    missing=[t for t in terms if t not in src]
    assert not missing,f'{filename}: {missing}'
s=(root/'RegimentBenchmarkRunner.java').read_text()
assert s.count('new Plan(')==14
assert 'mc.level.entitiesForRendering()' in s
assert 'RegimentRenderLOD.setTierResolution(0,saved.physical())' in s
assert 'RegimentRenderLOD.setTierResolution(1,saved.remote())' in s
assert 'RegimentRenderLOD.setTierResolution(2,saved.virtual())' in s
print('PASS: 14 benchmark stages, client/server recording, per-subsystem timing, restoration, report export, UI wiring')

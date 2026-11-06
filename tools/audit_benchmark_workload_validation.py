#!/usr/bin/env python3
"""Checks Phase 3.1 additions without claiming NeoForge compilation."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
runner=(root/'src/main/java/com/bannerclaim/RegimentBenchmarkRunner.java').read_text()
renderer=(root/'src/main/java/com/bannerclaim/RegimentRenderLOD.java').read_text()
ui=(root/'src/main/java/com/bannerclaim/RegimentLODSettingsScreen.java').read_text()
for key in ('registered_regiment_members','loaded_regiment_members','remote_snapshots','virtual_snapshots','drawn_distant_sprites','workload_class','initial_workload','physical_regiment_ab_valid','workload_validation.txt'):
    assert key in runner, key
for key in ('benchmarkRegisteredMembers()', 'benchmarkRemoteSnapshots()', 'benchmarkVirtualSnapshots()', 'benchmarkDrawnDistantSprites()'):
    assert key in renderer and key in runner,key
assert "benchmarkHasMember" in renderer and "benchmarkHasMember" in runner
assert 'RegimentBenchmarkRunner.sceneStatus()' in ui
assert 'NO LOADED PHYSICAL REGIMENTS' in runner
assert 'saved=new Settings' in runner and 'restore();' in runner
assert 'mc.level.entitiesForRendering()' in runner
assert 'The result is NOT a physical regiment LOD stress comparison' in runner
print('PASS: workload guardrails, counts, CSV/JSON/summary export, stage notes and F8 display')

#!/usr/bin/env python3
"""Phase 7 static invariants. Does not prove NeoForge compilation or renderer compatibility."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
java=root/'src/main/java/com/bannerclaim'
r=(java/'RegimentRenderLOD.java').read_text()
u=(java/'RegimentLODSettingsScreen.java').read_text()
b=(java/'RegimentBenchmarkRunner.java').read_text()
l=(java/'RegimentSpriteLibrary.java').read_text()
checks=[
 ('registry list', 'for(EntityType<?> type:BuiltInRegistries.ENTITY_TYPE)' in r),
 ('client-only prototypes', 'Entity sample=type.create(mc.level)' in r and 'addFreshEntity' not in r),
 ('only Mob captures', 'if(!(sample instanceof Mob mob))' in r),
 ('renderer validation', 'instanceof LivingEntityRenderer<?,?> livingRenderer' in r),
 ('one-shot registration', 'static boolean startRegistryCapture()' in r),
 ('bounded queue', 'REGISTRY_QUEUE_WINDOW=8' in r and 'if(spawned++>=2)return' in r),
 ('no mob renderer suppression', 'if(!enabled || !regimentMember)return;' in r),
 ('capture while lod disabled', 'if((!enabled && !capturePermitted())' in r),
 ('manual all observed mobs', 'if(!regimentMember && !manualCaptureSession)return;' in r),
 ('registry capture bypasses MEMBERS', 'if(!job.registry() && !manualCaptureSession && !MEMBERS.contains' in r),
 ('no shadow capture', 'if(isIrisShadowPass())return;' in r),
 ('explicit capture only', 'registryCaptureActive=false;' in r and 'autoCaptureRoster=false' in r),
 ('persistent sprite alias', 'RegimentSpriteLibrary.capture(job.key(),job.alias(),job.view(),img' in r),
 ('registry type alias', '"entity:"+BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())' in r),
 ('report manifest', 'registry-capture-report.csv' in r and 'captured_views,expected_views' in r),
 ('UI triggers', 'Capture ALL registered mob types' in u and 'Stop full mob registry capture' in u),
 ('UI unloaded captures', 'Capture loaded mobs (all types)' in u),
 ('benchmark protection', 'Stop the full mob sprite capture before benchmarking' in b),
 ('library still persists', 'Files.createDirectories(directory())' in l and 'image.writeToFile(target)' in l),
 ('no Voxy bridge', 'VoxyLODVisibility' not in r and 'voxyTerrainOcclusion' not in r),
]
for name,ok in checks:
    if not ok: raise AssertionError(name)
print('PASS: '+str(len(checks))+' Phase 7 registry sweep, capture, persistence, benchmark and safety invariants')

#!/usr/bin/env python3
"""Check fallbacks, persistent master cache, roster packet and F8 quality controls."""
from pathlib import Path
import struct
root=Path(__file__).resolve().parent.parent
assets=root/'src/main/resources/assets/bannerclaim/textures/gui'
code=root/'src/main/java/com/bannerclaim'
renderer=(code/'RegimentRenderLOD.java').read_text()
lib=(code/'RegimentSpriteLibrary.java').read_text()
screen=(code/'RegimentLODSettingsScreen.java').read_text()
roster=(code/'RegimentVirtualLODTransfer.java').read_text()
for size in (128,64,32,16,8):
    for kind in ('soldier','archer','cavalry','artillery'):
        name=assets/f'virtual_{kind}_{size}.png'
        header=name.read_bytes()[:24]
        assert header[:8]==b'\x89PNG\r\n\x1a\n',name
        assert struct.unpack('>II',header[16:24])==(size,size),name
for token in ('physicalResolution','remoteResolution','virtualResolution','autoCaptureRoster',
              'RegimentSpriteLibrary.forAlias','RegimentSpriteLibrary.forKey',
              'RegimentSpriteLibrary.capture','irisShaderLighting','impostorShadows'):
    assert token in renderer,token
for token in ('config/bannerclaim-regiment-lods','image.writeToFile(target)',
              'assets/bannerclaim/regiment_lod_library/', 'NativeImage.read(source)',
              'static Path exportFolder'):
    assert token in lib,token
for token in ('Nearby physical:','Remote physical:','Virtual regiments:',
              'Export captured sprite library','Capture loaded mobs (all types)',
              'Iris / shader lighting on sprites:'):
    assert token in screen,token
for token in ('List<Unit> units','MAX_TYPES=32','roster(List<String> ids)'):
    assert token in roster,token
assert 'RegimentVirtualLODTransfer.roster(p.roster)' in (code/'NpcKingdomManager.java').read_text()
assert 'RegimentVirtualLODTransfer.roster(unitIds)' in (code/'PatrolManager.java').read_text()
assert 'unitAliases.getOrDefault(id,"")' in (code/'RegimentChunkloadTest.java').read_text()
print('PASS: 20 fallback sprites, persistent master library, composition packets, three F8 quality tiers, Iris settings')

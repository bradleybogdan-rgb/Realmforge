from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from PIL import Image
import hashlib,json,io,time
R=Path('/mnt/data');W=R/'realmforge_v254_work'
base=R/'realmforge-1.6.2-dragonborn.18-command-wheel-v25.3-RENDER-FIX-TEST.jar'
out=R/'realmforge-1.6.2-dragonborn.18-command-wheel-targets-v25.4-TEST.jar'
replacements={}
for p in (W/'patch_classes').rglob('*.class'):replacements[str(p.relative_to(W/'patch_classes')).replace('\\','/')]=p.read_bytes()
for name in ['V251WheelLayout','V254PatrolMarker','V254TargetRules','V254TargetsClient','V254TargetsClient$Profile','V254TargetsScreen']:
 p=W/'build'/'com/bannerclaim'/f'{name}.class'
 replacements[f'com/bannerclaim/{name}.class']=p.read_bytes()
for p in (W/'assets').rglob('*.png'):
 with Image.open(p) as im:
  assert im.size==(2048,2048) and im.mode=='RGBA',p
 replacements['assets/'+str(p.relative_to(W/'assets')).replace('\\','/')]=p.read_bytes()
print('Replacing/adding',len(replacements),'entries');print('Changed classes:',len([s for s in replacements if s.endswith('.class')]))
with ZipFile(base) as zin, ZipFile(out,'w',compression=ZIP_DEFLATED,compresslevel=2,allowZip64=True) as zout:
 baseNames=set(zin.namelist())
 for info in zin.infolist():
  data=replacements.pop(info.filename,zin.read(info))
  zout.writestr(info,data,compress_type=info.compress_type,compresslevel=2 if info.compress_type==ZIP_DEFLATED else None)
 for name,data in sorted(replacements.items()):zout.writestr(name,data,compress_type=ZIP_DEFLATED,compresslevel=6)
with ZipFile(base) as zin,ZipFile(out) as zout:
 ins=set(zin.namelist());ons=set(zout.namelist());assert zin.testzip() is None;assert zout.testzip() is None
 assert len(zout.namelist())==len(ons), 'duplicate ZIP names'
 changes=[x for x in sorted(ins&ons) if zin.getinfo(x).CRC!=zout.getinfo(x).CRC]
 additions=sorted(ons-ins)
 assert all(x.startswith('assets/bannerclaim/textures/gui/rf_unified') or x.startswith('com/bannerclaim/') for x in changes+additions)
 assert len(changes)>=15 and len(additions)>=5,(changes,additions)
 report={'base':base.name,'output':out.name,'bytes':out.stat().st_size,'entries':len(ons),'changed':changes,'added':additions,'sha256':hashlib.sha256(out.read_bytes()).hexdigest(),'zip_integrity':'passed','minecraft_launch':'not tested','server_rules':'unit-owner-authorized; per-regiment save data; per-companion persistent data','target_editor':'mob registry grouping, custom presets, rename/copy/delete; local saved profiles'}
(W/'build_report.json').write_text(json.dumps(report,indent=2))
print(json.dumps(report,indent=2)[:8000])

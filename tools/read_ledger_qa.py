"""Inspect actual Minecraft screenshot QA reports; optional annotated PNG via Pillow.
Usage: python tools/read_ledger_qa.py <screenshot_file_or_json_file>
"""
from pathlib import Path
import json,sys
if len(sys.argv)!=2:sys.exit(__doc__)
p=Path(sys.argv[1]); meta=p.with_suffix('.json')
if not meta.exists():sys.exit(f'No matching report: {meta}')
obj=json.loads(meta.read_text(encoding='utf-8'))
print(f"{obj.get('screen')}, {obj.get('scope')}: {obj.get('warningCount')} warnings")
for issue in obj.get('warnings',[]):print(' !',issue)
print(f"{obj.get('visibleWidgetCount')} visible widgets, {obj.get('textCount')} text runs")
try:
 from PIL import Image, ImageDraw
 im=Image.open(meta.with_suffix('.png')).convert('RGB');draw=ImageDraw.Draw(im)
 scale=im.width/max(1,obj.get('screenWidth',im.width))
 for e in obj.get('widgets',[]):
  l,t,w,h=(int(e[k]*scale) for k in ('x','y','width','height'))
  draw.rectangle((l,t,l+w,t+h),outline='#6DD8B1',width=2)
 for e in obj.get('text',[]):
  l,t,w,h=(int(e[k]*scale) for k in ('x','y','width','height'))
  draw.rectangle((l,t,l+w,t+h),outline='#F6C75F',width=1)
 dest=meta.with_name(meta.stem+'_bounds.png');im.save(dest)
 print('Annotated:',dest)
except ImportError:
 print('Install Pillow if you want an annotated image: pip install pillow')

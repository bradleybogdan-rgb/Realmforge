from PIL import Image,ImageDraw,ImageFilter
import math, pathlib, os
OUT=pathlib.Path('/mnt/data/realmforge_v254_work/assets/bannerclaim/textures/gui');OUT.mkdir(parents=True,exist_ok=True)
S=2048; K=S/640; M=S/2
# Draw directly at 2048px, 3.2x the original 640px source. No procedural noise, dots or jagged fill overlaps.
def p(r,a):return M+r*K*math.cos(math.radians(a)), M+r*K*math.sin(math.radians(a))
def pol(ri,ro,lo,hi):
 n=max(12, int(abs(hi-lo)*3));return [p(ro,lo+(hi-lo)*i/n) for i in range(n+1)]+[p(ri,hi-(hi-lo)*i/n) for i in range(n+1)]
def oval(d,r,fill=None,outline=None,w=1):d.ellipse((M-r*K,M-r*K,M+r*K,M+r*K),fill=fill,outline=outline,width=round(w*K))
def ringarc(d,r,lo,hi,fill,w=1):d.arc((M-r*K,M-r*K,M+r*K,M+r*K),lo,hi,fill=fill,width=max(1,round(w*K)))
def save(im,name): im.save(OUT/(name+'.png'),optimize=True)
base=Image.new('RGBA',(S,S),(0,0,0,0));d=ImageDraw.Draw(base)
# circular silhouette, each ring is opaque enough not to show square background
oval(d,295, fill=(9,30,31,226),outline=(40,104,99,210),w=1.2)
for rad,c in [(287,(8,30,31,236)),(276,(10,36,37,238)),(232,(16,42,42,246))]:oval(d,rad,fill=c)
# brushed solid rings, no random studs
for r,c,w in [(289,(39,99,95,200),1.5),(280,(21,69,67,200),1),(235,(182,148,93,230),1.7),(227,(23,61,59,235),3),(220,(206,177,123,238),1.4)]:oval(d,r,outline=c,w=w)
for i in range(5):
  start=-126+i*72+0.72;end=start+70.56
  clr=(32,58,59,242) if i%2 else (37,62,63,242)
  d.polygon(pol(87,214,start,end),fill=clr)
  # polished but quiet segment edges and no accidental color pixels
  ringarc(d,213.1,start,end,(105,150,146,232),w=1.4)
  ringarc(d,87.4,start,end,(21,48,47,240),w=1.8)
  for a in (start,end):d.line([p(87,a),p(215,a)],fill=(118,154,149,196),width=round(1.5*K),joint='curve')
for r,c,w in [(217,(184,168,130,238),1.3),(83,(228,186,112,251),2),(78,(65,116,110,235),1),(72,(18,49,48,235),1)]:oval(d,r,outline=c,w=w)
oval(d,82,fill=(7,28,30,253),outline=(230,184,109,254),w=2)
oval(d,75,outline=(58,105,101,218),w=1)
# smooth fine detailing only, no dots / bullets / artificial noise
for a in (-90,90):ringarc(d,275,a-33,a+33,(23,67,65,160),w=1)
save(base,'rf_unified_base_5')
for i in range(5):
 im=Image.new('RGBA',(S,S),(0,0,0,0));d=ImageDraw.Draw(im)
 start=-126+i*72+0.72;end=start+70.56
 d.polygon(pol(87.5,214,start,end),fill=(134,182,165,135))
 ringarc(d,214,start,end,(245,219,166,252),w=2)
 ringarc(d,87.5,start,end,(234,198,144,248),w=1.3)
 for a in (start,end):d.line([p(88,a),p(214,a)],fill=(229,205,164,242),width=round(K*1.4))
 save(im,f'rf_unified_main_{i}')

print('Created 5-sector main wheel:', len(list(OUT.glob('*.png'))))

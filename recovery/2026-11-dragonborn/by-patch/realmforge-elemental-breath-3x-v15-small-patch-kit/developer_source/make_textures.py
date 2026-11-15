from PIL import Image, ImageDraw, ImageFilter
from pathlib import Path
import math,random,numpy as np
root=Path('/mnt/data/v15_work/assets/bannerclaim/textures/particle'); root.mkdir(parents=True,exist_ok=True)
S=256

def sparkle(d,x,y,r,col):
    d.ellipse((x-r,y-r,x+r,y+r), fill=col)

def water_lance(spray=False):
    rand=random.Random(125+int(spray)); img=Image.new('RGBA',(S,S)); d=ImageDraw.Draw(img,'RGBA')
    for layer in range(3):
        points=[]
        for k in range(22):
            x=6 + k*10.7
            amp=(6 if not spray else 15) + 17*k/21
            y=128 + math.sin(k*.53+layer*1.1)*amp*.33
            points.append((x,y))
        thick= (31 if not spray else 18) - layer*9
        color=[(13,66,139,220),(22,148,218,231),(176,243,250,241)][layer]
        d.line(points,fill=color,width=thick,joint='curve')
        for x,y in points[2::2]:
            r=(7-layer*2) * rand.uniform(.6,1.4)
            sparkle(d,x,y,r,color)
    for i in range(82 if spray else 44):
        x=rand.uniform(18,253)
        span=(16 if not spray else 38)+(x/256)*14
        y=128+rand.gauss(0,span)
        r=rand.uniform(1.3,5.5) if spray else rand.uniform(1,3.1)
        sparkle(d,x,y,r,(130,236,251,rand.randint(110,230)))
    if not spray:
        d.line([(12,128),(49,123),(90,126),(145,112),(195,113),(247,100)], fill=(235,255,255,235),width=7,joint='curve')
    return img

def impact_water():
    rand=random.Random(18); img=Image.new('RGBA',(S,S)); d=ImageDraw.Draw(img,'RGBA')
    # surface pool at bottom
    for i in range(4):
        d.ellipse((16-i*2,197-i*4,240+i*2,244+i*2),fill=[(8,54,154,132),(20,122,211,180),(31,181,226,201),(121,246,252,185)][i])
    # upward splashing water tongues
    for i in range(28):
        x=128+rand.uniform(-97,97)
        y=205+rand.uniform(-17,14)
        h=rand.uniform(25,114)*(1-abs(x-128)/250)
        tipx=x+rand.uniform(-32,32)
        w=rand.uniform(3,14)
        d.polygon([(x-w,y),(x+w,y),(tipx,y-h)],fill=rand.choice([(32,165,227,211),(56,207,238,202),(128,240,251,224)]))
    for i in range(90):
        x=rand.uniform(9,247); y=rand.uniform(32,195)
        r=rand.uniform(1.5,6.0)*(1.0-y/430)
        sparkle(d,x,y,r,rand.choice([(152,244,252,195),(64,207,241,199),(205,253,255,221)]))
    return img

def gas_jet():
    rand=random.Random(34); img=Image.new('RGBA',(S,S));
    low=Image.new('RGBA',(S,S));d=ImageDraw.Draw(low,'RGBA')
    for i in range(86):
        frac=rand.random();x=7+frac*237;y=128+rand.gauss(0,11+frac*37)
        r=rand.uniform(9,24)+frac*24
        c=rand.choice([(47,93,29,100),(88,154,38,144),(137,183,34,135),(182,206,58,99)])
        d.ellipse((x-r,y-r,x+r,y+r),fill=c)
    low=low.filter(ImageFilter.GaussianBlur(7))
    img.alpha_composite(low)
    d=ImageDraw.Draw(img,'RGBA')
    for i in range(38):
        x=rand.uniform(12,250);y=128+rand.gauss(0,7+x*.11)
        r=rand.uniform(2,10)
        d.ellipse((x-r,y-r,x+r,y+r),fill=rand.choice([(117,205,55,180),(176,222,77,134),(58,139,33,150)]))
    return img

def gas_cloud(ground=False):
    rand=random.Random(98+int(ground));img=Image.new('RGBA',(S,S)); base=Image.new('RGBA',(S,S));d=ImageDraw.Draw(base,'RGBA')
    for i in range(95):
        x=rand.gauss(128,55) if not ground else rand.uniform(17,237)
        y=(rand.gauss(130,52) if not ground else rand.gauss(182,28))
        r=rand.uniform(15,37) if not ground else rand.uniform(12,33)
        c=rand.choice([(39,82,24,117),(76,121,23,144),(122,173,38,128),(184,199,56,102)])
        d.ellipse((x-r,y-r,x+r,y+r), fill=c)
    img.alpha_composite(base.filter(ImageFilter.GaussianBlur(5)))
    d=ImageDraw.Draw(img,'RGBA')
    for i in range(44):
        x=rand.gauss(129,56) if not ground else rand.uniform(26,230)
        y=rand.gauss(126,48) if not ground else rand.gauss(178,20)
        r=rand.uniform(3,11)
        sparkle(d,x,y,r,rand.choice([(150,216,55,119),(180,237,87,100),(54,110,26,134)]))
    return img

images={
    'rf_water_jet':water_lance(),
    'rf_water_spray':water_lance(True),
    'rf_water_splash':impact_water(),
    'rf_poison_jet':gas_jet(),
    'rf_poison_cloud':gas_cloud(),
    'rf_poison_ground':gas_cloud(True),
}
for n,im in images.items():
    im.save(root/f'{n}.png',optimize=True)
    arr=np.asarray(im)
    print(n,len(im.getbbox().__str__()),'nonzero',int((arr[:,:,3]>0).sum()),'alpha center',int(arr[128,128,3]))
# contact sheet
out=Image.new('RGB',(768,512),(29,35,39))
from PIL import ImageFont
D=ImageDraw.Draw(out)
for i,(n,im) in enumerate(images.items()):
    x=(i%3)*256;y=(i//3)*256
    for u in range(x,x+256,16):
      for v in range(y,y+256,16):
        if ((u-x)//16+(v-y)//16)%2==0:D.rectangle((u,v,u+15,v+15), fill=(48,53,56))
    out.paste(im,(x,y),im)
    D.text((x+9,y+230),n,fill=(255,255,255))
out.save('/mnt/data/v15_work/elemental_textures_preview.png')

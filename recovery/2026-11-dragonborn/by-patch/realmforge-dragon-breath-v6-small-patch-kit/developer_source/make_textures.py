from pathlib import Path
from zipfile import ZipFile
from PIL import Image, ImageFilter
from io import BytesIO
import numpy as np
src=Path('/mnt/data/realmforge-1.6.2-dragonborn.18-firebreath-impact-v5.jar')
dst=Path('/mnt/data/dragon_v6_work/kit/assets/bannerclaim/textures/particle')
dst.mkdir(parents=True,exist_ok=True)
with ZipFile(src) as z:
  for n in range(3):
    name=f'dragon_breath_fire_{n}.png'
    im=Image.open(BytesIO(z.read(f'assets/bannerclaim/textures/particle/{name}'))).convert('RGBA')
    arr=np.asarray(im).astype(np.float32)
    # Original texture has a fixed dark-red background. Derive temperature detail from
    # green intensity and keep a neutral white luminance mask so particle tint can
    # decide gold/orange/red instead of the sprite itself imposing red on every lane.
    intensity=np.clip((arr[:,:,1]-28.0)/224.0,0,1)
    hot=np.clip(intensity**0.72,0,1)
    neutral=172.0+83*hot
    output=np.zeros_like(arr)
    output[:,:,:3]=neutral[:,:,None]
    # Keep the flame center opaque. Reduce cold red halo opacity to 20% of old value.
    shape_alpha=arr[:,:,3] * (0.18 + 0.82*np.clip(intensity**0.54,0,1))
    alpha_img=Image.fromarray(np.uint8(np.clip(shape_alpha,0,255)),mode='L')
    soft=alpha_img.filter(ImageFilter.GaussianBlur(radius=1.12))
    output[:,:,3]=np.maximum(np.asarray(soft,dtype=np.float32)*0.31, shape_alpha*(0.35 + 0.65*intensity))
    # The brightest center remains high opacity; only the irregular perimeter feathers.
    out=Image.fromarray(np.uint8(np.clip(output,0,255)),mode='RGBA')
    out.save(dst/name,optimize=True)
    out.resize((384,384),Image.Resampling.NEAREST).save(Path('/mnt/data/dragon_v6_work')/f'preview_fire_{n}.png')
    arr2=np.array(out)
    print(name,'size',out.size,'alpha max',arr2[:,:,3].max(), 'bright area pixels',((arr2[:,:,3]>190)).sum(),'weak area pixels',((arr2[:,:,3]<70)&(arr2[:,:,3]>0)).sum())

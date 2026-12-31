"""Rebuild original launcher assets from splash_logo.png and original alpha mask. Requires Pillow, NumPy, SciPy. Run python tools/refine_launcher.py from native or any directory."""
from pathlib import Path
from PIL import Image,ImageDraw
import numpy as np
base=Path(__file__).resolve().parents[1]/"app/src/main/res"
out=base/"mipmap-xxxhdpi"
splash=Image.open(base/'drawable-nodpi/splash_logo.png').convert('RGBA')
mask=Image.open(Path(__file__).with_name("launcher_original_mask.png")).convert("L")
# Existing alpha defines the original silhouette. The 1024px splash supplies
# the original high-resolution color and fold highlights, not a redrawn logo.
# Registration from the matching source image's bounding rectangle.
crop=splash.crop((178,185,845,862))
matte=Image.new('L',crop.size,0)
matte.paste(mask.resize((643,653),Image.Resampling.LANCZOS),(12,12))
# Recover the exact high-res antialias from source pixels in a narrow band
# around the known silhouette, projecting against nearby original foreground
# and background colors. This keeps the original geometry and removes navy fringes.
from scipy.ndimage import binary_erosion,binary_dilation,distance_transform_edt
src=np.asarray(crop,dtype=np.float32)[...,:3]
seed=np.asarray(matte)>127
inner=binary_erosion(seed,iterations=6)
outer=~binary_dilation(seed,iterations=7)
fidx=distance_transform_edt(~inner,return_distances=False,return_indices=True)
bidx=distance_transform_edt(~outer,return_distances=False,return_indices=True)
fg=src[fidx[0],fidx[1]]
bg=src[bidx[0],bidx[1]]
diff=fg-bg
a=np.sum((src-bg)*diff,axis=2)/np.maximum(np.sum(diff*diff,axis=2),1e-3)
a=np.clip(a,0,1)
a[inner]=1;a[outer]=0
safe=np.maximum(a,.06)[...,None]
rgb=np.clip((src-bg*(1-a[...,None]))/safe,0,255)
rgb=np.where((a<.06)[...,None],fg,rgb)
rgba=np.concatenate([rgb,a[...,None]*255],axis=2).astype('uint8')
mark=Image.fromarray(rgba,'RGBA')
mark=mark.crop(mark.getchannel('A').getbbox())
# Preserve brand shape: uniformly scale only, with safe Android mask bounds.
size=(180,183)
mark_hi=mark
mark=mark.resize(size,Image.Resampling.LANCZOS)
canvas=Image.new('RGBA',(432,432),(0,0,0,0))
canvas.alpha_composite(mark,((432-size[0])//2,(432-size[1])//2))
canvas.save(out/'ic_launcher_foreground.png')
mono=Image.new('RGBA',canvas.size,'white');mono.putalpha(canvas.getchannel('A'));mono.save(out/'ic_launcher_monochrome.png')
# Full bleed backdrop: deep navy original family, restrained blue illumination.
# No pre-rounded frame or double border; Android's actual mask supplies shape.
N=432;y,x=np.mgrid[0:N,0:N]/(N-1);w=(x+y)/2
top=np.array([6,33,66]);bot=np.array([5,19,44])
rgb=top[None,None,:]*(1-w[...,None])+bot[None,None,:]*w[...,None]
gl1=np.exp(-(((x-.10)/.55)**2+((y-.07)/.56)**2))*0.54
gl2=np.exp(-(((x-.90)/.68)**2+((y-.98)/.72)**2))*0.36
rgb=rgb*(1-gl1[...,None])+np.array([12,85,145])*gl1[...,None]
rgb=rgb*(1-gl2[...,None])+np.array([9,37,78])*gl2[...,None]
back=Image.fromarray(np.uint8(np.clip(rgb,0,255)),'RGB').convert('RGBA');back.save(out/'ic_launcher_background.png')
full=Image.alpha_composite(back,canvas)
def mask_icon(im,sz,r):
 im=im.crop((72,72,360,360)).resize((sz*3,sz*3),Image.Resampling.LANCZOS)
 a=Image.new('L',im.size,0);ImageDraw.Draw(a).rounded_rectangle((0,0,im.width-1,im.height-1),radius=round(im.width*r),fill=255);im.putalpha(a)
 return im.resize((sz,sz),Image.Resampling.LANCZOS)
mask_icon(full,192,.21).save(out/'ic_launcher.png')
mask_icon(full,192,.5).save(out/'ic_launcher_round.png')
# The splash lockup uses the same launcher material at higher resolution,
# retaining the original high-resolution mark rather than enlarging a PNG icon.
badge_n=768
badge=back.crop((72,72,360,360)).resize((badge_n,badge_n),Image.Resampling.LANCZOS)
badge_size=(round(size[0]*badge_n/288),round(size[1]*badge_n/288))
badge_mark=mark_hi.resize(badge_size,Image.Resampling.LANCZOS)
badge.alpha_composite(badge_mark,((badge_n-badge_size[0])//2,(badge_n-badge_size[1])//2))
badge_mask=Image.new('L',badge.size)
ImageDraw.Draw(badge_mask).rounded_rectangle((0,0,badge_n-1,badge_n-1),radius=round(badge_n*.21),fill=255)
badge.putalpha(badge_mask)
badge.save(base/'drawable-nodpi'/'splash_badge_refined.png')

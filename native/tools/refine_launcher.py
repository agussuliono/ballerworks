"""Historical v1.0.27 launcher concept, not the current exact v5.12 restoration.

Do not run to reproduce the current launcher. Use restore_v512_launcher.py.
Regenerate the old refined launcher concept from the original APK asset.

Requires Pillow and NumPy only. Usage: python native/tools/refine_launcher.py.
Original provenance: BallerWorks-v5.12.apk, res/mipmap-xxxhdpi-v4/
ic_launcher_foreground.png (432²). The original B silhouette matte was already
registered in launcher_original_mask.png. res/drawable-nodpi/splash_logo.png
is an exact copy of res/drawable-nodpi-v4/splash_logo.png (1340²), not generated.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
import numpy as np
import hashlib

TOOLS = Path(__file__).resolve().parent
OUT = TOOLS.parent / 'app/src/main/res/mipmap-xxxhdpi'
SOURCE = TOOLS / 'v512_launcher_foreground.png'
N = 432
S = 268
CENTER_Y = 185  # measured centre of v5.12 inner badge, not the artwork bounds
orig = Image.open(SOURCE).convert('RGB')
assert orig.size == (N, N)
print('Original launcher source SHA-256:', hashlib.sha256(SOURCE.read_bytes()).hexdigest())

# User-selected B / Luminous Metal: preserve original hue and geometry,
# brighten only the registered B silhouette (not the navy field or rim).
# The tonal curve is the exact one shown in the accepted preview.
rgb = np.asarray(orig, dtype=float)
matte = Image.new('L', (N,N))
matte.paste(Image.open(TOOLS/'launcher_original_mask.png').convert('L')
            .resize((204,202),Image.Resampling.LANCZOS),(115,85))
mask = np.asarray(matte.filter(ImageFilter.GaussianBlur(.75)),dtype=float)/255
lum = rgb[...,0]*.2126 + rgb[...,1]*.7152 + rgb[...,2]*.0722
desired = 255*np.power(lum/255,.44)
gain = np.clip(desired/np.maximum(lum,1),1,2.5)
refined = Image.fromarray(np.uint8(np.clip(rgb*(1+(gain-1)*mask)[...,None],0,255)))
refined = refined.filter(ImageFilter.UnsharpMask(1.0,25,3))

# An independent matte foreground holds the original glass badge and restrained
# surrounding blue glow. The independent full-bleed background prevents mask
# corners / transition parallax from exposing empty or mismatched pixels.
art = refined.resize((S, S), Image.Resampling.LANCZOS)
Y,X = np.mgrid[0:S,0:S]
edge = np.maximum(abs(X-(S-1)/2), abs(Y-(S-1)/2))
alpha = np.clip((S/2-edge)/18, 0, 1)
art.putalpha(Image.fromarray(np.uint8(alpha*255)))
off_x = (N-S)//2
# The logo's actual centre was 31px above its bitmap centre; fix optic balance.
off_y = round(N/2-CENTER_Y*S/N)
fore = Image.new('RGBA', (N,N))
fore.alpha_composite(art,(off_x,off_y))
fore.save(OUT/'ic_launcher_foreground.png')

back = Image.new('RGBA', (N,N), '#041326')
back.save(OUT/'ic_launcher_background.png')
full = Image.alpha_composite(back,fore)

# System themed icon: standalone B silhouette, no baked badge/glow.
# Original registered mark bbox = x115..319 / y85..287 (432px source).
mono = Image.new('RGBA',(N,N),'white')
mono_alpha = Image.new('L',(N,N))
mark = Image.open(TOOLS/'launcher_original_mask.png').convert('L')
mark = mark.resize((round(204*S/N),round(202*S/N)),Image.Resampling.LANCZOS)
mono_alpha.paste(mark,(off_x+round(115*S/N),off_y+round(85*S/N)))
mono.putalpha(mono_alpha)
mono.save(OUT/'ic_launcher_monochrome.png')

# Legacy fallback uses same adaptive art viewed at its 72dp centre crop.
def legacy(shape):
    im=full.crop((72,72,360,360)).resize((576,576),Image.Resampling.LANCZOS)
    a=Image.new('L',im.size);d=ImageDraw.Draw(a)
    d.rounded_rectangle((0,0,575,575), radius=288 if shape=='round' else 124,fill=255)
    im.putalpha(a)
    return im.resize((192,192),Image.Resampling.LANCZOS)

legacy('square').save(OUT/'ic_launcher.png')
legacy('round').save(OUT/'ic_launcher_round.png')

# The actual original mark must stay in the central 66dp safe circle.
for label, image in [('themed', mono_alpha), ('original badge', Image.new('L',(N,N)))]:
    if label=='original badge':
        d=ImageDraw.Draw(image)
        sx=off_x+round(58*S/N); sy=off_y+round(20*S/N)
        d.rounded_rectangle((sx,sy,off_x+round(374*S/N),off_y+round(350*S/N)),radius=round(80*S/N),fill=255)
    yy,xx=np.where(np.asarray(image)>127)
    assert np.max(np.hypot(xx-(N-1)/2,yy-(N-1)/2))<=132, label

"""Extract exact original BallerWorks-v5.12 launcher assets, no image processing.

Usage: python restore_v512_launcher.py <original-v5.12.apk> <output-directory>
Output is a candidate res tree only, never the production checkout by default.
Original AAPT2 resource inspection established:
 * both adaptive icons: background @color/ic_launcher_background
 * foreground @mipmap/ic_launcher_foreground
 * original background #FF0B1220 (opaque)
 * no custom API33 monochrome variant.
"""
from pathlib import Path
import sys,zipfile,hashlib,json
from PIL import Image
import io

APK=Path(sys.argv[1]);OUT=Path(sys.argv[2])
EXPECTED_APK='dcc34ebb590c3795709c1f90bd22356ace3782ad6a30ea538c123bf0fe6a1c4d'
sha=lambda data:hashlib.sha256(data).hexdigest()
assert sha(APK.read_bytes())==EXPECTED_APK,'Source must be the verified original v5.12 APK'
OUT.mkdir(parents=True,exist_ok=True)
sizes={'mdpi':(48,108),'hdpi':(72,162),'xhdpi':(96,216),
       'xxhdpi':(144,324),'xxxhdpi':(192,432)}
meta=[]
with zipfile.ZipFile(APK) as apk:
 for density,(legacy,adaptive) in sizes.items():
  for label in ['ic_launcher','ic_launcher_round','ic_launcher_foreground']:
   path=f'res/mipmap-{density}-v4/{label}.png'
   data=apk.read(path)
   p=OUT/f'mipmap-{density}/{label}.png';p.parent.mkdir(parents=True,exist_ok=True)
   p.write_bytes(data)
   assert p.read_bytes()==data
   im=Image.open(io.BytesIO(data));n=adaptive if label.endswith('foreground') else legacy
   assert im.size==(n,n)
   meta.append({'source':path,'destination':str(p.relative_to(OUT)),
       'dimensions':list(im.size),'mode':im.mode,'sha256':sha(data)})
  # Original round and square legacy images were exactly the same.
  assert (OUT/f'mipmap-{density}/ic_launcher.png').read_bytes()==(
   OUT/f'mipmap-{density}/ic_launcher_round.png').read_bytes()

# Textual XML equivalent to exact compiled resource tree from original APK.
xml='''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
</adaptive-icon>
'''
for label in ['ic_launcher','ic_launcher_round']:
 p=OUT/f'mipmap-anydpi-v26/{label}.xml';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(xml)
# Separate reference XML keeps the caller's splash colors untouched.
p=OUT.parent/'launcher-color-original.xml'
p.write_text('''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#0B1220</color>
</resources>
''')
(OUT.parent/'manifest.json').write_text(json.dumps({
 'original_apk_sha256':EXPECTED_APK,'adaptive_background_original':'#FF0B1220',
 'adaptive_foreground_reference':'@mipmap/ic_launcher_foreground',
 'adaptive_background_reference':'@color/ic_launcher_background',
 'original_v33_monochrome':False,'files':meta},indent=2)+'\n')
print(f'PASS: {len(meta)} exact-original PNG files, 2 equivalent original adaptive XMLs')

"""Generate Compose glyph definitions from the original Lucent SVG shapes.

Run: python native/tools/generate_lucent_glyphs.py
No third-party dependencies. Geometry, alpha and arc orientation come from
lucent_glyphs.json; native 24-unit SVG paths are retained without rasterization.
"""
from pathlib import Path
import json
import xml.etree.ElementTree as ET
base=Path(__file__).resolve().parent
glyph=json.loads((base/'lucent_glyphs.json').read_text())
def path_rect(x,y,w,h,r):
 r=min(r,w/2,h/2)
 if not r:return f'M{x} {y}h{w}v{h}h{-w}Z'
 return f'M{x+r} {y}H{x+w-r}A{r} {r} 0 0 1 {x+w} {y+r}V{y+h-r}A{r} {r} 0 0 1 {x+w-r} {y+h}H{x+r}A{r} {r} 0 0 1 {x} {y+h-r}V{y+r}A{r} {r} 0 0 1 {x+r} {y}Z'
def parse(node,sw=1.75,rotation=0,mirror=False,alpha=1.0,even=False):
 sw=float(node.get('stroke-width',sw));alpha*=float(node.get('opacity','1'))
 even=node.get('fill-rule','evenodd' if even else 'nonzero')=='evenodd'
 trans=node.get('transform','')
 if trans.startswith('rotate('):
  # Canvas transforms mirror before rotation, matching outer SVG groups.
  rotation+=float(trans.split('(')[1].split()[0])
 elif trans=='translate(24 0) scale(-1 1)':mirror=not mirror
 elif trans:raise ValueError(trans)
 if node.tag in ['root','g']:
  return [v for child in node for v in parse(child,sw,rotation,mirror,alpha,even)]
 if node.tag=='path':d=node.attrib['d']
 elif node.tag=='rect':d=path_rect(*[float(node.get(k,'0')) for k in ['x','y','width','height','rx']])
 elif node.tag=='circle':
  x,y,r=(float(node.get(k,'0')) for k in ['cx','cy','r'])
  d=f'M{x-r} {y}a{r} {r} 0 1 0 {2*r} 0a{r} {r} 0 1 0 {-2*r} 0Z'
 else:raise ValueError(node.tag)
 stroke=node.get('stroke')!='none'
 assert (node.get('fill')!='none') != stroke,(node.tag,node.attrib)
 return [(d,rotation,mirror,even,sw if stroke else 0,alpha)]
prefix='''package id.ballerworks.coredesignsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lucent Duotone: original 24-unit vector system, soft 30% underlays,
 * precise round geometry and matching optical weight. */
private data class FacetPart(val data:String,val rotation:Float=0f,
 val mirror:Boolean=false,val evenOdd:Boolean=false,val strokeWidth:Float=0f,
 val opacity:Float=1f)
private val facetGlyphs:Map<String,List<FacetPart>> = mapOf(
'''
suffix=''')
val FACET_GLYPH_IDS:Set<String> get()=facetGlyphs.keys
@Composable fun IkonFacet(id:String,warna:Color,ukuran:Dp=24.dp){
 val bagian=facetGlyphs.getValue(id)
 val paths=remember(id){bagian.map{p->
  PathParser().parsePathString(p.data).toPath().apply{
   if(p.evenOdd)fillType=PathFillType.EvenOdd
  }
 }}
 Canvas(Modifier.size(ukuran)){
  val s=minOf(size.width,size.height)/24f
  val cv=drawContext.canvas
  cv.save();cv.translate((size.width-24f*s)/2f,(size.height-24f*s)/2f);cv.scale(s,s)
  bagian.forEachIndexed{i,p->
   cv.save()
   if(p.mirror){cv.translate(24f,0f);cv.scale(-1f,1f)}
   if(p.rotation!=0f){cv.translate(12f,12f);cv.rotate(p.rotation);cv.translate(-12f,-12f)}
   val cor=warna.copy(alpha=warna.alpha*p.opacity)
   if(p.strokeWidth>0f)drawPath(paths[i],cor,style=Stroke(p.strokeWidth,cap=StrokeCap.Round,join=StrokeJoin.Round))
   else drawPath(paths[i],cor)
   cv.restore()
  }
  cv.restore()
 }
}
'''
def kfloat(x):return f'{float(x)}f'
assert len(glyph)==43
rows=[]
for name,shape in glyph.items():
 parts=parse(ET.fromstring('<root>'+shape+'</root>'))
 args=[f'FacetPart("{d}",{kfloat(r)},{str(m).lower()},{str(e).lower()},{kfloat(w)},{kfloat(a)})' for d,r,m,e,w,a in parts]
 rows.append(f' "{name}" to listOf('+','.join(args)+'),')
output=base.parent/'core-designsystem/src/main/java/id/ballerworks/coredesignsystem/FacetGlyph.kt'
output.write_text(prefix+'\n'.join(rows)+'\n'+suffix)
print("Generated",len(rows),"Lucent glyphs:",output)

package id.ballerworks.coredesignsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ceramic Slate (pilihan A, 1 Januari 2027). Solid opaque material;
 * depth is a single cast shadow or a shallow recessed control,
 * never a bright perimeter/reflection. All brushes are shared per theme.
 * Geometry and state/semantic colors stay at their existing call sites.
 */
data class PaletCeramicSlate(
 val latarAtas:Color,val latarBawah:Color,val cahayaAmbient:Color,
 val panelAtas:Color,val panelBawah:Color,
 val fieldAtas:Color,val fieldBawah:Color,
 val keyAtas:Color,val keyBawah:Color,
 val trayAtas:Color,val trayBawah:Color,
 val aksiAtas:Color,val aksiBawah:Color,
 val pilihanAtas:Color,val pilihanBawah:Color,val fokus:Color,
 val bayangan:Color,val bayanganDalam:Color,val sekat:Color
){
 val latar=Brush.verticalGradient(listOf(latarAtas,latarBawah))
 val panel=Brush.verticalGradient(listOf(panelAtas,panelBawah))
 val field=Brush.verticalGradient(listOf(fieldAtas,fieldBawah))
 val key=Brush.verticalGradient(listOf(keyAtas,keyBawah))
 val tray=Brush.verticalGradient(listOf(trayAtas,trayBawah))
 val aksi=Brush.verticalGradient(listOf(aksiAtas,aksiBawah))
 val pilihan=Brush.verticalGradient(listOf(pilihanAtas,pilihanBawah))
}

object CeramicSlate {
 val gelap=PaletCeramicSlate(
  Color(0xFF152332),Color(0xFF111C2A),Color(0xFF2D4155),
  Color(0xFF293C51),Color(0xFF213144),
  Color(0xFF142434),Color(0xFF182A3B),
  Color(0xFF31485D),Color(0xFF263849),
  Color(0xFF172637),Color(0xFF142131),
  Color(0xFF83DDE9),Color(0xFF72CEE0),
  Color(0xFF264D61),Color(0xFF254252),Color(0xFF72DFEB),
  Color(0xFF080F19),Color(0xFF000A14),Color(0xFFABC3D3).copy(alpha=.17f))
 val terang=PaletCeramicSlate(
  Color(0xFFD9E2EA),Color(0xFFE8EDF2),Color(0xFFF2F6FA),
  Color(0xFFFCFDFF),Color(0xFFF3F6FA),
  Color(0xFFE0E7EF),Color(0xFFE9EEF4),
  Color.White,Color(0xFFE8EEF3),
  Color(0xFFD9E3EC),Color(0xFFD6DFE7),
  Color(0xFF2056A0),Color(0xFF1F4E91),
  Color(0xFFD8E5F8),Color(0xFFD5E3F6),Color(0xFF1756B0),
  Color(0xFF8294A5),Color(0xFF43566A),Color(0xFF547490).copy(alpha=.19f))
 fun palet(gelap:Boolean)=if(gelap)this.gelap else terang
 val ElevasiPanel=5.dp
 val ElevasiTray=4.dp
 val ElevasiKey=2.dp
 val LebarFokus=1.5.dp
}

/** Static diffusion over the substrate, at most one broad ambient light.
 * No blur/capture, animation, reflection, or additional border layer.
 */
fun Modifier.latarCeramic(gelap:Boolean):Modifier=drawWithCache{
 val p=CeramicSlate.palet(gelap)
 val sx=1.1f;val sy=.52f
 val pusat=Offset(.02f/sx,.05f/sy)
 val ambient=Brush.radialGradient(
  listOf(p.cahayaAmbient.copy(alpha=.26f),p.cahayaAmbient.copy(alpha=.07f),Color.Transparent),
  center=pusat,radius=1f)
 onDrawBehind{
  drawRect(p.latar)
  scale(size.width*sx,size.height*sy,pivot=Offset.Zero){
   drawRect(ambient,size=Size(1f/sx,1f/sy))
  }
 }
}

private fun Modifier.permukaanCeramic(
 gelap:Boolean,bentuk:Shape,isi:Brush,
 elevasi:Dp=0.dp,cekung:Boolean=false,garis:Color?=null,
 lebarGaris:Dp=CeramicSlate.LebarFokus):Modifier{
 val p=CeramicSlate.palet(gelap)
 val bayangan=p.bayangan.copy(alpha=if(gelap).38f else .24f)
 return (if(elevasi>0.dp)shadow(elevasi,bentuk,clip=false,
  ambientColor=bayangan,spotColor=bayangan) else this)
  .clip(bentuk).drawWithCache{
   // One top-directed inset shadow, extending only 6dp into the field.
   // It is a fixed clipped gradient, never a stroke or live blur.
   val dalam=if(cekung)Brush.verticalGradient(
    listOf(p.bayanganDalam.copy(alpha=if(gelap).25f else .18f),
     p.bayanganDalam.copy(alpha=if(gelap).08f else .065f),Color.Transparent),
    startY=0f,endY=6.dp.toPx().coerceAtLeast(1f)) else null
   onDrawBehind{
    drawRect(isi)
    if(dalam!=null)drawRect(dalam)
   }
  }.then(if(garis!=null&&lebarGaris>0.dp)
    Modifier.border(lebarGaris,garis,bentuk) else Modifier)
}

/** Raised slab with just one cast shadow. */
fun Modifier.panelCeramic(gelap:Boolean,radius:Dp,flat:Boolean=false):Modifier=
 permukaanCeramic(gelap,RoundedCornerShape(radius),CeramicSlate.palet(gelap).panel,
  elevasi=if(flat)0.dp else CeramicSlate.ElevasiPanel)
fun Modifier.trayCeramic(gelap:Boolean,radius:Dp,flat:Boolean=false):Modifier=
 permukaanCeramic(gelap,RoundedCornerShape(radius),CeramicSlate.palet(gelap).tray,
  elevasi=if(flat)0.dp else CeramicSlate.ElevasiTray)
fun Modifier.keyCeramic(gelap:Boolean,radius:Dp):Modifier=
 permukaanCeramic(gelap,RoundedCornerShape(radius),CeramicSlate.palet(gelap).key,
  elevasi=CeramicSlate.ElevasiKey)
fun Modifier.aksiCeramic(gelap:Boolean,radius:Dp):Modifier=
 permukaanCeramic(gelap,RoundedCornerShape(radius),CeramicSlate.palet(gelap).aksi,
  elevasi=3.dp)
fun Modifier.fieldCeramic(gelap:Boolean,bentuk:Shape,garis:Color?=null):Modifier=
 permukaanCeramic(gelap,bentuk,CeramicSlate.palet(gelap).field,
  cekung=true,garis=garis)
fun Modifier.pilihanCeramic(gelap:Boolean,bentuk:Shape,aktif:Boolean=false):Modifier=
 permukaanCeramic(gelap,bentuk,CeramicSlate.palet(gelap).pilihan,
  garis=if(aktif)CeramicSlate.palet(gelap).fokus else null)

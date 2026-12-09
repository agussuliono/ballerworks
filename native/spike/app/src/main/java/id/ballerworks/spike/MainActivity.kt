package id.ballerworks.spike
import android.graphics.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

fun bmp(i:Int):Bitmap{val b=Bitmap.createBitmap(1200,900,Bitmap.Config.ARGB_8888);val c=android.graphics.Canvas(b);val p=android.graphics.Paint();p.color=android.graphics.Color.HSVToColor(floatArrayOf(i*55f,0.65f,0.85f));c.drawRect(0f,0f,1200f,900f,p);p.color=android.graphics.Color.WHITE;p.textSize=180f;p.isFakeBoldText=true;c.drawText("${i+1}",520f,500f,p);return b}
data class Sel(var scale:Float=1f,var off:Offset=Offset.Zero)

class MainActivity:ComponentActivity(){override fun onCreate(s:Bundle?){super.onCreate(s);setContent{Spike()}}}

@Composable fun Spike(){
 val ctx=LocalContext.current; val scope=rememberCoroutineScope()
 val bitmaps=remember{List(6){bmp(it)}}
 val sels=remember{mutableStateListOf<Sel>().apply{repeat(6){add(Sel())}}}
 var sheet by remember{mutableFloatStateOf(140f)}
 var status by remember{mutableStateOf("Geser/cubit tiap sel, tarik sheet")}
 Column(Modifier.fillMaxSize().background(Color(0xFF0B1220)).padding(12.dp)){
  Text("Spike Editor — Fase 1",color=Color.White,fontSize=22.sp)
  Text(status,color=Color(0xFF7DD3FC),fontSize=13.sp)
  Spacer(Modifier.height(8.dp))
  Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
   for(r in 0..2){Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    for(c in 0..1){val i=r*2+c;val sel=sels[i]
     Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().background(Color.DarkGray)
      .pointerInput(i){detectTransformGestures{_,pan,zoom,_->
        sels[i]=sel.copy(scale=(sel.scale*zoom).coerceIn(0.5f,4f),off=sel.off+pan)}}){
      Image(bitmaps[i].asImageBitmap(),null,Modifier.fillMaxSize().graphicsLayer(scaleX=sel.scale,scaleY=sel.scale,translationX=sel.off.x,translationY=sel.off.y),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
      if(i==0)Text("BallerWorks",color=Color.White,modifier=Modifier.align(Alignment.BottomStart).padding(8.dp))
     }}}}
  }
  Box(Modifier.fillMaxWidth().height(sheet.dp).background(Color(0xFF16263F),RoundedCornerShape(16.dp))
   .pointerInput(Unit){detectVerticalDragGestures{_,d->sheet=(sheet-d).coerceIn(90f,320f)}}){
   Column(Modifier.padding(12.dp)){
    Text("Sheet — tarik naik/turun",color=Color.White)
    Button(onClick={scope.launch{status="Ekspor…";val t=System.currentTimeMillis()
      val f=withContext(Dispatchers.Default){export(ctx.getExternalFilesDir(null)!!,bitmaps,sels)}
      status="Ekspor ${f.name} ${f.length()/1024}KB dalam ${System.currentTimeMillis()-t}ms, memori ${Runtime.getRuntime().totalMemory()/1048576}MB"}}){Text("Ekspor HD 4096")}
   }}}
}
fun export(dir:File,bitmaps:List<Bitmap>,sels:List<Sel>):File{
 val out=Bitmap.createBitmap(4096,4096,Bitmap.Config.ARGB_8888);val c=android.graphics.Canvas(out);c.drawColor(android.graphics.Color.BLACK)
 val cw=4096/2f;val ch=4096/3f;val gap=24f
 for(i in 0..5){val x=(i%2)*cw+gap/2;val y=(i/2)*ch+gap/2;val w=cw-gap;val h=ch-gap
  c.save();c.clipRect(x,y,x+w,y+h)
  val b=bitmaps[i];val sc=max(w/b.width,h/b.height)*sels[i].scale
  val m=android.graphics.Matrix();m.setScale(sc,sc);m.postTranslate(x+(w-b.width*sc)/2+sels[i].off.x*4,y+(h-b.height*sc)/2+sels[i].off.y*4)
  c.drawBitmap(b,m,android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));c.restore()}
 val p=android.graphics.Paint();p.color=android.graphics.Color.WHITE;p.textSize=110f;p.isFakeBoldText=true;p.setShadowLayer(12f,0f,4f,android.graphics.Color.BLACK)
 c.drawText("BallerWorks",80f,4096-90f,p)
 val f=File(dir,"spike-4096.jpg");FileOutputStream(f).use{out.compress(Bitmap.CompressFormat.JPEG,90,it)};out.recycle();return f}

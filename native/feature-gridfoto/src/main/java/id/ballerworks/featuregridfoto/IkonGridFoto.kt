package id.ballerworks.featuregridfoto
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ikon Grid Foto C Minimal Dot: satu keluarga vektor Canvas
 * di kisi 24, garis ramping 1,6, ujung dan sambungan
 * membulat, tanpa lingkaran pembungkus, kepala panah dan
 * segitiga balik terisi sebagai titik aksen minimal. Ukuran
 * selalu dp (bukan sp) supaya tidak membesar mengikuti
 * fontScale. Warna datang dari pemanggil sehingga state
 * aktif, nonaktif, dan destruktif konsisten dengan label.
 * Tidak ada glyph Unicode.
 */
enum class JenisIkonGF{GANTI,TAMBAH,HAPUS,PUTAR_KIRI,PUTAR_KANAN,
 BALIK_H,BALIK_V,POLA_TAJAM,CENTANG,DOCK_TEKS,BANTUAN,CARI,URUT,
 BINTANG,RESET,FOTO,KURANG,TEPI,BAYANG,POSISI}

@Composable fun IkonGF(jenis:JenisIkonGF,warna:Color,
 ukuran:Dp=24.dp){
 val pathCache=remember{Path()}
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f
  val garis=Stroke(1.85f*s,cap=StrokeCap.Round,
   join=StrokeJoin.Round)
  fun titik(x:Float,y:Float)=Offset(x*s,y*s)
  fun jalur(vararg xy:Float):Path{
   val p=pathCache;p.reset()
   p.moveTo(xy[0]*s,xy[1]*s)
   var i=2
   while(i<xy.size){p.lineTo(xy[i]*s,xy[i+1]*s);i+=2}
   return p}
  fun segitigaIsi(a:Offset,b:Offset,c:Offset){
   pathCache.reset();pathCache.moveTo(a.x,a.y);pathCache.lineTo(b.x,b.y);pathCache.lineTo(c.x,c.y);pathCache.close();drawPath(pathCache,warna,style=garis)}
  fun panahBusur(searahJarum:Boolean){
   // Busur terbuka ramping dengan kepala segitiga terisi.
   val pusat=titik(12f,12.5f);val r=7.2f*s
   val mulai=if(searahJarum)-55f else 235f
   val sapu=if(searahJarum)270f else -270f
   drawArc(warna,mulai,sapu,false,
    Offset(pusat.x-r,pusat.y-r),Size(2*r,2*r),style=garis)
   val rad=Math.toRadians((mulai+sapu).toDouble())
   val ujung=Offset(pusat.x+r*cos(rad).toFloat(),
    pusat.y+r*sin(rad).toFloat())
   val arah=if(searahJarum)1f else -1f
   val singgung=Offset(-sin(rad).toFloat()*arah,
    cos(rad).toFloat()*arah)
   val normal=Offset(cos(rad).toFloat(),sin(rad).toFloat())
   val pucuk=ujung+singgung*2.2f*s
   val a=ujung-singgung*2.6f*s+normal*2.4f*s
   val b=ujung-singgung*2.6f*s-normal*2.4f*s
   segitigaIsi(pucuk,a,b)}
  when(jenis){
   JenisIkonGF.GANTI->{
    // Dua panah mendatar berlawanan, kepala terisi.
    drawPath(jalur(4f,8.5f,16.5f,8.5f),warna,style=garis)
    segitigaIsi(titik(20.5f,8.5f),titik(15.5f,5.3f),
     titik(15.5f,11.7f))
    drawPath(jalur(20f,15.5f,7.5f,15.5f),warna,style=garis)
    segitigaIsi(titik(3.5f,15.5f),titik(8.5f,12.3f),
     titik(8.5f,18.7f))}
   JenisIkonGF.TAMBAH->{
    drawPath(jalur(12f,5f,12f,19f),warna,style=garis)
    drawPath(jalur(5f,12f,19f,12f),warna,style=garis)}
   JenisIkonGF.HAPUS->{
    // X ramping gaya C, bukan tong sampah.
    drawPath(jalur(6.5f,6.5f,17.5f,17.5f),warna,style=garis)
    drawPath(jalur(17.5f,6.5f,6.5f,17.5f),warna,style=garis)}
   JenisIkonGF.PUTAR_KIRI->panahBusur(false)
   JenisIkonGF.PUTAR_KANAN->panahBusur(true)
   JenisIkonGF.BALIK_H->{
    // Segitiga kiri terisi, kanan outline, sumbu tengah.
    segitigaIsi(titik(4.5f,12f),titik(10f,6.5f),
     titik(10f,17.5f))
    drawPath(jalur(19.5f,12f,14f,6.5f,14f,17.5f,19.5f,12f),
     warna,style=garis)
    drawLine(warna,titik(12f,4.5f),titik(12f,19.5f),
     1.85f*s,StrokeCap.Round)}
   JenisIkonGF.BALIK_V->{
    segitigaIsi(titik(12f,4.5f),titik(6.5f,10f),
     titik(17.5f,10f))
    drawPath(jalur(12f,19.5f,6.5f,14f,17.5f,14f,12f,19.5f),
     warna,style=garis)
    drawLine(warna,titik(4.5f,12f),titik(19.5f,12f),
     1.85f*s,StrokeCap.Round)}
   JenisIkonGF.POLA_TAJAM->{
    // Empat sel outline tegas bersudut kecil, keluarga
    // thumbnail pola yang sama. Radius lama 2,2 pada sel 7
    // membuat ikon dock ikut terlihat bulat, jadi radius
    // diturunkan ke 0,9 dan sambungan garis dibuat miter
    // supaya bentuk empat sel terbaca di ukuran dock.
    val garisPola=Stroke(1.85f*s,cap=StrokeCap.Butt,
     join=StrokeJoin.Miter)
    listOf(4f to 4f,13f to 4f,4f to 13f,13f to 13f)
     .forEach{(x,y)->drawRoundRect(warna.copy(alpha=0.36f),titik(x,y),
      Size(7f*s,7f*s),CornerRadius(0.9f*s,0.9f*s))
      drawRoundRect(warna,titik(x,y),
      Size(7f*s,7f*s),CornerRadius(0.9f*s,0.9f*s),
      style=garisPola)}}
   JenisIkonGF.CENTANG->
    drawPath(jalur(5f,12.5f,10f,17.5f,19f,6.5f),
     warna,style=garis)
   JenisIkonGF.DOCK_TEKS->{
    drawRoundRect(warna.copy(alpha=0.22f),titik(4f,4f),
     Size(16f*s,16f*s),CornerRadius(4f*s,4f*s))
    drawPath(jalur(7f,8f,17f,8f),warna,style=garis)
    drawPath(jalur(12f,8f,12f,17f),warna,style=garis)}
   JenisIkonGF.BANTUAN->{
    // Tanda tanya tanpa lingkaran pembungkus, titik bawah
    // sebagai aksen Minimal Dot.
    val p=pathCache;p.reset()
    p.moveTo(9.4f*s,8.6f*s)
    p.cubicTo(9.6f*s,6.2f*s,14.6f*s,6.2f*s,14.7f*s,8.8f*s)
    p.cubicTo(14.8f*s,11f*s,12f*s,11.4f*s,12f*s,13.6f*s)
    drawPath(p,warna,style=garis)
    drawCircle(warna,1.5f*s,titik(12f,17.4f))}
   JenisIkonGF.CARI->{
    drawCircle(warna,6.2f*s,titik(10.5f,10.5f),style=garis)
    drawLine(warna,titik(15.2f,15.2f),titik(20f,20f),
     1.85f*s,StrokeCap.Round)}
   JenisIkonGF.URUT->{
    drawPath(jalur(8f,19f,8f,6f),warna,style=garis)
    drawPath(jalur(4.8f,9.2f,8f,5.8f,11.2f,9.2f),
     warna,style=garis)
    drawPath(jalur(16f,5f,16f,18f),warna,style=garis)
    drawPath(jalur(12.8f,14.8f,16f,18.2f,19.2f,14.8f),
     warna,style=garis)}
   JenisIkonGF.BINTANG->{
    val p=pathCache;p.reset()
    for(i in 0 until 10){
     val r=if(i%2==0)8.6f else 3.6f
     val rad=Math.toRadians(-90.0+i*36.0)
     val x=(12f+r*cos(rad)).toFloat()*s
     val y=(12.4f+r*sin(rad)).toFloat()*s
     if(i==0)p.moveTo(x,y) else p.lineTo(x,y)}
    p.close()
    drawPath(p,warna,style=garis)}
   JenisIkonGF.RESET->{
    panahBusur(true)
    drawCircle(warna,1.7f*s,titik(12f,12.5f))}
   JenisIkonGF.FOTO->{
    drawRoundRect(warna.copy(alpha=0.22f),titik(4f,5f),
     Size(16f*s,14f*s),CornerRadius(3f*s,3f*s))
    drawRoundRect(warna,titik(4f,5f),Size(16f*s,14f*s),
     CornerRadius(3f*s,3f*s),style=garis)
    drawCircle(warna,2.2f*s,titik(9f,10f))
    drawPath(jalur(5.5f,17.5f,10f,13f,13f,15.5f,15.5f,13.5f,18.5f,17.5f),
     warna,style=garis)}
   JenisIkonGF.KURANG->
    drawPath(jalur(5f,12f,19f,12f),warna,style=garis)
   JenisIkonGF.TEPI->{
    drawRoundRect(warna.copy(alpha=0.20f),titik(5f,5f),
     Size(14f*s,14f*s),CornerRadius(3f*s,3f*s))
    drawRoundRect(warna,titik(5f,5f),Size(14f*s,14f*s),
     CornerRadius(3f*s,3f*s),style=garis)}
   JenisIkonGF.BAYANG->{
    drawRoundRect(warna.copy(alpha=0.30f),titik(8f,8f),
     Size(12f*s,12f*s),CornerRadius(3f*s,3f*s))
    drawRoundRect(warna,titik(4f,4f),Size(12f*s,12f*s),
     CornerRadius(3f*s,3f*s),style=garis)}
   JenisIkonGF.POSISI->{
    listOf(7f,12f,17f).forEach{x->listOf(7f,12f,17f).forEach{y->
     drawCircle(if(x==12f&&y==12f)warna else warna.copy(alpha=0.45f),
      (if(x==12f&&y==12f)2.4f else 1.6f)*s,titik(x,y))}}}}}}

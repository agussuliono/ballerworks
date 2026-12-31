package id.ballerworks.featuregridfoto
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredesignsystem.*
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin

// Mode per sel mengikuti fotonya saat tukar dan urutan dibalik.
// penuh=true berarti Penuh atau cover dan penuh=false berarti Pas atau contain.
data class Sel(var scale:Float=1f,var off:Offset=Offset.Zero,
 var penuh:Boolean=true,var rotasi:Float=0f,
 var balikH:Boolean=false,var balikV:Boolean=false)
fun snapRotasi(derajat:Float):Float{
 if(!derajat.isFinite())return 0f
 val normal=((derajat%360f)+360f)%360f
 val target=listOf(0f,90f,180f,270f,360f).minBy{abs(it-normal)}
 return if(abs(target-normal)<=4f)target%360f else normal}

/**
 * Validasi transformasi sel dari persistensi dan gestur. Nilai
 * non-finite (NaN atau Infinity) jatuh ke bawaan per bidang dan
 * nilai finite di luar rentang dijepit sehingga data lama rusak
 * tidak pernah membuat editor atau ekspor memakai transformasi
 * mustahil. Rentang skala longgar di atas batas cubit 4 supaya
 * skala setara transisi Pas Penuh yang dibekukan tetap sah.
 */
/** Rotasi mentah gestur: snap hanya nilai tampil, bukan dasar
 * akumulasi, supaya putar pelan bisa lepas dari sudut kardinal. */
fun rotasiMentahBerikut(mentah:Float,delta:Float):Float{
 if(!mentah.isFinite())return if(delta.isFinite())
  ((delta%360f)+360f)%360f else 0f
 if(!delta.isFinite())return ((mentah%360f)+360f)%360f
 return ((mentah+delta)%360f+360f)%360f}
/** Snap kardinal halus selama gestur putar: tarikan ke sudut
 * kardinal menguat mulus di dekatnya dan hilang mulus di tepi
 * zona 6 derajat sehingga foto tidak melompat sekitar 4 derajat
 * saat lepas dari zona snap keras. Nilai akhir gestur tetap
 * di-snap persis snapRotasi saat jari lepas. */
fun snapRotasiHalus(derajat:Float):Float{
 if(!derajat.isFinite())return 0f
 val normal=((derajat%360f)+360f)%360f
 val target=listOf(0f,90f,180f,270f,360f).minBy{abs(it-normal)}
 val d=normal-target
 if(abs(d)>=6f)return normal
 val t=abs(d)/6f
 val mulus=t*t*(3f-2f*t)
 return ((target+d*mulus)%360f+360f)%360f}
/** Putar vektor searah jarum jam (koordinat layar y ke bawah). */
fun putarVektor(v:Offset,derajat:Float):Offset{
 val rad=Math.toRadians(derajat.toDouble())
 val c=cos(rad).toFloat();val sn=sin(rad).toFloat()
 return Offset(v.x*c-v.y*sn,v.x*sn+v.y*c)}
/** Geser sesudah rotasi berjangkar centroid: titik foto di
 * bawah centroid tetap di bawah centroid, bukan berporos
 * pusat foto sehingga meleset dari jari. */
fun geserJangkarRotasi(centroid:Offset,pusat:Offset,
 geserLama:Offset,deltaDerajat:Float):Offset=
 centroid-pusat-putarVektor(centroid-pusat-geserLama,deltaDerajat)
/** Skala pengguna terpisah dari skala tampil cover-rotasi:
 * memutar ke 45 derajat menaikkan tampilan ke cover, memutar
 * kembali tidak meninggalkan zoom permanen (ratchet). */
fun skalaPenggunaBerikut(pengguna:Float,zoom:Float,
 skalaAwal:Float):Float{
 val aman=if(pengguna.isFinite()&&pengguna>0f)pengguna else 1f
 val z=if(zoom.isFinite()&&zoom>0f)zoom else 1f
 return (aman*z).coerceIn(minOf(1f,skalaAwal),
  maxOf(4f,skalaAwal))}
/** Zoom tampil gestur sistem v5.12: skala tersimpan adalah
 * zoom 1..4 terhadap skala dasar sadar rotasi (coverScale
 * atau fitScale gridfoto.js), jadi memutar foto Penuh
 * menaikkan skala dasarnya sendiri dan zoom pengguna tidak
 * ikut naik (tidak ratchet) dan tidak menyusut di bawah 1. */
fun skalaTampilGestur(pengguna:Float,penuh:Boolean,
 bmpW:Int,bmpH:Int,selW:Float,selH:Float,rotasi:Float):Float=
 if(penuh)maxOf(pengguna,1f) else pengguna
fun masukSnapKardinal(sebelum:Float,sesudah:Float):Boolean{
 fun kardinal(v:Float)=v==0f||v==90f||v==180f||v==270f
 return kardinal(sesudah)&&!kardinal(sebelum)}
/** Batas pan dari kotak pembatas foto sesudah rotasi. */
fun batasPanRotasi(lebarTampil:Float,tinggiTampil:Float,
 lebarSel:Float,tinggiSel:Float,rotasi:Float):Offset{
 val rad=Math.toRadians(
  (if(rotasi.isFinite())rotasi else 0f).toDouble())
 val c=abs(cos(rad)).toFloat();val sn=abs(sin(rad)).toFloat()
 val w=lebarTampil*c+tinggiTampil*sn
 val h=lebarTampil*sn+tinggiTampil*c
 return Offset(abs(w-lebarSel)/2f,abs(h-tinggiSel)/2f)}

/**
 * Skala dasar Penuh (cover) tanpa rotasi: yang dilakukan
 * ContentScale.Crop editor dan dasar ekspor. Satuan selW/selH
 * bebas (pecahan papan atau piksel) asal konsisten dengan off.
 */
fun skalaDasarPenuh(bmpW:Int,bmpH:Int,selW:Float,selH:Float):
 Float{
 val w=bmpW.coerceAtLeast(1).toFloat()
 val h=bmpH.coerceAtLeast(1).toFloat()
 val sw=if(selW.isFinite()&&selW>0f)selW else 1f
 val sh=if(selH.isFinite()&&selH>0f)selH else 1f
 return max(sw/w,sh/h)}
/**
 * Skala absolut minimum supaya foto terotasi menutup sel
 * penuh tanpa ruang kosong. Sudut sel diproyeksikan ke sumbu
 * gambar: kebutuhan lebar gambar |cos|*selW+|sin|*selH dan
 * tinggi |sin|*selW+|cos|*selH. Cover tanpa rotasi saja tidak
 * cukup: sudut sel terbuka begitu foto diputar.
 */
fun skalaCoverRotasi(bmpW:Int,bmpH:Int,selW:Float,selH:Float,
 rotasi:Float):Float{
 val w=bmpW.coerceAtLeast(1).toFloat()
 val h=bmpH.coerceAtLeast(1).toFloat()
 val sw=if(selW.isFinite()&&selW>0f)selW else 1f
 val sh=if(selH.isFinite()&&selH>0f)selH else 1f
 val rad=Math.toRadians(
  (if(rotasi.isFinite())rotasi else 0f).toDouble())
 val c=abs(cos(rad)).toFloat();val s=abs(sin(rad)).toFloat()
 return max((c*sw+s*sh)/w,(s*sw+c*sh)/h)}
/** Skala relatif minimum mode Penuh terhadap dasar Crop. */
fun skalaRelatifPenuhMinimal(bmpW:Int,bmpH:Int,selW:Float,
 selH:Float,rotasi:Float):Float{
 val dasar=skalaDasarPenuh(bmpW,bmpH,selW,selH)
 if(dasar<=0f||!dasar.isFinite())return 1f
 return skalaCoverRotasi(bmpW,bmpH,selW,selH,rotasi)/dasar}
/**
 * Skala dasar v5.12 (coverScale/fitScale gridfoto.js):
 * Penuh menutup sel pada rotasi berapa pun dengan epsilon
 * +0,3 persen supaya garis rambut latar tidak tersisa di
 * tepi sel, Pas memuat seluruh foto terotasi di dalam sel.
 * Satuan selW/selH bebas asal konsisten dengan off.
 */
fun skalaDasarV512(penuh:Boolean,bmpW:Int,bmpH:Int,
 selW:Float,selH:Float,rotasi:Float):Float{
 val w=bmpW.coerceAtLeast(1).toFloat()
 val h=bmpH.coerceAtLeast(1).toFloat()
 val sw=if(selW.isFinite()&&selW>0f)selW else 1f
 val sh=if(selH.isFinite()&&selH>0f)selH else 1f
 val rad=Math.toRadians(
  (if(rotasi.isFinite())rotasi else 0f).toDouble())
 val c=abs(cos(rad)).toFloat();val sn=abs(sin(rad)).toFloat()
 return if(penuh)
  max((c*sw+sn*sh)/w,(sn*sw+c*sh)/h)*1.003f
 else minOf(sw/(w*c+h*sn),sh/(w*sn+h*c))}
/**
 * Jepit geser persis clampOffset v5.12: sudut sel
 * diproyeksikan ke sumbu gambar. Penuh menjaga sudut sel
 * tetap di dalam foto (disentuh pinggirnya tidak membuka
 * ruang kosong), Pas menjaga foto tetap di dalam bingkai
 * sel terotasi. off dan selW/selH dalam satuan yang sama,
 * zoom adalah skala tersimpan terhadap skala dasar v5.12.
 */
fun jepitGeserV512(off:Offset,penuh:Boolean,bmpW:Int,
 bmpH:Int,selW:Float,selH:Float,zoom:Float,
 rotasi:Float):Offset{
 val sw=if(selW.isFinite()&&selW>0f)selW else 1f
 val sh=if(selH.isFinite()&&selH>0f)selH else 1f
 val z=if(zoom.isFinite()&&zoom>0f)zoom else 1f
 val dasar=skalaDasarV512(penuh,bmpW,bmpH,sw,sh,rotasi)
 val hw=dasar*z*bmpW.coerceAtLeast(1)/2f
 val hh=dasar*z*bmpH.coerceAtLeast(1)/2f
 val rad=Math.toRadians(
  (if(rotasi.isFinite())rotasi else 0f).toDouble())
 val c=cos(rad).toFloat();val sn=sin(rad).toFloat()
 var minX=Float.MAX_VALUE;var maxX=-Float.MAX_VALUE
 var minY=Float.MAX_VALUE;var maxY=-Float.MAX_VALUE
 for(sx in listOf(-1f,1f))for(sy in listOf(-1f,1f)){
  val x=sx*sw/2f;val y=sy*sh/2f
  val px=x*c+y*sn;val py=-x*sn+y*c
  minX=minOf(minX,px);maxX=maxOf(maxX,px)
  minY=minOf(minY,py);maxY=maxOf(maxY,py)}
 val ox=if(off.x.isFinite())off.x else 0f
 val oy=if(off.y.isFinite())off.y else 0f
 var oxp=ox*c+oy*sn;var oyp=-ox*sn+oy*c
 if(penuh){
  val loX=maxX-hw;val hiX=minX+hw
  val loY=maxY-hh;val hiY=minY+hh
  oxp=if(loX>hiX)(loX+hiX)/2f else oxp.coerceIn(loX,hiX)
  oyp=if(loY>hiY)(loY+hiY)/2f else oyp.coerceIn(loY,hiY)
 }else{
  val loX=minX+hw;val hiX=maxX-hw
  val loY=minY+hh;val hiY=maxY-hh
  oxp=if(loX>hiX)(loX+hiX)/2f else oxp.coerceIn(loX,hiX)
  oyp=if(loY>hiY)(loY+hiY)/2f else oyp.coerceIn(loY,hiY)}
 return Offset(oxp*c-oyp*sn,oxp*sn+oyp*c)}
/** Jepit geser Penuh: nama lama pemanggil gestur, kini
 * satu jalur clampOffset v5.12. */
fun jepitGeserPenuh(off:Offset,bmpW:Int,bmpH:Int,selW:Float,
 selH:Float,skalaRelatif:Float,rotasi:Float):Offset=
 jepitGeserV512(off,true,bmpW,bmpH,selW,selH,
  maxOf(skalaRelatif,1f),rotasi)
/**
 * Normalisasi transform mode Penuh sistem v5.12: zoom
 * di bawah 1 (transform lama/transisi beku) naik ke 1
 * karena skala dasar cover sadar rotasi yang menutup sel,
 * dan geser dijepit clampOffset. Zoom lama yang sudah
 * menutup tidak diperkecil. Mode Pas tidak diubah.
 * Satu jalur untuk editor, gestur, sheet, dan ekspor.
 */
fun normalisasiPenuh(sel:Sel,bmpW:Int,bmpH:Int,selW:Float,
 selH:Float):Sel{
 val a=sel.aman()
 if(!a.penuh)return a
 val zoom=maxOf(a.scale,1f)
 var off=jepitGeserV512(a.off,true,bmpW,bmpH,selW,selH,
  zoom,a.rotasi)
 // Jepit rotasi dapat menghasilkan komponen off di luar
 // batas aman -1..1. Memotongnya sekali sesudah jepit
 // membuka sudut sel. Proyeksi bergantian ke bingkai
 // rotasi dan kotak aman konvergen ke irisan keduanya.
 repeat(32){
  off=Offset(off.x.coerceIn(-1f,1f),
   off.y.coerceIn(-1f,1f))
  off=jepitGeserV512(off,true,bmpW,bmpH,selW,selH,
   zoom,a.rotasi)}
 return a.copy(scale=zoom,off=off).aman()}
/** Normalisasi kedua mode persis drawImageInCell v5.12:
 * Penuh cover, Pas contain, geser selalu clampOffset
 * sebelum digambar di editor dan ekspor. */
fun normalisasiV512(sel:Sel,bmpW:Int,bmpH:Int,selW:Float,
 selH:Float):Sel{
 val a=sel.aman()
 if(a.penuh)return normalisasiPenuh(a,bmpW,bmpH,selW,selH)
 return a.copy(off=jepitGeserV512(a.off,false,bmpW,bmpH,
  selW,selH,a.scale,a.rotasi)).aman()}

/** Transform yang benar-benar digambar editor. Mode Penuh
 * wajib menutup sel penuh termasuk selama animasi alih
 * Pas-Penuh: transform beku/terbatal/frame antara di bawah
 * cover (bukti HP Mas 2026-12-11 bidang ungu besar di atas
 * sel hero dan video bidang hitam saat berganti Penuh)
 * tidak pernah tampil apa adanya. Parameter animasiAlih
 * dipertahankan untuk pemanggil dan tes terkunci yang
 * menegaskan jaminan yang sama pada kedua keadaan. */
fun transformTampil(sel:Sel,bmpW:Int,bmpH:Int,selW:Float,
 selH:Float,animasiAlih:Boolean):Sel=
 normalisasiV512(sel,bmpW,bmpH,selW,selH)

fun Sel.aman():Sel=Sel(
 scale=if(scale.isFinite())scale.coerceIn(0.01f,16f) else 1f,
 off=Offset(
  if(off.x.isFinite())off.x.coerceIn(-1f,1f) else 0f,
  if(off.y.isFinite())off.y.coerceIn(-1f,1f) else 0f),
 penuh=penuh,
 rotasi=if(rotasi.isFinite())((rotasi%360f)+360f)%360f else 0f,
 balikH=balikH,balikV=balikV)

/**
 * Baca selsTersimpan. Format kini 7 bidang per sel dan format lama
 * 4 bidang (sebelum rotasi dan balik) tetap terbaca dengan bawaan.
 * Sel rusak jatuh ke Sel bawaan tanpa membuang sel lain dan entri
 * berlebih diabaikan.
 */
fun parseSelsTersimpan(tersimpan:String):List<Sel>{
 val bagian=tersimpan.split(";")
 return List(12){i->
  val q=bagian.getOrNull(i)?.split(",")
  if(q==null||q.size<4)Sel()
  else Sel(
   q.getOrNull(0)?.toFloatOrNull()?:1f,
   Offset(q.getOrNull(1)?.toFloatOrNull()?:0f,
    q.getOrNull(2)?.toFloatOrNull()?:0f),
   q.getOrNull(3)!="0",
   q.getOrNull(4)?.toFloatOrNull()?:0f,
   q.getOrNull(5)=="1",q.getOrNull(6)=="1").aman()}}

/** Tulis selsTersimpan hanya dari nilai yang sudah divalidasi. */
fun serialisasiSels(sels:List<Sel>):String=
 sels.joinToString(";"){val a=it.aman()
  "${a.scale},${a.off.x},${a.off.y},${if(a.penuh)1 else 0},"+
   "${a.rotasi},${if(a.balikH)1 else 0},${if(a.balikV)1 else 0}"}

/** Keputusan balik dari usap dua jari yang sudah terakumulasi. */
enum class BalikDuaJari{HORIZONTAL,VERTIKAL}

/**
 * Klasifikasi usap dua jari menjadi balik. Hanya sah bila cubit
 * dan putar nyaris tidak terjadi dan arah usap dominan jelas
 * sehingga cubit atau rotasi tidak salah tafsir menjadi balik.
 */
fun klasifikasiBalikDuaJari(akumulasi:Offset,zoomTotal:Float,
 putarTotal:Float,sudahBalik:Boolean,
 ambangPx:Float=92f):BalikDuaJari?{
 if(sudahBalik)return null
 if(!akumulasi.x.isFinite()||!akumulasi.y.isFinite()||
  !zoomTotal.isFinite()||!putarTotal.isFinite())return null
 // Ambang datang dari pemanggil dalam dp yang dikonversi ke px
 // (34dp), bukan piksel mentah yang berubah makna per densitas.
 val ambang=if(ambangPx.isFinite()&&ambangPx>0f)ambangPx else 92f
 if(zoomTotal !in 0.88f..1.12f||abs(putarTotal)>=14f)return null
 return when{
  abs(akumulasi.x)>ambang&&abs(akumulasi.x)>abs(akumulasi.y)*1.6f->
   BalikDuaJari.HORIZONTAL
  abs(akumulasi.y)>ambang&&abs(akumulasi.y)>abs(akumulasi.x)*1.6f->
   BalikDuaJari.VERTIKAL
  else->null}}

/**
 * Ketuk dua jari singkat tanpa gerak berarti layak menjadi separuh
 * reset transformasi. Cubit atau putar atau usap membatalkannya.
 */
fun ketukDuaJariLayakReset(durasiMs:Long,gerakTotal:Float,
 zoomTotal:Float,putarTotal:Float,ambangGerakPx:Float=28f):Boolean=
 durasiMs<320&&gerakTotal.isFinite()&&
  gerakTotal<(if(ambangGerakPx.isFinite()&&ambangGerakPx>0f)
   ambangGerakPx else 28f)&&
  zoomTotal.isFinite()&&zoomTotal in 0.92f..1.08f&&
  putarTotal.isFinite()&&abs(putarTotal)<8f

/**
 * Target gestur dua jari tingkat papan dari centroid pecahan
 * papan. Centroid di celah gap/pad atau slot kosong tidak punya
 * target: gestur tidak boleh jatuh ke foto terpilih dan mengubah
 * foto yang tidak disentuh.
 */
fun targetGesturPapan(daftar:List<SelPola>,centroid:Offset,
 jumlahFoto:Int):Int?{
 if(!centroid.x.isFinite()||!centroid.y.isFinite())return null
 return daftar.indexOfFirst{sel->
  centroid.x>=sel.x&&centroid.x<sel.x+sel.w&&
   centroid.y>=sel.y&&centroid.y<sel.y+sel.h}
  .takeIf{it in 0 until jumlahFoto}}

/**
 * Kepala editor dua baris saat font sistem besar: satu baris
 * memotong judul karena tombol SIMPAN ikut membesar dan ruang
 * judul menyusut. Baris kedua khusus SIMPAN menjaga judul utuh
 * tanpa mengecilkan font aksesibilitas.
 */
fun kepalaEditorDuaBaris(fontScale:Float,editor:Boolean):Boolean=
 editor&&fontScale.isFinite()&&fontScale>1.05f

/** Ketuk dua jari pertama yang menunggu pasangan reset. */
data class KetukDuaJariTerakhir(val indeksSel:Int,val waktuMs:Long)

/**
 * State machine reset dua jari. Pasangan hanya sah pada sel yang sama
 * dalam 650ms. Ketuk pada sel lain tidak mereset sel mana pun dan
 * menjadi ketuk pertama baru untuk sel itu.
 */
fun hasilKetukDuaJariReset(sebelumnya:KetukDuaJariTerakhir?,
 indeksSel:Int,waktuMs:Long):Pair<Boolean,KetukDuaJariTerakhir?>{
 if(indeksSel<0)return false to null
 val pasangan=sebelumnya!=null&&
  sebelumnya.indeksSel==indeksSel&&
  waktuMs-sebelumnya.waktuMs in 1..650
 return if(pasangan)true to null
 else false to KetukDuaJariTerakhir(indeksSel,waktuMs)}

/**
 * Font overlay adalah karya di papan dan ukuran ekspor kanonis tetap
 * pilihan pengguna. Di editor saja font sistem besar diberi dorongan
 * aksesibilitas akar kuadrat yang dibatasi 1,25x ukuran fisik supaya
 * teks tetap terbaca tanpa mengubah berkas ekspor atau menggeser
 * komposisi secara ekstrem. Penjaga pusat memakai ukuran terukur.
 */
fun skalaFontOverlayEditor(fontScale:Float):Float{
 val aman=if(fontScale.isFinite())fontScale.coerceIn(0.85f,2f) else 1f
 return kotlin.math.sqrt(aman.toDouble()).toFloat().coerceIn(1f,1.25f)}

/**
 * Parameter transformasi ekspor: skala dasar adalah
 * coverScale/fitScale v5.12 sadar rotasi dalam piksel sel.
 * Editor menggambar bitmap utuh dengan dasar yang sama di
 * GambarSelV512. Tanda balik dan rotasi dan geser pecahan
 * papan identik di kedua permukaan.
 */
data class ParameterTransformasi(val skalaX:Float,val skalaY:Float,
 val rotasi:Float,val geserX:Float,val geserY:Float)
fun parameterTransformasi(transform:Sel,
 skalaDasar:Float):ParameterTransformasi{
 val a=transform.aman()
 val dasar=if(skalaDasar.isFinite()&&skalaDasar>0f)skalaDasar else 1f
 return ParameterTransformasi(
  dasar*a.scale*if(a.balikH)-1f else 1f,
  dasar*a.scale*if(a.balikV)-1f else 1f,
  a.rotasi,a.off.x,a.off.y)}

/** Fill alpha di atas latar opak dibekukan jadi warna opak
 * setara: fill tembus cahaya pada wadah membulat membentuk
 * persegi dalam berjarak radius. Hasil persis tampilan lama. */
fun warnaOpakBlend(depan:Color,belakang:Color):Color{
 val a=depan.alpha.coerceIn(0f,1f)
 return Color(
  depan.red*a+belakang.red*(1f-a),
  depan.green*a+belakang.green*(1f-a),
  depan.blue*a+belakang.blue*(1f-a),1f)}

/** Luminansi relatif WCAG untuk memilih teks slot kosong
 * yang kontras terhadap warna latar papan aktual. */
fun luminansiWarna(w:Color):Float{
 fun lin(c:Float)=if(c<=0.03928f)c/12.92f
  else Math.pow(((c+0.055f)/1.055f).toDouble(),2.4).toFloat()
 return 0.2126f*lin(w.red)+0.7152f*lin(w.green)+
  0.0722f*lin(w.blue)}

/** Transformasi aksi TalkBack sel foto: zoom dan geser pecahan
 * papan, selalu di dalam batas ekspor lewat aman(). */
fun transformAksesibilitas(sel:Sel,zoomFaktor:Float,
 geser:Offset):Sel{
 val zoom=if(zoomFaktor.isFinite()&&zoomFaktor>0f)
  zoomFaktor else 1f
 return sel.copy(scale=sel.scale*zoom,
  off=Offset(sel.off.x+if(geser.x.isFinite())geser.x else 0f,
   sel.off.y+if(geser.y.isFinite())geser.y else 0f)).aman()}

fun warnaHex(hex:String,jatuh:Color=Color.Black):Color=try{
 Color(android.graphics.Color.parseColor(hex))}catch(e:Exception){jatuh}
fun hexWarna(w:Color):String="#%06X".format(w.toArgb() and 0xFFFFFF)
/** Potong teks per grapheme (bukan Char UTF-16) supaya emoji
 * di batas tidak menjadi surrogate rusak. */
fun potongGrapheme(teks:String,maks:Int):String{
 val it=java.text.BreakIterator.getCharacterInstance()
 it.setText(teks);var batas=0;var hitung=0
 while(hitung<maks){
  val berikut=it.next()
  if(berikut==java.text.BreakIterator.DONE)return teks
  batas=berikut;hitung++}
 return teks.substring(0,batas)}

/**
 * Pusat teks dijaga di dalam papan. Lebar dan tinggi adalah pecahan
 * papan termasuk latar dan tepi dan bayangan. Teks yang lebih besar
 * dari papan dipusatkan karena tidak ada posisi yang muat penuh.
 */
fun jagaPusatTeks(pusat:Offset,lebar:Float,tinggi:Float):Offset{
 fun sumbu(nilai:Float,ukuran:Float):Float{
  if(!nilai.isFinite())return 0.5f
  if(!ukuran.isFinite()||ukuran>=1f)return 0.5f
  val setengah=(ukuran/2f).coerceAtLeast(0f)
  return nilai.coerceIn(setengah,1f-setengah)}
 return Offset(sumbu(pusat.x,lebar),sumbu(pusat.y,tinggi))}


/** Mode galeri dibedakan tegas supaya batal dan Selesai tidak
 * merusak editor: AWAL galeri pertama saat kosong dan EDITOR
 * dibuka dari chevron/Back editor dengan pilihan lama ditandai
 * (keduanya: batal/tombol keluar keluar Grid Foto ke Laporan,
 * Selesai menerapkan pilihan), TAMBAH menambah foto baru,
 * GANTI_SATU mengganti satu foto terpilih (batal keduanya
 * kembali editor). Keluar dari galeri EDITOR tidak pernah
 * memutar balik ke editor. */
enum class ModeGaleri{AWAL,EDITOR,TAMBAH,GANTI_SATU}
enum class AksiKembali{TUTUP_DIALOG,TUTUP_SHEET,
 KE_EDITOR_DARI_PRATINJAU,KE_GALERI_EDITOR,KELUAR_GRIDFOTO,
 ABAIKAN_SIBUK}
/** Urutan kembali editor: sibuk diabaikan, dialog dulu, sheet
 * dulu, pratinjau ke editor, editor berfoto ke galeri pilihan
 * lama, editor kosong keluar Grid Foto. */
fun aksiKembaliEditor(sibuk:Boolean,dialogTerbuka:Boolean,
 sheetTerbuka:Boolean,pratinjau:Boolean,adaFoto:Boolean):
 AksiKembali=when{
  sibuk->AksiKembali.ABAIKAN_SIBUK
  dialogTerbuka->AksiKembali.TUTUP_DIALOG
  sheetTerbuka->AksiKembali.TUTUP_SHEET
  pratinjau->AksiKembali.KE_EDITOR_DARI_PRATINJAU
  adaFoto->AksiKembali.KE_GALERI_EDITOR
  else->AksiKembali.KELUAR_GRIDFOTO}
/** Batal galeri: galeri awal dan galeri dari editor keluar
 * Grid Foto; tambah/ganti kembali editor. */
/** Aksi foto langsung dari dock tanpa mengganggu edit yang ada. */
internal fun bilaFotoDock(jumlah:Int,terpilih:Int):ModeGaleri?=when{
 jumlah<=0->ModeGaleri.AWAL
 jumlah<10->ModeGaleri.TAMBAH
 terpilih in 0 until jumlah->ModeGaleri.GANTI_SATU
 else->null
}
fun batalGaleriKeluar(mode:ModeGaleri):Boolean=
 mode==ModeGaleri.AWAL||mode==ModeGaleri.EDITOR
enum class AksiKeluarX{ABAIKAN_SIBUK,TUTUP_DIALOG,
 KONFIRMASI_BUANG,KELUAR_LANGSUNG}
/** Tombol X header: keluar langsung ke Laporan tanpa edit,
 * konfirmasi Buang/Tetap Edit bila edit belum disimpan,
 * dialog yang terbuka ditutup dulu, sibuk diabaikan. */
fun aksiKeluarX(sibuk:Boolean,dialogTerbuka:Boolean,
 adaFoto:Boolean,editKotor:Boolean):AksiKeluarX=when{
  sibuk->AksiKeluarX.ABAIKAN_SIBUK
  dialogTerbuka->AksiKeluarX.TUTUP_DIALOG
  adaFoto&&editKotor->AksiKeluarX.KONFIRMASI_BUANG
  else->AksiKeluarX.KELUAR_LANGSUNG}

/** Gaya teks diturunkan dari saklar lengket, bukan dari tab.
 * Tab Warna/Tepi/Bayangan/Posisi hanya navigasi sehingga pil
 * Posisi tidak pernah menghapus gaya dan data kustom lama tetap
 * kustom selama kombinasinya dipertahankan. */
fun gayaTeksDariSaklar(tepi:Boolean,bayangan:Boolean,
 latar:Boolean):String=when{
  latar||(tepi&&bayangan)->"kustom"
  tepi->"tepi"
  bayangan->"shadow"
  else->"polos"}
/** Terapkan saklar ke setup sekaligus menurunkan gaya. Saklar
 * bayangan yang dinyalakan pengguna ditandai eksplisit supaya
 * normalisasi kustom lama tidak mematikannya. */
fun Pengaturan.denganSaklarTeks(tepi:Boolean=gfTepiOn,
 bayangan:Boolean=gfBayanganOn,latar:Boolean=gfLatarOn):
 Pengaturan=copy(gfTepiOn=tepi,gfBayanganOn=bayangan,
  gfLatarOn=latar,
  gfBayanganSet=gfBayanganSet||bayangan,
  gfTeksGaya=gayaTeksDariSaklar(tepi,bayangan,latar))

/** Radius sudut efektif: Bulat selalu 24, Lurus memakai slider. */
fun radiusEfektif(setup:Pengaturan):Int=
 if(setup.gfTepiBulat)24 else setup.gfRadius

/** Label ukuran teks rapi: terkuantisasi 0,5 tanpa ekor float. */
fun formatUkuranTeks(v:Float):String{
 if(!v.isFinite())return "11"
 val q=(v*2f).roundToInt()/2f
 return if(q%1f==0f)q.toInt().toString()
 else q.toString()}

/**
 * Ukuran teks: rentang tersimpan 4..22 (batas core-data) dengan
 * langkah slider 1. Faktor fisik dinaikkan dari 10 menjadi
 * 16,5 supaya adjustment signifikan: bawaan 11 tampil sekitar
 * 16dp di papan 360dp (lama 9,7dp) dan satu langkah slider
 * mengubah sekitar 1,45dp (lama 0,44dp per 0,5, nyaris tak
 * terlihat). Satu fungsi ini sumber ukuran editor dan ekspor.
 */
const val UKURAN_TEKS_MIN=4f
const val UKURAN_TEKS_MAX=32f
const val UKURAN_TEKS_LANGKAH=1f
const val FAKTOR_FONT_TEKS=16.5f
/** Kuantisasi nilai slider ke langkah 1 dalam rentang. */
fun kuantisasiUkuranTeks(v:Float):Float{
 if(!v.isFinite())return 11f
 val langkah=(v/UKURAN_TEKS_LANGKAH).roundToInt()*
  UKURAN_TEKS_LANGKAH
 return langkah.coerceIn(UKURAN_TEKS_MIN,UKURAN_TEKS_MAX)}
/** Ukuran font teks dalam satuan papanPx (editor) atau piksel
 * kanvas (ekspor 4096): proporsional persis keduanya. */
fun ukuranFontTeksPx(ukuran:Float,papanPx:Float):Float{
 val aman=if(ukuran.isFinite())
  ukuran.coerceIn(UKURAN_TEKS_MIN,UKURAN_TEKS_MAX) else 11f
 val papan=if(papanPx.isFinite()&&papanPx>0f)papanPx else 4096f
 return aman*FAKTOR_FONT_TEKS/4096f*papan}

/** Skala perkecil teks panjang supaya muat 92 persen papan.
 * Dipakai editor dan ekspor dengan lebar terukur masing-masing
 * sehingga teks 40 huruf tidak terpotong di kedua permukaan. */
fun skalaTeksMuat(lebarTeks:Float,lebarPapan:Float):Float{
 if(!lebarTeks.isFinite()||!lebarPapan.isFinite()||
  lebarTeks<=0f||lebarPapan<=0f)return 1f
 return minOf(1f,lebarPapan*0.92f/lebarTeks)
  .coerceAtLeast(0.2f)}

/** Rentang kolom Kustom yang hasil nyatanya tercapai: kolom
 * tidak melebihi jumlah foto dan 5 baris cukup menampungnya. */
fun rentangKolomKustom(jumlah:Int):IntRange{
 val n=jumlah.coerceIn(1,10)
 return ((n+4)/5)..minOf(5,n)}
fun rentangBarisKustom(jumlah:Int):IntRange=
 rentangKolomKustom(jumlah)
/** Bentuk Kustom dari pilihan kolom eksplisit: baris sekecil
 * yang menampung semua foto. Pilihan di rentang selalu hasil
 * nyata, tidak ditimpa penjaga proporsional. */
fun bentukKolomKustom(jumlah:Int,kolom:Int):Pair<Int,Int>{
 val n=jumlah.coerceIn(1,10)
 val k=kolom.coerceIn(rentangKolomKustom(n).first,
  rentangKolomKustom(n).last)
 return k to ((n+k-1)/k).coerceIn(1,5)}
fun bentukBarisKustom(jumlah:Int,baris:Int):Pair<Int,Int>{
 val n=jumlah.coerceIn(1,10)
 val b=baris.coerceIn(rentangBarisKustom(n).first,
  rentangBarisKustom(n).last)
 return ((n+b-1)/b).coerceIn(1,5) to b}

/** Target snap sheet sesudah seret badan atau gagang. */
fun targetSheetSetelahSeret(geserPx:Float,ciutPx:Float,
 tutupPx:Float,kecepatanY:Float,ambangTutupPx:Float,
 ambangKecepatanPx:Float=900f):Float=
 when{
  kecepatanY>ambangKecepatanPx&&geserPx>ciutPx*0.5f->tutupPx
  kecepatanY>ambangKecepatanPx->ciutPx
  kecepatanY<-ambangKecepatanPx->0f
  geserPx>ambangTutupPx->tutupPx
  geserPx<ciutPx/2f->0f
  else->ciutPx}

/** Perubahan setup yang membatalkan berkas ekspor basi. Tema,
 * getar, dan petunjuk tidak mengubah hasil ekspor. */
fun setupEksporBerubah(a:Pengaturan,b:Pengaturan):Boolean=
 a.gfGap!=b.gfGap||a.gfPad!=b.gfPad||a.gfRadius!=b.gfRadius||
 a.gfBg!=b.gfBg||a.gfTepiBulat!=b.gfTepiBulat||
 a.gfKolomKustom!=b.gfKolomKustom||
 a.gfBarisKustom!=b.gfBarisKustom||a.gfTeks!=b.gfTeks||
 a.gfTeksUkuran!=b.gfTeksUkuran||a.gfTeksGaya!=b.gfTeksGaya||
 a.gfTeksWarna!=b.gfTeksWarna||a.gfTepiOn!=b.gfTepiOn||
 a.gfTepiTebal!=b.gfTepiTebal||a.gfTimbul!=b.gfTimbul||
 a.gfBayanganOn!=b.gfBayanganOn||
 a.gfBayanganWarna!=b.gfBayanganWarna||a.gfBayanganLembut!=b.gfBayanganLembut||
 a.gfBayanganSet!=b.gfBayanganSet||a.gfLatarOn!=b.gfLatarOn||
 a.gfLatarWarna!=b.gfLatarWarna||a.gfTeksX!=b.gfTeksX||
 a.gfTeksY!=b.gfTeksY

/** Alpha bayangan bersama editor dan ekspor. */
const val ALPHA_BAYANGAN_TEKS=0.45f
const val ALPHA_POLOS_TEKS=0.55f
const val ALPHA_TIMBUL_TEKS=0.47f

/** Hasil penyesuaian papan dan bar aksi terhadap sheet. */
data class FitPapan(val skala:Float,val geserPapanY:Float,
 val geserAksiY:Float)

/**
 * Papan utuh di atas sheet mengikuti progres sheet. Papan dan bar
 * aksi awalnya terpusat di panggung. Saat sheet naik papan menyusut
 * seperlunya dan bar aksi naik tepat di bawah papan sehingga tidak
 * ada bagian papan atau bar aksi yang tertutup sheet. Semua nilai
 * piksel lokal panggung dan dibaca hanya di graphicsLayer.
 */
fun fitPapanDiAtasSheet(panggungPx:Float,papanPx:Float,
 aksiPx:Float,sheetTerlihatPx:Float):FitPapan{
 if(panggungPx<=0f||papanPx<=0f)
  return FitPapan(1f,0f,0f)
 val terlihat=sheetTerlihatPx.coerceIn(0f,panggungPx)
 val tersedia=(panggungPx-terlihat).coerceAtLeast(0f)
 val skala=minOf(1f,
  ((tersedia-aksiPx).coerceAtLeast(0f))/papanPx)
 val tinggiPapan=papanPx*skala
 val atasTujuan=max(0f,(tersedia-tinggiPapan-aksiPx)/2f)
 val atasAwal=(panggungPx-papanPx-aksiPx)/2f
 return FitPapan(skala,atasTujuan-atasAwal,
  atasTujuan+tinggiPapan-(atasAwal+papanPx))}

/**
 * Kenaikan sheet akibat keyboard dibatasi kebutuhan bidang
 * teks: bidang Isi teks berada sekitar 112dp dari atas sheet,
 * jadi sheet hanya naik bila bidang itu akan tertutup IME.
 * Kenaikan penuh sebesar IME membuat papan menyusut sampai
 * hilang dan sheet menutup header pada layar 800dp ke bawah
 * (audit tumpang tindih v0.20).
 */
fun kenaikanSheetImePx(imePx:Float,dockPx:Float,
 sheetPx:Float,geserPx:Float,offsetBidangPx:Float):Float=
 minOf(imePx.coerceAtLeast(0f),
  (imePx-(dockPx+sheetPx-geserPx-offsetBidangPx))
   .coerceAtLeast(0f))

/**
 * Grid Foto native: galeri native (GaleriNative, bukan Photo Picker),
 * pola lengkap v5.12 + favorit per jumlah foto, sheet Tata Letak
 * (Pola/Jarak/Sudut) dan Teks (Warna/Tepi/Bayangan/Kustom), setup
 * tersimpan permanen lewat Pengaturan (foto tetap mulai kosong).
 */
@Composable fun GridFotoScreen(gelap:Boolean=true,
 pengaturan:Pengaturan=Pengaturan(),
 onPengaturanBerubah:(Pengaturan)->Unit={},onKembali:()->Unit={},
 panelTerbuka:Boolean=false,layarAktif:Boolean=true){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var jobMuat by remember{mutableStateOf<Job?>(null)}
 var generasiMuat by remember{mutableIntStateOf(0)}
 // Foto TIDAK dipulihkan sesudah proses mati (aturan mulai kosong
 // v5.12, P1-5); state editor disimpan saveable + layar tetap
 // terkomposisi di App sehingga pindah layar tidak menghapus edit.
 var bitmaps by remember{mutableStateOf<List<Bitmap>>(emptyList())}
 // Uri sumber sejajar bitmap tampil: ekspor men-decode ulang dari Uri
 // pada resolusi ekspor, bitmap tampil tidak dipakai ekspor.
 var urisFoto by remember{mutableStateOf<List<Uri>>(emptyList())}
 var polaKunci by rememberSaveable{mutableStateOf(polaBawaan(8).kunci)}
 val pola=polaDariKunci(polaKunci)
 fun ubahPola(p:Pola){polaKunci=p.kunci}
 var selsTersimpan by rememberSaveable{mutableStateOf("")}
 val sels=remember{mutableStateListOf<Sel>().apply{
  addAll(parseSelsTersimpan(selsTersimpan))}}
 fun simpanSels(){selsTersimpan=serialisasiSels(sels)}
 var tab by rememberSaveable{mutableStateOf("tata")}
 if(tab=="hasil")tab="tata"
 var subTata by rememberSaveable{mutableStateOf("pola")}
 // Tab Teks terpisah dari gfTeksGaya: navigasi saja.
 var subTeks by rememberSaveable{mutableStateOf("warna")}
 var petunjukTerbuka by remember{mutableStateOf(false)}
 // Hoisted supaya Back (aksiKembali) juga menyimpan pilihan
 // Jangan tampilkan lagi, bukan hanya Mengerti/onDismiss.
 var petunjukJanganTampil by remember{mutableStateOf(false)}
 var petunjukSudahTampil by remember{mutableStateOf(false)}
 var konfirmasiHapusSemua by remember{mutableStateOf(false)}
 // Edit belum disimpan (belum ekspor) untuk konfirmasi X.
 // Pilihan foto awal saja bukan edit; ekspor sukses membersihkan.
 var editKotor by remember{mutableStateOf(false)}
 var konfirmasiKeluar by remember{mutableStateOf(false)}
 // Penjaga galeri otomatis: sesudah keluar eksplisit jangan
 // buka galeri lagi selagi layar masih aktif (loop keluar).
 // Diatur ulang saat layar tidak aktif.
 var keluarDiminta by remember{mutableStateOf(false)}
 var memuatFoto by remember{mutableStateOf(false)}
 var pesanGalat by remember{mutableStateOf<String?>(null)}
 var galatEkspor by remember{mutableStateOf(false)}
 var pesanFoto by remember{mutableStateOf<String?>(null)}
 LaunchedEffect(pesanFoto){if(pesanFoto!=null){delay(2200);pesanFoto=null}}
 // Satu foto terpilih untuk bar Ganti dan Pas dan Penuh dan Hapus.
 var terpilih by remember{mutableIntStateOf(-1)}
 // Perintah Pas atau Penuh dari bar aksi ke sel terpilih. Nomor
 // urut membuat perintah yang sama tetap terbaca sebagai baru.
 val sheetTerbukaState=remember{mutableStateOf(false)}
 var sheetTerbuka by sheetTerbukaState
 val sheetExpandedState=remember{mutableStateOf(false)}
 var sheetExpanded by sheetExpandedState
 // Langkah dan galeri tidak saveable: sesudah proses mati foto
 // kosong dan editor mulai bersih tanpa dialog atau preview basi.
 var langkah by remember{mutableStateOf("editor")}
 val kurangiMotion=LocalGerakKurangi.current
 val progresLangkah=remember{Animatable(1f)}
 LaunchedEffect(langkah,kurangiMotion){
  if(kurangiMotion)progresLangkah.snapTo(1f)
  else{
   progresLangkah.snapTo(0f)
   progresLangkah.animateTo(1f,pegasKritis(MotionBallerWorks.PREVIEW_MS))
  }
 }
 var galeriTerbuka by remember{mutableStateOf(false)}
 var modeGaleri by remember{mutableStateOf(ModeGaleri.AWAL)}
 // Keadaan tukar foto: sumber/target untuk sorotan, geser dibaca di
 // graphicsLayer supaya gerak seret tidak merekomposisi editor.
 var tukarSumber by remember{mutableStateOf<Int?>(null)}
 var tukarTarget by remember{mutableStateOf<Int?>(null)}
 val tukarGeser=remember{mutableStateOf(Offset.Zero)}
 // Gestur dua jari tingkat papan: satu gestur aktif lintas sel.
 // State gestur papan dibaca hanya di graphicsLayer sel tujuan
 // (fase gambar) sehingga event dua jari tidak merekomposisi
 // seluruh layar termasuk sheet dan dock tiap event.
 val gesturPapanState=remember{
  mutableStateOf<Pair<Int,Sel>?>(null)}
 // Pan satu jari yang sedang berjalan per sel. Gestur papan dua
 // jari membaca ini sebagai awal supaya pan tidak hilang saat
 // jari kedua masuk dan papan mengambil alih. Hanya dibaca di
 // pointerInput, tidak merekomposisi layar.
 val panBerjalanState=remember{
  mutableStateOf<Pair<Int,Sel>?>(null)}
 val labelGuidePapanState=remember{mutableStateOf("")}
 var labelGuidePapan by labelGuidePapanState
 val alphaGuidePapan=remember{Animatable(0f)}
 // durasiGerak itu @Composable: dibaca di sini, dipakai
 // coroutine gestur yang bukan konteks Composable.
 val durasiGuidePapan=durasiGerak(350)
 var jobGuidePapan by remember{mutableStateOf<Job?>(null)}
 // Animasi snap kardinal papan sesudah jari lepas, sama
 // seperti jalur sel: tersimpan final seketika, tampilan
 // menyusul pegas singkat tanpa lompatan derajat.
 val durasiSnapPapan=durasiGerak(200)
 var jobSnapPapan by remember{mutableStateOf<Job?>(null)}
 var ketukDuaPapanTerakhir by remember{
  mutableStateOf<KetukDuaJariTerakhir?>(null)}
 // Sheet padat: sheet dan dock 47 persen layar, ciut bergeser 5 persen,
 // bagian papan yang terlihat lebih banyak. Offset dibaca graphicsLayer.
 val konfigurasiLayar=LocalConfiguration.current
 val tinggiLayarDp=konfigurasiLayar.screenHeightDp.dp
 val lebarLayarDp=konfigurasiLayar.screenWidthDp
 val densitasAwal=LocalDensity.current
 // IME dihoist sekali: nilai inset dibaca fase gambar untuk
 // kenaikan sheet terbatas dan fit papan satu sumber.
 val imeInsetsGrid=WindowInsets.ime
 val manajerFokus=androidx.compose.ui.platform
  .LocalFocusManager.current
 // Dock tab tetap terlihat dan bisa diketuk saat sheet terbuka.
 // Tinggi dock mengikuti font besar supaya label tidak terpotong
 // dan sheet tidak menutup tab. Sheet dan dock bersama tetap
 // setinggi 47 persen layar supaya papan tidak makin tertutup.
 val navBawahDp=WindowInsets.navigationBars.asPaddingValues()
  .calculateBottomPadding()
 val tinggiDockDp=maxOf(58.dp,
  (47f+11f*densitasAwal.fontScale).dp)+navBawahDp
 val dockPx=with(densitasAwal){tinggiDockDp.toPx()}
 // Pecahan sheet tetap 0.45 untuk Tata dan Teks. Pecahan
 // berbeda per tab membuat tinggi sheet dan skala papan ikut
 // beranimasi tiap ganti tab bersamaan fade isi sehingga
 // pergantian terasa ribet dan papan ikut bergerak.
 val kurangiGerakSheet=LocalGerakKurangi.current
 val pecahanSheet=0.46f
 val tinggiSheetPx=(with(densitasAwal){
  (tinggiLayarDp*pecahanSheet).toPx()}-dockPx).coerceAtLeast(1f)
 val ciutSheetPx=with(densitasAwal){(tinggiLayarDp*0.08f).toPx()}
 // Tutup penuh cukup sejauh tinggi sheet: wadah sheet ter-clip
 // tepat di atas dock sehingga sheet ciut tidak menutup dock.
 val tutupSheetPx=tinggiSheetPx
 // Satu sumber progres sheet: geserSheetPx menggerakkan sheet dan
 // sheet dan panggung sekaligus dan hanya dibaca di graphicsLayer.
 // Pegas teredam kritis sasaran 360ms tanpa overshoot dan tanpa
 // lompatan kecepatan saat seretan dilepas.
 val geserSheetState=remember{
  mutableFloatStateOf(tutupSheetPx)}
 var geserSheetPx by geserSheetState
 fun kenaikanSheetPx():Float=kenaikanSheetImePx(
  imeInsetsGrid.getBottom(densitasAwal).toFloat(),dockPx,
  tinggiSheetPx,geserSheetPx,
  with(densitasAwal){112.dp.toPx()})
 val sheetTerpasangState=remember{mutableStateOf(false)}
 var sheetTerpasang by sheetTerpasangState
 val sheetMenyeretState=remember{mutableStateOf(false)}
 var sheetMenyeret by sheetMenyeretState
 var sheetBergerak by remember{mutableStateOf(false)}
 var jobSheet by remember{mutableStateOf<Job?>(null)}
 var targetSheetPx by remember{mutableFloatStateOf(tutupSheetPx)}
 fun animasiSheetKe(target:Float,kecepatanAwal:Float=0f,
  selesai:()->Unit={}){
  jobSheet?.cancel();val awal=geserSheetPx
  targetSheetPx=target
  if(kurangiGerakSheet||awal==target){
   geserSheetPx=target;sheetBergerak=false;selesai();return}
  sheetBergerak=true
  val omega=6640f/MotionBallerWorks.SHEET_MS
  jobSheet=scope.launch{
   try{
    androidx.compose.animation.core.animate(awal,target,
     kecepatanAwal,
     spring(dampingRatio=1f,stiffness=omega*omega,
      visibilityThreshold=0.5f)){nilai,_->
     geserSheetPx=nilai}
    sheetBergerak=false;selesai()
   }catch(e:CancellationException){throw e}}}
 LaunchedEffect(sheetTerbuka,sheetExpanded,tinggiSheetPx,dockPx){
  if(sheetMenyeret)return@LaunchedEffect
  val target=when{
   sheetTerbuka&&sheetExpanded->0f
   sheetTerbuka->ciutSheetPx
   else->tutupSheetPx}
  if(sheetTerbuka)sheetTerpasang=true
  // Seretan lepas sudah memulai animasi ke target yang sama.
  // Jangan mulai ulang karena kecepatan awalnya akan hilang.
  if(jobSheet?.isActive==true&&targetSheetPx==target)
   return@LaunchedEffect
  if(sheetTerbuka||sheetTerpasang)
   animasiSheetKe(target){
    if(!sheetTerbuka)sheetTerpasang=false}}
 var berkasEksporPath by rememberSaveable{mutableStateOf("")}
 var berkasEkspor by remember{mutableStateOf<File?>(
  berkasEksporPath.takeIf{it.isNotEmpty()}
   ?.let{File(it)}?.takeIf{it.exists()})}
 var eksporBerjalan by remember{mutableStateOf(false)}
 var jobEkspor by remember{mutableStateOf<Job?>(null)}
 var membatalkanEkspor by remember{mutableStateOf(false)}
 var progresEkspor by remember{mutableIntStateOf(0)}
 var menyimpanPerangkat by remember{mutableStateOf(false)}
 var pesanSimpan by remember{mutableStateOf<String?>(null)}
 var berkasSimpan by remember{mutableStateOf<File?>(null)}
 val simpanDokumen=rememberLauncherForActivityResult(
  ActivityResultContracts.CreateDocument("image/jpeg")){tujuan->
  val sumber=berkasSimpan
  berkasSimpan=null
  if(tujuan==null||sumber==null){menyimpanPerangkat=false}
  else scope.launch{
   try{
    withContext(Dispatchers.IO){
     ctx.contentResolver.openOutputStream(tujuan,"wt")?.use{keluar->
      sumber.inputStream().use{it.copyTo(keluar)}
     }?:throw IOException("Penyimpanan tujuan tidak tersedia")
    }
    pesanSimpan="Foto HD tersimpan di perangkat.";pesanGalat=null
   }catch(e:CancellationException){throw e}
   catch(e:Exception){pesanGalat="Foto belum tersimpan. Coba pilih lokasi lain."}
   finally{menyimpanPerangkat=false}
  }
 }
 fun simpanKePerangkat(){
  if(menyimpanPerangkat)return
  val f=berkasEkspor
  if(f==null||!f.isFile||f.length()==0L){
   pesanGalat="Berkas hasil akhir tidak ditemukan. Buat ulang foto.";return}
  berkasSimpan=f;menyimpanPerangkat=true;pesanSimpan=null
  try{ simpanDokumen.launch("BallerWorks-GridFoto-"+System.currentTimeMillis()+".jpg") }
  catch(e:Exception){berkasSimpan=null;menyimpanPerangkat=false
   pesanGalat="Pemilih lokasi penyimpanan tidak tersedia."}
 }

 LaunchedEffect(berkasEkspor){
  berkasEksporPath=berkasEkspor?.absolutePath?:""}
 var kirimTerakhir by remember{mutableLongStateOf(0L)}
 var generasiEdit by remember{mutableIntStateOf(0)}
 // Bitmap pratinjau dibuat ekspor dari kanvas hasil sebelum
 // dibebaskan, jadi Hasil Akhir tampil seketika sesudah SIMPAN
 // tanpa decode berkas async yang meninggalkan kotak kosong.
 var pratinjauBitmap by remember{mutableStateOf<Bitmap?>(null)}
 fun bebasPratinjau(){
  pratinjauBitmap?.let{if(!it.isRecycled)it.recycle()}
  pratinjauBitmap=null}
 val sibuk=eksporBerjalan||memuatFoto||menyimpanPerangkat
 fun invalidasiEkspor(){berkasEkspor=null;pesanSimpan=null;galatEkspor=false;bebasPratinjau()
  generasiEdit++;editKotor=true}
 // Setup sinkron dua arah tanpa menimpa perubahan luar (tema dll).
 var setup by remember{mutableStateOf(pengaturan)}
 var terakhirDikirim by remember{
  mutableStateOf<Pengaturan?>(pengaturan)}
 LaunchedEffect(pengaturan){
  if(pengaturan!=terakhirDikirim){
   setup=pengaturan;terakhirDikirim=pengaturan}}
 // Setup lokal berubah seketika untuk pratinjau papan. Kiriman ke
 // induk didebounce supaya slider tidak merekomposisi layar lain
 // dan simpan berkas di induk berjalan lewat jalur IO.
 fun ubahSetup(baru:Pengaturan){
  if(setupEksporBerubah(setup,baru))invalidasiEkspor()
  setup=baru}
 val kirimSetupTerkini by rememberUpdatedState(onPengaturanBerubah)
 LaunchedEffect(setup){
  if(setup!=terakhirDikirim){delay(200)
   terakhirDikirim=setup;kirimSetupTerkini(setup)}}
 fun flushSetup(){
  if(setup!=terakhirDikirim){
   terakhirDikirim=setup;kirimSetupTerkini(setup)}}
 LaunchedEffect(layarAktif){if(!layarAktif){
  flushSetup();keluarDiminta=false}}
 // Autosave flush saat pause/stop: perubahan terakhir (termasuk
 // posisi teks persisten) dikirim ke induk sebelum proses
 // berpeluang dimatikan, tidak menunggu debounce 200ms.
 val pemilikSiklus=ctx as? androidx.lifecycle.LifecycleOwner
 val flushTerkini by rememberUpdatedState(::flushSetup)
 DisposableEffect(pemilikSiklus){
  val pengamat=androidx.lifecycle.LifecycleEventObserver{_,e->
   if(e==androidx.lifecycle.Lifecycle.Event.ON_PAUSE||
    e==androidx.lifecycle.Lifecycle.Event.ON_STOP)
    flushTerkini()}
  pemilikSiklus?.lifecycle?.addObserver(pengamat)
  onDispose{pemilikSiklus?.lifecycle
   ?.removeObserver(pengamat)}}
 // Posisi teks persisten di Pengaturan gfTeksX/gfTeksY.
 val teksX=setup.gfTeksX;val teksY=setup.gfTeksY
 val bitmapsTerkini by rememberUpdatedState(bitmaps)
 LaunchedEffect(layarAktif,setup.gfPetunjukSembunyi,
  bitmaps.isNotEmpty()){
  if(layarAktif&&!setup.gfPetunjukSembunyi&&
   bitmaps.isNotEmpty()&&!petunjukSudahTampil){
   petunjukSudahTampil=true;petunjukTerbuka=true}}
 fun bukaGaleriMode(mode:ModeGaleri){
  if(eksporBerjalan||memuatFoto)return
  modeGaleri=mode;sheetTerbuka=false;sheetExpanded=false
  galeriTerbuka=true}
 // Satu pintu keluar ke Laporan (callback onKembali induk):
 // penjaga galeri otomatis dipasang sebelum callback supaya
 // layar kosong tidak membuka galeri lagi selagi masih aktif.
 // buang=true mengosongkan sesi edit; tanpa buang sesi tetap
 // utuh saat kembali ke Grid Foto.
 fun buangEdit(){
  val lama=bitmaps;bitmaps=emptyList();urisFoto=emptyList()
  bebaskanBitmaps(lama);terpilih=-1
  repeat(12){sels[it]=Sel()};simpanSels()
  berkasEkspor=null;generasiEdit++;editKotor=false}
 fun keluarKeLaporan(buang:Boolean){
  if(buang)buangEdit()
  bebasPratinjau()
  keluarDiminta=true;galeriTerbuka=false
  sheetTerbuka=false;sheetExpanded=false
  konfirmasiKeluar=false;langkah="editor"
  if(buang||bitmaps.isEmpty())editKotor=false
  flushSetup();onKembali()}
 fun tutupDialogTerbuka(){
  if(petunjukTerbuka&&petunjukJanganTampil){
   ubahSetup(setup.copy(gfPetunjukSembunyi=true))
   flushSetup()}
  petunjukTerbuka=false;konfirmasiHapusSemua=false
  konfirmasiKeluar=false}
 fun aksiKembali(){
  when(aksiKembaliEditor(sibuk,
   petunjukTerbuka||konfirmasiHapusSemua||konfirmasiKeluar,
   sheetTerbuka,langkah=="pratinjau",bitmaps.isNotEmpty())){
   AksiKembali.ABAIKAN_SIBUK->Unit
   AksiKembali.TUTUP_DIALOG->tutupDialogTerbuka()
   AksiKembali.TUTUP_SHEET->{
    sheetTerbuka=false;sheetExpanded=false}
   AksiKembali.KE_EDITOR_DARI_PRATINJAU->{
    bebasPratinjau();langkah="editor"}
   // Editor kembali ke galeri dulu, pilihan lama ditandai.
   AksiKembali.KE_GALERI_EDITOR->
    bukaGaleriMode(ModeGaleri.EDITOR)
   AksiKembali.KELUAR_GRIDFOTO->keluarKeLaporan(false)}}
 // Chevron editor digabung tombol X (pilihan Mas):
 // berperilaku X, konfirmasi hanya bila edit belum
 // disimpan, dan bila setuju buang edit kembali ke
 // galeri. Tanpa edit kotor langsung ke galeri pilihan
 // lama. Chevron galeri yang keluar Grid Foto.
 fun aksiChevronEditor(){
  when(aksiKeluarX(sibuk,
   petunjukTerbuka||konfirmasiHapusSemua||konfirmasiKeluar,
   bitmaps.isNotEmpty(),editKotor)){
   AksiKeluarX.ABAIKAN_SIBUK->Unit
   AksiKeluarX.TUTUP_DIALOG->tutupDialogTerbuka()
   AksiKeluarX.KONFIRMASI_BUANG->konfirmasiKeluar=true
   AksiKeluarX.KELUAR_LANGSUNG->
    bukaGaleriMode(if(bitmaps.isEmpty())ModeGaleri.AWAL
     else ModeGaleri.EDITOR)}}
 // Back sistem editor selalu ditangani di sini (galeri yang
 // terbuka punya BackHandler sendiri: panel dulu, lalu batal
 // sesuai mode). Sheet/dialog tutup dulu sebelum galeri.
 BackHandler(layarAktif&&!panelTerbuka&&!galeriTerbuka){
  aksiKembali()}
 val setupTerkini by rememberUpdatedState(setup)
 val polaTerkini by rememberUpdatedState(pola)
 val sibukTerkini by rememberUpdatedState(sibuk)
 val terkirimTerkini by rememberUpdatedState(terakhirDikirim)
 val pratinjauTerkini by rememberUpdatedState(pratinjauBitmap)
 DisposableEffect(Unit){onDispose{
  if(setupTerkini!=terkirimTerkini)
   kirimSetupTerkini(setupTerkini)
  pratinjauTerkini?.let{if(!it.isRecycled)it.recycle()}
  bebaskanBitmaps(bitmapsTerkini)}}

 fun sesuaikanPola(jumlah:Int){
  if(jumlah<=0)return
  val kini=polaDariKunci(polaKunci)
  fun jagaKustom(){
   val (k,b)=jagaSlotKustom(jumlah,setup.gfKolomKustom,
    setup.gfBarisKustom)
   if(k!=setup.gfKolomKustom||b!=setup.gfBarisKustom)
    ubahSetup(setup.copy(gfKolomKustom=k,gfBarisKustom=b))}
  // Favorit jumlah ini menang, termasuk Kustom yang pulih dan
  // Acuan 8 Foto untuk 8 foto.
  if(setup.polaKustomFavorit(jumlah)){
   ubahPola(polaDariKunci("custom"));jagaKustom();return}
  val fav=setup.polaFavorit(jumlah)
  if(fav!=null&&polaDariKunci(fav).slot==jumlah){
   ubahPola(polaDariKunci(fav));return}
  if(kini.kunci=="custom"){jagaKustom();return}
  if(kini.slot==jumlah)return
  ubahPola(polaBawaan(jumlah))}
 fun terimaFoto(uris:List<Uri>){
  // Snapshot mode dan target saat galeri selesai: ketukan selama
  // decode tidak boleh memindahkan hasil ke sel lain.
  val mode=modeGaleri;val targetSnapshot=terpilih
  galeriTerbuka=false
  if(mode==ModeGaleri.EDITOR&&uris==urisFoto){
   langkah="editor";return}
  jobMuat?.cancel()
  val generasi=++generasiMuat
  memuatFoto=true;pesanGalat=null;galatEkspor=false;pesanFoto=null
  jobMuat=scope.launch{
   val terkumpul=mutableListOf<Pair<Uri,Bitmap>>()
   var gagal=0
   try{
    withContext(Dispatchers.IO){
     for(uri in uris){
      ensureActive()
      try{val b=decodeSampel(ctx,uri,MAKS_BITMAP_TAMPIL)
       if(b!=null)terkumpul.add(uri to b) else gagal++}
      catch(e:CancellationException){throw e}
      catch(e:Exception){gagal++}}}
    if(generasi!=generasiMuat){
     bebaskanBitmaps(terkumpul.map{it.second});return@launch}
    if(terkumpul.isEmpty()){
     pesanGalat="Foto gagal dimuat. Coba pilih foto lain."
     return@launch}
    // A failed re-selection must not silently delete an existing collage.
    if(mode==ModeGaleri.EDITOR&&gagal>0&&bitmaps.isNotEmpty()){
     bebaskanBitmaps(terkumpul.map{it.second},bitmaps)
     pesanGalat="Sebagian foto tidak bisa dibuka. Kolase sebelumnya dipertahankan; pilih ulang foto yang tersedia."
     return@launch}
    if(mode==ModeGaleri.GANTI_SATU&&
     targetSnapshot in bitmaps.indices){
     val terpilih=targetSnapshot
     // Ganti satu foto terpilih saja. Edit foto lain tidak berubah
     // dan foto pengganti mulai dari transform bawaan.
     val lama=bitmaps[terpilih]
     val daftarBitmap=bitmaps.toMutableList()
     val daftarUri=urisFoto.toMutableList()
     daftarBitmap[terpilih]=terkumpul.first().second
     if(terpilih in daftarUri.indices)
      daftarUri[terpilih]=terkumpul.first().first
     bitmaps=daftarBitmap;urisFoto=daftarUri
     sels[terpilih]=Sel();simpanSels()
     bebaskanBitmaps(listOf(lama)+
      terkumpul.drop(1).map{it.second},bitmaps)
    }else if(mode==ModeGaleri.TAMBAH&&bitmaps.isNotEmpty()){
     // Tambah: edit foto lama dipertahankan apa adanya, foto baru
     // mulai dari transform bawaan.
     val ruang=(10-bitmaps.size).coerceAtLeast(0)
     val diterima=terkumpul.take(ruang)
     bebaskanBitmaps(terkumpul.drop(ruang).map{it.second})
     if(diterima.isEmpty())return@launch
     val awal=bitmaps.size
     bitmaps=bitmaps+diterima.map{it.second}
     urisFoto=urisFoto+diterima.map{it.first}
     for(i in awal until bitmaps.size)sels[i]=Sel()
     if(terpilih !in bitmaps.indices)terpilih=awal
     simpanSels();sesuaikanPola(bitmaps.size)
    }else{
     // EDITOR: Selesai menerapkan pilihan; transform foto yang
     // tetap dipilih dipertahankan menurut Uri, foto baru mulai
     // bawaan. AWAL: editor baru dari kosong.
     val lama=bitmaps
     // Antre per Uri: foto duplikat mempertahankan transform
     // tiap kemunculannya sendiri, bukan satu Sel bersama.
     val antreSelLama=mutableMapOf<Uri,MutableList<Sel>>()
     urisFoto.forEachIndexed{i,uri->
      antreSelLama.getOrPut(uri){mutableListOf()}.add(sels[i])}
     bitmaps=terkumpul.map{it.second}
     urisFoto=terkumpul.map{it.first}
     repeat(12){i->sels[i]=if(mode==ModeGaleri.EDITOR)
      urisFoto.getOrNull(i)?.let{uri->
       antreSelLama[uri]?.takeIf{it.isNotEmpty()}
        ?.removeAt(0)}?:Sel() else Sel()}
     simpanSels()
     terpilih=if(bitmaps.isEmpty())-1
      else terpilih.coerceIn(0,bitmaps.lastIndex)
     sesuaikanPola(bitmaps.size)
     bebaskanBitmaps(lama,bitmaps)}
    invalidasiEkspor();langkah="editor"
    // Pilihan foto awal saja bukan edit belum disimpan.
    if(mode==ModeGaleri.AWAL)editKotor=false
    if(gagal>0)pesanGalat=
     "$gagal foto gagal dimuat dan dilewati."
    else pesanFoto=when(mode){
     ModeGaleri.GANTI_SATU->"Foto diganti"
     ModeGaleri.TAMBAH->"${terkumpul.size} foto ditambahkan"
     else->"${bitmaps.size} foto siap diedit"
    }}
   catch(e:CancellationException){
    bebaskanBitmaps(terkumpul.map{it.second});throw e}
   catch(e:OutOfMemoryError){
    bebaskanBitmaps(terkumpul.map{it.second})
    if(generasi==generasiMuat)pesanGalat=
     "Memori tidak cukup untuk memuat foto. Kurangi jumlah foto."}
   catch(e:Exception){
    bebaskanBitmaps(terkumpul.map{it.second})
    if(generasi==generasiMuat)pesanGalat=
     "Foto gagal dimuat. Coba lagi."}
   finally{if(generasi==generasiMuat)memuatFoto=false}}}
 fun hapusFoto(indeks:Int){
  if(indeks !in bitmaps.indices||eksporBerjalan||memuatFoto)return
  val lama=bitmaps[indeks]
  bitmaps=bitmaps.filterIndexed{j,_ ->j!=indeks}
  urisFoto=urisFoto.filterIndexed{j,_ ->j!=indeks}
  // Edit foto lain ikut bergeser bersama fotonya, tidak direset.
  for(j in indeks until 11)sels[j]=sels[j+1]
  sels[11]=Sel();simpanSels()
  bebaskanBitmaps(listOf(lama),bitmaps)
  invalidasiEkspor()
  terpilih=when{
   bitmaps.isEmpty()->-1
   terpilih>indeks->terpilih-1
   terpilih==indeks->minOf(indeks,bitmaps.lastIndex)
   else->terpilih}
  if(bitmaps.isEmpty()){sheetTerbuka=false;sheetExpanded=false
   editKotor=false}
  else sesuaikanPola(bitmaps.size)}
 fun balikUrutan(){
  if(bitmaps.size<2||eksporBerjalan||memuatFoto)return
  val jumlah=bitmaps.size
  bitmaps=bitmaps.reversed();urisFoto=urisFoto.reversed()
  // Transform mengikuti fotonya ke posisi cermin.
  val lamaSels=(0 until jumlah).map{sels[it]}
  for(i in 0 until jumlah)sels[i]=lamaSels[jumlah-1-i]
  if(terpilih in 0 until jumlah)terpilih=jumlah-1-terpilih
  simpanSels();invalidasiEkspor()}
 fun hapusSemuaFoto(){
  if(bitmaps.isEmpty()||eksporBerjalan||memuatFoto)return
  val lama=bitmaps;bitmaps=emptyList();urisFoto=emptyList()
  bebaskanBitmaps(lama);invalidasiEkspor();terpilih=-1
  repeat(12){sels[it]=Sel()};simpanSels()
  sheetTerbuka=false;sheetExpanded=false;editKotor=false}
 fun bukaGaleri(mode:ModeGaleri)=bukaGaleriMode(mode)
 fun ekspor(){
  if(eksporBerjalan||memuatFoto||urisFoto.isEmpty())return
  // Sheet ditutup saat SIMPAN: pratinjau Hasil Akhir tidak
  // menelan Back pertama untuk sheet yang sudah tidak tampil.
  sheetTerbuka=false;sheetExpanded=false
  // Cache thumbnail galeri tidak ikut menanggung puncak ekspor.
  bersihkanCacheThumb();bebasPratinjau()
  eksporBerjalan=true;membatalkanEkspor=false;galatEkspor=false;progresEkspor=0;pesanSimpan=null;pesanGalat=null
  val generasiEkspor=generasiMuat
  val generasiEditEkspor=generasiEdit
  // Snapshot: ubah setup/foto selama ekspor tidak ikut terbawa.
  val uriSnap=urisFoto;val selsSnap=sels.map{it.copy()}
  val polaSnap=pola;val setupSnap=setup
  val tx=teksX;val ty=teksY
  jobEkspor=scope.launch{
   var belumDiambil:HasilEkspor?=null
   try{val dir=File(ctx.cacheDir,"ekspor").apply{mkdirs()}
    val hasil=withContext(Dispatchers.Default){
     exportDariUri(dir,uriSnap,selsSnap,polaSnap,setupSnap,tx,ty,ctx){jumlah->
      withContext(Dispatchers.Main.immediate){progresEkspor=jumlah}
     }.also{belumDiambil=it}}
    belumDiambil=null
    // Hasil hanya dipakai bila tidak ada edit selama ekspor;
    // kontrol nonaktif selama ekspor, penjaga ini untuk edit
    // dari jalur lain supaya berkas basi tidak tampil.
    if(generasiEkspor==generasiMuat&&
     generasiEditEkspor==generasiEdit){
     berkasEkspor=hasil.berkas
     pratinjauBitmap=hasil.pratinjau
     langkah="pratinjau";editKotor=false}
    else{hasil.berkas.delete()
     hasil.pratinjau?.let{if(!it.isRecycled)it.recycle()}}}
   catch(e:CancellationException){
    if(membatalkanEkspor)pesanFoto="Ekspor dibatalkan. Edit tetap aman."
    throw e}
   catch(e:OutOfMemoryError){
    galatEkspor=true;pesanGalat="Memori tidak cukup untuk ekspor HD. "+
     "Kurangi jumlah foto lalu coba lagi."}
   catch(e:Exception){
    galatEkspor=true;pesanGalat="Ekspor gagal. Periksa foto lalu coba lagi."}
   finally{
    belumDiambil?.let{hasil->hasil.berkas.delete()
     hasil.pratinjau?.let{if(!it.isRecycled)it.recycle()}}
    eksporBerjalan=false;membatalkanEkspor=false;jobEkspor=null}}}
 fun kirimWa(){val f=berkasEkspor
  if(f==null||!f.isFile||f.length()<=0L){
   pesanGalat="Berkas hasil akhir tidak ditemukan. "+
    "Tekan SIMPAN lagi untuk membuat ulang.";return}
  if(System.currentTimeMillis()-kirimTerakhir<4000)return
  val uri=try{FileProvider.getUriForFile(ctx,
   "${ctx.packageName}.fileprovider",f)}
  catch(e:Exception){
   pesanGalat="Berkas hasil akhir tidak bisa dikirim. "+
    "Tekan SIMPAN lagi untuk membuat ulang.";return}
  fun intentWa(paket:String?)=Intent(Intent.ACTION_SEND).apply{
   type="image/jpeg";putExtra(Intent.EXTRA_STREAM,uri)
   clipData=android.content.ClipData.newUri(
    ctx.contentResolver,"Grid Foto",uri)
   addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
   if(paket!=null)setPackage(paket)}
  // Waktu kirim dicatat hanya sesudah intent berhasil dibuka:
  // gagal tidak mengunci tombol selama jeda anti-dobel.
  try{ctx.startActivity(intentWa("com.whatsapp"))
   kirimTerakhir=System.currentTimeMillis();pesanGalat=null}
  catch(e:Exception){
   try{ctx.startActivity(Intent.createChooser(
    intentWa(null),"Kirim Grid Foto"))
    kirimTerakhir=System.currentTimeMillis();pesanGalat=null}
   catch(e2:Exception){
    pesanGalat="Tidak ada aplikasi untuk mengirim foto. "+
     "Coba lagi."}}}

 // Grid Foto kosong langsung galeri. Layar kosong Tambah Foto
 // tidak ditampilkan. Editor lama tetap bila foto sudah ada.
 LaunchedEffect(layarAktif,bitmaps.isEmpty(),keluarDiminta){
  if(layarAktif&&bitmaps.isEmpty()&&!galeriTerbuka&&
   !keluarDiminta&&!eksporBerjalan&&!memuatFoto)
   bukaGaleri(ModeGaleri.AWAL)}
 if(galeriTerbuka){
  GaleriNative(gelap,
   // Batal: galeri awal dan galeri dari editor keluar Grid
   // Foto ke Laporan tanpa loop balik editor; tambah dan
   // ganti kembali editor tanpa mengubah apa pun.
   onBatal={val keluar=batalGaleriKeluar(modeGaleri)
    galeriTerbuka=false
    if(keluar)keluarKeLaporan(false)},
   onSelesai={uris->terimaFoto(uris)},
   maksPilih=when(modeGaleri){
    ModeGaleri.TAMBAH->(10-bitmaps.size).coerceIn(1,10)
    ModeGaleri.GANTI_SATU->1
    else->10},
   gantiSatu=modeGaleri==ModeGaleri.GANTI_SATU,
   // Pilihan lama ditandai pada galeri dari editor.
   pilihanAwal=if(modeGaleri==ModeGaleri.EDITOR)urisFoto
    else emptyList(),
   labelKembali=if(batalGaleriKeluar(modeGaleri))
    "Keluar Grid Foto ke Laporan" else "Kembali ke editor")
  return
 }
 val warnaTeks=SkyGlass.teks(gelap)
 // Kanvas dan toolbar satu keluarga token dengan layar laporan.
 Box(Modifier.fillMaxSize().background(SkyGlass.editorWorkspace(gelap))){
 Column(Modifier.fillMaxSize()){
  // Kepala Aurora Glass melayang: kartu kaca membulat di atas
  // latar bersama, permukaan dock SkyGlass yang sama.
  Column(Modifier.padding(
   top=WindowInsets.statusBars.asPaddingValues()
    .calculateTopPadding(),
   start=8.dp,end=8.dp)){
   // Font besar: SIMPAN pindah baris kedua supaya judul editor
   // tidak terpotong tombol yang ikut membesar.
   val kepalaDuaBaris=kepalaEditorDuaBaris(
    densitasAwal.fontScale,langkah=="editor")
   val tombolSimpan:@Composable (Modifier)->Unit={modifierSimpan->
    val sumberSimpan=remember{MutableInteractionSource()}
    Box(modifierSimpan.heightIn(min=48.dp)
     .clip(RoundedCornerShape(12.dp))
     .alpha(if(eksporBerjalan||memuatFoto||bitmaps.isEmpty())0.55f else 1f)
     .background(if(gelap)SolidColor(SkyGlass.Lime) else SkyGlass.brushTombolUtama(gelap))
     .tekanSkala(sumberSimpan)
     .clickable(sumberSimpan,indication=null,
      enabled=!eksporBerjalan&&!memuatFoto&&bitmaps.isNotEmpty()){ekspor()}
     .padding(horizontal=12.dp)
     .semantics{contentDescription="Selesai, simpan, ekspor HD 4096"
      if(sibuk||bitmaps.isEmpty())disabled()},
     contentAlignment=Alignment.Center){
     Text("Simpan",
      color=if(gelap)Color(0xFF18300B) else Color.White,
      fontSize=13.sp,lineHeight=20.sp,maxLines=1,
      overflow=TextOverflow.Ellipsis,
      fontWeight=FontWeight.Bold)}}
   Column(Modifier.fillMaxWidth().heightIn(min=56.dp)
    .padding(horizontal=0.dp,vertical=4.dp),
    verticalArrangement=Arrangement.spacedBy(12.dp)){
   Row(Modifier.fillMaxWidth(),
    verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(4.dp)){
    val sumberKembali=remember{MutableInteractionSource()}
    Box(Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)
     .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
     .tekanSkala(sumberKembali)
     .clickable(sumberKembali,indication=null,
      enabled=!sibuk){
       if(langkah=="editor"&&!sheetTerbuka)
        aksiChevronEditor() else aksiKembali()}
     .semantics{contentDescription=when{
       langkah=="pratinjau"->"Kembali mengedit"
       sheetTerbuka->"Tutup sheet"
       else->"Kembali ke Pilih Foto"}
      if(sibuk)disabled()},
     contentAlignment=Alignment.Center){
     IkonChevron(if(gelap)Color(0xFFF4F8FF) else Color(0xFF334155),24.dp,kiri=true,tebal=2.2f)}
    Column(Modifier.weight(1f)){
     Text(if(langkah=="pratinjau")"Hasil Akhir" else "Grid Foto",
      color=SkyGlass.teks(gelap),
      fontSize=19.sp,lineHeight=25.sp,
      fontWeight=FontWeight.Bold,maxLines=1,
      overflow=TextOverflow.Ellipsis,
      modifier=Modifier.semantics{heading()})
     if(langkah=="editor"&&bitmaps.isNotEmpty())Text(pesanFoto?:"${bitmaps.size} foto  ·  4096 × 4096",color=SkyGlass.redup(gelap),fontSize=11.sp,lineHeight=16.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
    }
    if(langkah=="editor"){
     if(!kepalaDuaBaris)tombolSimpan(Modifier)}
    if(langkah=="pratinjau"){
     val sumberKeluar=remember{MutableInteractionSource()}
     Box(Modifier.heightIn(min=48.dp)
      .shadow(6.dp,RoundedCornerShape(999.dp))
      .clip(RoundedCornerShape(999.dp))
      .background(if(gelap)SolidColor(SkyGlass.KacaGelapPekat) else SkyGlass.permukaanSel(gelap)).border(1.dp,SkyGlass.tepiKartu(gelap),RoundedCornerShape(999.dp))
      .tekanSkala(sumberKeluar)
      .clickable(sumberKeluar,indication=null,
       enabled=!sibuk){keluarKeLaporan(false)}
      .padding(horizontal=12.dp)
      .semantics{contentDescription="Keluar Grid Foto"
       if(sibuk)disabled()},
      contentAlignment=Alignment.Center){
      Text("Keluar",color=SkyGlass.redup(gelap),fontSize=13.sp,
       lineHeight=20.sp,maxLines=1,
       fontWeight=FontWeight.ExtraBold)}}
    }
   if(kepalaDuaBaris)tombolSimpan(
    Modifier.align(Alignment.End).widthIn(min=150.dp))}}
  if(pesanGalat!=null)Row(Modifier.fillMaxWidth()
   .background(SkyGlass.galatBg(gelap))
   .padding(horizontal=14.dp,vertical=4.dp),
   verticalAlignment=Alignment.CenterVertically){
   Text(pesanGalat!!,color=SkyGlass.galatTeks(gelap),fontSize=13.sp,lineHeight=18.sp,
    fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f)
     .semantics{liveRegion=LiveRegionMode.Polite})
   if(galatEkspor&&!sibuk&&langkah=="editor")
    TextButton(onClick={ekspor()},modifier=Modifier.heightIn(min=48.dp).testTag("ulang-ekspor")){
     Text("Coba lagi",fontWeight=FontWeight.Bold)}
   else TextButton(onClick={pesanGalat=null;galatEkspor=false},
    modifier=Modifier.heightIn(min=48.dp)){
    Text("Tutup",fontWeight=FontWeight.ExtraBold)}}
  if(memuatFoto)Row(Modifier.fillMaxWidth()
   .padding(horizontal=24.dp,vertical=18.dp),
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.Center){
   CircularProgressIndicator(Modifier.size(18.dp),
    color=SkyGlass.redup(gelap),strokeWidth=2.5.dp)
   Spacer(Modifier.width(10.dp))
   Text("Memuat foto…",color=warnaTeks,fontSize=13.sp,
    fontWeight=FontWeight.Bold)}
  if(eksporBerjalan)Column(Modifier.fillMaxWidth()
   .padding(horizontal=16.dp,vertical=8.dp)){
   val semua=urisFoto.size.coerceAtLeast(1)
   val progres=progresEkspor.coerceIn(0,semua).toFloat()/semua
   // One quiet status row; actual completed photo count, never fake progress.
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f).padding(end=8.dp)){
     Text(if(membatalkanEkspor)"Membatalkan ekspor…"
      else if(progresEkspor>=semua)"Menyelesaikan JPEG HD…"
      else "Menyiapkan ekspor HD…",
      color=warnaTeks,fontSize=13.sp,lineHeight=18.sp,
      fontWeight=FontWeight.Bold,
      modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite})
     Text("${progresEkspor.coerceIn(0,semua)} dari $semua foto",
      color=SkyGlass.redup(gelap),fontSize=11.sp,lineHeight=16.sp)
    }
    TextButton(onClick={membatalkanEkspor=true;jobEkspor?.cancel()},
     enabled=!membatalkanEkspor,modifier=Modifier.heightIn(min=48.dp).testTag("batal-ekspor")){
     Text("Batal",fontWeight=FontWeight.Bold)}
   }
   Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
    .background(SkyGlass.permukaanDalam(gelap))
    .semantics{contentDescription="Progres ekspor HD"
     progressBarRangeInfo=ProgressBarRangeInfo(progres,0f..1f)}){
    if(progres>0f)Box(Modifier.fillMaxHeight().fillMaxWidth(progres)
     .clip(RoundedCornerShape(50)).background(SkyGlass.aksen(gelap)))
   }
  }
  when(langkah){
  "pratinjau"->{
   val f=berkasEkspor
   // Jalur utama bitmap dari ekspor tampil seketika. Decode
   // berkas hanya cadangan bila bitmap ekspor tidak ada, dan
   // selama menunggu/gagal kotak tidak tampil kosong diam.
   var pratinjauCadangan by remember{
    mutableStateOf<Bitmap?>(null)}
   var pratinjauGagal by remember{mutableStateOf(false)}
   LaunchedEffect(f,pratinjauBitmap){
    if(pratinjauBitmap!=null||f==null)return@LaunchedEffect
    pratinjauGagal=false
    val hasil=try{withContext(Dispatchers.IO){
     android.graphics.BitmapFactory.decodeFile(f.absolutePath,
      android.graphics.BitmapFactory.Options().apply{
       inSampleSize=4})}}
     catch(e:OutOfMemoryError){null}
     catch(e:Exception){null}
    val lama=pratinjauCadangan
    pratinjauCadangan=hasil;pratinjauGagal=hasil==null
    if(lama!=null&&lama!==hasil&&!lama.isRecycled)
     lama.recycle()}
   DisposableEffect(Unit){onDispose{
    pratinjauCadangan?.let{if(!it.isRecycled)it.recycle()}}}
   val pratinjauTampil=pratinjauBitmap
    ?.takeIf{!it.isRecycled}
    ?:pratinjauCadangan?.takeIf{!it.isRecycled}
   var skalaZoom by remember{mutableFloatStateOf(1f)}
   var geserZoom by remember{mutableStateOf(Offset.Zero)}
   var ukuranPreview by remember{mutableStateOf(
    androidx.compose.ui.unit.IntSize.Zero)}
   val skalaZoomTerkini by rememberUpdatedState(skalaZoom)
   // Ketuk dua kali pratinjau beranimasi pegas kritis yang sama
   // dengan alih Pas Penuh, berjangkar titik ketuk, bukan
   // melompat seketika 1 ke 2,2. Cubit membatalkan animasi dan
   // lanjut dari nilai tampil persis.
   var jobZoomPreview by remember{mutableStateOf<Job?>(null)}
   val durasiZoomPreview=durasiGerak(300)
   fun alihZoomPreview(titik:Offset?){
    val targetSkala=if(skalaZoom>1f)1f else 2.2f
    val maksX=(targetSkala-1f)*ukuranPreview.width/2f
    val maksY=(targetSkala-1f)*ukuranPreview.height/2f
    val targetGeser=if(targetSkala<=1f)Offset.Zero
     else if(titik!=null)Offset(
      ((ukuranPreview.width/2f-titik.x)*(targetSkala-1f))
       .coerceIn(-maksX,maksX),
      ((ukuranPreview.height/2f-titik.y)*(targetSkala-1f))
       .coerceIn(-maksY,maksY))
     else Offset(geserZoom.x.coerceIn(-maksX,maksX),
      geserZoom.y.coerceIn(-maksY,maksY))
    jobZoomPreview?.cancel()
    if(durasiZoomPreview<=0){
     skalaZoom=targetSkala;geserZoom=targetGeser;return}
    val awalSkala=skalaZoom;val awalGeser=geserZoom
    jobZoomPreview=scope.launch{
     androidx.compose.animation.core.animate(0f,1f,0f,
      pegasKritis(300)){fraksi,_->
      // Skala berinterpolasi logaritmik: rasa zoom merata.
      skalaZoom=exp(ln(awalSkala.coerceAtLeast(0.01f))+
       (ln(targetSkala)-ln(awalSkala.coerceAtLeast(0.01f)))*
        fraksi)
      geserZoom=Offset(
       awalGeser.x+(targetGeser.x-awalGeser.x)*fraksi,
       awalGeser.y+(targetGeser.y-awalGeser.y)*fraksi)}
     skalaZoom=targetSkala;geserZoom=targetGeser}}
   BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()
    .navigationBarsPadding().padding(horizontal=12.dp,vertical=4.dp),
    contentAlignment=Alignment.Center){
   val papanPreview=minOf(maxWidth,
    (maxHeight-236.dp).coerceAtLeast(96.dp).coerceAtMost(maxHeight))
   Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
    .graphicsLayer{
     val f=if(kurangiMotion)1f else progresLangkah.value
     alpha=MotionBallerWorks.alphaMasuk(f)
     translationY=MotionBallerWorks.geserMasuk(f).dp.toPx()
    },horizontalAlignment=Alignment.CenterHorizontally,
    verticalArrangement=Arrangement.Center){
    Box(Modifier.size(papanPreview)
     .onSizeChanged{ukuranPreview=it}
     .shadow(38.dp,RoundedCornerShape(12.dp))
     .clip(RoundedCornerShape(12.dp))
     .border(0.dp,Color.Transparent,
      RoundedCornerShape(12.dp))
     .background(if(gelap)SkyGlass.NavyGridFotoBrush else SkyGlass.permukaanLembar(gelap))
     .pointerInput(Unit){
      detectTapGestures(onDoubleTap={titik->
       alihZoomPreview(titik)})}
     .pointerInput(Unit){
      detectTransformGestures{_,pan,zoom,_->
       if(skalaZoomTerkini>1f||zoom>1f){
        jobZoomPreview?.cancel()
        if(zoom.isFinite()&&zoom>0f)
         skalaZoom=(skalaZoom*zoom).coerceIn(1f,4f)
        if(pan.x.isFinite()&&pan.y.isFinite()){
         val maksX=(skalaZoom-1f)*ukuranPreview.width/2f
         val maksY=(skalaZoom-1f)*ukuranPreview.height/2f
         geserZoom=Offset(
          (geserZoom.x+pan.x).coerceIn(-maksX,maksX),
          (geserZoom.y+pan.y).coerceIn(-maksY,maksY))}
        if(skalaZoom<=1f)geserZoom=Offset.Zero}}}
     .semantics{contentDescription=
      "Preview grid foto final. Ketuk dua kali untuk zoom"
      customActions=listOf(CustomAccessibilityAction(
       if(skalaZoom>1f)"Perkecil preview" else "Perbesar preview"){
       alihZoomPreview(null);true})},
     contentAlignment=Alignment.Center){
     if(pratinjauTampil!=null)Image(
      pratinjauTampil.asImageBitmap(),
      "Preview grid foto final",
      Modifier.fillMaxSize().graphicsLayer{
       scaleX=skalaZoom;scaleY=skalaZoom
       translationX=geserZoom.x;translationY=geserZoom.y},
      contentScale=ContentScale.Crop)
     else if(pratinjauGagal)Text(
      "Pratinjau tidak bisa dimuat. Berkas tetap tersimpan.",
      color=warnaTeks,fontSize=13.sp,lineHeight=19.5.sp,
      fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(24.dp)
       .semantics{liveRegion=LiveRegionMode.Polite})
     else CircularProgressIndicator(
      color=SkyGlass.redup(gelap),
      modifier=Modifier.size(36.dp)
       .semantics{contentDescription="Memuat pratinjau"},
      strokeWidth=3.dp)}
    Spacer(Modifier.height(12.dp))
    Text("${bitmaps.size} foto · JPEG HD 4096 × 4096",
     color=SkyGlass.redup(gelap),fontSize=13.sp,
     fontWeight=FontWeight.SemiBold,
     textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    pesanSimpan?.let{Text(it,color=SkyGlass.aksen(gelap),fontSize=13.sp,
     modifier=Modifier.padding(top=4.dp).semantics{liveRegion=LiveRegionMode.Polite})}
    Spacer(Modifier.height(12.dp))
    // Susunan Hasil Akhir v5.12: Kirim WA hijau selebar
    // penuh 48dp radius 14 teks putih, Kembali Mengedit
    // selebar penuh di bawahnya (audit CI 152 P0 teks
    // gelap di atas navy kontras 1,3).
    Column(Modifier.fillMaxWidth(),
     verticalArrangement=Arrangement.spacedBy(10.dp)){
     val sumberWa=remember{MutableInteractionSource()}
     Box(Modifier.fillMaxWidth().heightIn(min=48.dp)
      .shadow(8.dp,RoundedCornerShape(14.dp))
      .clip(RoundedCornerShape(14.dp))
      .background(SkyGlass.HijauWA)
      .tekanSkala(sumberWa,0.985f)
      .clickable(sumberWa,indication=null,enabled=!menyimpanPerangkat){kirimWa()}
      .semantics{contentDescription="Kirim WA"},
      contentAlignment=Alignment.Center){
      Text("Kirim WA",color=Color.White,
       fontSize=13.sp,lineHeight=18.sp,maxLines=1,
       overflow=TextOverflow.Ellipsis,
       fontWeight=FontWeight.ExtraBold,
       modifier=Modifier.padding(horizontal=8.dp))}
     OutlinedButton(onClick={simpanKePerangkat()},
      enabled=!menyimpanPerangkat&&f!=null,
      modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
      shape=RoundedCornerShape(14.dp),
      colors=ButtonDefaults.outlinedButtonColors(contentColor=SkyGlass.aksen(gelap))){
      Text(if(menyimpanPerangkat)"Menyimpan…" else "Simpan ke Perangkat",
       fontSize=14.sp,fontWeight=FontWeight.ExtraBold,
       textAlign=androidx.compose.ui.text.style.TextAlign.Center)
     }
     val sumberEdit=remember{MutableInteractionSource()}
     Box(Modifier.fillMaxWidth().heightIn(min=48.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(SkyGlass.permukaanSel(gelap))
      .border(1.dp,SkyGlass.tepiKartu(gelap),
       RoundedCornerShape(14.dp))
      .tekanSkala(sumberEdit,0.985f)
      .clickable(sumberEdit,indication=null,enabled=!menyimpanPerangkat){
       bebasPratinjau();langkah="editor"}
      .semantics{contentDescription="Edit lagi"},
      contentAlignment=Alignment.Center){
      Text("Kembali Mengedit",color=warnaTeks,fontSize=14.sp,
       lineHeight=20.sp,maxLines=1,
       overflow=TextOverflow.Ellipsis,
       fontWeight=FontWeight.ExtraBold,
       modifier=Modifier.padding(horizontal=8.dp))}}}}}
  else->{
   // Panggung editor: papan persegi menjadi satu titik fokus di
   // atas latar tema aplikasi. Sheet overlay berhenti di atas dock
   // dan di bawah papan utuh.
   // Panggung proporsional. Papan persegi dan bar aksi di bawahnya
   // utuh di atas sheet dan mengikuti progres sheet yang sama lewat
   // graphicsLayer saja sehingga gerak sheet tidak merekomposisi
   // papan dan tidak menganimasikan ukuran layout.
   BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()
    .padding(horizontal=12.dp,vertical=10.dp),
    // Papan persegi dibatasi lebar: sisa vertikal layar
    // tinggi dibagi sama atas-bawah (tengah panggung,
    // render CI 151 kosong bawah jauh lebih besar) dan
    // fitPapanDiAtasSheet memang mengasumsikan papan
    // mulai dari tengah saat sheet terbuka.
    contentAlignment=Alignment.Center){
    val aksiDp=0.dp
    val papan=minOf(maxWidth,
     (maxHeight-aksiDp).coerceAtLeast(0.dp))
    val densitasPanggung=LocalDensity.current
    // Kenaikan IME terbatas dibaca fase gambar lewat
    // kenaikanSheetPx satu sumber dengan wadah sheet.
    // WindowInsets.ime sendiri dihoist di tingkat layar
    // karena getter-nya @Composable (galat CI 48688951661).
    val panggungPx=with(densitasPanggung){maxHeight.toPx()}
    val papanAwalPx=with(densitasPanggung){papan.toPx()}
    val aksiPx=with(densitasPanggung){aksiDp.toPx()}
    val bayanganPapanPx=with(densitasPanggung){24.dp.toPx()}
    val bayanganGerakPx=with(densitasPanggung){5.dp.toPx()}
    Column(horizontalAlignment=Alignment.CenterHorizontally){
     if(bitmaps.isEmpty()){
      Column(Modifier.size(papan)
       .graphicsLayer{
        val imePx=kenaikanSheetPx()
        val fit=fitPapanDiAtasSheet(panggungPx,papanAwalPx,aksiPx,
         (tinggiSheetPx+with(densitasPanggung){8.dp.toPx()}-
          geserSheetPx+imePx).coerceAtLeast(0f))
        scaleX=fit.skala;scaleY=fit.skala
        transformOrigin=
         androidx.compose.ui.graphics.TransformOrigin(0.5f,0f)
        translationY=fit.geserPapanY
        shadowElevation=if(sheetBergerak||sheetMenyeret)
         bayanganGerakPx else bayanganPapanPx
        shape=RoundedCornerShape(12.dp)}
       .clip(RoundedCornerShape(12.dp))
       .background(if(gelap)SkyGlass.NavyGridFotoBrush else SkyGlass.permukaanLembar(gelap))
       .border(1.dp,SkyGlass.tepiKartu(gelap),
        RoundedCornerShape(12.dp))
       .padding(32.dp),
       horizontalAlignment=Alignment.CenterHorizontally,
       verticalArrangement=Arrangement.Center){
       if(!memuatFoto)IkonGrid(SkyGlass.aksen(gelap),40.dp)
       Spacer(Modifier.height(26.dp))
       val sumberTambah=remember{MutableInteractionSource()}
       if(!memuatFoto)Box(Modifier.fillMaxWidth().heightIn(min=52.dp)
        .shadow(8.dp,RoundedCornerShape(SkyGlass.RadiusKartu))
        .clip(RoundedCornerShape(SkyGlass.RadiusKartu))
        .background(SkyGlass.brushTombolUtama(gelap))
        .tekanSkala(sumberTambah,0.985f)
        .clickable(sumberTambah,indication=null,
         enabled=!sibuk){bukaGaleri(ModeGaleri.AWAL)}
        .semantics{contentDescription="Tambah Foto"},
        contentAlignment=Alignment.Center){
        Text("Tambah Foto",color=Color.White,
         fontSize=15.sp,lineHeight=21.sp,
         fontWeight=FontWeight.ExtraBold)}}}
     else BoxWithConstraints(Modifier.size(papan)
      .graphicsLayer{
       // Keyboard ikut dihitung: wadah sheet naik sebesar IME
       // sehingga papan menyusut dan tidak tertutup sheet.
       val imePx=kenaikanSheetPx()
       val fit=fitPapanDiAtasSheet(panggungPx,papanAwalPx,aksiPx,
        (tinggiSheetPx+with(densitasPanggung){8.dp.toPx()}-
         geserSheetPx+imePx).coerceAtLeast(0f))
       scaleX=fit.skala;scaleY=fit.skala
       transformOrigin=
        androidx.compose.ui.graphics.TransformOrigin(0.5f,0f)
       translationY=fit.geserPapanY
       shadowElevation=if(sheetBergerak||sheetMenyeret)
        bayanganGerakPx else bayanganPapanPx
       shape=RoundedCornerShape(12.dp)}
      .clip(RoundedCornerShape(12.dp))
      .border(0.5.dp,SkyGlass.workspaceDivider(gelap),
       RoundedCornerShape(12.dp))
      .background(warnaHex(setup.gfBg))
      .pointerInput(papan,durasiGuidePapan){
       val papanPxGestur=papan.toPx()
       awaitEachGesture{
        // Geometri terbaru dibaca saat gestur mulai: pola, gap,
        // pad, kustom, dan bitmap tidak basi walau pointerInput
        // tidak dimulai ulang.
        var daftar=emptyList<SelPola>()
        val posisi=mutableMapOf<
         androidx.compose.ui.input.pointer.PointerId,Offset>()
        var aktif=false;var target=-1
        // Gestur dua jari yang mulai di celah papan diabaikan
        // sampai semua jari lepas, tidak berpindah ke foto
        // terpilih dan tidak aktif terlambat saat centroid
        // masuk sel di tengah gestur yang sama.
        var diabaikan=false
        var kini:Sel?=null;var awal:Sel?=null
        var centroidLama=Offset.Zero;var jarakLama=0f
        var sudutLama=0f;var akumulasi=Offset.Zero
        var zoomTotal=1f;var putarTotal=0f;var gerak=0f
        var sudahBalik=false;var rotasiMentah=0f
        var waktuMulai=0L
        var idJariDua=emptySet<
         androidx.compose.ui.input.pointer.PointerId>()
        // Satu jari lepas lalu nempel lagi: baseline centroid/
        // jarak/sudut wajib diulang, kalau tidak zoom dan
        // rotasi melompat dari baseline lama.
        var perluBaselineUlang=false
        var skalaPengguna=1f
        var satuLama:Offset?=null
        fun tampilGuidePapan(label:String){
         // Jalur panas: jangan tulis state dan jangan batal/
         // luncurkan coroutine tiap event bila label sama dan
         // guide sudah tampil penuh.
         if(labelGuidePapan==label&&
          alphaGuidePapan.value>=1f)return
         labelGuidePapan=label
         if(alphaGuidePapan.value<1f){
          jobGuidePapan?.cancel()
          jobGuidePapan=scope.launch{
           alphaGuidePapan.snapTo(1f)}}}
        while(true){
         val peristiwa=awaitPointerEvent(PointerEventPass.Initial)
         val tertekan=peristiwa.changes.filter{it.pressed}
         if(tertekan.isEmpty()){
          if(aktif&&target>=0&&kini!=null&&awal!=null){
           val lepas=peristiwa.changes.firstOrNull()
           val kiniMs=lepas?.uptimeMillis?:waktuMulai
           // Delta event lepas terakhir tidak hilang.
           val deltaLepas=peristiwa.changes.fold(Offset.Zero){
            acc,ubah->acc+ubah.positionChange()}/
            peristiwa.changes.size.coerceAtLeast(1).toFloat()
           gerak+=deltaLepas.getDistance()
           if(ketukDuaJariLayakReset(kiniMs-waktuMulai,gerak,
             zoomTotal,putarTotal,10.dp.toPx())){
            val (reset,ketukBaru)=hasilKetukDuaJariReset(
             ketukDuaPapanTerakhir,target,kiniMs)
            ketukDuaPapanTerakhir=ketukBaru
            if(reset){
             sels[target]=Sel(penuh=false);simpanSels()
             invalidasiEkspor();tampilGuidePapan("Reset")}
            gesturPapanState.value=null
           }else{
            val selSimpan=daftar.getOrNull(target)
            val bmpSimpan=bitmapsTerkini.getOrNull(target)
            var kiniJalan=kini!!
            if(deltaLepas.getDistance()>0f&&!sudahBalik&&
             selSimpan!=null&&bmpSimpan!=null){
             val geserLepas=Offset(
              kiniJalan.off.x*papanPxGestur+deltaLepas.x,
              kiniJalan.off.y*papanPxGestur+deltaLepas.y)
             val skalaLepas=skalaTampilGestur(skalaPengguna,
              kiniJalan.penuh,bmpSimpan.width,bmpSimpan.height,
              selSimpan.w,selSimpan.h,kiniJalan.rotasi)
             val jepitLepas=jepitGeserV512(geserLepas,
              kiniJalan.penuh,bmpSimpan.width,bmpSimpan.height,
              selSimpan.w*papanPxGestur,
              selSimpan.h*papanPxGestur,skalaLepas,
              kiniJalan.rotasi)
             kiniJalan=kiniJalan.copy(scale=skalaPengguna,
              off=Offset(jepitLepas.x/papanPxGestur,
               jepitLepas.y/papanPxGestur))}
            // Akhir gestur: rotasi di-snap persis kardinal bila
            // mentahnya dekat, sesudah snap halus selama gerak.
            // Tampilan beranimasi ke snap, bukan melompat.
            val kiniAkhir=kiniJalan.copy(
             rotasi=snapRotasi(rotasiMentah))
            val akhirSnap=if(selSimpan!=null&&bmpSimpan!=null)
             normalisasiPenuh(kiniAkhir,bmpSimpan.width,
              bmpSimpan.height,selSimpan.w,selSimpan.h)
             else kiniAkhir.aman()
            sels[target]=akhirSnap
            simpanSels();invalidasiEkspor()
            val deltaSnap=((akhirSnap.rotasi-kiniJalan.rotasi)
             %360f+540f)%360f-180f
            if(durasiSnapPapan>0&&abs(deltaSnap)>0.05f&&
             selSimpan!=null&&bmpSimpan!=null){
             val tampilAwal=kiniJalan.copy()
             val targetSnap=target
             jobSnapPapan?.cancel()
             jobSnapPapan=scope.launch{
              androidx.compose.animation.core.animate(0f,1f,0f,
               pegasKritis(200)){fraksi,_->
               gesturPapanState.value=targetSnap to
                normalisasiPenuh(akhirSnap.copy(
                 scale=tampilAwal.scale+
                  (akhirSnap.scale-tampilAwal.scale)*fraksi,
                 off=Offset(
                  tampilAwal.off.x+
                   (akhirSnap.off.x-tampilAwal.off.x)*fraksi,
                  tampilAwal.off.y+
                   (akhirSnap.off.y-tampilAwal.off.y)*fraksi),
                 rotasi=((tampilAwal.rotasi+deltaSnap*fraksi)
                  %360f+360f)%360f),
                 bmpSimpan.width,bmpSimpan.height,
                 selSimpan.w,selSimpan.h)}
              gesturPapanState.value=null;jobSnapPapan=null}}
            else gesturPapanState.value=null}
           jobGuidePapan?.cancel();jobGuidePapan=scope.launch{
            delay(450);alphaGuidePapan.animateTo(0f,tween(durasiGuidePapan))}}
          break}
         tertekan.forEach{posisi[it.id]=it.position}
         posisi.keys.retainAll(tertekan.map{it.id}.toSet())
         if(tertekan.size<2){
          if(aktif){
           perluBaselineUlang=true
           // Lepas satu jari sesudah cubit: jari sisa lanjut
           // menggeser foto, bukan mati sampai semua lepas.
           val satu=tertekan.firstOrNull()
           val kiniSatu=kini;val selSatu=daftar.getOrNull(target)
           val bmpSatu=bitmapsTerkini.getOrNull(target)
           if(satu!=null&&kiniSatu!=null&&selSatu!=null&&
            bmpSatu!=null&&!sudahBalik){
            val lamaSatu=satuLama
            if(lamaSatu!=null){
             val panSatu=satu.position-lamaSatu
             gerak+=panSatu.getDistance()
             akumulasi+=panSatu
             val geserSatu=Offset(
              kiniSatu.off.x*papanPxGestur+panSatu.x,
              kiniSatu.off.y*papanPxGestur+panSatu.y)
             val skalaSatu=skalaTampilGestur(skalaPengguna,
              kiniSatu.penuh,bmpSatu.width,bmpSatu.height,
              selSatu.w,selSatu.h,kiniSatu.rotasi)
             val jepitSatu=if(kiniSatu.penuh)
              jepitGeserPenuh(geserSatu,bmpSatu.width,
               bmpSatu.height,selSatu.w*papanPxGestur,
               selSatu.h*papanPxGestur,skalaSatu,kiniSatu.rotasi)
              else jepitGeserV512(geserSatu,false,
               bmpSatu.width,bmpSatu.height,
               selSatu.w*papanPxGestur,
               selSatu.h*papanPxGestur,skalaSatu,
               kiniSatu.rotasi)
             kini=kiniSatu.copy(scale=skalaPengguna,off=Offset(
              jepitSatu.x/papanPxGestur,
              jepitSatu.y/papanPxGestur))
             gesturPapanState.value=target to
              normalisasiPenuh(kini!!,bmpSatu.width,
               bmpSatu.height,selSatu.w,selSatu.h)}
            // Baseline sebelum delta event transisi supaya
            // gerak jari sisa pada event ini tidak hilang.
            satuLama=if(lamaSatu==null)
             satu.position-satu.positionChange()
             else satu.position
            peristiwa.changes.forEach{it.consume()}}}
          continue}
         if(tertekan.size>2){
          // Jari ketiga tidak menggeser centroid/jarak/sudut:
          // gestur dibekukan dan baseline diulang saat kembali
          // dua jari supaya tidak ada lompatan.
          if(aktif)perluBaselineUlang=true
          peristiwa.changes.forEach{it.consume()}
          continue}
         if(aktif&&tertekan.map{it.id}.toSet()!=idJariDua)
          perluBaselineUlang=true
         satuLama=null
         val centroid=Offset(
          tertekan.map{it.position.x}.average().toFloat(),
          tertekan.map{it.position.y}.average().toFloat())
         val a=tertekan[0].position;val b=tertekan[1].position
         val jarak=(a-b).getDistance().coerceAtLeast(1f)
         val sudut=Math.toDegrees(kotlin.math.atan2(
          (b.y-a.y).toDouble(),(b.x-a.x).toDouble())).toFloat()
         if(sibukTerkini)continue
         if(diabaikan){
          // Konsumsi supaya dua jari di celah tidak menggeser
          // dua sel foto sekaligus di bawah papan.
          peristiwa.changes.forEach{it.consume()}
          continue}
         if(!aktif){
          val setupKini=setupTerkini
          daftar=selPola(polaTerkini,setupKini.gfKolomKustom,
           setupKini.gfBarisKustom,setupKini.gfGap,
           setupKini.gfPad)
          waktuMulai=tertekan.maxOf{it.uptimeMillis}
          // Tanpa fallback foto terpilih: centroid di celah
          // gap/pad mengabaikan seluruh gestur ini.
          val targetBaru=targetGesturPapan(daftar,Offset(
           centroid.x/papanPxGestur.coerceAtLeast(1f),
           centroid.y/papanPxGestur.coerceAtLeast(1f)),
           bitmapsTerkini.size)
          if(targetBaru==null){diabaikan=true;continue}
          jobSnapPapan?.cancel();jobSnapPapan=null
          aktif=true;target=targetBaru
          idJariDua=tertekan.map{it.id}.toSet()
          terpilih=target
          // Pan satu jari yang berjalan menjadi awal gestur
          // papan, bukan transform tersimpan lama.
          awal=panBerjalanState.value
           ?.takeIf{it.first==target}?.second?.copy()
           ?:sels[target].copy();kini=awal!!.copy()
          rotasiMentah=kini!!.rotasi;skalaPengguna=awal!!.scale
          satuLama=null
          centroidLama=centroid;jarakLama=jarak;sudutLama=sudut
          gesturPapanState.value=target to kini!!
          peristiwa.changes.forEach{it.consume()}
          continue}
         if(perluBaselineUlang){
          perluBaselineUlang=false
          idJariDua=tertekan.map{it.id}.toSet()
          centroidLama=centroid;jarakLama=jarak;sudutLama=sudut
          peristiwa.changes.forEach{it.consume()}
          continue}
         val pan=centroid-centroidLama
         // Jari sangat berdekatan: vektor mungil membuat sudut
         // dan zoom liar dari jitter, abaikan putar/zoom-nya.
         val jariDekat=jarak<24.dp.toPx()
         val zoom=if(jariDekat)1f else (jarak/jarakLama).takeIf{
          it.isFinite()&&it>0f}?:1f
         var putar=if(jariDekat)0f else sudut-sudutLama
         if(putar>180f)putar-=360f
         if(putar<-180f)putar+=360f
         centroidLama=centroid;jarakLama=jarak;sudutLama=sudut
         akumulasi+=pan;gerak+=pan.getDistance()
         zoomTotal*=zoom;putarTotal+=putar
         val selTarget=daftar[target]
         val lebarSelPx=selTarget.w*papanPxGestur
         val tinggiSelPx=selTarget.h*papanPxGestur
         val bmp=bitmapsTerkini.getOrNull(target)?:continue
         var kerja=kini!!
         if(!sudahBalik){
          val skalaLama=kerja.scale.coerceAtLeast(0.01f)
          // Penuh tidak menyusut di bawah cover rotasi;
          // transform lama di bawah minimum naik ke minimum.
          skalaPengguna=skalaPenggunaBerikut(
           skalaPengguna,zoom,awal!!.scale)
          val skalaBaru=skalaTampilGestur(skalaPengguna,
           kerja.penuh,bmp.width,bmp.height,selTarget.w,
           selTarget.h,kerja.rotasi)
          val rasio=skalaBaru/skalaLama
          val pusatSel=Offset(
           (selTarget.x+selTarget.w/2f)*papanPxGestur,
           (selTarget.y+selTarget.h/2f)*papanPxGestur)
          val geserLama=Offset(kerja.off.x*papanPxGestur,
           kerja.off.y*papanPxGestur)
          var geserBaru=centroid+pan-pusatSel-
           (centroid-pusatSel-geserLama)*rasio
          geserBaru=if(kerja.penuh)
           jepitGeserPenuh(geserBaru,bmp.width,bmp.height,
            lebarSelPx,tinggiSelPx,skalaBaru,kerja.rotasi)
           else jepitGeserV512(geserBaru,false,bmp.width,
            bmp.height,lebarSelPx,tinggiSelPx,skalaBaru,
            kerja.rotasi)
          kerja=kerja.copy(scale=skalaPengguna,off=Offset(
           geserBaru.x/papanPxGestur,
           geserBaru.y/papanPxGestur))}
         if(!sudahBalik&&abs(putar)>0.01f){
          val sebelum=kerja.rotasi
          val mentahSebelum=rotasiMentah
          rotasiMentah=rotasiMentahBerikut(rotasiMentah,putar)
          val rotasiBaru=snapRotasiHalus(rotasiMentah)
          val pusatRot=Offset(
           (selTarget.x+selTarget.w/2f)*papanPxGestur,
           (selTarget.y+selTarget.h/2f)*papanPxGestur)
          val geserRot=geserJangkarRotasi(centroid,pusatRot,
           Offset(kerja.off.x*papanPxGestur,
            kerja.off.y*papanPxGestur),rotasiBaru-sebelum)
          kerja=kerja.copy(rotasi=rotasiBaru,off=Offset(
           geserRot.x/papanPxGestur,geserRot.y/papanPxGestur))
          if(masukSnapKardinal(snapRotasi(mentahSebelum),
            snapRotasi(rotasiMentah)))
           getarHalus(ctx,setupTerkini.getar)
          tampilGuidePapan("${kerja.rotasi.roundToInt()}°")
         }else if(abs(zoomTotal-1f)>0.03f)
          tampilGuidePapan("${(kerja.scale*100).roundToInt()}%")
         when(klasifikasiBalikDuaJari(akumulasi,zoomTotal,
           putarTotal,sudahBalik,34.dp.toPx())){
          BalikDuaJari.HORIZONTAL->{sudahBalik=true
           kerja=awal!!.copy(balikH=!awal!!.balikH)
           rotasiMentah=kerja.rotasi
           tampilGuidePapan("Balik H")}
          BalikDuaJari.VERTIKAL->{sudahBalik=true
           kerja=awal!!.copy(balikV=!awal!!.balikV)
           rotasiMentah=kerja.rotasi
           tampilGuidePapan("Balik V")}
          null->Unit}
         // Rotasi/balik baru tidak membuka ruang kosong Penuh.
         kerja=normalisasiPenuh(kerja,bmp.width,bmp.height,
          selTarget.w,selTarget.h)
         kini=kerja;gesturPapanState.value=target to kerja
         peristiwa.changes.forEach{it.consume()}
        }
       }
      }){
      val papanPx=with(LocalDensity.current){papan.toPx()}
      val radiusDp=radiusEfektif(setup).toFloat()/
       2400f*papan.value
      // Cache bentuk radius dinamis berkunci radiusDp.
      val bentukSel=remember(radiusDp){
       RoundedCornerShape(radiusDp.dp)}
      val daftarSel=selPola(pola,setup.gfKolomKustom,
       setup.gfBarisKustom,setup.gfGap,setup.gfPad)
      daftarSel.forEachIndexed{i,sel->
       if(i<bitmaps.size){
        key(urisFoto.getOrNull(i)?.toString()?:"foto$i",i){
         SelFotoEditor(
          bitmap=bitmaps[i],indeks=i,jumlah=bitmaps.size,
          sel=sel,kunciPola=pola.kunci,
          papan=papan,papanPx=papanPx,radiusDp=radiusDp,
          gelap=gelap,warnaLatar=warnaHex(setup.gfBg),
          tersimpan=sels[i],
          terpilih=terpilih==i,
          getarAktif=setup.getar,
          transformPapanState=gesturPapanState,
          panBerjalanState=panBerjalanState,
          sibuk=sibuk,
          onPilih={if(terpilih!=i)terpilih=i},
          adalahSumber=tukarSumber==i,
          adalahTarget=tukarTarget==i,
          onSimpan={baru->
           sels[i]=normalisasiPenuh(baru,bitmaps[i].width,
            bitmaps[i].height,sel.w,sel.h)
           simpanSels();invalidasiEkspor()},
          onTukarGeser={titik,geser->
           // Tulis state sorotan hanya saat nilainya berubah supaya
           // gerak jari tidak merekomposisi papan tiap event.
           if(tukarSumber!=i)tukarSumber=i
           tukarGeser.value=geser
           val targetBaru=daftarSel.indexOfFirst{calon->
            titik.x>=calon.x&&titik.x<calon.x+calon.w&&
             titik.y>=calon.y&&titik.y<calon.y+calon.h}
            .takeIf{it>=0&&it<bitmaps.size&&it!=i}
           if(tukarTarget!=targetBaru)tukarTarget=targetBaru},
          onTukarLepas={titik->
           val target=daftarSel.indexOfFirst{calon->
            titik.x>=calon.x&&titik.x<calon.x+calon.w&&
             titik.y>=calon.y&&titik.y<calon.y+calon.h}
            .takeIf{it>=0&&it<bitmaps.size&&it!=i}
           if(target!=null){
            // Transaksi tukar: bitmap dan Uri dan transform berpindah
            // bersama lalu disimpan satu kali.
            val daftarBitmap=bitmaps.toMutableList()
            val daftarUri=urisFoto.toMutableList()
            val sementaraBitmap=daftarBitmap[i]
            daftarBitmap[i]=daftarBitmap[target]
            daftarBitmap[target]=sementaraBitmap
            if(i in daftarUri.indices&&target in daftarUri.indices){
             val sementaraUri=daftarUri[i]
             daftarUri[i]=daftarUri[target]
             daftarUri[target]=sementaraUri}
            val sementaraSel=sels[i]
            sels[i]=sels[target];sels[target]=sementaraSel
            bitmaps=daftarBitmap;urisFoto=daftarUri
            if(terpilih==i)terpilih=target
            else if(terpilih==target)terpilih=i
            simpanSels();invalidasiEkspor()
            getarHalus(ctx,setup.getar)}
           tukarSumber=null;tukarTarget=null
           tukarGeser.value=Offset.Zero},
          onTukarBatal={
           tukarSumber=null;tukarTarget=null
           tukarGeser.value=Offset.Zero})}}
       else Box(Modifier.offset(papan*sel.x,papan*sel.y)
         .size(papan*sel.w,papan*sel.h)
         .gerakPola(sel,papanPx,pola.kunci)
         .clip(bentukSel)
         .background(if(gelap)SkyGlass.PermukaanDalamGelap
          else warnaOpakBlend(Color.White.copy(alpha=0.72f),
           warnaHex(setup.gfBg)))
         .semantics{contentDescription="Slot kosong"},
         contentAlignment=Alignment.Center){
         Text("Kosong",color=if(gelap)SkyGlass.aksen(gelap)
          else if(luminansiWarna(warnaOpakBlend(
           Color.White.copy(alpha=0.72f),
           warnaHex(setup.gfBg)))>0.35f)
           SkyGlass.TeksTerang else Color.White,
          fontSize=13.sp,lineHeight=19.5.sp,
          fontWeight=FontWeight.SemiBold)}}
      // Ghost tukar hidup di overlay koordinat papan dan bukan di sel
      // sumber. Sel sumber tetap diam sebagai placeholder warna setup
      // sehingga koordinat jari tidak berbalik melawan translasi ghost.
      // Ghost memakai ukuran sel persis tanpa penyusutan mendadak.
      val sumberTukar=tukarSumber
      if(sumberTukar!=null&&sumberTukar in bitmaps.indices&&
       sumberTukar in daftarSel.indices){
       val selSumber=daftarSel[sumberTukar]
       val transformSumber=normalisasiPenuh(sels[sumberTukar],
        bitmaps[sumberTukar].width,bitmaps[sumberTukar].height,
        selSumber.w,selSumber.h)
       Box(Modifier.offset(papan*selSumber.x,papan*selSumber.y)
        .size(papan*selSumber.w,papan*selSumber.h)
        .zIndex(4f)
        .graphicsLayer{
         translationX=tukarGeser.value.x
         translationY=tukarGeser.value.y
         alpha=0.94f;shadowElevation=3.dp.toPx()
         shape=bentukSel;clip=true}
        .clip(bentukSel).clipToBounds()
        .background(warnaHex(setup.gfBg))
        .border(3.dp,SkyGlass.aksen(gelap),
         bentukSel)){
        GambarSelV512(bitmaps[sumberTukar],selSumber,
         papanPx,radiusDp){transformSumber}}}
      // Label target juga overlay papan supaya satu baris utuh dan
      // tidak terpotong clip sel kecil atau tertutup ghost.
      var ukuranLabelTukar by remember{
       mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)}
      val targetTukar=tukarTarget
      if(targetTukar!=null&&targetTukar in daftarSel.indices){
       val selTarget=daftarSel[targetTukar]
       val fontLabel=((papan.value*selTarget.w-20f)/9.6f)
        .coerceIn(7f,13f)
       Box(Modifier.align(Alignment.TopStart).zIndex(5f)
        .onSizeChanged{ukuranLabelTukar=it}
        .offset{
         val tengahX=(selTarget.x+selTarget.w/2f)*papanPx
         val tengahY=(selTarget.y+selTarget.h/2f)*papanPx
         IntOffset(
          (tengahX-ukuranLabelTukar.width/2f).roundToInt()
           .coerceIn(0,(papanPx-ukuranLabelTukar.width)
            .roundToInt().coerceAtLeast(0)),
          (tengahY-ukuranLabelTukar.height/2f).roundToInt()
           .coerceIn(0,(papanPx-ukuranLabelTukar.height)
            .roundToInt().coerceAtLeast(0)))}
        .clip(RoundedCornerShape(999.dp))
        .background(Color.Black.copy(alpha=0.62f))
        .clearAndSetSemantics{}
        .padding(horizontal=10.dp,vertical=6.dp)){
        Text("Lepas untuk tukar",color=Color.White,
         fontSize=fontLabel.sp,lineHeight=(fontLabel*1.35f).sp,
         fontWeight=FontWeight.ExtraBold,
         maxLines=1,softWrap=false)}}
      val indeksGuidePapan by remember{
       derivedStateOf{gesturPapanState.value?.first}}
      GuidePapan(labelGuidePapanState,alphaGuidePapan,
       indeksGuidePapan,daftarSel,papan,gelap)
      if(setup.gfTeks.isNotBlank()){
       TeksEditor(gelap=gelap,setup=setup,papan=papan,papanPx=papanPx,
        posisiX=teksX,posisiY=teksY,sibuk=sibuk,
        onSimpan={x,y->
         ubahSetup(setup.copy(gfTeksX=x,gfTeksY=y))
         flushSetup()},
        tampilKontrol=sheetTerbuka&&tab=="teks",
        onKetuk={tab="teks";sheetTerbuka=true
         sheetExpanded=false})}
      // Saat ekspor/memuat papan tidak menerima gestur; kontrol
      // sheet dan dock juga nonaktif visual dan semantik.
      if(sibuk)Box(Modifier.fillMaxSize().zIndex(8f)
       .telanGestur().clearAndSetSemantics{
        contentDescription=if(eksporBerjalan)
         "Ekspor berjalan" else "Memuat foto"
        liveRegion=LiveRegionMode.Polite})}
    }}
   // Bottombar v5.12: dua tab Tata Letak dan Teks.
   Column(Modifier.padding(bottom=navBawahDp+6.dp,top=4.dp,start=14.dp,end=14.dp)) {
    Row(Modifier.fillMaxWidth()
     .height((tinggiDockDp-navBawahDp-10.dp).coerceAtLeast(48.dp))
     .workspaceGlass(gelap,16.dp,false)
     .padding(horizontal=6.dp,vertical=1.dp),
     horizontalArrangement=Arrangement.spacedBy(6.dp),
     verticalAlignment=Alignment.CenterVertically){
     listOf(Triple("tata","Tata Letak","Tata Letak"),Triple("teks","Teks","Teks"))
      .forEach{(k,l,deskripsi)->
       val aktifTab=sheetTerbuka&&tab==k
       val sumberTab=remember(k){MutableInteractionSource()}
       val warnaTab=if(aktifTab)SkyGlass.aksen(gelap) else SkyGlass.redup(gelap)
       Row(Modifier.weight(1f).fillMaxHeight()
        .clip(RoundedCornerShape(12.dp))
        .background(if(aktifTab)SkyGlass.pilihanWorkspace(gelap) else Color.Transparent)
        .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
        .tekanSkala(sumberTab,0.96f)
        .selectable(aktifTab,sumberTab,indication=null,role=Role.Tab,enabled=!sibuk){
         manajerFokus.clearFocus()
         if(aktifTab){sheetTerbuka=false;sheetExpanded=false}
         else if(k=="tata"){tab="tata";sheetTerbuka=true;sheetExpanded=false}
         else{tab="teks";sheetTerbuka=true;sheetExpanded=false}}
        .semantics{contentDescription=deskripsi;if(sibuk)disabled()},
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally)){
        if(k=="tata")IkonGF(JenisIkonGF.POLA_TAJAM,warnaTab,22.dp)
        else IkonGF(JenisIkonGF.DOCK_TEKS,warnaTab,22.dp)
        Text(l,color=warnaTab,fontSize=12.sp,lineHeight=16.sp,maxLines=1,
         overflow=TextOverflow.Ellipsis,
         fontWeight=if(aktifTab)FontWeight.SemiBold else FontWeight.Medium)
}}
    }}
  }
 }
 }
 // Sheet berhenti di atas dock dan di bawah papan utuh supaya
 // Galeri dan ketiga tab dan papan selalu terlihat. Tanpa scrim
 // papan tetap terang dan bisa dicubit saat sheet terbuka.
 if(sheetTerpasang&&langkah=="editor"){
  // Posisi scroll terpisah per subtab Tata dan Teks.
  val scrollSubTata=remember{
   listOf("foto","pola","jarak","sudut")
    .associateWith{ScrollState(0)}}
  val scrollSubTeks=remember{
   listOf("warna","tepi","bayangan","posisi")
    .associateWith{ScrollState(0)}}
  val tabSheetTerkini by rememberUpdatedState(tab)
  val subTataTerkini by rememberUpdatedState(subTata)
  val subTeksTerkini by rememberUpdatedState(subTeks)
  val animasiSheetTerkini by rememberUpdatedState<
   (Float,Float,()->Unit)->Unit>(
   {t,v,selesai->animasiSheetKe(t,v,selesai)})
  // Badan sheet bisa diseret: seret naik memperluas sheet dulu
  // sebelum isi scroll, seret turun saat isi di atas menutup
  // sheet. Seg subtab tetap di luar area scroll.
  val koneksiSeretSheet=remember(tinggiSheetPx,ciutSheetPx){
   object:NestedScrollConnection{
    override fun onPreScroll(available:Offset,
     source:NestedScrollSource):Offset{
     if(source!=NestedScrollSource.UserInput||
      !sheetTerbukaState.value)return Offset.Zero
     val geser=geserSheetState.value
     val scrollAktif=if(tabSheetTerkini=="tata")
      scrollSubTata[subTataTerkini]
       ?:scrollSubTata.getValue("foto")
      else scrollSubTeks[subTeksTerkini]
       ?:scrollSubTeks.getValue("warna")
     return when{
      available.y<0f&&geser>0f->{
       val dipakai=maxOf(available.y,-geser)
       geserSheetState.value=geser+dipakai
       sheetMenyeretState.value=true
       Offset(0f,dipakai)}
      available.y>0f&&scrollAktif.value==0&&
       geser<tinggiSheetPx->{
       val dipakai=minOf(available.y,tinggiSheetPx-geser)
       geserSheetState.value=geser+dipakai
       sheetMenyeretState.value=true
       Offset(0f,dipakai)}
      else->Offset.Zero}}
    override fun onPostScroll(consumed:Offset,
     available:Offset,source:NestedScrollSource):Offset{
     if(source!=NestedScrollSource.UserInput||
      !sheetTerbukaState.value)return Offset.Zero
     val geser=geserSheetState.value
     if(available.y>0f&&geser<tinggiSheetPx){
      val dipakai=minOf(available.y,tinggiSheetPx-geser)
      geserSheetState.value=geser+dipakai
      sheetMenyeretState.value=true
      return Offset(0f,dipakai)}
     return Offset.Zero}
    override suspend fun onPreFling(
     available:Velocity):Velocity{
     val geser=geserSheetState.value
     val diSnap=geser<=0.5f||
      abs(geser-ciutSheetPx)<=0.5f||
      geser>=tinggiSheetPx-0.5f
     if(!sheetTerbukaState.value||diSnap){
      sheetMenyeretState.value=false;return Velocity.Zero}
     sheetMenyeretState.value=false
     val target=targetSheetSetelahSeret(geser,ciutSheetPx,
      tinggiSheetPx,available.y,
      ciutSheetPx+with(densitasAwal){70.dp.toPx()},
      with(densitasAwal){520.dp.toPx()})
     when(target){
      0f->{sheetExpandedState.value=true
       animasiSheetTerkini(0f,available.y){}}
      tinggiSheetPx->{sheetTerbukaState.value=false
       sheetExpandedState.value=false
       animasiSheetTerkini(tinggiSheetPx,available.y){
        sheetTerpasangState.value=false}}
      else->{sheetExpandedState.value=false
       animasiSheetTerkini(ciutSheetPx,available.y){}}}
     return available}}}
  // Wadah ter-clip tepat di atas dock (ruang 18dp di atas untuk
  // bayangan): sheet ciut bergeser turun di dalam wadah dan
  // tidak pernah menutup atau menelan sentuhan dock.
  Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
   .padding(bottom=tinggiDockDp)
   // Keyboard menaikkan wadah sheet hanya sebesar kebutuhan
   // bidang teks (kenaikanSheetPx), bukan IME penuh, supaya
   // papan tidak hilang dan sheet tidak menutup header.
   .graphicsLayer{translationY=-kenaikanSheetPx()}
   .height(tinggiLayarDp*pecahanSheet-tinggiDockDp+18.dp)
   .clipToBounds()){
  // Sheet Aurora Glass melayang membulat penuh dengan margin
  // kecil; tinggi dan progres geser tidak berubah.
  Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
   .height(tinggiLayarDp*pecahanSheet-tinggiDockDp)
   .graphicsLayer{translationY=geserSheetPx
    shadowElevation=with(densitasAwal){
     if(sheetBergerak||sheetMenyeret)5.dp.toPx()
     else 8.dp.toPx()}
    shape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp)}
   .permukaanRata(RoundedCornerShape(topStart=24.dp,topEnd=24.dp),if(gelap)SkyGlass.NavyGridFotoBrush else Brush.verticalGradient(listOf(Color(0xFFF4F8FE),Color(0xFFEDE7FB))),
    null)
   .telanGestur()
   .then(if(sheetTerbuka)Modifier else Modifier
    .clearAndSetSemantics{}
    .pointerInput(Unit){
     // Sheet yang sedang keluar tidak menerima sentuhan apa pun
     // dan sentuhan tidak jatuh ke isi atau papan di bawahnya.
     awaitPointerEventScope{
      while(true){
       val peristiwa=awaitPointerEvent(PointerEventPass.Initial)
       peristiwa.changes.forEach{it.consume()}}}})
   .padding(start=14.dp,end=14.dp)){
   // Kepala sheet padat minimal 52dp. Area seret meliputi gagang
   // dan kepala dan sheet mengikuti jari.
   Column(Modifier.fillMaxWidth().heightIn(min=52.dp)
    .pointerInput(sheetTerbuka,sheetExpanded,
     tinggiSheetPx,ciutSheetPx){
     val pelacak=VelocityTracker()
     detectVerticalDragGestures(
      onDragStart={titik->
       sheetMenyeret=true;jobSheet?.cancel()
       pelacak.resetTracking()},
      onDragEnd={
       val kecepatan=pelacak.calculateVelocity().y
       sheetMenyeret=false
       val target=targetSheetSetelahSeret(geserSheetPx,
        ciutSheetPx,tutupSheetPx,kecepatan,
        ciutSheetPx+with(densitasAwal){70.dp.toPx()},
        with(densitasAwal){520.dp.toPx()})
       when(target){
        0f->{sheetExpanded=true
         animasiSheetKe(0f,kecepatan)}
        tutupSheetPx->{sheetTerbuka=false;sheetExpanded=false
         animasiSheetKe(tutupSheetPx,kecepatan){
          sheetTerpasang=false}}
        else->{sheetExpanded=false
         animasiSheetKe(ciutSheetPx,kecepatan)}}},
      onDragCancel={
       sheetMenyeret=false
       animasiSheetKe(
        if(!sheetTerbuka)tutupSheetPx
        else if(sheetExpanded)0f else ciutSheetPx){
        if(!sheetTerbuka)sheetTerpasang=false}},
      onVerticalDrag={perubahan,jumlah->
       perubahan.consume()
       pelacak.addPosition(perubahan.uptimeMillis,
        perubahan.position)
       geserSheetPx=(geserSheetPx+jumlah)
        .coerceIn(0f,tutupSheetPx)})}
    .semantics{contentDescription=
     "Gagang sheet, seret untuk perluas atau tutup"}){
    Box(Modifier.align(Alignment.CenterHorizontally)
     .padding(top=8.dp)
     .width(48.dp).height(5.dp)
     .clip(RoundedCornerShape(999.dp))
     .background(SkyGlass.aksen(gelap).copy(alpha=0.55f)))
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),
     verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Text(if(tab=="tata")"Tata Letak" else "Teks",
      color=warnaTeks,fontSize=14.sp,lineHeight=23.sp,
      fontWeight=FontWeight.ExtraBold,maxLines=1,
      overflow=TextOverflow.Ellipsis,
      modifier=Modifier.weight(1f).semantics{heading()})
     if(bitmaps.isNotEmpty())Text("${bitmaps.size} foto",
      color=SkyGlass.aksen(gelap),fontSize=12.sp,
      lineHeight=18.sp,fontWeight=FontWeight.ExtraBold,
      style=TextStyle(fontFeatureSettings="tnum",
       fontFamily=FontPlusJakartaSans))
     val sumberSelesai=remember{MutableInteractionSource()}
     // Selesai satu rupa di Tata dan Teks: pil aksen penuh
     // yang sama, bukan pil di satu tab dan teks polos di tab lain.
     Box(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(999.dp))
      .background(SkyGlass.aksen(gelap))
      .tekanSkala(sumberSelesai)
      .clickable(sumberSelesai,indication=null){manajerFokus.clearFocus();sheetTerbuka=false;sheetExpanded=false}
      .padding(horizontal=14.dp)
      .semantics{contentDescription="Selesai, tutup sheet"},
      contentAlignment=Alignment.Center){
      Text("Selesai",color=SkyGlass.diAksen(gelap),
       fontSize=12.5.sp,lineHeight=20.sp,maxLines=1,
       fontWeight=FontWeight.ExtraBold)}}}
   // Isi tab berganti dengan satu spec pegas kritis 260ms untuk
   // masuk dan keluar sekaligus tanpa animasi ukuran layout.
   // Spec dibuat di konteks Composable karena membaca
   // reduced-motion. Lambda transitionSpec bukan Composable.
   val specSheetFade=pegasKritisSpec<Float>(320)
   val specSheetGeser=pegasKritisSpec<IntOffset>(320)
   val geser16Px=with(densitasAwal){16.dp.roundToPx()};val geser8Px=geser16Px/2;val specSheetMasuk=specSheetFade;val specSheetKeluar=specSheetFade;val specSheetGeserMasuk=specSheetGeser;val specSheetGeserKeluar=specSheetGeser
   AnimatedContent(tab,Modifier.weight(1f),
    transitionSpec={
     val arah=if(targetState=="teks")1 else -1
     ContentTransform(
      targetContentEnter=fadeIn(specSheetMasuk)+
       slideInHorizontally(specSheetGeserMasuk){arah*geser8Px},
      initialContentExit=fadeOut(specSheetKeluar)+
       slideOutHorizontally(specSheetGeserKeluar){-arah*geser8Px},
      sizeTransform=null)},label="sheetTab"){tabKini->
    Column(Modifier.fillMaxSize()
     .padding(bottom=if(sheetExpanded)28.dp
      else tinggiLayarDp*0.05f+12.dp),
     verticalArrangement=Arrangement.spacedBy(12.dp)){
     if(tabKini=="tata")SheetTata(gelap,bitmaps.size,pola,setup,
      subTata,{subTata=it},terpilih,
      if(terpilih in bitmaps.indices)sels[terpilih] else null,
      sibuk=sibuk,scrollStates=scrollSubTata,
      koneksiSeret=koneksiSeretSheet,
      onPola={p->
       // Ketuk pola yang sama bukan edit: jangan tandai kotor.
       if(p.kunci!=pola.kunci){
       ubahPola(p);invalidasiEkspor()
       var baru=setup
       if(p.kunci=="custom"){
        val (k,b)=jagaSlotKustom(bitmaps.size,
         baru.gfKolomKustom,baru.gfBarisKustom)
        baru=baru.copy(gfKolomKustom=k,gfBarisKustom=b)}
       ubahSetup(baru
        .denganPolaFavorit(bitmaps.size,p.kunci)
        .denganPolaKustomFavorit(bitmaps.size,
         p.kunci=="custom"))}},
      onSetup={ubahSetup(it)},onFlush={flushSetup()},
      onGanti={bukaGaleri(ModeGaleri.GANTI_SATU)},
      onTambah={bukaGaleri(ModeGaleri.TAMBAH)},
      onHapus={hapusFoto(terpilih)},
      onBalikUrutan={balikUrutan()},
      onHapusSemua={konfirmasiHapusSemua=true},
      onTransform={baru->
       if(terpilih in bitmaps.indices){
        val selTujuan=selPola(pola,setup.gfKolomKustom,
         setup.gfBarisKustom,setup.gfGap,setup.gfPad)
         .getOrNull(terpilih)
        sels[terpilih]=if(selTujuan!=null)
         normalisasiPenuh(baru,bitmaps[terpilih].width,
          bitmaps[terpilih].height,selTujuan.w,selTujuan.h)
         else baru.aman()
        simpanSels();invalidasiEkspor()}})
     else SheetTeks(gelap,setup,teksX,teksY,
      subTeks,{subTeks=it},sibuk=sibuk,
      scrollStates=scrollSubTeks,
      koneksiSeret=koneksiSeretSheet,
      onSetup={ubahSetup(it)},onFlush={flushSetup()},
      onPosisi={x,y->
       ubahSetup(setup.copy(gfTeksX=x,gfTeksY=y))
       flushSetup()},
      onBebas={
       labelGuidePapan="Seret teks di papan"
       jobGuidePapan?.cancel()
       jobGuidePapan=scope.launch{
        alphaGuidePapan.snapTo(1f);delay(1400)
        alphaGuidePapan.animateTo(0f,tween(durasiGuidePapan))}})
    }
   }
  }
 }
 }
}

 if(petunjukTerbuka){
  AlertDialog(onDismissRequest={
    if(petunjukJanganTampil){
     ubahSetup(setup.copy(gfPetunjukSembunyi=true))
     flushSetup()}
    petunjukTerbuka=false},
   containerColor=if(gelap)SkyGlass.PermukaanGelap
    else SkyGlass.PermukaanTerang,
   titleContentColor=warnaTeks,textContentColor=warnaTeks,
   shape=RoundedCornerShape(SkyGlass.radius(gelap)),
   title={Text("Petunjuk Gestur",fontWeight=FontWeight.ExtraBold)},
   text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
    listOf("Ketuk 2×" to "Pas / Penuh",
     "Geser 1 jari" to "Pindah foto",
     "Cubit 2 jari" to "Perbesar / perkecil",
     "Putar 2 jari" to "Rotasi + guide",
     "Usap 2 jari kiri-kanan" to "Balik horizontal",
     "Usap 2 jari atas-bawah" to "Balik vertikal",
     "Ketuk 2 jari 2×" to "Reset transformasi",
     "Tekan lama" to "Tukar posisi").forEach{(a,b)->
     Row(Modifier.fillMaxWidth()){
      Text(a,modifier=Modifier.weight(1f),
       fontWeight=FontWeight.ExtraBold,fontSize=13.sp)
      Text(b,fontSize=13.sp)}}
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
     .clickable{petunjukJanganTampil=!petunjukJanganTampil}
     .semantics{contentDescription="Jangan tampilkan lagi"
      selected=petunjukJanganTampil},
     verticalAlignment=Alignment.CenterVertically){
     Checkbox(petunjukJanganTampil,{petunjukJanganTampil=it})
     Text("Jangan tampilkan lagi",fontSize=13.sp)}}},
   confirmButton={TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={
    if(petunjukJanganTampil){
     ubahSetup(setup.copy(gfPetunjukSembunyi=true))
     flushSetup()}
    petunjukTerbuka=false}){Text("Mengerti")}})}
 if(konfirmasiHapusSemua){
  AlertDialog(onDismissRequest={konfirmasiHapusSemua=false},
   containerColor=if(gelap)SkyGlass.PermukaanGelap
    else SkyGlass.PermukaanTerang,
   titleContentColor=warnaTeks,textContentColor=warnaTeks,
   shape=RoundedCornerShape(SkyGlass.radius(gelap)),
   title={Text("Hapus semua foto?",
    fontWeight=FontWeight.ExtraBold)},
   text={Text("Semua foto di papan akan dihapus.")},
   dismissButton={TextButton(modifier=Modifier.heightIn(min=48.dp),
    onClick={konfirmasiHapusSemua=false}){Text("Batal")}},
   confirmButton={TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={
    konfirmasiHapusSemua=false;hapusSemuaFoto()}){
    Text("Hapus",color=SkyGlass.bahaya(gelap))}})}
 if(konfirmasiKeluar){
  AlertDialog(onDismissRequest={konfirmasiKeluar=false},
   containerColor=if(gelap)SkyGlass.PermukaanGelap
    else SkyGlass.PermukaanTerang,
   titleContentColor=warnaTeks,textContentColor=warnaTeks,
   shape=RoundedCornerShape(SkyGlass.radius(gelap)),
   title={Text("Buang edit?",
    fontWeight=FontWeight.ExtraBold)},
   text={Text("Edit Grid Foto belum disimpan. "+
    "Buang edit ini dan kembali ke Pilih Foto?")},
   dismissButton={TextButton(modifier=Modifier.heightIn(min=48.dp),
    onClick={konfirmasiKeluar=false}){
    Text("Tetap Edit",fontWeight=FontWeight.ExtraBold)}},
   confirmButton={TextButton(modifier=Modifier.heightIn(min=48.dp),onClick={
    konfirmasiKeluar=false;buangEdit()
    bukaGaleriMode(ModeGaleri.AWAL)}){
    Text("Buang",color=SkyGlass.bahaya(gelap),
     fontWeight=FontWeight.ExtraBold)}})}
}


/**
 * Gerak ganti pola tanpa melompat. Layout langsung memakai sel
 * tujuan dan graphicsLayer menginterpolasi pusat dan ukuran dari
 * sel lama ke sel tujuan dengan pegas teredam kritis 280ms.
 * Perubahan jarak dan margin tidak dianimasikan supaya slider
 * tetap mengikuti jari satu banding satu.
 */
@Composable private fun Modifier.gerakPola(sel:SelPola,
 papanPx:Float,kunciPola:String):Modifier{
 var dari by remember{mutableStateOf(sel)}
 var ke by remember{mutableStateOf(sel)}
 var kunciTerakhir by remember{mutableStateOf(kunciPola)}
 val progres=remember{Animatable(1f)}
 val selTerkini by rememberUpdatedState(sel)
 val kurangi=LocalGerakKurangi.current
 LaunchedEffect(sel){
  if(progres.value>=1f){dari=sel;ke=sel}}
 LaunchedEffect(kunciPola,kurangi){
  if(kunciPola==kunciTerakhir)return@LaunchedEffect
  kunciTerakhir=kunciPola
  val tujuan=selTerkini
  if(kurangi||tujuan==ke){
   dari=tujuan;ke=tujuan;progres.snapTo(1f)
   return@LaunchedEffect}
  val f=progres.value.coerceIn(0f,1f)
  dari=SelPola(
   dari.x+(ke.x-dari.x)*f,dari.y+(ke.y-dari.y)*f,
   dari.w+(ke.w-dari.w)*f,dari.h+(ke.h-dari.h)*f)
  ke=tujuan
  progres.snapTo(0f)
  progres.animateTo(1f,pegasKritis(280))
  dari=selTerkini;ke=selTerkini}
 return this.graphicsLayer{
  val f=progres.value
  if(f<1f){
   val lebarKini=dari.w+(ke.w-dari.w)*f
   val tinggiKini=dari.h+(ke.h-dari.h)*f
   scaleX=lebarKini/ke.w.coerceAtLeast(0.001f)
   scaleY=tinggiKini/ke.h.coerceAtLeast(0.001f)
   translationX=((dari.x+dari.w/2f)-(ke.x+ke.w/2f))*
    papanPx*(1f-f)
   translationY=((dari.y+dari.h/2f)-(ke.y+ke.h/2f))*
    papanPx*(1f-f)}}}

/** Overlay guide papan terisolasi: label derajat berubah tiap
 * event putar hanya merekomposisi overlay kecil ini, bukan
 * seluruh layar. Alpha dibaca di fase gambar. */
@Composable private fun BoxScope.GuidePapan(
 labelState:State<String>,
 alphaState:androidx.compose.animation.core.Animatable<Float,
  androidx.compose.animation.core.AnimationVector1D>,
 indeks:Int?,daftarSel:List<SelPola>,papan:Dp,gelap:Boolean){
 val label=labelState.value
 if(label.isEmpty()||label=="Pas"||label=="Penuh")return
 if(label.endsWith("°")&&indeks!=null&&
  indeks in daftarSel.indices){
  val selGuide=daftarSel[indeks]
  Canvas(Modifier.offset(papan*selGuide.x,papan*selGuide.y)
   .size(papan*selGuide.w,papan*selGuide.h)
   .graphicsLayer{alpha=alphaState.value}){
   val pusat=Offset(size.width/2f,size.height/2f)
   val radius=minOf(size.width,size.height)*0.34f
   val aksen=SkyGlass.aksen(gelap)
   drawCircle(aksen,radius,pusat,style=Stroke(2.dp.toPx()))
   for(derajat in 0 until 360 step 15){
    val rad=Math.toRadians(derajat.toDouble()).toFloat()
    val panjang=if(derajat%90==0)14.dp.toPx() else 8.dp.toPx()
    drawLine(aksen,
     Offset(pusat.x+cos(rad)*(radius-panjang),
      pusat.y+sin(rad)*(radius-panjang)),
     Offset(pusat.x+cos(rad)*radius,
      pusat.y+sin(rad)*radius),2.dp.toPx(),
     StrokeCap.Round)}}}
 Box(Modifier.align(Alignment.TopCenter)
  .padding(top=10.dp)
  .graphicsLayer{alpha=alphaState.value}
  .clip(RoundedCornerShape(999.dp))
  .background(Color.Black.copy(alpha=0.62f))
  .padding(horizontal=12.dp,vertical=4.dp)
  .clearAndSetSemantics{}){
  Text(label,color=Color.White,fontSize=13.sp,
   fontWeight=FontWeight.ExtraBold,maxLines=1)}}

/** Overlay guide sel terisolasi dengan alasan yang sama.
 * Label Pas dan Penuh tidak digambar di sini: chip tunggal
 * di sudut bawah sel terpilih sudah menunjukkan mode itu dan
 * teksnya berganti di tempat saat mode dialihkan. Pil guide
 * Pas Penuh di atas sel membuat dua chip tampil bersama
 * selama guide belum memudar. Pola yang sama dengan
 * GuidePapan yang sudah menyaring kedua label itu. */
@Composable private fun BoxScope.GuideSel(
 labelState:State<String>,
 alphaState:androidx.compose.animation.core.Animatable<Float,
  androidx.compose.animation.core.AnimationVector1D>,
 transformLayer:State<Sel>,gelap:Boolean){
 val label=labelState.value
 if(label.isEmpty()||label=="Pas"||label=="Penuh")return
 if(label.endsWith("°"))Canvas(Modifier.fillMaxSize()
  .graphicsLayer{alpha=alphaState.value}){
  val pusat=Offset(size.width/2f,size.height/2f)
  val radius=minOf(size.width,size.height)*0.34f
  val aksen=SkyGlass.aksen(gelap)
  drawCircle(aksen,radius,pusat,style=Stroke(2.dp.toPx()))
  for(derajat in 0 until 360 step 15){
   val rad=Math.toRadians(derajat.toDouble()).toFloat()
   val panjang=if(derajat%90==0)14.dp.toPx() else 8.dp.toPx()
   drawLine(aksen,
    Offset(pusat.x+cos(rad)*(radius-panjang),
     pusat.y+sin(rad)*(radius-panjang)),
    Offset(pusat.x+cos(rad)*radius,
     pusat.y+sin(rad)*radius),2.dp.toPx(),StrokeCap.Round)}
  val radKini=Math.toRadians(
   (transformLayer.value.rotasi-90f).toDouble()).toFloat()
  drawCircle(aksen,5.dp.toPx(),
   Offset(pusat.x+cos(radKini)*radius,
    pusat.y+sin(radKini)*radius))}
 Box(Modifier.align(Alignment.TopCenter).padding(top=10.dp)
  .graphicsLayer{alpha=alphaState.value}
  .clip(RoundedCornerShape(999.dp))
  .background(Color.Black.copy(alpha=0.62f))
  .padding(horizontal=12.dp,vertical=4.dp)
  .clearAndSetSemantics{}){
  Text(label,color=Color.White,fontSize=13.sp,
   fontWeight=FontWeight.ExtraBold,maxLines=1)}}

/**
 * Gambar satu sel persis drawImageInCell v5.12: bitmap
 * UTUH digambar dengan skala dasar cover/fit sadar rotasi
 * kali zoom, dirotasi, lalu di-clip bentuk sel. Cara lama
 * Image ContentScale.Crop/Fit plus graphicsLayer menggambar
 * foto yang sudah ter-crop seukuran sel, sehingga geser ke
 * pinggir membuka ruang kosong dan rotasi membuka sudut
 * sel walau chip menyebut Penuh (bukti video HP Mas
 * 2026-12-30). Transform dibaca di fase gambar saja.
 */
@Composable private fun GambarSelV512(
 bitmap:Bitmap,sel:SelPola,papanPx:Float,radiusDp:Float,
 transform:()->Sel){
 val cat=remember{Paint(Paint.FILTER_BITMAP_FLAG or
  Paint.ANTI_ALIAS_FLAG)}
 Canvas(Modifier.fillMaxSize()){
  val t=normalisasiV512(transform(),bitmap.width,
   bitmap.height,sel.w,sel.h)
  val dasar=skalaDasarV512(t.penuh,bitmap.width,
   bitmap.height,size.width,size.height,t.rotasi)
  with(drawContext.canvas.nativeCanvas){
   save()
   val jalur=Path().apply{addRoundRect(
    RectF(0f,0f,size.width,size.height),
    radiusDp.dp.toPx(),radiusDp.dp.toPx(),
    Path.Direction.CW)}
   clipPath(jalur)
   translate(size.width/2f+t.off.x*papanPx,
    size.height/2f+t.off.y*papanPx)
   rotate(t.rotasi)
   scale(dasar*t.scale*if(t.balikH)-1f else 1f,
    dasar*t.scale*if(t.balikV)-1f else 1f)
   drawBitmap(bitmap,-bitmap.width/2f,
    -bitmap.height/2f,cat)
   restore()}}}

/**
 * Satu sel foto editor. Transform aktif hanya dibaca di
 * fase gambar Canvas sehingga pan dan pinch dan animasi Pas
 * Penuh tidak merekomposisi sel tiap event dan hanya disimpan ke
 * state bersama saat gestur selesai.
 * Ketuk memilih satu foto ini untuk bar aksi. Ketuk dua kali
 * mengalihkan Penuh dan Pas beranimasi halus dengan titik foto di
 * bawah ketuk tetap berjangkar selama transisi.
 * Tekan lama lalu seret masuk mode tukar lewat overlay papan.
 */
@Composable private fun SelFotoEditor(
 bitmap:Bitmap,indeks:Int,jumlah:Int,sel:SelPola,kunciPola:String,
 papan:Dp,papanPx:Float,radiusDp:Float,gelap:Boolean,
 warnaLatar:Color,
 tersimpan:Sel,terpilih:Boolean,
 getarAktif:Boolean=true,
 transformPapanState:State<Pair<Int,Sel>?>,
 panBerjalanState:MutableState<Pair<Int,Sel>?>,
 sibuk:Boolean=false,
 onPilih:()->Unit,
 adalahSumber:Boolean,adalahTarget:Boolean,
 onSimpan:(Sel)->Unit,
 onTukarGeser:(Offset,Offset)->Unit,
 onTukarLepas:(Offset)->Unit,
 onTukarBatal:()->Unit){
 // Transform lama Penuh dinormalisasi sejak frame pertama:
 // skala di bawah cover rotasi dan geser pembuka sudut tidak
 // pernah tampil.
 val transformLayer=remember{mutableStateOf(
  normalisasiPenuh(tersimpan,bitmap.width,bitmap.height,
   sel.w,sel.h))}
 // Cache bentuk radius dinamis berkunci radiusDp.
 val bentukSel=remember(radiusDp){
  RoundedCornerShape(radiusDp.dp)}
 var modePenuh by remember{mutableStateOf(tersimpan.penuh)}
 val sedangGestur=remember{mutableStateOf(false)}
 val pilihTerkini by rememberUpdatedState(onPilih)
 val tersimpanTerkini by rememberUpdatedState(tersimpan)
 val simpanTerkini by rememberUpdatedState(onSimpan)
 val tukarGeserTerkini by rememberUpdatedState(onTukarGeser)
 val tukarLepasTerkini by rememberUpdatedState(onTukarLepas)
 val tukarBatalTerkini by rememberUpdatedState(onTukarBatal)
 val selTerkini by rememberUpdatedState(sel)
 val indeksTerkini by rememberUpdatedState(indeks)
 val getarTerkini by rememberUpdatedState(getarAktif)
 val sibukTerkini by rememberUpdatedState(sibuk)
 val scopeSel=rememberCoroutineScope()
 val ctxSel=LocalContext.current
 val waktuKetukTerakhir=remember{mutableLongStateOf(0L)}
 val ketukDuaSelTerakhir=remember{
  mutableStateOf<KetukDuaJariTerakhir?>(null)}
 val labelGuideState=remember{mutableStateOf("")}
 var labelGuide by labelGuideState
 val alphaGuide=remember{Animatable(0f)}
 var jobGuide by remember{mutableStateOf<Job?>(null)}
 val kurangiGuide=LocalGerakKurangi.current
 val skalaFontChip=LocalDensity.current.fontScale
 fun tampilGuide(label:String){
  // Jalur panas gestur: label sama dan guide tampil penuh tidak
  // menulis state dan tidak membatalkan/meluncurkan coroutine.
  if(labelGuide==label&&alphaGuide.value>=1f)return
  labelGuide=label
  if(alphaGuide.value<1f){jobGuide?.cancel()
   jobGuide=scopeSel.launch{alphaGuide.snapTo(1f)}}}
 fun pudarGuide(){
  jobGuide?.cancel();jobGuide=scopeSel.launch{
   delay(450);alphaGuide.animateTo(0f,tween(if(kurangiGuide)0 else 350))}}
 val titikKetukTerakhir=remember{mutableStateOf(Offset.Zero)}
 var jobAlih by remember(bitmap){mutableStateOf<Job?>(null)}
 var jobPutar by remember(bitmap){mutableStateOf<Job?>(null)}
 // Animasi snap kardinal sesudah jari lepas: nilai tersimpan
 // final seketika, tampilan menyusul pegas singkat supaya
 // foto tidak melompat sampai sekitar 3 derajat.
 var jobSnap by remember(bitmap){mutableStateOf<Job?>(null)}
 val snapTersimpan=remember{mutableStateOf<Sel?>(null)}
 // True hanya selama animasi alih Pas-Penuh berjalan;
 // sesudah selesai/terbatal render Penuh wajib cover.
 val animasiAlih=remember{mutableStateOf(false)}
 val alihTersimpan=remember{mutableStateOf<Sel?>(null)}
 var tujuanPutar by remember{mutableStateOf<Sel?>(null)}
 val durasiAlih=durasiGerak(300)
 // Transform luar masuk hanya saat tidak ada gestur atau animasi
 // supaya sinkronisasi tidak melawan jari.
 LaunchedEffect(tersimpan){
  // Transform luar berubah selama animasi Pas Penuh berarti aksi
  // sheet menang: batalkan animasi supaya tidak menimpa aksi itu.
  if(jobAlih?.isActive==true&&tersimpan!=alihTersimpan.value){
   jobAlih?.cancel();jobAlih=null
   animasiAlih.value=false}
  if(!sedangGestur.value&&
   !(jobAlih?.isActive==true&&tersimpan==alihTersimpan.value)){
   val tampilLama=transformLayer.value
   val tujuan=normalisasiPenuh(tersimpan,
    bitmap.width,bitmap.height,sel.w,sel.h)
   // Tombol Putar Kiri/Kanan sheet: rotasi berubah tepat
   // 90 derajat. Animasikan putarannya dengan pegas kritis
   // yang sama seperti alih Pas Penuh, bukan melompat seketika.
   // Skala dan geser ikut berinterpolasi ke nilai tujuan yang
   // sudah dinormalisasi cover sehingga sudut sel tidak kosong.
   val deltaPutar=((tujuan.rotasi-tampilLama.rotasi)%360f+540f)%360f-180f
   if(durasiAlih>0&&(abs(deltaPutar) in 80f..100f||
    (jobPutar?.isActive==true&&abs(deltaPutar)>10f))&&
    tujuan.penuh==tampilLama.penuh&&
    tujuan.balikH==tampilLama.balikH&&
    tujuan.balikV==tampilLama.balikV){
    jobPutar?.cancel();tujuanPutar=tujuan
    modePenuh=tujuan.penuh
    tampilGuide("${tujuan.rotasi.roundToInt()}°")
    jobPutar=scopeSel.launch{
     androidx.compose.animation.core.animate(0f,1f,0f,
      pegasKritis(300)){fraksi,_->
      val antara=tujuan.copy(
       scale=tampilLama.scale+(tujuan.scale-tampilLama.scale)*fraksi,
       off=Offset(
        tampilLama.off.x+(tujuan.off.x-tampilLama.off.x)*fraksi,
        tampilLama.off.y+(tujuan.off.y-tampilLama.off.y)*fraksi),
       rotasi=((tampilLama.rotasi+deltaPutar*fraksi)%360f+360f)%360f)
      transformLayer.value=normalisasiPenuh(antara,
       bitmap.width,bitmap.height,sel.w,sel.h)}
     transformLayer.value=tujuan;jobPutar=null
     tujuanPutar=null;pudarGuide()}}
   else if(jobSnap?.isActive==true&&
    tersimpan==snapTersimpan.value){
    // Animasi snap lepas sedang berjalan menuju nilai ini:
    // sinkronisasi luar tidak boleh melompatkan tampilan.
    modePenuh=tujuan.penuh}
   else{
    jobPutar?.cancel();jobPutar=null
    transformLayer.value=tujuan
    modePenuh=tujuan.penuh}}}
 // Pola/sel berubah: transform yang sama dinormalisasi ke
 // bentuk sel baru supaya Penuh tetap menutup.
 LaunchedEffect(sel,bitmap){
  if(!sedangGestur.value&&jobAlih?.isActive!=true&&
   jobPutar?.isActive!=true&&jobSnap?.isActive!=true){
   // Turunkan dari transform tersimpan, bukan tampilan yang
   // sudah ter-clamp pola sebelumnya: ganti pola bolak-balik
   // tidak menggeser editor dari ekspor.
   transformLayer.value=normalisasiPenuh(
    tersimpanTerkini,bitmap.width,bitmap.height,
    sel.w,sel.h)
   modePenuh=transformLayer.value.penuh}}
 fun alihMode(titikKetuk:Offset,target: Boolean?=null){
  if(target!=null&&target==modePenuh)return
  val awal=transformLayer.value.copy()
  val targetPenuh=target?:!awal.penuh
  val lebarSelPx=selTerkini.w*papanPx
  val tinggiSelPx=selTerkini.h*papanPx
  // Validasi ukuran sebelum mode dan chip berganti: kembali
  // sesudah modePenuh berubah membuat chip menyebut Penuh
  // sedangkan transform lama Pas belum dinormalisasi dan
  // bidang latar sel tersisa di sisi foto.
  if(lebarSelPx<=0f||tinggiSelPx<=0f||papanPx<=0f)return
  // Dasar alih sadar rotasi persis coverScale/fitScale
  // v5.12, bukan Crop/Fit tanpa rotasi.
  val dasarPenuh=skalaDasarV512(true,bitmap.width,
   bitmap.height,lebarSelPx,tinggiSelPx,awal.rotasi)
  val dasarPas=skalaDasarV512(false,bitmap.width,
   bitmap.height,lebarSelPx,tinggiSelPx,awal.rotasi)
  val dasarLama=if(awal.penuh)dasarPenuh else dasarPas
  val dasarBaru=if(targetPenuh)dasarPenuh else dasarPas
  if(dasarLama<=0f||dasarBaru<=0f)return
  jobAlih?.cancel();jobAlih=null
  jobPutar?.cancel();jobPutar=null
  jobSnap?.cancel();jobSnap=null;snapTersimpan.value=null
  // Sel ini menjadi terpilih supaya chip mode tunggalnya
  // tampil juga dari aksi TalkBack dan bukan hanya ketuk.
  pilihTerkini()
  modePenuh=targetPenuh
  tampilGuide(if(targetPenuh)"Penuh" else "Pas")
  val skalaAwal=awal.scale.coerceAtLeast(0.01f)
  // Skala setara menjaga ukuran tampil persis sama pada frame pertama
  // sesudah mode berganti sehingga tidak ada lompatan visual.
  val skalaSetara=skalaAwal*dasarLama/dasarBaru
  val pusat=Offset(lebarSelPx/2f,tinggiSelPx/2f)
  val jangkar=titikKetuk-pusat
  val geserAwal=Offset(awal.off.x*papanPx,awal.off.y*papanPx)
  fun selPada(fraksi:Float):Sel{
   val skala=exp(ln(skalaSetara)*(1f-fraksi))
   val rasioTampil=dasarBaru*skala/(dasarLama*skalaAwal)
   var geser=jangkar-(jangkar-geserAwal)*rasioTampil
   geser=if(targetPenuh)
    jepitGeserPenuh(geser,bitmap.width,bitmap.height,
     lebarSelPx,tinggiSelPx,skala,awal.rotasi)
    else jepitGeserV512(geser,false,bitmap.width,
     bitmap.height,lebarSelPx,tinggiSelPx,skala,
     awal.rotasi)
   // Frame akhir Penuh wajib cover rotasi penuh tanpa ruang
   // kosong; frame antara menjaga kontinuitas visual dari Pas.
   val hasil=awal.copy(scale=skala,
    off=Offset(geser.x/papanPx,geser.y/papanPx),
    penuh=targetPenuh).aman()
   return if(targetPenuh&&fraksi>=1f)
    normalisasiPenuh(hasil,bitmap.width,bitmap.height,
     selTerkini.w,selTerkini.h)
    else hasil}
  transformLayer.value=selPada(0f)
  // Simpan final saat animasi mulai: sheet/SIMPAN dalam
  // jendela 300ms memakai mode target, bukan mode lama.
  val akhirAlih=selPada(1f)
  alihTersimpan.value=akhirAlih;simpanTerkini(akhirAlih)
  if(durasiAlih<=0){
   val akhir=selPada(1f)
   transformLayer.value=akhir;simpanTerkini(akhir)
   animasiAlih.value=false
   pudarGuide();return}
  animasiAlih.value=true
  jobAlih=scopeSel.launch{
   androidx.compose.animation.core.animate(0f,1f,0f,
    pegasKritis(300)){nilai,_->
    transformLayer.value=selPada(nilai)}
   transformLayer.value=akhirAlih
   jobAlih=null;animasiAlih.value=false
   alihTersimpan.value=null;pudarGuide()}}
 // Aksi TalkBack zoom dan geser empat arah dengan batas pan
 // yang sama dengan gestur jari. Tukar posisi tetap lewat
 // tekan lama seret (tidak dibuatkan aksi kustom).
 fun ubahAkses(zoomFaktor:Float,geser:Offset){
  if(sibukTerkini)return
  jobAlih?.cancel();jobAlih=null;animasiAlih.value=false
  jobPutar?.cancel();jobPutar=null
  jobSnap?.cancel();jobSnap=null;snapTersimpan.value=null
  pilihTerkini()
  var baru=transformAksesibilitas(
   transformLayer.value,zoomFaktor,geser)
  val lebarSelPx=selTerkini.w*papanPx
  val tinggiSelPx=selTerkini.h*papanPx
  if(lebarSelPx>0f&&tinggiSelPx>0f&&papanPx>0f){
   run{
    val awal=transformLayer.value
    val minSkala=minOf(1f,awal.scale)
    val maksSkala=maxOf(4f,awal.scale)
    baru=baru.copy(scale=baru.scale.coerceIn(minSkala,maksSkala))}
   baru=normalisasiV512(baru,bitmap.width,bitmap.height,
    selTerkini.w,selTerkini.h)}
  transformLayer.value=baru;modePenuh=baru.penuh
  simpanTerkini(baru)}
 Box(Modifier.offset(papan*sel.x,papan*sel.y)
  .size(papan*sel.w,papan*sel.h)
  .gerakPola(sel,papanPx,kunciPola)
  .zIndex(if(adalahTarget)1f else if(terpilih)2f else 0f)
  .clip(bentukSel).clipToBounds()
  // Latar sel adalah warna setup. Warna ini tampil sebagai bidang Pas
  // dan placeholder sel asal selama ghost tukar mengikuti jari.
  .background(warnaLatar)
  .then(if(adalahTarget||adalahSumber)
   Modifier.border(3.dp,SkyGlass.aksen(gelap),
    bentukSel)
   else if(terpilih)Modifier.border(1.5.dp,
    SkyGlass.aksen(gelap).copy(alpha=0.85f),
    bentukSel) else Modifier)
  .clearAndSetSemantics{
   contentDescription=
    "Foto ${indeks+1} dari $jumlah. Mode "+
     (if(modePenuh)"Penuh" else "Pas")+
     ". Geser atau cubit untuk mengatur. Tekan lama lalu seret untuk tukar. Ketuk dua kali untuk "+
     (if(modePenuh)"Pas" else "Penuh")
   stateDescription=if(modePenuh)"Penuh" else "Pas"
   selected=terpilih
   if(sibuk)disabled()
   onClick{if(!sibukTerkini)pilihTerkini();true}
   customActions=listOf(
    CustomAccessibilityAction("Pilih foto ini"){
     if(!sibukTerkini)pilihTerkini();true},
    CustomAccessibilityAction(
     if(modePenuh)"Ubah ke Pas" else "Ubah ke Penuh"){
     if(!sibukTerkini)alihMode(Offset(
      selTerkini.w*papanPx/2f,selTerkini.h*papanPx/2f));true},
    CustomAccessibilityAction("Perbesar foto"){
     ubahAkses(1.25f,Offset.Zero);true},
    CustomAccessibilityAction("Perkecil foto"){
     ubahAkses(0.8f,Offset.Zero);true},
    CustomAccessibilityAction("Geser foto ke kiri"){
     ubahAkses(1f,Offset(-0.02f,0f));true},
    CustomAccessibilityAction("Geser foto ke kanan"){
     ubahAkses(1f,Offset(0.02f,0f));true},
    CustomAccessibilityAction("Geser foto ke atas"){
     ubahAkses(1f,Offset(0f,-0.02f));true},
    CustomAccessibilityAction("Geser foto ke bawah"){
     ubahAkses(1f,Offset(0f,0.02f));true})}
  .pointerInput(bitmap,papanPx,durasiAlih){
   awaitEachGesture{
    if(sibukTerkini){
     // Nonaktif saat ekspor/memuat: tunggu jari lepas tanpa
     // mengonsumsi supaya overlay sibuk yang menelan.
     while(true){val e=awaitPointerEvent()
      if(e.changes.none{it.pressed})break}
     return@awaitEachGesture}
    val selGestur=selTerkini
    val lebarSelPx=selGestur.w*papanPx
    val tinggiSelPx=selGestur.h*papanPx
    // Down yang sudah dikonsumsi glyph teks tidak memulai pan foto.
    val turun=awaitFirstDown()
    val mulai=turun.position
    val waktuMulai=turun.uptimeMillis
    var mode="menunggu"
    // Sentuhan baru membekukan animasi Pas Penuh pada posisi tampil
    // persis lalu gestur lanjut dari transform itu tanpa lompatan.
    val animasiDibekukan=jobAlih?.isActive==true||
     jobPutar?.isActive==true||jobSnap?.isActive==true
    if(animasiDibekukan){jobAlih?.cancel();jobAlih=null
     jobSnap?.cancel();jobSnap=null;snapTersimpan.value=null
     // Ketuk membekukan Putar tombol di tujuan 90 derajat,
     // bukan menyimpan sudut antara.
     if(jobPutar?.isActive==true&&tujuanPutar!=null)
      transformLayer.value=tujuanPutar!!
     jobPutar?.cancel();jobPutar=null;tujuanPutar=null
     animasiAlih.value=false}
    var lokalKini=transformLayer.value.copy()
    // Batas cubit dijangkar pada skala awal gestur. Minimum satu
    // berarti Pas atau Penuh penuh dan tidak menyusut di bawahnya.
    // Skala setara transisi yang dibekukan tetap boleh dipertahankan.
    val skalaAwalGestur=lokalKini.scale
    var skalaPenggunaSel=skalaAwalGestur
    var titikTerakhir=mulai
    var waktuTerakhir=waktuMulai
    var akumulasiTukar=Offset.Zero
    var akumulasiDua=Offset.Zero
    val awalGestur=lokalKini.copy()
    var rotasiMentah=lokalKini.rotasi
    var zoomDua=1f;var putarDua=0f;var sudahBalik=false
    var pernahDua=false;var gerakDua=0f
    fun titikPapan(posisi:Offset)=Offset(
     selGestur.x+posisi.x/papanPx.coerceAtLeast(1f),
     selGestur.y+posisi.y/papanPx.coerceAtLeast(1f))
    val titikAwalPapan=titikPapan(mulai)
    fun titikTukarPapan()=titikAwalPapan+Offset(
     akumulasiTukar.x/papanPx.coerceAtLeast(1f),
     akumulasiTukar.y/papanPx.coerceAtLeast(1f))
    fun terapkan(centroid:Offset,pan:Offset,zoom:Float){
     val skalaLama=lokalKini.scale.coerceAtLeast(0.01f)
     // Penuh tidak menyusut di bawah cover rotasi, termasuk
     // transform lama/transisi beku di bawah minimum.
     skalaPenggunaSel=skalaPenggunaBerikut(
      skalaPenggunaSel,zoom,skalaAwalGestur)
     val skalaBaru=skalaTampilGestur(skalaPenggunaSel,
      lokalKini.penuh,bitmap.width,bitmap.height,
      selGestur.w,selGestur.h,lokalKini.rotasi)
     val rasio=skalaBaru/skalaLama
     val pusat=Offset(lebarSelPx/2f,tinggiSelPx/2f)
     val geserLama=Offset(lokalKini.off.x*papanPx,
      lokalKini.off.y*papanPx)
     // Jangkar centroid: titik foto di bawah centroid tetap di
     // bawah centroid sesudah zoom dan pan.
     var geserBaru=centroid+pan-pusat-
      (centroid-pusat-geserLama)*rasio
     // Kedua mode dijepit clampOffset v5.12: Penuh sudut
     // sel tidak kosong, Pas foto tetap di bingkai sel.
     geserBaru=jepitGeserV512(geserBaru,lokalKini.penuh,
      bitmap.width,bitmap.height,lebarSelPx,tinggiSelPx,
      skalaBaru,lokalKini.rotasi)
     // Pan/cubit disimpan di dalam batas ekspor dan pan
     // berjalan dicatat untuk gestur papan dua jari.
     lokalKini=lokalKini.copy(scale=skalaPenggunaSel,off=Offset(
      geserBaru.x/papanPx.coerceAtLeast(1f),
      geserBaru.y/papanPx.coerceAtLeast(1f))).aman()
     transformLayer.value=normalisasiPenuh(lokalKini,
      bitmap.width,bitmap.height,selGestur.w,selGestur.h)
     panBerjalanState.value=indeksTerkini to lokalKini}
    try{
     sedangGestur.value=true
     while(true){
      val peristiwa=if(mode=="menunggu"){
       val sisa=(waktuMulai+350L-waktuTerakhir)
        .coerceAtLeast(1L)
       withTimeoutOrNull(sisa){awaitPointerEvent()}
      }else awaitPointerEvent()
      if(peristiwa==null){
       // Tekan lama tercapai tanpa gerak melewati slop.
       mode="tukar";waktuKetukTerakhir.longValue=0L
       if(animasiDibekukan)simpanTerkini(lokalKini.aman())
       pilihTerkini();akumulasiTukar=Offset.Zero
       tukarGeserTerkini(titikAwalPapan,Offset.Zero)
       continue}
      waktuTerakhir=peristiwa.changes.firstOrNull()
       ?.uptimeMillis?:waktuTerakhir
      if((mode=="pan"||mode=="cubit"||mode=="tukar")&&peristiwa.changes.any{
        it.consumed.positionChange}){
       // Jari kedua masuk dan papan mengambil alih: pan
       // berjalan disimpan dulu supaya tidak hilang. Mode
       // tukar dibatalkan supaya satu pemilik gestur saja.
       if(mode=="tukar")tukarBatalTerkini()
       simpanTerkini(lokalKini.aman());break}
      if(mode=="menunggu"&&
       peristiwa.changes.any{
        it.consumed.downChange||it.consumed.positionChange}){
       if(animasiDibekukan)simpanTerkini(lokalKini.aman())
       break}
      val tertekan=peristiwa.changes.filter{it.pressed}
      if(tertekan.isEmpty()){
       val lepas=peristiwa.changes.firstOrNull()
       val posisiLepas=lepas?.position?:titikTerakhir
       pudarGuide()
       if(pernahDua&&mode=="cubit"&&ketukDuaJariLayakReset(
        (lepas?.uptimeMillis?:waktuMulai)-waktuMulai,
        gerakDua,zoomDua,putarDua,10.dp.toPx())){
        val kini=lepas?.uptimeMillis?:waktuMulai
        val (reset,ketukBaru)=hasilKetukDuaJariReset(
         ketukDuaSelTerakhir.value,indeksTerkini,kini)
        ketukDuaSelTerakhir.value=ketukBaru
        if(reset){
         lokalKini=Sel(penuh=false);modePenuh=false
         transformLayer.value=lokalKini;simpanTerkini(lokalKini)
         tampilGuide("Reset");pudarGuide()
        }else{lokalKini=awalGestur;transformLayer.value=lokalKini}
       }else when(mode){
        "tukar"->{
         if(lepas!=null)akumulasiTukar+=lepas.positionChange()
         tukarLepasTerkini(titikTukarPapan())}
        "pan","cubit"->{
         // Delta event lepas terakhir tidak hilang: foto
         // berhenti persis di titik jari meninggalkan layar.
         val deltaLepas=peristiwa.changes.fold(Offset.Zero){
          acc,ubah->acc+ubah.positionChange()}/
          peristiwa.changes.size.coerceAtLeast(1).toFloat()
         if(deltaLepas.getDistance()>0f&&!sudahBalik)
          terapkan(posisiLepas,deltaLepas,1f)
         val tampilSebelumSnap=transformLayer.value.copy()
         if(pernahDua)lokalKini=lokalKini.copy(
          rotasi=snapRotasi(rotasiMentah))
         val akhirSnap=normalisasiPenuh(lokalKini.aman(),
          bitmap.width,bitmap.height,selGestur.w,selGestur.h)
         lokalKini=akhirSnap
         val deltaSnap=((akhirSnap.rotasi-
          tampilSebelumSnap.rotasi)%360f+540f)%360f-180f
         if(pernahDua&&durasiAlih>0&&abs(deltaSnap)>0.05f){
          snapTersimpan.value=akhirSnap.aman()
          jobSnap=scopeSel.launch{
           androidx.compose.animation.core.animate(0f,1f,0f,
            pegasKritis(200)){fraksi,_->
            transformLayer.value=normalisasiPenuh(
             akhirSnap.copy(
              scale=tampilSebelumSnap.scale+
               (akhirSnap.scale-tampilSebelumSnap.scale)*fraksi,
              off=Offset(
               tampilSebelumSnap.off.x+
                (akhirSnap.off.x-tampilSebelumSnap.off.x)*fraksi,
               tampilSebelumSnap.off.y+
                (akhirSnap.off.y-tampilSebelumSnap.off.y)*fraksi),
              rotasi=((tampilSebelumSnap.rotasi+
               deltaSnap*fraksi)%360f+360f)%360f),
             bitmap.width,bitmap.height,selGestur.w,selGestur.h)}
           transformLayer.value=akhirSnap
           jobSnap=null;snapTersimpan.value=null}}
         else transformLayer.value=lokalKini
         simpanTerkini(lokalKini.aman())}
        else->{
         val waktuLepas=lepas?.uptimeMillis?:waktuMulai
         val jarakKetuk=(posisiLepas-
          titikKetukTerakhir.value).getDistance()
         if(waktuLepas-waktuKetukTerakhir.longValue in 1..600&&
          jarakKetuk<=max(viewConfiguration.touchSlop*3f,
           32.dp.toPx())){
          waktuKetukTerakhir.longValue=0L
          // Animasi mengambil alih lokal dari titik ketuk kedua.
          pilihTerkini();alihMode(posisiLepas)
         }else{
          pilihTerkini()
          if(animasiDibekukan)simpanTerkini(lokalKini.aman())
          waktuKetukTerakhir.longValue=waktuLepas
          titikKetukTerakhir.value=posisiLepas}}}
       break}
      if(tertekan.size>2){
       // Jari ketiga membekukan cubit/putar sesaat; calculate*
       // memakai posisi event terakhir sehingga kembali dua
       // jari tidak melompat.
       peristiwa.changes.forEach{it.consume()}
       titikTerakhir=tertekan[0].position
      }else if(tertekan.size>=2){
       if(mode=="tukar")tukarBatalTerkini()
       waktuKetukTerakhir.longValue=0L
       if(mode!="cubit"){mode="cubit";pilihTerkini()
        transformLayer.value=lokalKini}
       pernahDua=true
       val centroid=peristiwa.calculateCentroid(true)
       if(centroid!=Offset.Unspecified){
        // Jari sangat berdekatan seperti jalur papan: vektor
        // mungil membuat zoom dan sudut liar dari jitter.
        val jariDekatSel=tertekan.size>=2&&
         (tertekan[0].position-tertekan[1].position)
          .getDistance()<24.dp.toPx()
        val zoom=if(jariDekatSel)1f
         else peristiwa.calculateZoom()
        val panDua=peristiwa.calculatePan()
        val putar=if(jariDekatSel)0f
         else peristiwa.calculateRotation()
        akumulasiDua+=panDua;gerakDua+=panDua.getDistance()
        if(zoom.isFinite()&&zoom>0f)zoomDua*=zoom
        if(putar.isFinite())putarDua+=putar
        if(!sudahBalik&&centroid.x.isFinite()&&
         centroid.y.isFinite()&&panDua.x.isFinite()&&
         panDua.y.isFinite())
         terapkan(centroid,panDua,
          if(zoom.isFinite()&&zoom>0f)zoom else 1f)
        if(!sudahBalik&&putar.isFinite()&&abs(putar)>0.01f){
         val sebelum=lokalKini.rotasi
         val mentahSebelum=rotasiMentah
         rotasiMentah=rotasiMentahBerikut(rotasiMentah,putar)
         val rotasiBaru=snapRotasiHalus(rotasiMentah)
         val geserRot=geserJangkarRotasi(centroid,
          Offset(lebarSelPx/2f,tinggiSelPx/2f),
          Offset(lokalKini.off.x*papanPx,
           lokalKini.off.y*papanPx),rotasiBaru-sebelum)
         lokalKini=lokalKini.copy(rotasi=rotasiBaru,
          scale=skalaPenggunaSel,off=Offset(
           geserRot.x/papanPx.coerceAtLeast(1f),
           geserRot.y/papanPx.coerceAtLeast(1f))).aman()
         transformLayer.value=normalisasiPenuh(lokalKini,
          bitmap.width,bitmap.height,selGestur.w,selGestur.h)
         if(masukSnapKardinal(snapRotasi(mentahSebelum),
           snapRotasi(rotasiMentah)))
          getarHalus(ctxSel,getarTerkini)
         tampilGuide("${lokalKini.rotasi.roundToInt()}°")
        }else if(abs(zoomDua-1f)>0.03f){
         tampilGuide("${(lokalKini.scale*100).roundToInt()}%")}
        when(klasifikasiBalikDuaJari(akumulasiDua,zoomDua,
         putarDua,sudahBalik,34.dp.toPx())){
         BalikDuaJari.HORIZONTAL->{sudahBalik=true
          skalaPenggunaSel=awalGestur.scale
          lokalKini=normalisasiPenuh(
           awalGestur.copy(balikH=!awalGestur.balikH),
           bitmap.width,bitmap.height,selGestur.w,selGestur.h)
          rotasiMentah=lokalKini.rotasi
          transformLayer.value=lokalKini;tampilGuide("Balik H")}
         BalikDuaJari.VERTIKAL->{sudahBalik=true
          skalaPenggunaSel=awalGestur.scale
          lokalKini=normalisasiPenuh(
           awalGestur.copy(balikV=!awalGestur.balikV),
           bitmap.width,bitmap.height,selGestur.w,selGestur.h)
          rotasiMentah=lokalKini.rotasi
          transformLayer.value=lokalKini;tampilGuide("Balik V")}
         null->Unit}}
       peristiwa.changes.forEach{
        if(it.positionChanged())it.consume()}
       titikTerakhir=tertekan[0].position
      }else{
       val posisi=tertekan[0].position
       when(mode){
        "menunggu"->{
         val vektorSlop=posisi-mulai
         val jarakSlop=vektorSlop.getDistance()
         if(jarakSlop>viewConfiguration.touchSlop){
          mode="pan";waktuKetukTerakhir.longValue=0L
          pilihTerkini();transformLayer.value=lokalKini
          // Kelebihan gerak di atas slop diterapkan seketika:
          // pan mulai halus tanpa foto tertinggal sejauh slop
          // dari jari selama sisa seretan.
          terapkan(posisi,vektorSlop*
           ((jarakSlop-viewConfiguration.touchSlop)/
            jarakSlop),1f)}}
        "pan"->terapkan(posisi,
         tertekan[0].positionChange(),1f)
        "cubit"->{
         // Satu jari tersisa sesudah pinch: delta event ini
         // diterapkan lalu lanjut pan tanpa lompatan dan
         // tanpa gerak jari yang hilang.
         mode="pan"
         if(!sudahBalik)terapkan(posisi,
          tertekan[0].positionChange(),1f)}
        "tukar"->{
         // Delta event diakumulasi dalam koordinat papan. Ghost di
         // overlay menerima delta persis ini satu banding satu dan
         // tidak mengubah koordinat sel sumber yang menerima jari.
         akumulasiTukar+=tertekan[0].positionChange()
         tukarGeserTerkini(titikTukarPapan(),akumulasiTukar)}}
       if(mode=="pan"||mode=="tukar")
        tertekan[0].consume()
       titikTerakhir=posisi}
     }
    }catch(e:CancellationException){
     if(mode=="tukar")tukarBatalTerkini()
     throw e}
    finally{sedangGestur.value=false
     if(panBerjalanState.value?.first==indeksTerkini)
      panBerjalanState.value=null}
   }
  }){
  // Sel sumber hanya placeholder warna setup karena fotonya tampil
  // sebagai ghost overlay. Sel lain memakai mode per selnya sendiri.
  if(!adalahSumber)GambarSelV512(bitmap,sel,papanPx,
   radiusDp){
   // modePenuh sumber kebenaran chip dan gambar: transform
   // yang penuhnya tertinggal dari mode tetap dinormalisasi
   // cover selama mode menyebut Penuh.
   val papanKini=transformPapanState.value
    ?.takeIf{it.first==indeksTerkini}?.second
   (papanKini?:transformLayer.value).copy(penuh=modePenuh)}
  GuideSel(labelGuideState,alphaGuide,transformLayer,gelap)
  // Indikator Pas/Penuh kecil dan jelas pada foto terpilih;
  // semantik sel sudah menyebut mode yang sama.
  if(terpilih&&!adalahSumber)Box(
   Modifier.align(Alignment.BottomEnd)
    .padding(end=18.dp,bottom=18.dp).shadow(10.dp,RoundedCornerShape(999.dp),clip=false)
    
    .clip(RoundedCornerShape(999.dp))
    .background(Color.Black.copy(alpha=0.62f))
    .border(1.dp,SkyGlass.aksen(gelap).copy(alpha=0.8f),
     RoundedCornerShape(999.dp))
    .clearAndSetSemantics{}
    .padding(horizontal=6.dp,vertical=2.dp)){
   Text(if(modePenuh)"Penuh" else "Pas",color=Color.White,
    fontSize=10.sp,lineHeight=14.sp,
    fontWeight=FontWeight.ExtraBold,maxLines=1)}
  if(adalahTarget)Box(Modifier.fillMaxSize()
   .background(Color.Black.copy(alpha=0.28f)))
  // Gagang sudut foto terpilih gaya preview.
  if(terpilih&&!adalahSumber)Canvas(Modifier.fillMaxSize()){
   val aksen=SkyGlass.aksen(gelap)
   val tebal=1.5.dp.toPx()
   val panjang=minOf(22.dp.toPx(),size.width/3f,size.height/3f)
   val i=tebal/2f+5.dp.toPx()
   val kanan=size.width-i;val bawah=size.height-i;val halo=3.5.dp.toPx();val putih=Color.White.copy(alpha=0.96f);drawLine(putih,Offset(i,i),Offset(i+panjang,i),halo,StrokeCap.Round);drawLine(putih,Offset(i,i),Offset(i,i+panjang),halo,StrokeCap.Round);drawLine(putih,Offset(kanan,i),Offset(kanan-panjang,i),halo,StrokeCap.Round);drawLine(putih,Offset(kanan,i),Offset(kanan,i+panjang),halo,StrokeCap.Round);drawLine(putih,Offset(i,bawah),Offset(i+panjang,bawah),halo,StrokeCap.Round);drawLine(putih,Offset(i,bawah),Offset(i,bawah-panjang),halo,StrokeCap.Round);drawLine(putih,Offset(kanan,bawah),Offset(kanan-panjang,bawah),halo,StrokeCap.Round);drawLine(putih,Offset(kanan,bawah),Offset(kanan,bawah-panjang),halo,StrokeCap.Round)
   drawLine(aksen,Offset(i,i),Offset(i+panjang,i),tebal,
    StrokeCap.Round)
   drawLine(aksen,Offset(i,i),Offset(i,i+panjang),tebal,
    StrokeCap.Round)
   drawLine(aksen,Offset(kanan,i),Offset(kanan-panjang,i),tebal,
    StrokeCap.Round)
   drawLine(aksen,Offset(kanan,i),Offset(kanan,i+panjang),tebal,
    StrokeCap.Round)
   drawLine(aksen,Offset(i,bawah),Offset(i+panjang,bawah),tebal,
    StrokeCap.Round)
   drawLine(aksen,Offset(i,bawah),Offset(i,bawah-panjang),tebal,
    StrokeCap.Round)
   drawLine(aksen,Offset(kanan,bawah),
    Offset(kanan-panjang,bawah),tebal,StrokeCap.Round)
   drawLine(aksen,Offset(kanan,bawah),
    Offset(kanan,bawah-panjang),tebal,StrokeCap.Round)}}
}

/**
 * Teks editor dengan area seret sebatas gabungan kotak glyph.
 * Sentuhan di luar glyph tidak dikonsumsi sehingga pan foto di
 * bawahnya tetap berjalan. Ketuk glyph membuka sheet Teks dan
 * seret memindahkan teks. Pusat teks selalu dijaga di dalam papan
 * termasuk latar dan tepi dan bayangan dengan rumus yang sama
 * dengan ekspor. Ukuran dan bantalan dan bayangan proporsional
 * terhadap papan sehingga editor dan ekspor selaras.
 */
@Composable private fun BoxScope.TeksEditor(
 gelap:Boolean,setup:Pengaturan,papan:Dp,papanPx:Float,
 posisiX:Float,posisiY:Float,sibuk:Boolean=false,
 onSimpan:(Float,Float)->Unit,tampilKontrol:Boolean=false,
 onKetuk:()->Unit){
 var lokal by remember{mutableStateOf<Offset?>(null)}
 val posisi=lokal?:Offset(posisiX,posisiY)
 val posisiTerkini by rememberUpdatedState(Offset(posisiX,posisiY))
 val simpanTerkini by rememberUpdatedState(onSimpan)
 val ketukTerkini by rememberUpdatedState(onKetuk)
 val sibukTerkini by rememberUpdatedState(sibuk)
 var ukuranKotak by remember{mutableStateOf(
  androidx.compose.ui.unit.IntSize.Zero)}
 var ukuranTeks by remember{mutableStateOf(
  androidx.compose.ui.unit.IntSize.Zero)}
 var batasGlyph by remember(setup.gfTeks){
  mutableStateOf<Rect?>(null)}
 val batasGlyphTerkini by rememberUpdatedState(batasGlyph)
 val densitas=LocalDensity.current
 val gaya=setup.gfTeksGaya
 // Efek aktif sama persis dengan ekspor: tepi stroke, bayangan,
 // dan latar bisa bersama pada kustom; saklar mati berarti
 // efek itu tidak tampil walau tabnya dibuka.
 val tepiAktif=(gaya=="tepi"||gaya=="kustom")&&setup.gfTepiOn
 val bayanganAktif=(gaya=="shadow"||gaya=="kustom")&&
  setup.gfBayanganOn
 val latarTampil=gaya=="kustom"&&setup.gfLatarOn
 // Teks panjang diperkecil supaya muat 92 persen papan, rumus
 // skalaTeksMuat yang sama dengan ekspor. Skala dihitung dari
 // layout pertama pada ukuran penuh lalu dikunci per isi/ukuran.
 var skalaMuat by remember(setup.gfTeks,setup.gfTeksUkuran,
  papan){mutableFloatStateOf(1f)}
 val skalaOverlay=skalaFontOverlayEditor(densitas.fontScale)
 // Satu sumber ukuran dengan ekspor: ukuranFontTeksPx.
 val fontPx=ukuranFontTeksPx(setup.gfTeksUkuran,papanPx)*
  skalaMuat
 val fontDp=fontPx/densitas.density
 // Cache bentuk latar teks radius dinamis berkunci fontDp.
 val bentukLatarTeks=remember(fontDp){
  RoundedCornerShape((fontDp*0.28f).dp)}
 val bayangan=when{
  gaya=="polos"->Shadow(
   SkyGlass.TintaFoto.copy(alpha=ALPHA_POLOS_TEKS),
   Offset(0f,fontPx*0.04f),fontPx*0.12f)
  bayanganAktif->Shadow(
   (if(setup.gfBayanganSet)warnaHex(setup.gfBayanganWarna)
    else SkyGlass.TintaFoto).copy(alpha=ALPHA_BAYANGAN_TEKS),
   Offset(0f,fontPx*0.03f),fontPx*(0.02f+setup.gfBayanganLembut/100f))
  else->null}
 // Timbul: bayangan pada lapisan stroke, sama dengan ekspor.
 val bayanganTimbul=if(tepiAktif&&setup.gfTimbul)Shadow(
  Color.Black.copy(alpha=ALPHA_TIMBUL_TEKS),
  Offset(0f,fontPx*0.04f),fontPx*0.05f) else null
 val tebalTepiPx=setup.gfTepiTebal/4096f*papanPx
 val padGlyphX=if(latarTampil)fontPx*0.38f else 0f
 val padGlyphY=if(latarTampil)fontPx*0.16f else 0f
 val padKontrolPx=if(tampilKontrol)
  with(densitas){4.dp.toPx()} else 0f
 val marginTeksPx=maxOf(
  when{
   gaya=="polos"->fontPx*0.16f
   bayanganAktif->fontPx*0.13f
   else->0f},
  if(tepiAktif)tebalTepiPx*0.5f else 0f)
 val lebarTeksPecahan=
  (ukuranTeks.width+2f*marginTeksPx)/papanPx.coerceAtLeast(1f)
 val tinggiTeksPecahan=
  (ukuranTeks.height+2f*marginTeksPx)/papanPx.coerceAtLeast(1f)
 val posisiTampil=jagaPusatTeks(posisi,lebarTeksPecahan,
  tinggiTeksPecahan)
 val ukuranTerkini by rememberUpdatedState(
  lebarTeksPecahan to tinggiTeksPecahan)
 val offsetGlyph=Offset(
  (ukuranKotak.width-ukuranTeks.width)/2f+
   padKontrolPx+padGlyphX,
  (ukuranKotak.height-ukuranTeks.height)/2f+
   padKontrolPx+padGlyphY)
 val offsetGlyphTerkini by rememberUpdatedState(offsetGlyph)
 // Kotak luar minimal 48dp: target sentuh dan TalkBack tidak
 // lebih kecil dari glyph teks pendek. Frame awal ukuran
 // kotak dan teks masih nol sehingga offset belum bisa
 // memusatkan teks: alpha nol sampai keduanya terukur supaya
 // teks tidak berkedip di posisi salah lalu melompat. Offset
 // membaca ukuranKotak di fase layout dan alpha di fase
 // gambar sehingga ukuran baru tidak merekomposisi editor.
 Box(Modifier.align(Alignment.TopStart).zIndex(6f)
  .sizeIn(minWidth=48.dp,minHeight=48.dp)
  .onSizeChanged{ukuranKotak=it}
  .offset{IntOffset(
   (papanPx*posisiTampil.x-ukuranKotak.width/2f).roundToInt(),
   (papanPx*posisiTampil.y-ukuranKotak.height/2f).roundToInt())}
  .graphicsLayer{alpha=if(
   ukuranKotak==IntSize.Zero||ukuranTeks==IntSize.Zero)
   0f else 1f}
  .pointerInput(papanPx){
   awaitEachGesture{
    val turun=awaitFirstDown()
    val glyph=batasGlyphTerkini?.translate(
     offsetGlyphTerkini)
    val minSentuh=with(densitas){48.dp.toPx()}
    val batas=glyph?.let{
     val cx=(it.left+it.right)/2f
     val cy=(it.top+it.bottom)/2f
     val w=maxOf(it.width,minSentuh)
     val h=maxOf(it.height,minSentuh)
     Rect(cx-w/2f,cy-h/2f,cx+w/2f,cy+h/2f)}
    if(sibukTerkini||batas==null||turun.position !in batas){
     // Di luar glyph atau saat sibuk: jangan konsumsi apa pun
     // dan tunggu jari lepas supaya pan foto menerima gestur.
     while(true){
      val peristiwa=awaitPointerEvent()
      if(peristiwa.changes.none{it.pressed})break}
     return@awaitEachGesture}
    turun.consume()
    val awal=jagaPusatTeks(posisiTerkini,
     ukuranTerkini.first,ukuranTerkini.second)
    var akumulasi=Offset.Zero
    var menyeret=false
    try{
     while(true){
      val peristiwa=awaitPointerEvent()
      val tertekan=peristiwa.changes.filter{it.pressed}
      if(tertekan.isEmpty()){
       if(menyeret)lokal?.let{simpanTerkini(it.x,it.y)}
       else ketukTerkini()
       lokal=null;break}
      if(tertekan.size>=2){
       if(menyeret)lokal?.let{simpanTerkini(it.x,it.y)}
       lokal=null
       while(true){
        val sisa=awaitPointerEvent()
        sisa.changes.forEach{it.consume()}
        if(sisa.changes.none{it.pressed})break}
       break}
      val perubahan=tertekan[0]
      akumulasi+=perubahan.positionChange()
      perubahan.consume()
      if(!menyeret&&akumulasi.getDistance()>
       viewConfiguration.touchSlop)menyeret=true
      if(menyeret){
       // Kelebihan di atas slop saja: teks tidak melompat
       // sejauh slop dan tidak tertinggal dari jari.
       val jarakAkum=akumulasi.getDistance()
       val efektif=if(jarakAkum>0f)akumulasi*
        ((jarakAkum-viewConfiguration.touchSlop)/
         jarakAkum).coerceAtLeast(0f) else Offset.Zero
       lokal=jagaPusatTeks(Offset(
        awal.x+efektif.x/papanPx.coerceAtLeast(1f),
        awal.y+efektif.y/papanPx.coerceAtLeast(1f)),
        ukuranTerkini.first,ukuranTerkini.second)}}}
    catch(e:CancellationException){lokal=null;throw e}}}
  .clearAndSetSemantics{contentDescription=
   "Teks ${setup.gfTeks}, ketuk untuk pengaturan teks, seret untuk geser"
   if(sibuk)disabled()
   onClick{if(!sibukTerkini)ketukTerkini();true}
   customActions=listOf(CustomAccessibilityAction(
    "Buka pengaturan teks"){
    if(!sibukTerkini)ketukTerkini();true})},
  contentAlignment=Alignment.Center){
  Box(Modifier.onSizeChanged{ukuranTeks=it}.then(
   if(tampilKontrol)Modifier.border(1.dp,
    SkyGlass.aksen(gelap).copy(alpha=0.55f),
    RoundedCornerShape(6.dp)).padding(4.dp) else Modifier)
   .then(if(latarTampil)
    Modifier.background(warnaHex(setup.gfLatarWarna),
     bentukLatarTeks)
     .padding(horizontal=(fontDp*0.38f).dp,
      vertical=(fontDp*0.16f).dp)
   else Modifier),
   contentAlignment=Alignment.Center){
   val ukuranFontSp=(fontDp*skalaOverlay/
    densitas.fontScale).sp
   val tinggiBarisSp=(fontDp*1.1f*skalaOverlay/
    densitas.fontScale).sp
   if(tepiAktif)Text(setup.gfTeks,
    color=warnaTepiOtomatis(setup.gfTeksWarna),
    fontSize=ukuranFontSp,lineHeight=tinggiBarisSp,
    fontWeight=FontWeight.ExtraBold,maxLines=1,softWrap=false,
    style=TextStyle(shadow=bayanganTimbul,
     fontFamily=FontPlusJakartaSans,
     drawStyle=Stroke(width=tebalTepiPx,
      join=StrokeJoin.Round)))
   Text(setup.gfTeks,
    color=warnaHex(setup.gfTeksWarna,Color.White),
    fontSize=ukuranFontSp,lineHeight=tinggiBarisSp,
    fontWeight=FontWeight.ExtraBold,maxLines=1,softWrap=false,
    style=TextStyle(shadow=bayangan,
     fontFamily=FontPlusJakartaSans),
    onTextLayout={hasil->
     if(skalaMuat>=1f){
      val s=skalaTeksMuat(
       hasil.size.width+2f*(padGlyphX+marginTeksPx)*
        skalaOverlay,papanPx)
      if(s<1f)skalaMuat=s}
     var kiri=Float.MAX_VALUE;var atas=Float.MAX_VALUE
     var kanan=-Float.MAX_VALUE;var bawah=-Float.MAX_VALUE
     for(i in setup.gfTeks.indices){
      val kotak=hasil.getBoundingBox(i)
      kiri=minOf(kiri,kotak.left);atas=minOf(atas,kotak.top)
      kanan=max(kanan,kotak.right);bawah=max(bawah,kotak.bottom)}
     if(kiri<=kanan&&atas<=bawah)
      batasGlyph=Rect(kiri,atas,kanan,bawah)})}}
}

/** Indikator scroll tipis di tepi kanan area sheet. Nilai
 * scroll dibaca di fase gambar sehingga scroll tidak
 * merekomposisi isi sheet. */
@Composable private fun BoxScope.IndikatorScrollSheet(
 gelap:Boolean,state:ScrollState){
 Canvas(Modifier.align(Alignment.CenterEnd)
  .padding(end=6.dp).fillMaxHeight().width(4.dp)){
  val maks=state.maxValue
  if(maks<=0||maks==Int.MAX_VALUE)return@Canvas
  val tinggi=size.height
  val thumb=(tinggi*tinggi/(tinggi+maks))
   .coerceAtLeast(24.dp.toPx()).coerceAtMost(tinggi)
  val y=(tinggi-thumb)*(state.value.toFloat()/maks)
  drawRoundRect(Color(0xFF94A3B8).copy(alpha=0.75f),
   Offset(0f,y),androidx.compose.ui.geometry.Size(
    size.width,thumb),
   androidx.compose.ui.geometry.CornerRadius(
    size.width/2f,size.width/2f))}}

/** Pudar tepi bawah sheet saat isi masih bisa digulir:
 * elemen yang terpotong setengah memudar masuk latar sheet,
 * bukan terpotong keras di atas bottombar (audit CI 152).
 * Nilai scroll dibaca fase gambar. */
@Composable private fun BoxScope.PudarBawahSheet(
 gelap:Boolean,state:ScrollState){
 val dasar=if(gelap)Color(0xFF0A1626) else Color(0xFFEDE7FB)
 Canvas(Modifier.align(Alignment.BottomCenter)
  .fillMaxWidth().height(44.dp)){
  val maks=state.maxValue
  if(maks<=0||maks==Int.MAX_VALUE)return@Canvas
  val sisa=(maks-state.value).toFloat()
  val alpha=(sisa/48.dp.toPx()).coerceIn(0f,1f)
  if(alpha<=0f)return@Canvas
  drawRect(Brush.verticalGradient(listOf(
   dasar.copy(alpha=0f),dasar.copy(alpha=alpha))))}}

@Composable private fun SegGridFoto(gelap:Boolean,
 opsi:List<Pair<String,String>>,aktif:String,
 enabled:Boolean=true,
 onPilih:(String)->Unit){
 val indeksAktif=opsi.indexOfFirst{it.first==aktif}.coerceAtLeast(0)
 val kurangi=LocalGerakKurangi.current
 val posisi=remember{Animatable(indeksAktif.toFloat())}
 val melar=remember{Animatable(1f)}
 LaunchedEffect(indeksAktif){
  if(kurangi){posisi.snapTo(indeksAktif.toFloat())
   melar.snapTo(1f)}
  else{
   launch{melar.animateTo(1.08f,pegasKritis(160))
    melar.animateTo(1f,pegasKritis(320))}
   posisi.animateTo(indeksAktif.toFloat(),pegasKritis(320))}}
 val tinggiSeg=maxOf(52.dp,
  (34f+15f*LocalDensity.current.fontScale).dp)
 BoxWithConstraints(Modifier.fillMaxWidth().height(tinggiSeg)
  .alpha(if(enabled)1f else 0.45f)
  .clip(RoundedCornerShape(SkyGlass.radius(gelap)))
  // Permukaan sel kaca bersama SkyGlass, opak penuh.
  .background(SkyGlass.permukaanSel(gelap))
  .border(1.dp,SkyGlass.tepiKartu(gelap),
   RoundedCornerShape(SkyGlass.radius(gelap))).padding(4.dp)){
  val lebarItem=maxWidth/opsi.size.coerceAtLeast(1) // Layout 102: maxWidth sudah di dalam padding 4dp
  Box(Modifier.width(lebarItem).fillMaxHeight()
   .graphicsLayer{
    translationX=posisi.value*lebarItem.toPx()
    scaleX=melar.value;transformOrigin=
     androidx.compose.ui.graphics.TransformOrigin(0.5f,0.5f)}
   .shadow(5.dp,RoundedCornerShape(
    (SkyGlass.radius(gelap)-4.dp).coerceAtLeast(8.dp)))
   .clip(RoundedCornerShape(
    (SkyGlass.radius(gelap)-4.dp).coerceAtLeast(8.dp)))
   .background(SkyGlass.brushTombolUtama(gelap))
   .border(1.dp,Color(0xFF94A3B8).copy(alpha=0.45f),
    RoundedCornerShape(
     (SkyGlass.radius(gelap)-4.dp).coerceAtLeast(8.dp))))
  Row(Modifier.fillMaxSize()){
   opsi.forEach{(k,l)->
    val sumber=remember(k){MutableInteractionSource()}
    Box(Modifier.weight(1f).fillMaxHeight()
     .tekanSkala(sumber,0.97f)
     .selectable(aktif==k,sumber,indication=null,
      role=Role.Tab,enabled=enabled){onPilih(k)}
     .semantics{contentDescription=l
      if(!enabled)disabled()},
     contentAlignment=Alignment.Center){
     val warna by androidx.compose.animation.animateColorAsState(
      if(aktif==k)androidx.compose.ui.graphics.Color.White
      else SkyGlass.redup(gelap),tween(durasiGerak(320)),
      label="pilTeks")
     Text(l,fontSize=(12.5f/
       LocalDensity.current.fontScale.coerceIn(1f,1.6f)).sp,
      lineHeight=18.sp,
      fontWeight=if(aktif==k)FontWeight.ExtraBold
       else FontWeight.Bold,maxLines=1,
      overflow=TextOverflow.Ellipsis,color=warna)}}}}}
 /**
 * Slider Grid Foto dengan callback dan rentang selalu segar lewat
 * rememberUpdatedState. Posisi diterapkan sejak sentuhan pertama
 * dan selama seret, bukan menunggu jari lepas.
 */
@Composable private fun SliderGridFoto(gelap:Boolean,label:String,
 nilai:Float,rentang:ClosedFloatingPointRange<Float>,satuan:String,
 aktif:Boolean=true,rapat:Boolean=false,
 langkahKhusus:Int?=null,deskripsi:String?=null,
 formatNilai:(Float)->String={it.toInt().toString()},
 id:String=label,
 onLepas:()->Unit={},
 onUbah:(Float)->Unit){
 val langkah=langkahKhusus?:((rentang.endInclusive-
  rentang.start)).toInt().coerceAtLeast(1)
 val ubahTerkini by rememberUpdatedState(onUbah)
 val nilaiTerkini by rememberUpdatedState(nilai)
 val rentangTerkini by rememberUpdatedState(rentang)
 val langkahTerkini by rememberUpdatedState(langkah)
 val aktifTerkini by rememberUpdatedState(aktif)
 val lepasTerkini by rememberUpdatedState(onLepas)
 var ukuran by remember{mutableStateOf(
  androidx.compose.ui.unit.IntSize.Zero)}
 // Nilai transien lokal mengikuti jari seketika tanpa menunggu
 // nilai induk kembali. Induk menerima langkah terkuantisasi
 // yang berubah saja dan penyimpanan didebounce di jalur IO.
 val transienState=remember(id){
  mutableStateOf<Float?>(null)}
 var transien by transienState
 var terkirimTerakhir by remember(id){
  mutableStateOf<Float?>(null)}
 val nilaiTampil=transien?:nilai
 @Composable fun Trek(modifier:Modifier){
  val densitas=LocalDensity.current
  Box(modifier.heightIn(min=48.dp)
   .onSizeChanged{ukuran=it}
   .semantics{
    contentDescription=deskripsi?:label
    if(!aktif)disabled()
    stateDescription=formatNilai(nilaiTampil)
    progressBarRangeInfo=
     androidx.compose.ui.semantics.ProgressBarRangeInfo(
      nilaiTampil,rentang,langkah)
    setProgress{target->
     if(!aktifTerkini)false else{
      val r=rentangTerkini
      var f=if(r.endInclusive>r.start)
       ((target-r.start)/(r.endInclusive-r.start))
        .coerceIn(0f,1f) else 0f
      if(langkahTerkini>0)
       f=kotlin.math.round(f*langkahTerkini)/langkahTerkini
      val baru=r.start+f*(r.endInclusive-r.start)
      transien=baru;ubahTerkini(baru)
      // Transien dibersihkan sesudah setProgress supaya nilai
      // induk (yang bisa terjepit) yang tampil, bukan basi.
      transien=null;terkirimTerakhir=null;true}}}
   .pointerInput(Unit){
    awaitEachGesture{
     val turun=awaitFirstDown(requireUnconsumed=false)
     fun terapkan(x:Float){
      if(ukuran.width<=0||!aktifTerkini)return
      val r=rentangTerkini
      // Jempol mengikuti jari kontinu tanpa lompatan langkah.
      // Induk hanya menerima nilai terkuantisasi yang berubah.
      val inset=with(densitas){11.dp.toPx()}
      val f=((x-inset)/(ukuran.width-2f*inset)
       .coerceAtLeast(1f)).coerceIn(0f,1f)
      transien=r.start+f*(r.endInclusive-r.start)
      var fq=f
      if(langkahTerkini>0)
       fq=kotlin.math.round(fq*langkahTerkini)/langkahTerkini
      val baru=r.start+fq*(r.endInclusive-r.start)
      if(terkirimTerakhir!=baru){
       terkirimTerakhir=baru;ubahTerkini(baru)}}
     // Nilai tampil seketika saat jari turun supaya ketuk dan
     // seret terasa langsung mengikuti jari, bukan menunggu
     // lepas. Arah tetap diputuskan sesudah touch slop: gerak
     // tegak berarti scroll sheet dan nilai awal dipulihkan
     // persis sebelum scroll mengambil alih.
     var mode="menunggu"
     var berubah=false
     val nilaiAwalSentuh=nilaiTerkini
     if(aktifTerkini){terapkan(turun.position.x);berubah=true}
     while(true){
      val peristiwa=awaitPointerEvent()
      val tertekan=peristiwa.changes.filter{it.pressed}
      if(tertekan.isEmpty())break
      val jari=tertekan.firstOrNull{it.id==turun.id}
       ?:break
      val posisi=jari.position
      if(mode=="menunggu"){
       val dx=posisi.x-turun.position.x
       val dy=posisi.y-turun.position.y
       if(maxOf(abs(dx),abs(dy))>
        viewConfiguration.touchSlop){
        if(abs(dy)>abs(dx)){
         mode="scroll"
         if(berubah){transien=nilaiAwalSentuh
          terkirimTerakhir=nilaiAwalSentuh
          ubahTerkini(nilaiAwalSentuh);berubah=false}
         break}
        mode="slider";terapkan(posisi.x);berubah=true
        tertekan.forEach{it.consume()}}
      }else if(mode=="slider"){
       terapkan(posisi.x);berubah=true
       tertekan.forEach{it.consume()}}}
     transien=null;terkirimTerakhir=null
     // Autosave flush saat jari lepas dari slider.
     if(berubah)lepasTerkini()}},
   contentAlignment=Alignment.CenterStart){
   val warnaAktif=SkyGlass.aksen(gelap)
    .copy(alpha=if(aktif)1f else 0.35f)
   Box(Modifier.fillMaxWidth().padding(horizontal=11.dp)
    .height(4.dp)
    .clip(RoundedCornerShape(999.dp))
    .background(SkyGlass.permukaanDalam(gelap)))
   Box(Modifier.fillMaxWidth().padding(horizontal=11.dp)
    .height(4.dp)
    .graphicsLayer{
     val kini=transienState.value?:nilai
     scaleX=(if(rentang.endInclusive>rentang.start)
      (kini-rentang.start)/
       (rentang.endInclusive-rentang.start) else 1f)
      .coerceIn(0.001f,1f)
     transformOrigin=
      androidx.compose.ui.graphics.TransformOrigin(0f,0.5f)}
    .clip(RoundedCornerShape(999.dp))
    .background(warnaAktif))
   Box(Modifier.graphicsLayer{
     val kini=transienState.value?:nilai
     val pecahan=(if(rentang.endInclusive>rentang.start)
      (kini-rentang.start)/
       (rentang.endInclusive-rentang.start) else 1f)
      .coerceIn(0f,1f)
     translationX=with(densitas){11.dp.toPx()}+
      pecahan*(ukuran.width-with(densitas){22.dp.toPx()})-
      with(densitas){11.dp.toPx()}}
    .size(18.dp).shadow(3.dp,RoundedCornerShape(999.dp))
    .clip(RoundedCornerShape(999.dp))
    .background(if(gelap)SkyGlass.PermukaanGelap else Color.White)
    .border(3.dp,if(aktif)SkyGlass.aksen(gelap) else SkyGlass.redup(gelap),
     RoundedCornerShape(999.dp)),contentAlignment=Alignment.Center){Box(Modifier.size(6.dp).clip(RoundedCornerShape(999.dp)).background(SkyGlass.aksen(gelap)))}}}
 if(rapat){
  Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
   .alpha(if(aktif)1f else 0.72f),
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.spacedBy(12.dp)){
   Text(label,color=SkyGlass.redup(gelap),fontSize=12.5.sp,
    lineHeight=18.sp,fontWeight=FontWeight.Bold,maxLines=1,
    overflow=TextOverflow.Ellipsis,
    modifier=Modifier.widthIn(min=64.dp))
   Trek(Modifier.weight(1f))
   Text("${formatNilai(nilaiTampil)}"+
    if(satuan.isNotEmpty())" $satuan" else "",
    color=SkyGlass.redup(gelap),fontSize=13.sp,lineHeight=18.sp,
    fontWeight=FontWeight.ExtraBold,maxLines=1,
    textAlign=androidx.compose.ui.text.style.TextAlign.End,
    style=TextStyle(fontFeatureSettings="tnum",
     fontFamily=FontPlusJakartaSans),
    modifier=Modifier.widthIn(min=42.dp))}
 }else{
  Column(Modifier.alpha(if(aktif)1f else 0.72f)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text(label,color=SkyGlass.redup(gelap),fontSize=12.5.sp,
     lineHeight=18.sp,fontWeight=FontWeight.Bold,maxLines=1,
     overflow=TextOverflow.Ellipsis,
     modifier=Modifier.weight(1f))
    Text("${formatNilai(nilaiTampil)}"+
     if(satuan.isNotEmpty())" $satuan" else "",
     color=SkyGlass.redup(gelap),fontSize=12.5.sp,lineHeight=18.sp,
     fontWeight=FontWeight.ExtraBold,
     textAlign=androidx.compose.ui.text.style.TextAlign.End,
     style=TextStyle(fontFeatureSettings="tnum",
      fontFamily=FontPlusJakartaSans),
     modifier=Modifier.widthIn(min=52.dp))}
   Trek(Modifier.fillMaxWidth())}}
}

/** Tepi kontras otomatis: teks terang bertepi gelap dan sebaliknya. */
fun warnaTepiOtomatis(hexTeks:String):Color{
 val c=warnaHex(hexTeks,Color.White)
 val lum=0.2126f*c.red+0.7152f*c.green+0.0722f*c.blue
 return if(lum>0.55f)SkyGlass.TintaFoto else Color.White}
fun namaWarna(hex:String):String=when(hex.lowercase()){
 "#ffffff"->"putih";"#e5e7eb"->"abu terang"
 "#9ca3af"->"abu";"#374151"->"abu gelap"
 "#050E1E"->"biru sangat gelap";"#f472b6"->"pink"
 "#f87171"->"merah muda";"#22d3ee"->"cyan"
 "#111111"->"hitam lembut";"#fecaca"->"pink terang"
 "#a3e635"->"hijau lime";"#facc15"->"kuning"
 "#7c3aed"->"ungu";"#0284c7"->"biru"
 "#000000"->"hitam";"#2dd4bf"->"mint";else->hex}

@Composable private fun PilihanWarna(gelap:Boolean,label:String,
 hex:String,aktif:Boolean=true,onPilih:(String)->Unit){
 // Bar warna spektrum tipis cincin putih dan titik cepat.
 val cepat=listOf("#ffffff","#000000","#2dd4bf","#facc15")
 var lebarBar by remember{mutableStateOf(1)}
 val densitasBar=LocalDensity.current
 val hsv=FloatArray(3)
 android.graphics.Color.colorToHSV(
  warnaHex(hex,Color.White).toArgb(),hsv)
 val pecahanHex=(hsv[0]/360f).coerceIn(0f,1f)
 // Pecahan bar adalah state utama posisi thumb: hue 360 di
 // ujung kanan dan hue 0 di ujung kiri menghasilkan hex merah
 // yang sama sehingga menurunkan posisi dari hex membuat
 // thumb melompat ke kiri saat seretan mencapai ujung kanan.
 // Hex yang berubah bukan dari seretan bar ini (titik cepat
 // atau dari luar) menyinkronkan ulang pecahan dari hex baru
 // supaya state bar tidak basi.
 var pecahanBar by remember{mutableFloatStateOf(pecahanHex)}
 var hexDariBar by remember{mutableStateOf<String?>(null)}
 val hexTerkini by rememberUpdatedState(hex)
 LaunchedEffect(hex){
  // Efek hex lama yang baru berjalan sesudah seretan cepat
  // menghasilkan hex lebih baru tidak boleh menimpa posisi
  // thumb terbaru dengan pecahan hex lama itu.
  if(hexTerkini.equals(hex,true)&&
   !hex.equals(hexDariBar,true)){
   pecahanBar=pecahanHex;hexDariBar=null}}
 fun pilihDi(x:Float){
  if(!aktif||lebarBar<=0)return
  val f=(x/lebarBar).coerceIn(0f,1f)
  val argb=android.graphics.Color.HSVToColor(
   floatArrayOf(f*360f,0.85f,1f))
  val hexBaru="#%06X".format(argb and 0xFFFFFF)
  pecahanBar=f;hexDariBar=hexBaru
  onPilih(hexBaru)}
 Column(Modifier.alpha(if(aktif)1f else 0.72f),
  verticalArrangement=Arrangement.spacedBy(14.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Text(label,color=SkyGlass.redup(gelap),fontSize=12.5.sp,
    lineHeight=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.weight(1f))
   cepat.forEach{w->
    val sumber=remember(w){MutableInteractionSource()}
    Box(Modifier.size(48.dp).tekanSkala(sumber,0.92f)
     .selectable(hex.equals(w,true),sumber,indication=null,
      role=Role.RadioButton,enabled=aktif){onPilih(w)}
     .semantics{contentDescription=label+" "+namaWarna(w)
      selected=hex.equals(w,true);if(!aktif)disabled()},
     contentAlignment=Alignment.Center){
     Box(Modifier.size(22.dp).clip(RoundedCornerShape(999.dp))
      .background(warnaHex(w))
      .border(if(hex.equals(w,true))2.dp else if(w.equals("#ffffff",true))1.5.dp else 1.dp,
       if(w.equals("#ffffff",true))Color(0xFF526987) else if(hex.equals(w,true))Color.White
       else SkyGlass.tepiKartu(gelap),RoundedCornerShape(999.dp)))}}}
  Box(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=11.dp)
   .onSizeChanged{lebarBar=it.width}
   .semantics{contentDescription=label
    stateDescription=namaWarna(hex);if(!aktif)disabled()}
   .pointerInput(aktif){
    awaitEachGesture{
     // Warna tampil seketika saat jari turun seperti slider.
     // Seret tegak menggulir sheet dan warna awal dipulihkan
     // persis; seret mendatar memilih warna mengikuti jari.
     val turun=awaitFirstDown(requireUnconsumed=false)
     var modeWarna="menunggu"
     val hexAwalSentuh=hexTerkini
     val pecahanAwalSentuh=pecahanBar
     pilihDi(turun.position.x)
     while(true){
      val e=awaitPointerEvent()
      val tkn=e.changes.filter{it.pressed}
      if(tkn.isEmpty())break
      val jariW=tkn.firstOrNull{it.id==turun.id}?:break
      val posisi=jariW.position
      if(modeWarna=="menunggu"){
       val dx=posisi.x-turun.position.x
       val dy=posisi.y-turun.position.y
       if(maxOf(abs(dx),abs(dy))>viewConfiguration.touchSlop){
        if(abs(dy)>abs(dx)){
         pecahanBar=pecahanAwalSentuh;hexDariBar=null
         onPilih(hexAwalSentuh);break}
        modeWarna="warna";pilihDi(posisi.x)
        tkn.forEach{it.consume()}}
      }else{pilihDi(posisi.x);tkn.forEach{it.consume()}}}}},
   contentAlignment=Alignment.CenterStart){
   Box(Modifier.fillMaxWidth().height(8.dp)
    .clip(RoundedCornerShape(999.dp))
    .background(Brush.horizontalGradient(SkyGlass.SpektrumGridFoto)))
   Box(Modifier.graphicsLayer{
     translationX=pecahanBar*(lebarBar-
      with(densitasBar){22.dp.toPx()})}
    .size(22.dp).shadow(3.dp,RoundedCornerShape(999.dp))
    .clip(RoundedCornerShape(999.dp))
    .background(warnaHex(hex,Color.White))
    .border(2.5.dp,if(hex.equals("#ffffff",true))Color(0xFF526987) else Color.White,RoundedCornerShape(999.dp)))}}
}


@Composable private fun SheetFoto(gelap:Boolean,jumlah:Int,
 terpilih:Int,sel:Sel?,sibuk:Boolean=false,
 onGanti:()->Unit,onTambah:()->Unit,
 onHapus:()->Unit,onBalikUrutan:()->Unit,
 onHapusSemua:()->Unit,onTransform:(Sel)->Unit){
 val aktif=terpilih in 0 until jumlah&&sel!=null&&!sibuk
 val warnaBahaya=SkyGlass.bahaya(gelap)
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),
  verticalAlignment=Alignment.CenterVertically){
  Box(Modifier.size(8.dp).clip(RoundedCornerShape(999.dp))
   .background(SkyGlass.aksen(gelap)))
  Spacer(Modifier.width(8.dp))
  Text(if(terpilih in 0 until jumlah&&sel!=null)
   "Foto ${terpilih+1} terpilih" else "Pilih foto",
   color=SkyGlass.teks(gelap),fontSize=13.sp,
   fontWeight=FontWeight.ExtraBold)}
 Row(Modifier.fillMaxWidth(),
  horizontalArrangement=Arrangement.SpaceEvenly){
  @Composable fun Aksi(label:String,jenis:JenisIkonGF,
   bahaya:Boolean=false,enabled:Boolean=true,aksi:()->Unit){
   val sumber=remember(label){MutableInteractionSource()}
   val warnaIkon=if(bahaya)warnaBahaya
    else SkyGlass.aksen(gelap)
   // Seluruh kolom ikon+label adalah target, minimal 48dp.
   Column(horizontalAlignment=Alignment.CenterHorizontally,
    modifier=Modifier.widthIn(min=64.dp)
     .alpha(if(enabled)1f else if(bahaya)0.8f else 0.72f)
     .tekanSkala(sumber,0.96f)
     .clickable(sumber,indication=null,enabled=enabled){aksi()}
     .padding(vertical=6.dp)
     .semantics{contentDescription=label
      if(!enabled)disabled()}) {
    // C Minimal Dot: tanpa lingkaran, ikon garis ramping
    // berdiri sendiri di atas permukaan sheet.
    IkonGF(jenis,warnaIkon,26.dp)
    Spacer(Modifier.height(4.dp))
    Text(label.substringBefore(" foto"),
     color=if(bahaya)warnaBahaya else SkyGlass.teks(gelap),
     fontSize=12.sp,fontWeight=FontWeight.ExtraBold)}}
  Aksi("Ganti foto",JenisIkonGF.GANTI,enabled=aktif){onGanti()}
  Aksi("Tambah foto",JenisIkonGF.TAMBAH,
   enabled=jumlah<10&&!sibuk){onTambah()}
  Aksi("Hapus foto",JenisIkonGF.HAPUS,bahaya=true,
   enabled=aktif){onHapus()}}
 HorizontalDivider(color=SkyGlass.tepiKartu(gelap))
 Row(Modifier.fillMaxWidth().heightIn(min=56.dp)
  .clip(RoundedCornerShape(SkyGlass.radius(gelap)))
  .background(SkyGlass.permukaanSel(gelap))
  .border(1.dp,SkyGlass.tepiKartu(gelap),
   RoundedCornerShape(SkyGlass.radius(gelap))).padding(4.dp),
  horizontalArrangement=Arrangement.spacedBy(12.dp)){
  @Composable fun RowScope.Transform(label:String,
   jenis:JenisIkonGF,aktifTombol:Boolean=false,
   aksi:()->Unit){
   val sumber=remember(label){MutableInteractionSource()}
   Column(Modifier.weight(1f).fillMaxHeight()
    .alpha(if(aktif)1f else 0.4f)
    .clip(RoundedCornerShape(
     (SkyGlass.radius(gelap)-4.dp).coerceAtLeast(8.dp)))
    .background(if(aktifTombol)warnaOpakBlend(
     SkyGlass.aksen(gelap).copy(alpha=0.18f),
     SkyGlass.bidangGrid(gelap))
     else Color.Transparent)
    .tekanSkala(sumber,0.97f)
    .clickable(sumber,indication=null,enabled=aktif){aksi()}
    .semantics{contentDescription=label;selected=aktifTombol
     if(!aktif)disabled()},
    horizontalAlignment=Alignment.CenterHorizontally,
    verticalArrangement=Arrangement.Center){
    IkonGF(jenis,if(aktifTombol)SkyGlass.aksen(gelap)
     else SkyGlass.teks(gelap).copy(alpha=0.85f),22.dp)
    Text(label,color=SkyGlass.teks(gelap),fontSize=11.sp,
     lineHeight=13.sp,fontWeight=FontWeight.Bold,maxLines=1,
     overflow=TextOverflow.Ellipsis)}}
  Transform("Putar Kiri",JenisIkonGF.PUTAR_KIRI){
   sel?.let{onTransform(it.copy(
    rotasi=snapRotasi(it.rotasi-90f)))}}
  Transform("Putar Kanan",JenisIkonGF.PUTAR_KANAN){
   sel?.let{onTransform(it.copy(
    rotasi=snapRotasi(it.rotasi+90f)))}}
  Transform("Balik H",JenisIkonGF.BALIK_H,sel?.balikH==true){
   sel?.let{onTransform(it.copy(balikH=!it.balikH))}}
  Transform("Balik V",JenisIkonGF.BALIK_V,sel?.balikV==true){
   sel?.let{onTransform(it.copy(balikV=!it.balikV))}}}
 // Reset transformasi foto terpilih, sama dengan ketuk dua
 // jari dua kali: Pas tanpa skala/geser/rotasi/balik.
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
  .alpha(if(aktif)1f else 0.4f)
  .clip(RoundedCornerShape(SkyGlass.radius(gelap)))
  .background(SkyGlass.permukaanSel(gelap))
  .border(1.dp,SkyGlass.tepiKartu(gelap),
   RoundedCornerShape(SkyGlass.radius(gelap)))
  .clickable(enabled=aktif){onTransform(Sel(penuh=false))}
  .padding(horizontal=12.dp)
  .semantics{contentDescription=
   "Reset transformasi foto terpilih"
   if(!aktif)disabled()},
  verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(22.dp)){
  IkonGF(JenisIkonGF.RESET,SkyGlass.aksen(gelap),20.dp)
  Text("Reset Transformasi",color=SkyGlass.teks(gelap),
   fontSize=13.sp,fontWeight=FontWeight.ExtraBold)}
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),
  verticalAlignment=Alignment.CenterVertically){
  val bisaBalik=jumlah>=2&&!sibuk
  Box(Modifier.weight(1f).heightIn(min=48.dp)
   .alpha(if(bisaBalik)1f else 0.4f)
   .clickable(enabled=bisaBalik){onBalikUrutan()}
   .semantics{contentDescription="Balik urutan foto"
    if(!bisaBalik)disabled()},
   contentAlignment=Alignment.CenterStart){
   Text("Balik Urutan",color=SkyGlass.teks(gelap),
    fontSize=12.5.sp,fontWeight=FontWeight.ExtraBold)}
  val bisaHapusSemua=jumlah>0&&!sibuk
  Box(Modifier.heightIn(min=48.dp)
   .alpha(if(bisaHapusSemua)1f else 0.4f)
   .clickable(enabled=bisaHapusSemua){onHapusSemua()}
   .padding(horizontal=8.dp)
   .semantics{contentDescription="Hapus semua foto"
    if(!bisaHapusSemua)disabled()},
   contentAlignment=Alignment.Center){
   Text("Hapus Semua",color=warnaBahaya,
    fontSize=12.5.sp,fontWeight=FontWeight.ExtraBold)}}}

@Composable private fun ColumnScope.SheetTata(
 gelap:Boolean,jumlah:Int,pola:Pola,
 setup:Pengaturan,sub:String,ubahSub:(String)->Unit,
 terpilih:Int,selTerpilih:Sel?,
 sibuk:Boolean=false,scrollStates:Map<String,ScrollState>,
 koneksiSeret:NestedScrollConnection,
 onPola:(Pola)->Unit,onSetup:(Pengaturan)->Unit,
 onFlush:()->Unit={},
 onGanti:()->Unit,onTambah:()->Unit,onHapus:()->Unit,
 onBalikUrutan:()->Unit,onHapusSemua:()->Unit,
 onTransform:(Sel)->Unit){
 // Seg Pola/Jarak/Sudut v5.12 di luar area scroll.
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
  .background(if(gelap)Color(0xFF081426) else Color.White).padding(3.dp),
  horizontalArrangement=Arrangement.spacedBy(2.dp)){
  listOf("foto" to "Foto","pola" to "Pola","jarak" to "Jarak","sudut" to "Sudut").forEach{(k,l)->
   val aktifSeg=sub==k
   val sumberSeg=remember(k){MutableInteractionSource()}
   val latarSeg by animateColorAsState(
    if(aktifSeg)SkyGlass.aksen(gelap) else Color.Transparent,
    tween(durasiGerak(200)),label="segTata")
   val warnaSeg by animateColorAsState(
    if(aktifSeg)SkyGlass.diAksen(gelap) else SkyGlass.redup(gelap),
    tween(durasiGerak(200)),label="segTataTeks")
   Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(999.dp))
    .background(latarSeg)
    .tekanSkala(sumberSeg,0.97f)
    .selectable(aktifSeg,sumberSeg,indication=null,
     role=Role.Tab,enabled=!sibuk){ubahSub(k)}
    .semantics{contentDescription=l;selected=aktifSeg
     if(sibuk)disabled()},
    contentAlignment=Alignment.Center){
    Text(l,color=warnaSeg,
     fontSize=12.5.sp,fontWeight=FontWeight.Bold,maxLines=1)}}}
 Spacer(Modifier.height(4.dp))
 val urutanSub=listOf("foto","pola","jarak","sudut")
 val geserSubPx=with(LocalDensity.current){8.dp.roundToPx()}
 // Berganti berurutan seperti tab sheet: isi lama memudar
 // keluar 70ms lebih dulu dan isi baru masuk sesudahnya
 // selama 170ms supaya dua isi subtab tidak tampil dobel
 // bertumpukan dan pergantian tidak terasa ribet.
 val specSubKeluar=tween<Float>(durasiGerak(120))
 val specSubMasuk=tween<Float>(durasiGerak(200))
 val specSubGeserKeluar=tween<IntOffset>(durasiGerak(120))
 val specSubGeserMasuk=tween<IntOffset>(durasiGerak(200))
 AnimatedContent(sub,Modifier.weight(1f),transitionSpec={
  val arah=if(urutanSub.indexOf(targetState)>=
   urutanSub.indexOf(initialState))1 else -1
  ContentTransform(
   targetContentEnter=fadeIn(specSubMasuk)+
    slideInHorizontally(specSubGeserMasuk){arah*geserSubPx},
   initialContentExit=fadeOut(specSubKeluar)+
    slideOutHorizontally(specSubGeserKeluar){-arah*geserSubPx},
   sizeTransform=null)},label="subTata"){subKini->
 val scrollState=scrollStates[subKini]
  ?:scrollStates.getValue("foto")
 Box(Modifier.fillMaxSize()){
 Column(Modifier.fillMaxSize()
  .nestedScroll(koneksiSeret)
  .verticalScroll(scrollState)
  .padding(end=16.dp,bottom=16.dp),
  verticalArrangement=Arrangement.spacedBy(12.dp)){
 when(subKini){
 "foto"->SheetFoto(gelap,jumlah,terpilih,selTerpilih,sibuk,
  onGanti,onTambah,onHapus,onBalikUrutan,
  onHapusSemua,onTransform)
 "pola"->{
  val favorit=setup.polaFavorit(jumlah)
  val kustomFavorit=setup.polaKustomFavorit(jumlah)
  // Thumbnail mencerminkan gap, pad, sudut, dan warna latar
  // yang sedang aktif. Semua pola tampil tanpa scroll dalam
  // (maksimal dua baris) dan indikator scroll sheet di kanan.
  polaUntuk(jumlah).chunked(4).forEach{barisPola->
   Row(Modifier.fillMaxWidth(),
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    barisPola.forEach{p->
     val adalahFavorit=if(p.kunci=="custom")kustomFavorit
      else favorit==p.kunci&&!kustomFavorit
     // Kartu luar pola tegas 4dp atas pilihan Mas 2026-12-19
     // menggantikan RadiusKartu 12dp hanya di kartu pola ini.
     Column(Modifier.weight(1f)
      .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
      .clip(RoundedCornerShape(16.dp))
      .then(if(pola==p)Modifier.background(warnaOpakBlend(
       SkyGlass.aksen(gelap).copy(alpha=0.12f),
       SkyGlass.bidangGridDalam(gelap)))
       else Modifier.background(
        SkyGlass.permukaanSel(gelap)))
      .border(if(pola==p)1.5.dp else 1.dp,
       if(pola==p)SkyGlass.aksen(gelap)
       else SkyGlass.tepiKartu(gelap),
       RoundedCornerShape(16.dp))
      .clickable(enabled=!sibuk){onPola(p)}
      .padding(6.dp)
      .semantics{contentDescription=p.nama+
       if(adalahFavorit)" (favorit)" else ""
       selected=pola==p;if(sibuk)disabled()},
      horizontalAlignment=Alignment.CenterHorizontally){
      Box(Modifier.fillMaxWidth().height(56.dp)){
       // Thumbnail pola: sel outline tegas bersudut kecil
       // tanpa lingkaran lencana. Radius lama 5dp membuat sel
       // kecil terlihat bulat bulat dan bentuk polanya hilang,
       // jadi radius dibatasi 2dp dan paling besar 12 persen
       // sisi terpendek sel tanpa mengubah susunan enam kolom.
       Canvas(Modifier.fillMaxSize()){
        val garisThumb=1.4.dp.toPx()
        selPola(p,setup.gfKolomKustom,setup.gfBarisKustom,
         setup.gfGap,setup.gfPad).forEach{sel->
         val inset=garisThumb/2f+1.dp.toPx()
         val w=(sel.w*size.width-2f*inset).coerceAtLeast(1f)
         val h=(sel.h*size.height-2f*inset).coerceAtLeast(1f)
         val r=minOf(2.dp.toPx(),minOf(w,h)*0.12f)
          .coerceAtLeast(0f)
         val sudut=androidx.compose.ui.geometry
          .CornerRadius(r,r)
         val posisi=Offset(sel.x*size.width+inset,
          sel.y*size.height+inset)
         val ukuranSel=androidx.compose.ui.geometry.Size(w,h)
         drawRoundRect(
          if(pola==p)SkyGlass.aksen(gelap)
          else if(gelap)Color(0xFF1D3A56) else Color(0xFF8FB4DE),
          posisi,ukuranSel,sudut)}}
       // Lencana beralas lingkaran opak supaya centang dan
       // bintang tidak menimpa garis sel ikon pola dan tetap
       // terbaca tegas di kedua tema.
       if(adalahFavorit)Box(
        Modifier.align(Alignment.TopStart).size(18.dp)
         .clip(RoundedCornerShape(999.dp))
         .background(SkyGlass.bidangGridDalam(gelap))
         .border(1.dp,SkyGlass.aksen(gelap),
          RoundedCornerShape(999.dp)),
        contentAlignment=Alignment.Center){
        IkonGF(JenisIkonGF.BINTANG,
         SkyGlass.aksen(gelap),12.dp)}
       if(pola==p)Box(Modifier.align(Alignment.TopEnd)
        .size(18.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(SkyGlass.bidangGridDalam(gelap))
        .border(1.dp,SkyGlass.aksen(gelap),
         RoundedCornerShape(999.dp)),
        contentAlignment=Alignment.Center){
        IkonGF(JenisIkonGF.CENTANG,
         SkyGlass.aksen(gelap),12.dp)}}
      Text(p.nama,color=if(pola==p)SkyGlass.aksen(gelap)
       else SkyGlass.redup(gelap),fontSize=10.sp,lineHeight=14.sp,
       fontWeight=FontWeight.SemiBold,maxLines=1,
       overflow=TextOverflow.Ellipsis,
       modifier=Modifier.padding(top=4.dp))
}}
    repeat(4-barisPola.size){
     Spacer(Modifier.weight(1f))}}}
  SliderGridFoto(gelap,"Jarak",setup.gfGap.toFloat(),
   0f..16f,"px",aktif=!sibuk,rapat=true,onLepas=onFlush){
   onSetup(setup.copy(gfGap=it.toInt()))}
  SliderGridFoto(gelap,"Sudut",radiusEfektif(setup).toFloat(),
   0f..60f,"px",aktif=!sibuk,rapat=true,onLepas=onFlush){
   onSetup(setup.copy(gfRadius=it.toInt(),gfTepiBulat=false))}
  if(pola.kunci=="custom"){
   val rentangK=rentangKolomKustom(jumlah)
   val rentangB=rentangBarisKustom(jumlah)
   Text("Bentuk ${setup.gfKolomKustom} kolom × "+
    "${setup.gfBarisKustom} baris untuk $jumlah foto",
    color=SkyGlass.redup(gelap),fontSize=12.sp,
    lineHeight=17.sp,fontWeight=FontWeight.SemiBold)
   Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
    Column(Modifier.weight(1f)){
     SliderGridFoto(gelap,"Kolom (Kustom)",
      setup.gfKolomKustom.toFloat(),
      rentangK.first.toFloat()..rentangK.last.toFloat(),"",
      aktif=!sibuk&&rentangK.first<rentangK.last,
      langkahKhusus=(rentangK.last-rentangK.first)
       .coerceAtLeast(1),onLepas=onFlush){
      val (k,b)=bentukKolomKustom(jumlah,it.roundToInt())
      onSetup(setup.copy(gfKolomKustom=k,gfBarisKustom=b))}}
    Column(Modifier.weight(1f)){
     SliderGridFoto(gelap,"Baris (Kustom)",
      setup.gfBarisKustom.toFloat(),
      rentangB.first.toFloat()..rentangB.last.toFloat(),"",
      aktif=!sibuk&&rentangB.first<rentangB.last,
      langkahKhusus=(rentangB.last-rentangB.first)
       .coerceAtLeast(1),onLepas=onFlush){
      val (k,b)=bentukBarisKustom(jumlah,it.roundToInt())
      onSetup(setup.copy(gfKolomKustom=k,gfBarisKustom=b))}}}}}
 "jarak"->{
  SliderGridFoto(gelap,"Jarak antar foto",setup.gfGap.toFloat(),
   0f..16f,"px",aktif=!sibuk,onLepas=onFlush){
   onSetup(setup.copy(gfGap=it.toInt()))}
  SliderGridFoto(gelap,"Margin tepi",setup.gfPad.toFloat(),
   0f..16f,"px",aktif=!sibuk,onLepas=onFlush){
   onSetup(setup.copy(gfPad=it.toInt()))}}
 else->{
  // Slider menunjukkan radius efektif: Bulat selalu 24px.
  // Menggeser slider beralih ke Lurus dengan nilai itu.
  SliderGridFoto(gelap,
   if(setup.gfTepiBulat)"Sudut membulat (Bulat)"
   else "Sudut membulat",
   radiusEfektif(setup).toFloat(),
   0f..60f,"px",aktif=!sibuk,id="sudut-membulat",onLepas=onFlush){
   onSetup(setup.copy(gfRadius=it.toInt(),
    gfTepiBulat=false))}
  Text("Tepi foto",color=SkyGlass.teks(gelap),fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)
  SegGridFoto(gelap,listOf("bulat" to "Bulat","lurus" to "Lurus"),
   if(setup.gfTepiBulat)"bulat" else "lurus",
   enabled=!sibuk){
   onSetup(setup.copy(gfTepiBulat=it=="bulat"))}
  PilihanWarna(gelap,"Warna latar papan",setup.gfBg,
   aktif=!sibuk){onSetup(setup.copy(gfBg=it))}}}}
 PudarBawahSheet(gelap,scrollState)
 IndikatorScrollSheet(gelap,scrollState)}}}

@Composable private fun ColumnScope.SheetTeks(
 gelap:Boolean,setup:Pengaturan,
 teksX:Float,teksY:Float,
 sub:String,ubahSub:(String)->Unit,
 sibuk:Boolean=false,scrollStates:Map<String,ScrollState>,
 koneksiSeret:NestedScrollConnection,
 onSetup:(Pengaturan)->Unit,onFlush:()->Unit={},
 onPosisi:(Float,Float)->Unit,onBebas:()->Unit={}){
 Row(Modifier.fillMaxWidth()
  .padding(end=16.dp).graphicsLayer{alpha=if(sibuk)0.72f else 1f},
  verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(14.dp)){
  Box(Modifier.weight(1f)){
   BidangTeksBallerWorks(setup.gfTeks,
    {onSetup(setup.copy(gfTeks=potongGrapheme(it,40)))},gelap,
    Modifier.fillMaxWidth(),
    placeholder="Tulis teks…",tinggi=48.dp,radius=999.dp,
    ukuranFont=13.sp,deskripsi="Isi teks")
   if(sibuk)Box(Modifier.matchParentSize().telanGestur()
    .clearAndSetSemantics{contentDescription="Isi teks"
     disabled()})}
  @Composable fun Stepper(label:String,jenis:JenisIkonGF,
   delta:Float){
   val sumber=remember(label){MutableInteractionSource()}
   val bisa=!sibuk&&((delta<0&&setup.gfTeksUkuran>UKURAN_TEKS_MIN)||
    (delta>0&&setup.gfTeksUkuran<UKURAN_TEKS_MAX))
   Box(Modifier.size(48.dp)
    .alpha(if(bisa)1f else 0.45f)
    .shadow(4.dp,RoundedCornerShape(999.dp))
    .clip(RoundedCornerShape(999.dp))
    .background(if(gelap)SkyGlass.OrbKacaGridFotoBrush
     else SkyGlass.permukaanSel(gelap))
    .border(1.dp,(if(gelap)SkyGlass.aksen(gelap) else SkyGlass.redup(gelap)).copy(alpha=0.7f),
     RoundedCornerShape(999.dp))
    .tekanSkala(sumber,0.94f)
    .clickable(sumber,indication=null,enabled=bisa){
     onSetup(setup.copy(gfTeksUkuran=
      kuantisasiUkuranTeks(setup.gfTeksUkuran+delta)))
     onFlush()}
    .semantics{contentDescription=label;if(!bisa)disabled()},
    contentAlignment=Alignment.Center){
    IkonGF(jenis,if(gelap)SkyGlass.aksen(gelap) else SkyGlass.teks(gelap),18.dp)}}
  Stepper("Kurangi ukuran teks",JenisIkonGF.KURANG,-1f)
  Text(formatUkuranTeks(setup.gfTeksUkuran),
   color=if(gelap)SkyGlass.aksen(gelap) else SkyGlass.teks(gelap),fontSize=15.sp,lineHeight=19.sp,
   fontWeight=FontWeight.ExtraBold,
   modifier=Modifier.widthIn(min=30.dp)
    .semantics{contentDescription=
     "Ukuran teks ${formatUkuranTeks(setup.gfTeksUkuran)}"},
   textAlign=androidx.compose.ui.text.style.TextAlign.Center,
   style=TextStyle(fontFeatureSettings="tnum",
    fontFamily=FontPlusJakartaSans))
  Stepper("Tambah ukuran teks",JenisIkonGF.TAMBAH,1f)}
 // Tab hanya navigasi: memilih Posisi tidak mengubah
 // gfTeksGaya dan saklar tepi/bayangan/latar tetap lengket.
 // Layout J: tanpa subtab, semua setup teks satu panel.
 val urutanSub=listOf("warna","tepi","bayangan","posisi")
 val geserSubPx=with(LocalDensity.current){8.dp.roundToPx()}
 // Berganti berurutan seperti tab sheet: isi lama memudar
 // keluar 70ms lebih dulu dan isi baru masuk sesudahnya
 // selama 170ms supaya dua isi subtab tidak tampil dobel
 // bertumpukan dan pergantian tidak terasa ribet.
 val specSubKeluar=tween<Float>(durasiGerak(120))
 val specSubMasuk=tween<Float>(durasiGerak(200))
 val specSubGeserKeluar=tween<IntOffset>(durasiGerak(120))
 val specSubGeserMasuk=tween<IntOffset>(durasiGerak(200))
 @Composable fun BarisSaklar(label:String,nyala:Boolean,
  ubah:(Boolean)->Unit){
  Row(verticalAlignment=Alignment.CenterVertically,
   modifier=Modifier.graphicsLayer{alpha=if(sibuk)0.72f else 1f}){
   Text(label,color=SkyGlass.teks(gelap),fontSize=13.sp,
    lineHeight=18.sp,fontWeight=FontWeight.SemiBold,
    modifier=Modifier.weight(1f))
   Box{
    SaklarBallerWorks(nyala,gelap,label,setup.getar,ubah)
    if(sibuk)Box(Modifier.matchParentSize().telanGestur()
     .clearAndSetSemantics{contentDescription=label
      disabled()})}}}
 // Seg tetap Warna/Tepi/Bayang/Posisi di luar scroll: jalan
 // balik selalu terlihat, indikator subtab terpisah dari
 // saklar efek di pil konten Warna.
 Row(Modifier.fillMaxWidth().padding(end=16.dp)
  .clip(RoundedCornerShape(999.dp))
  .background(if(gelap)Color(0xFF081426) else Color.White)
  .padding(3.dp),
  horizontalArrangement=Arrangement.spacedBy(2.dp)){
  listOf("warna" to "Warna","tepi" to "Tepi",
   "bayangan" to "Bayang","posisi" to "Posisi").forEach{(k,l)->
   val aktifSeg=sub==k
   val sumberSeg=remember(k){MutableInteractionSource()}
   Box(Modifier.weight(1f).heightIn(min=48.dp)
    .clip(RoundedCornerShape(999.dp))
    .background(if(aktifSeg)SkyGlass.aksen(gelap)
     else Color.Transparent)
    .tekanSkala(sumberSeg,0.97f)
    .selectable(aktifSeg,sumberSeg,indication=null,
     role=Role.Tab,enabled=!sibuk){ubahSub(k)}
    .semantics{contentDescription="Setup teks "+l
     selected=aktifSeg;if(sibuk)disabled()},
    contentAlignment=Alignment.Center){
    Text(l,color=if(aktifSeg)SkyGlass.diAksen(gelap)
     else SkyGlass.redup(gelap),fontSize=12.5.sp,
     fontWeight=FontWeight.Bold,maxLines=1)}}}
 Spacer(Modifier.height(4.dp))
 AnimatedContent(sub,Modifier.weight(1f),transitionSpec={
  val arah=if(urutanSub.indexOf(targetState)>=
   urutanSub.indexOf(initialState))1 else -1
  ContentTransform(
   targetContentEnter=fadeIn(specSubMasuk)+
    slideInHorizontally(specSubGeserMasuk){arah*geserSubPx},
   initialContentExit=fadeOut(specSubKeluar)+
    slideOutHorizontally(specSubGeserKeluar){-arah*geserSubPx},
   sizeTransform=null)},label="subTeks"){subKini->
 val scrollState=scrollStates[subKini]
  ?:scrollStates.getValue("warna")
 Box(Modifier.fillMaxSize()){
 Column(Modifier.fillMaxSize()
  .nestedScroll(koneksiSeret)
  .verticalScroll(scrollState)
  .padding(end=16.dp,bottom=32.dp),
  verticalArrangement=Arrangement.spacedBy(12.dp)){
 when(subKini){
 "warna"->{
  // Makna pil Warna: warna huruf dan latar teks saja.
  // Tepi dan bayangan diatur saklarnya sendiri dan tidak
  // berubah dari tab ini.
  PilihanWarna(gelap,"Warna huruf",setup.gfTeksWarna,
   aktif=!sibuk){onSetup(setup.copy(gfTeksWarna=it))}
  Row(Modifier.fillMaxWidth(),
   horizontalArrangement=Arrangement.spacedBy(12.dp)){
   @Composable fun RowScope.PilSetup(label:String,
    jenis:JenisIkonGF,nyala:Boolean,aksi:()->Unit){
    val sumber=remember(label){MutableInteractionSource()}
    Row(Modifier.weight(1f).heightIn(min=48.dp)
     .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
     .clip(RoundedCornerShape(999.dp))
     .background(if(nyala)SolidColor(SkyGlass.aksen(gelap))
      else if(gelap)SkyGlass.OrbKacaGridFotoBrush
      else SkyGlass.permukaanSel(gelap))
     .border(1.dp,(if(gelap)SkyGlass.aksen(gelap) else SkyGlass.redup(gelap)).copy(alpha=0.7f),
      RoundedCornerShape(999.dp))
     .tekanSkala(sumber,0.97f)
     .clickable(sumber,indication=null,enabled=!sibuk){aksi()}
     .semantics{contentDescription="Setup "+label
      selected=nyala;if(sibuk)disabled()},
     verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.Center){
     IkonGF(jenis,if(nyala)SkyGlass.diAksen(gelap)
      else if(gelap)SkyGlass.aksen(gelap) else SkyGlass.teks(gelap),17.dp)
     Spacer(Modifier.width(5.dp))
     Text(label,color=if(nyala)SkyGlass.diAksen(gelap)
      else SkyGlass.teks(gelap),fontSize=12.5.sp,
      fontWeight=FontWeight.ExtraBold,maxLines=1)}}
   PilSetup("Tepi",JenisIkonGF.TEPI,setup.gfTepiOn){
    onSetup(setup.denganSaklarTeks(tepi=!setup.gfTepiOn))}
   PilSetup("Bayang",JenisIkonGF.BAYANG,setup.gfBayanganOn){
    onSetup(setup.denganSaklarTeks(bayangan=!setup.gfBayanganOn))}
   PilSetup("Posisi",JenisIkonGF.POSISI,sub=="posisi"){
    ubahSub("posisi")}}
  BarisSaklar("Latar teks",setup.gfLatarOn){
   onSetup(setup.denganSaklarTeks(latar=it))}
  PilihanWarna(gelap,"Warna latar teks",
   setup.gfLatarWarna,aktif=!sibuk&&setup.gfLatarOn){
   onSetup(setup.copy(gfLatarWarna=it))}}
 "tepi"->{
  BarisSaklar("Tepi teks",setup.gfTepiOn){
   onSetup(setup.denganSaklarTeks(tepi=it))}
  Text("Warna tepi menyesuaikan kontras huruf otomatis.",
   color=SkyGlass.redup(gelap),fontSize=12.sp,
   lineHeight=17.sp,fontWeight=FontWeight.SemiBold)
  SliderGridFoto(gelap,"Tebal tepi",setup.gfTepiTebal.toFloat(),
   6f..30f,"",aktif=!sibuk&&setup.gfTepiOn,rapat=true,
   onLepas=onFlush){
   onSetup(setup.copy(gfTepiTebal=it.roundToInt()))}
  Text("Efek tepi",color=SkyGlass.teks(gelap),fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)
  SegGridFoto(gelap,listOf("off" to "Biasa","on" to "Timbul"),
   if(setup.gfTimbul)"on" else "off",
   enabled=!sibuk&&setup.gfTepiOn){
   onSetup(setup.copy(gfTimbul=it=="on"))}}
 "bayangan"->{
  BarisSaklar("Bayangan teks",setup.gfBayanganOn){
   onSetup(setup.denganSaklarTeks(bayangan=it))}
  PilihanWarna(gelap,"Warna bayangan",
   setup.gfBayanganWarna,
   aktif=!sibuk&&setup.gfBayanganOn){
   onSetup(setup.copy(gfBayanganWarna=it,
    gfBayanganSet=true))}
  SliderGridFoto(gelap,"Lembut bayangan",
   setup.gfBayanganLembut.toFloat(),0f..30f,"",
   aktif=!sibuk&&setup.gfBayanganOn,rapat=true,
   onLepas=onFlush){
   onSetup(setup.copy(gfBayanganLembut=it.roundToInt()))}}
 else->{
  var modeBebas by rememberSaveable{
   mutableStateOf(false)}
  val posisiKini=if(modeBebas)"bebas" else when{
   teksY<0.35f&&teksX in 0.4f..0.6f->"atas"
   teksY in 0.4f..0.6f&&teksX in 0.4f..0.6f->"tengah"
   teksY>0.7f&&teksX in 0.4f..0.6f->"bawah"
   else->"bebas"}
  Column(Modifier.fillMaxWidth(),
   horizontalAlignment=Alignment.CenterHorizontally,
   verticalArrangement=Arrangement.spacedBy(12.dp)){
   listOf(0.20f,0.50f,0.80f).forEach{y->
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
     listOf(0.20f,0.50f,0.80f).forEach{x->
      val aktifTitik=!modeBebas&&
       kotlin.math.abs(teksX-x)<0.06f&&
       kotlin.math.abs(teksY-y)<0.06f
      val sumber=remember(x,y){MutableInteractionSource()}
      Box(Modifier.size(48.dp)
       .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
       .clip(RoundedCornerShape(999.dp))
       .background(if(aktifTitik)SkyGlass.OrbAktifGridFotoBrush
        else if(gelap)SkyGlass.OrbKacaGridFotoBrush
        else SkyGlass.permukaanSel(gelap))
       .border(1.dp,(if(gelap)SkyGlass.aksen(gelap) else SkyGlass.aksen(gelap)).copy(alpha=if(gelap)0.6f else 0.45f),
        RoundedCornerShape(999.dp))
       .tekanSkala(sumber,0.94f)
       .clickable(sumber,indication=null,enabled=!sibuk){
        modeBebas=false;onPosisi(x,y)}
       .semantics{contentDescription=
        "Posisi teks "+when(y){0.20f->"atas";0.50f->"tengah";else->"bawah"}+
        " "+when(x){0.20f->"kiri";0.50f->"tengah";else->"kanan"}
        selected=aktifTitik;if(sibuk)disabled()},
       contentAlignment=Alignment.Center){
       Box(Modifier.size(if(aktifTitik)12.dp else 8.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(if(aktifTitik)SkyGlass.NavyGridFoto
         else if(gelap)SkyGlass.aksen(gelap) else SkyGlass.aksen(gelap)))}}}}}
  Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
   .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
   .clip(RoundedCornerShape(999.dp))
   .background(if(modeBebas)SkyGlass.OrbAktifGridFotoBrush
    else if(gelap)SkyGlass.OrbKacaGridFotoBrush
    else SkyGlass.permukaanSel(gelap))
   .border(1.dp,(if(gelap)SkyGlass.aksen(gelap) else SkyGlass.redup(gelap)).copy(alpha=0.7f),
    RoundedCornerShape(999.dp))
   .clickable(enabled=!sibuk){modeBebas=true;onBebas()}
   .semantics{contentDescription="Posisi bebas"
    selected=modeBebas;if(sibuk)disabled()},
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.Center){
   Text("Bebas",color=if(modeBebas)SkyGlass.NavyGridFoto
    else SkyGlass.teks(gelap),fontSize=13.sp,
    fontWeight=FontWeight.ExtraBold)}
  Text(if(posisiKini=="bebas")
   "Mode Bebas aktif. Seret teks di papan ke posisi mana pun."
   else "Pilih Bebas lalu seret teks di papan.",
   color=if(posisiKini=="bebas")SkyGlass.aksen(gelap)
    else SkyGlass.redup(gelap),fontSize=12.sp,
   lineHeight=17.sp,fontWeight=FontWeight.SemiBold,
   modifier=Modifier.semantics{
    liveRegion=LiveRegionMode.Polite})
  Box(Modifier.fillMaxWidth().heightIn(min=48.dp)
   .graphicsLayer{alpha=if(sibuk)0.72f else 1f}
   .clip(RoundedCornerShape(SkyGlass.radius(gelap)))
   .border(1.dp,SkyGlass.tepiKartu(gelap),
    RoundedCornerShape(SkyGlass.radius(gelap)))
   .clickable(enabled=!sibuk){
    modeBebas=false;onPosisi(0.5f,0.80f)}
   .semantics{contentDescription="Reset posisi teks"
    if(sibuk)disabled()},
   contentAlignment=Alignment.Center){
   Text("Reset Posisi",color=SkyGlass.teks(gelap),
    fontSize=13.sp,fontWeight=FontWeight.ExtraBold)}}}}
 PudarBawahSheet(gelap,scrollState)
 IndikatorScrollSheet(gelap,scrollState)}}}

private fun gambarSelEkspor(c:Canvas,b:Bitmap,sel:SelPola,
 transform:Sel,ukuran:Int,radius:Float,
 koreksi:KoreksiOrientasi?=null){
 val x=sel.x*ukuran;val y=sel.y*ukuran
 val w=sel.w*ukuran;val h=sel.h*ukuran
 c.save()
 val jalur=Path().apply{addRoundRect(RectF(x,y,x+w,y+h),
  radius,radius,Path.Direction.CW)}
 c.clipPath(jalur)
 // Ekspor menghormati mode per sel yang sama dengan editor
 // dan normalisasi Penuh yang sama: transform lama di bawah
 // cover rotasi tidak meninggalkan ruang kosong di berkas.
 // Dasar ekspor coverScale/fitScale sadar rotasi dan
 // clampOffset kedua mode persis drawImageInCell v5.12,
 // identik dengan gambar editor.
 // Dimensi efektif sesudah koreksi EXIF: bitmap mentah
 // portrait EXIF 90 tampil landscape di editor dan ekspor.
 val lebarEfektif=if(koreksi?.rotasi==90f||
  koreksi?.rotasi==270f)b.height else b.width
 val tinggiEfektif=if(koreksi?.rotasi==90f||
  koreksi?.rotasi==270f)b.width else b.height
 val aman=normalisasiV512(transform,lebarEfektif,
  tinggiEfektif,sel.w,sel.h)
 val dasar=skalaDasarV512(aman.penuh,lebarEfektif,
  tinggiEfektif,w,h,aman.rotasi)
 val par=parameterTransformasi(aman,dasar)
 val m=Matrix()
 m.postTranslate(-b.width/2f,-b.height/2f)
 // Koreksi EXIF dilipat di sini persis matriksOrientasiExif
 // (putar lalu flip) tanpa salinan bitmap terotasi, jadi
 // anggaran decode penuh untuk satu bitmap tajam.
 if(koreksi!=null){
  if(koreksi.rotasi!=0f)m.postRotate(koreksi.rotasi)
  if(koreksi.flipHorizontal||koreksi.flipVertikal)
   m.postScale(if(koreksi.flipHorizontal)-1f else 1f,
    if(koreksi.flipVertikal)-1f else 1f)}
 m.postScale(par.skalaX,par.skalaY)
 m.postRotate(par.rotasi)
 m.postTranslate(x+w/2+par.geserX*ukuran,
  y+h/2+par.geserY*ukuran)
 c.drawBitmap(b,m,Paint(Paint.FILTER_BITMAP_FLAG));c.restore()}

/**
 * Teks ekspor memakai pusat dan ukuran dan bantalan dan bayangan
 * proporsional yang sama dengan editor. Garis dasar dihitung dari
 * metrik huruf supaya pusat glyph sama dengan pusat editor dan
 * seluruh teks dijaga di dalam papan dengan jagaPusatTeks.
 */
private fun gambarTeksEkspor(c:Canvas,setup:Pengaturan,
 teksX:Float,teksY:Float,ukuran:Int,
 ctx:android.content.Context?){
 if(setup.gfTeks.isBlank())return
 val p=Paint(Paint.ANTI_ALIAS_FLAG)
 p.textSize=ukuranFontTeksPx(setup.gfTeksUkuran,
  ukuran.toFloat())
 p.typeface=try{ctx?.resources?.getFont(
   id.ballerworks.coredesignsystem.R.font
    .plus_jakarta_sans_extrabold)}catch(e:Exception){null}
   ?:android.graphics.Typeface.DEFAULT_BOLD
 p.textAlign=Paint.Align.CENTER
 // Font terkunci Plus Jakarta Sans; gfTeksFont lama diabaikan
 // aman dan gfTepiWarna lama tidak dipakai karena warna tepi
 // otomatis kontras.
 val gaya=setup.gfTeksGaya
 val tepiAktif=(gaya=="tepi"||gaya=="kustom")&&setup.gfTepiOn
 val bayanganAktif=(gaya=="shadow"||gaya=="kustom")&&
  setup.gfBayanganOn
 val latar=gaya=="kustom"&&setup.gfLatarOn
 // Teks panjang diperkecil dengan rumus yang sama dengan
 // editor supaya tidak terpotong tepi kanvas.
 // Lebar total termasuk padding latar dan margin bayangan
 // supaya teks panjang tidak melewati kanvas.
 val padXAwal=if(latar)p.textSize*0.38f else 0f
 val marginAwal=maxOf(when{
   gaya=="polos"->p.textSize*0.16f
   bayanganAktif->p.textSize*0.13f
   else->0f},
  if(tepiAktif)setup.gfTepiTebal/4096f*ukuran*0.5f else 0f)
 p.textSize*=skalaTeksMuat(
  p.measureText(setup.gfTeks)+2f*padXAwal+2f*marginAwal,
  ukuran.toFloat())
 val padX=if(latar)p.textSize*0.38f else 0f
 val padY=if(latar)p.textSize*0.16f else 0f
 val margin=maxOf(when{
   gaya=="polos"->p.textSize*0.16f
   bayanganAktif->p.textSize*0.13f
   else->0f},
  if(tepiAktif)setup.gfTepiTebal/4096f*ukuran*0.5f else 0f)
 val lebarTeks=p.measureText(setup.gfTeks)+2f*padX+2f*margin
 val tinggiTeks=p.textSize*1.1f+2f*padY+2f*margin
 val pusat=jagaPusatTeks(Offset(teksX,teksY),
  lebarTeks/ukuran,tinggiTeks/ukuran)
 val tx=pusat.x*ukuran;val cy=pusat.y*ukuran
 val metrik=p.fontMetrics
 val ty=cy-(metrik.ascent+metrik.descent)/2f
 if(latar){
  val lebar=p.measureText(setup.gfTeks)
  val tinggi=p.textSize*1.1f+2f*padY
  p.color=warnaHex(setup.gfLatarWarna).toArgb()
  c.drawRoundRect(RectF(tx-lebar/2f-padX,cy-tinggi/2f,
   tx+lebar/2f+padX,cy+tinggi/2f),
   p.textSize*0.28f,p.textSize*0.28f,p)}
 // Alpha bayangan sama persis dengan editor.
 if(gaya=="polos")
  p.setShadowLayer(p.textSize*0.12f,0f,p.textSize*0.04f,
   SkyGlass.TintaFoto.copy(alpha=ALPHA_POLOS_TEKS).toArgb())
 if(bayanganAktif)
  p.setShadowLayer(p.textSize*(0.02f+setup.gfBayanganLembut/100f),0f,p.textSize*0.03f,
   (if(setup.gfBayanganSet)warnaHex(setup.gfBayanganWarna)
    else SkyGlass.TintaFoto)
    .copy(alpha=ALPHA_BAYANGAN_TEKS).toArgb())
 if(tepiAktif){
  val tepi=Paint(p);tepi.style=Paint.Style.STROKE
  tepi.strokeWidth=setup.gfTepiTebal/4096f*ukuran
  tepi.strokeJoin=Paint.Join.ROUND
  tepi.color=warnaTepiOtomatis(setup.gfTeksWarna).toArgb()
  // Paint(p) menyalin shadow bayangan: lapisan tepi hanya
  // ber-shadow saat Timbul, sama dengan editor. Tanpa ini
  // kustom tepi+bayangan Timbul mati ber-bayangan ganda.
  tepi.clearShadowLayer()
  if(setup.gfTimbul)tepi.setShadowLayer(
   p.textSize*0.05f,0f,p.textSize*0.04f,
   Color.Black.copy(alpha=ALPHA_TIMBUL_TEKS).toArgb())
  c.drawText(setup.gfTeks,tx,ty,tepi)}
 p.color=warnaHex(setup.gfTeksWarna,Color.White).toArgb()
 c.drawText(setup.gfTeks,tx,ty,p)}

/**
 * Kompresi dan penulisan berkas berjalan di luar kunci bitmap
 * sumber. Bitmap hasil dibebaskan sesudahnya kecuali pemanggil
 * masih membutuhkannya untuk membuat pratinjau.
 */
private fun tulisEkspor(dir:File,out:Bitmap,
 bebaskan:Boolean=true):File{
 try{
  val f=File(dir,"grid-foto-4096-"+
   java.util.UUID.randomUUID().toString().take(8)+".jpg")
  val part=File(dir,f.name+".part")
  try{
   FileOutputStream(part).use{
    if(!out.compress(Bitmap.CompressFormat.JPEG,90,it))
     throw IOException("Kompresi JPEG ekspor gagal")}
   if(!part.renameTo(f))throw IOException("Gagal menyimpan ekspor")
  }finally{if(part.exists())part.delete()}
  dir.listFiles{berkas->berkas.name.startsWith("grid-foto-4096-")&&
    berkas.name.endsWith(".jpg")}
   ?.sortedByDescending{it.lastModified()}
   ?.drop(2)?.forEach{it.delete()}
  return f
 }finally{if(bebaskan&&!out.isRecycled)out.recycle()}}

/** Berkas ekspor dan bitmap pratinjau 1024 dari kanvas yang sama.
 * Pratinjau boleh null bila alokasinya gagal; berkas tetap sah
 * dan layar memakai decode cadangan. */
data class HasilEkspor(val berkas:File,val pratinjau:Bitmap?)

private fun kanvasEkspor(setup:Pengaturan):Pair<Bitmap,Canvas>{
 val out=Bitmap.createBitmap(4096,4096,Bitmap.Config.ARGB_8888)
 val c=Canvas(out)
 c.drawColor(warnaHex(setup.gfBg).toArgb())
 return out to c}

private fun radiusEkspor(setup:Pengaturan):Float=
 radiusEfektif(setup).toFloat()*4096/2400f

fun export(dir:File,bitmaps:List<Bitmap>,sels:List<Sel>,pola:Pola,
 setup:Pengaturan,teksX:Float=0.5f,teksY:Float=0.85f,
 ctx:android.content.Context?=null):File{
 val (out,c)=kanvasEkspor(setup)
 try{
  // Kunci hanya selama menggambar bitmap sumber.
  kunciBitmapSumber.lock()
  try{
   require(bitmaps.none{it.isRecycled}){
    "Bitmap sumber sudah dibebaskan"}
   selPola(pola,setup.gfKolomKustom,setup.gfBarisKustom,
    setup.gfGap,setup.gfPad).forEachIndexed{i,sel->
    if(i<bitmaps.size)gambarSelEkspor(c,bitmaps[i],sel,
     sels[i],4096,radiusEkspor(setup))}
  }finally{kunciBitmapSumber.unlock()}
  gambarTeksEkspor(c,setup,teksX,teksY,4096,ctx)
 }catch(e:OutOfMemoryError){
  if(!out.isRecycled)out.recycle();throw e}
 catch(e:Exception){
  if(!out.isRecycled)out.recycle();throw e}
 return tulisEkspor(dir,out)}

/**
 * Ekspor dari Uri sumber. Bitmap ekspor terpisah dari bitmap tampil
 * dan di-decode satu per satu per sel lalu langsung dibebaskan,
 * sehingga memori puncak hanya bitmap hasil dan satu foto sumber.
 */
suspend fun exportDariUri(dir:File,uris:List<Uri>,sels:List<Sel>,pola:Pola,
 setup:Pengaturan,teksX:Float=0.5f,teksY:Float=0.85f,
 ctx:android.content.Context,onProgress:suspend (Int)->Unit={}):HasilEkspor{
 val (out,c)=kanvasEkspor(setup)
 try{
  selPola(pola,setup.gfKolomKustom,setup.gfBarisKustom,
   setup.gfGap,setup.gfPad).forEachIndexed{i,sel->
   if(i>=uris.size)return@forEachIndexed
   currentCoroutineContext().ensureActive()
   val amanSel=sels[i].aman()
   val hasil=decodeEkspor(ctx,uris[i],
    (sel.w*4096f).roundToInt().coerceAtLeast(1),
    (sel.h*4096f).roundToInt().coerceAtLeast(1),
    amanSel.penuh,amanSel.rotasi,amanSel.scale)
    ?:throw IOException("Foto ekspor gagal dimuat")
   try{gambarSelEkspor(c,hasil.bitmap,sel,sels[i],4096,
    radiusEkspor(setup),hasil.koreksi)}
   finally{if(!hasil.bitmap.isRecycled)
    hasil.bitmap.recycle()}
   onProgress(i+1)
  }
  currentCoroutineContext().ensureActive()
  gambarTeksEkspor(c,setup,teksX,teksY,4096,ctx)
 }catch(e:OutOfMemoryError){
  if(!out.isRecycled)out.recycle();throw e}
 catch(e:Exception){
  if(!out.isRecycled)out.recycle();throw e}
 // Pratinjau diskala dari kanvas hasil sesudah berkas tertulis
 // dan sesudah bitmap sumber terakhir bebas, jadi Hasil Akhir
 // tidak menunggu decode berkas dan puncak hanya bertambah
 // bitmap pratinjau 1024. Gagal alokasi tidak menggagalkan
 // berkas yang sudah sah.
 val berkas=try{tulisEkspor(dir,out,bebaskan=false)}
  catch(e:Exception){
   if(!out.isRecycled)out.recycle();throw e}
  catch(e:OutOfMemoryError){
   if(!out.isRecycled)out.recycle();throw e}
 val pratinjau=try{
  Bitmap.createScaledBitmap(out,1024,1024,true)
   .takeIf{it!==out}}
  catch(e:OutOfMemoryError){null}
  catch(e:Exception){null}
 if(!out.isRecycled)out.recycle()
 if(!currentCoroutineContext().isActive){
  berkas.delete();pratinjau?.let{if(!it.isRecycled)it.recycle()}
  currentCoroutineContext().ensureActive()
 }
 return HasilEkspor(berkas,pratinjau)}

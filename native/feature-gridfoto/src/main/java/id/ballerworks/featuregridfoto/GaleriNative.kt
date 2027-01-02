package id.ballerworks.featuregridfoto
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import id.ballerworks.coredesignsystem.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Bentuk tetap dipakai bersama supaya tidak dialokasikan ulang
// tiap rekomposisi; tampilannya sama persis dengan bentuk lama.
private val BentukRadiusKartu=RoundedCornerShape(SkyGlass.RadiusKartu)
private val BentukRadius4=RoundedCornerShape(5.dp)
private val BentukKapsul=RoundedCornerShape(999.dp)

/**
 * Galeri native Grid Foto — port GalleryActivity v5.12 ke Compose:
 * izin media (termasuk izin terbatas Android 14), album/folder + cari,
 * urutan 6 macam, grid 4 kolom, pilihan maks 10 berlencana urutan,
 * keadaan memuat/kosong/error/izin ditolak, thumbnail ter-cache.
 * Photo Picker sistem tersedia sebagai alternatif tanpa izin galeri penuh.
 */
val NAMA_URUTAN_GALERI=listOf("Terbaru","Terlama","Nama A–Z","Nama Z–A","Terbesar","Terkecil")
const val MAKS_PILIH_FOTO=10

/**
 * Ketuk foto: pilih (maks 10) atau batalkan satu kemunculan;
 * urutan pilihan dipertahankan. Foto duplikat dari papan hanya
 * kehilangan kemunculan terakhirnya, bukan semua salinannya
 * (dipilih-item lama menghapus semua yang sama).
 */
fun <T> togglePilihan(dipilih:List<T>,item:T,maks:Int=MAKS_PILIH_FOTO):List<T>{
 val indeks=dipilih.lastIndexOf(item)
 return when{
  indeks>=0->dipilih.filterIndexed{i,_ ->i!=indeks}
  dipilih.size>=maks->dipilih
  else->dipilih+item}}

/**
 * Ketuk foto galeri. Mode ganti-satu (maks 1) langsung mengganti
 * pilihan lama dengan foto yang diketuk, tidak mentok; ketuk foto
 * yang sama melepas pilihan. Mode lain sama seperti togglePilihan
 * dan daftar yang sama dikembalikan bila mentok batas.
 */
/** Pilihan awal dari papan: multiplisitas Uri duplikat
 * dipertahankan apa adanya sampai Selesai tanpa ubah. */
fun <T> pilihanAwalGaleri(pilihan:List<T>,maks:Int):List<T> =
 pilihan.take(maks.coerceAtLeast(0))

fun <T> pilihGaleri(dipilih:List<T>,item:T,maks:Int=MAKS_PILIH_FOTO,
 gantiSatu:Boolean=false):List<T> =
 if(gantiSatu&&item !in dipilih)listOf(item)
 else togglePilihan(dipilih,item,maks)

/** Enam urutan MediaStore seperti GalleryActivity v5.12, dengan fallback tanggal nol. */
fun urutanGaleriSql(indeks:Int):String{
 // Nol juga berarti tanggal tidak diketahui di banyak penyedia MediaStore.
 // Gunakan ekspresi yang sama dengan metadata pengelompokan di bawah.
 val ambil=MediaStore.Images.Media.DATE_TAKEN
 val ubah=MediaStore.Images.Media.DATE_MODIFIED
 val tanggal="CASE WHEN $ambil>0 THEN $ambil WHEN $ubah>0 THEN $ubah*1000 ELSE 0 END"
 return when(indeks){
  1->"$tanggal ASC, ${MediaStore.Images.Media._ID} ASC"
  2->"${MediaStore.Images.Media.DISPLAY_NAME} COLLATE NOCASE ASC, ${MediaStore.Images.Media._ID} DESC"
  3->"${MediaStore.Images.Media.DISPLAY_NAME} COLLATE NOCASE DESC, ${MediaStore.Images.Media._ID} DESC"
  4->"${MediaStore.Images.Media.SIZE} DESC, ${MediaStore.Images.Media._ID} DESC"
  5->"${MediaStore.Images.Media.SIZE} ASC, ${MediaStore.Images.Media._ID} DESC"
  else->"$tanggal DESC, ${MediaStore.Images.Media._ID} DESC"}
}

/** Provider MediaStore tertentu menolak ekspresi CASE pada sort.
 * Fallback hanya memakai nama kolom asli, tanpa mengubah izin/filter.
 * Pilihan SQL dikunci pada halaman pertama untuk semua OFFSET berikutnya. */
internal fun fallbackUrutanTanggalGaleri(urutan:Int):String{
 val arah=if(urutan==1)"ASC" else "DESC"
 return "${MediaStore.Images.Media.DATE_TAKEN} $arah, "+
  "${MediaStore.Images.Media.DATE_MODIFIED} $arah, ${MediaStore.Images.Media._ID} $arah"
}
internal data class HasilUrutanGaleri<T>(val hasil:T,val sql:String)
internal fun <T> muatUrutanGaleriAwal(urutan:Int,muat:(String)->T):HasilUrutanGaleri<T>{
 val utama=urutanGaleriSql(urutan)
 try{return HasilUrutanGaleri(muat(utama),utama)}
 catch(e:Exception){
  if(!urutanKronologisGaleri(urutan)||
    (e !is IllegalArgumentException&&e !is SecurityException))throw e
  val fallback=fallbackUrutanTanggalGaleri(urutan)
  return HasilUrutanGaleri(muat(fallback),fallback)}}

data class AlbumGaleri(val id:String?,val nama:String,val jumlah:Int,val sampul:Uri?,val sampulDiubah:Long=0L)
data class FotoGaleri(val uri:Uri,val diubah:Long,val tanggalMillis:Long=0L)

/** DATE_TAKEN dalam milidetik, DATE_MODIFIED dalam detik. */
internal fun tanggalGaleriMillis(diambil:Long?,diubah:Long):Long=
 when{
  diambil!=null&&diambil>0L->diambil
  diubah>0L&&diubah<=Long.MAX_VALUE/1000L->diubah*1000L
  else->0L}
internal fun urutanKronologisGaleri(urutan:Int)=urutan==0||urutan==1
internal data class BagianTanggalGaleri(val tanggal:LocalDate?,val awal:Int,val jumlah:Int)

/** Kelompok kontigu, tidak pernah mengubah urutan MediaStore atau membuang foto.
 * Foto tanpa tanggal diberi grup tersendiri; halaman berikut memperpanjang
 * grup terakhir bila tanggal sama sehingga kunci grid tetap stabil. */
internal fun bagianTanggalGaleri(tanggalMillis:List<Long>,urutan:Int,
 zona:ZoneId):List<BagianTanggalGaleri>{
 if(!urutanKronologisGaleri(urutan)||tanggalMillis.isEmpty())return emptyList()
 fun hari(millis:Long)=if(millis>0L)
  Instant.ofEpochMilli(millis).atZone(zona).toLocalDate() else null
 val bagian=mutableListOf<BagianTanggalGaleri>()
 var awal=0
 var sekarang=hari(tanggalMillis.first())
 for(i in 1 until tanggalMillis.size){
  val tanggal=hari(tanggalMillis[i])
  if(tanggal!=sekarang){
   bagian.add(BagianTanggalGaleri(sekarang,awal,i-awal))
   awal=i;sekarang=tanggal}}
 bagian.add(BagianTanggalGaleri(sekarang,awal,tanggalMillis.size-awal))
 return bagian}
internal fun labelTanggalGaleri(tanggal:LocalDate?,hariIni:LocalDate):String=
 when(tanggal){
  null->"Tanggal tidak diketahui"
  hariIni->"Hari ini"
  hariIni.minusDays(1)->"Kemarin"
  else->tanggal.format(DateTimeFormatter.ofPattern(
   if(tanggal.year==hariIni.year)"d MMMM" else "d MMMM yyyy",Locale("id","ID")))}
/** Indeks header LazyGrid bukan indeks foto: paging memakai kunci Uri foto. */
internal fun indeksFotoTerakhirGaleri(kunciTerlihat:List<Any>,indeksFoto:Map<String,Int>):Int=
 kunciTerlihat.maxOfOrNull{(it as? String)?.let{key->indeksFoto[key]}?:-1}?:-1
internal fun perluHalamanGaleri(jumlahFoto:Int,indeksTerakhir:Int):Boolean=
 jumlahFoto>0&&indeksTerakhir>=0&&indeksTerakhir>=jumlahFoto-24

/** G2 geometry/selection stay native. Ceramic Slate is shared chrome only. */
private data class PaletGaleriG2(val gelap:Boolean,val permukaan:Color,
 val garis:Color,val teks:Color,val redup:Color,val aksen:Color,val diAksen:Color,
 val field:Color,val pilihan:Color)
private fun paletGaleriG2(gelap:Boolean):PaletGaleriG2{
 val p=CeramicSlate.palet(gelap)
 return if(gelap)PaletGaleriG2(true,p.panelAtas,p.sekat,Color(0xFFF1F7FC),
  Color(0xFFB7CCDD),Color(0xFF81E4EB),Color(0xFF132B35),p.fieldAtas,p.pilihanAtas)
 else PaletGaleriG2(false,p.panelAtas,p.sekat,Color(0xFF18334B),
  Color(0xFF4A6178),Color(0xFF245DB2),Color.White,p.fieldAtas,p.pilihanAtas)
}
private fun Modifier.latarGaleriG2(palet:PaletGaleriG2)=latarCeramic(palet.gelap)

/** Status izin galeri: TERBATAS hanya Android 14+ saat pengguna
 * memilih sebagian foto (READ_MEDIA_VISUAL_USER_SELECTED) tanpa
 * izin penuh. Keadaan ini butuh jalur minta ulang supaya foto
 * lain bisa ditambahkan ke pilihan sistem. */
enum class StatusIzinGaleri{PENUH,TERBATAS,TIDAK}
fun statusIzinGaleri(sdk:Int,izinGambar:Boolean,
 izinPilihanTerbatas:Boolean,izinPenyimpanan:Boolean):
 StatusIzinGaleri=when{
  sdk>=33&&izinGambar->StatusIzinGaleri.PENUH
  sdk>=34&&izinPilihanTerbatas->StatusIzinGaleri.TERBATAS
  sdk<33&&izinPenyimpanan->StatusIzinGaleri.PENUH
  else->StatusIzinGaleri.TIDAK}
private fun statusIzinGaleri(ctx:Context):StatusIzinGaleri{
 fun diberikan(izin:String)=ContextCompat.checkSelfPermission(
  ctx,izin)==PackageManager.PERMISSION_GRANTED
 return statusIzinGaleri(Build.VERSION.SDK_INT,
  diberikan(Manifest.permission.READ_MEDIA_IMAGES),
  if(Build.VERSION.SDK_INT>=34)
   diberikan(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  else false,
  diberikan(Manifest.permission.READ_EXTERNAL_STORAGE))}
private fun izinGaleriDiberikan(ctx:Context):Boolean=
 statusIzinGaleri(ctx)!=StatusIzinGaleri.TIDAK
private fun izinGaleriDiminta():Array<String>{
 return when{
  Build.VERSION.SDK_INT>=34->arrayOf(Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  Build.VERSION.SDK_INT>=33->arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
  else->arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
 }
}

private fun muatAlbum(ctx:Context):List<AlbumGaleri>{
 val peta=linkedMapOf<String,AlbumGaleri>()
 val proyeksi=arrayOf(MediaStore.Images.Media._ID,
  MediaStore.Images.Media.BUCKET_ID,MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
  MediaStore.Images.Media.DATE_MODIFIED)
 ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
  proyeksi,if(Build.VERSION.SDK_INT>=29)MediaStore.Images.Media.IS_PENDING+"=0" else null,null,MediaStore.Images.Media.DATE_ADDED+" DESC")?.use{cursor->
  val idCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
  val bucketCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
  val namaCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
  val ubahCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
  while(cursor.moveToNext()){
   val bucket=cursor.getString(bucketCol)?:""
   var nama=cursor.getString(namaCol)
   if(nama.isNullOrBlank())nama="Galeri"
   val lama=peta[bucket]
   peta[bucket]=if(lama==null)AlbumGaleri(bucket,nama,1,
    Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
     cursor.getLong(idCol).toString()),cursor.getLong(ubahCol))
   else lama.copy(jumlah=lama.jumlah+1)
  }}?:throw IllegalStateException("Galeri tidak bisa dibaca")
 val semua=AlbumGaleri(null,"Terbaru",peta.values.sumOf{it.jumlah},
  peta.values.firstOrNull()?.sampul,
  peta.values.firstOrNull()?.sampulDiubah?:0L)
 return listOf(semua)+peta.values
}
const val UKURAN_HALAMAN_GALERI=120

/**
 * Satu halaman foto album lewat QUERY_ARG_LIMIT/OFFSET supaya galeri
 * besar tidak dimuat seluruhnya ke memori. Urutan tetap persis v5.12.
 */
private fun muatFoto(ctx:Context,album:AlbumGaleri,urutanSql:String,
 offset:Int=0,batas:Int=UKURAN_HALAMAN_GALERI):List<FotoGaleri>{
 val hasil=mutableListOf<FotoGaleri>()
 val argumen=Bundle().apply{
  val pending=if(Build.VERSION.SDK_INT>=29)
   MediaStore.Images.Media.IS_PENDING+"=0" else null
  if(album.id!=null){
   putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,
    MediaStore.Images.Media.BUCKET_ID+"=?"+if(pending!=null)" AND "+pending else "")
   putStringArray(
    android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
    arrayOf(album.id))}
  else if(pending!=null)putString(
   android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,pending)
  putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
   urutanSql)
  putInt(android.content.ContentResolver.QUERY_ARG_LIMIT,batas)
  putInt(android.content.ContentResolver.QUERY_ARG_OFFSET,offset)}
 ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
  arrayOf(MediaStore.Images.Media._ID,MediaStore.Images.Media.DATE_MODIFIED,
   MediaStore.Images.Media.DATE_TAKEN),
  argumen,null)?.use{cursor->
  val idCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
  val ubahCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
  val ambilCol=cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
  while(cursor.moveToNext()){
   val diubah=cursor.getLong(ubahCol)
   val diambil=if(ambilCol>=0&&!cursor.isNull(ambilCol))cursor.getLong(ambilCol)else null
   hasil.add(FotoGaleri(Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
    cursor.getLong(idCol).toString()),diubah,tanggalGaleriMillis(diambil,diubah)))}
 }?:throw IllegalStateException("Galeri tidak bisa dibaca")
 return hasil
}

// Cache thumbnail 12MB (tekanan memori lebih kecil); kunci memuat
// DATE_MODIFIED supaya foto yang diganti isinya tidak tampil basi.
private val cacheThumb=object:LruCache<String,Bitmap>(12*1024*1024){
 override fun sizeOf(kunci:String,nilai:Bitmap)=nilai.byteCount}
/** Kosongkan cache thumbnail sebelum ekspor HD supaya puncak
 * memori ekspor tidak menanggung cache galeri 12MB. */
fun bersihkanCacheThumb(){cacheThumb.evictAll()}
/** Dipanggil sistem saat memori menipis. */
fun onTrimMemoryGaleri(level:Int){if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)bersihkanCacheThumb()}
/** Decode only the visible tile resolution, rounded up to a stable cache class.
 * The unchanged 12 MB cache and four-decode semaphore bound memory/work. */
internal fun facetThumbSize(tilePx:Float):Int=
 ((kotlin.math.ceil(tilePx.coerceAtLeast(1f)/64f).toInt())*64).coerceIn(256,768)
// Keep retries bounded and release the decode permit before waiting.
// Permanent access denial and memory-pressure failures never trigger another decode.
internal data class HasilMuatThumbnail<T>(val nilai:T?,val bolehUlang:Boolean)
internal suspend fun <T> muatThumbnailTerbatas(
 ambil:suspend ()->HasilMuatThumbnail<T>,
 tunggu:suspend (Long)->Unit={delay(it)}):T?{
 val jeda=listOf(140L,320L,720L)
 for(i in 0..jeda.size){
  val hasil=ambil()
  if(hasil.nilai!=null)return hasil.nilai
  if(!hasil.bolehUlang||i==jeda.size)return null
  tunggu(jeda[i])
 }
 return null
}
// The selection tray is smaller than the grid. It can borrow a ready
// grid thumbnail at equal or higher resolution (same URI + modification).
internal fun kelasThumbSekurangnya(ukuran:Int):List<Int> =
 ((((ukuran.coerceIn(256,768)+63)/64)*64)..768 step 64).toList()
private fun kunciThumb(f:FotoGaleri,ukuran:Int)="${f.uri}|${f.diubah}|$ukuran"
private fun thumbSiap(f:FotoGaleri,ukuran:Int):Bitmap?{
 for(kelas in kelasThumbSekurangnya(ukuran)){
  val b=cacheThumb.get(kunciThumb(f,kelas))
  if(b!=null&&!b.isRecycled)return b
 }
 return null
}
private fun ambilThumb(ctx:Context,foto:FotoGaleri,ukuran:Int=256):HasilMuatThumbnail<Bitmap>{
 val kunci=kunciThumb(foto,ukuran)
 thumbSiap(foto,ukuran)?.let{return HasilMuatThumbnail(it,false)}
 // Native MediaStore thumbnails can be unavailable for a valid source.
 // Decode the actual source as fallback before treating a read as transient.
 val native=if(Build.VERSION.SDK_INT>=29)try{
  ctx.contentResolver.loadThumbnail(foto.uri,Size(ukuran,ukuran),null)
 }catch(e:OutOfMemoryError){cacheThumb.evictAll();return HasilMuatThumbnail(null,false)}
 catch(e:CancellationException){throw e}
 catch(e:Exception){null} else null
 val bitmap=native?:try{decodeSampel(ctx,foto.uri,ukuran)}
 catch(e:OutOfMemoryError){cacheThumb.evictAll();return HasilMuatThumbnail(null,false)}
 catch(e:SecurityException){return HasilMuatThumbnail(null,false)}
 catch(e:CancellationException){throw e}
 catch(e:Exception){null}
 if(bitmap==null||bitmap.isRecycled)return HasilMuatThumbnail(null,true)
 try{cacheThumb.put(kunci,bitmap)}catch(e:OutOfMemoryError){cacheThumb.evictAll()}
 return HasilMuatThumbnail(bitmap,false)
}
// Batas paralel thumbnail: scroll cepat tidak membanjiri IO MediaStore.
private val izinThumb=Semaphore(4)

@Composable private fun ThumbGaleri(foto:FotoGaleri?,gelap:Boolean,
 modifier:Modifier=Modifier,deskripsi:String?=null,
 ukuran:Int=256){
 val ctx=LocalContext.current
 // Identitas sama seperti cache: perubahan metadata tanggal saja
 // tidak mengosongkan gambar. Decode sementara dicoba ulang secara terbatas;
 // slot IO dilepas selama jeda, dan scroll tetap
 // dapat membatalkan coroutine. Tidak ada loop retry tanpa batas.
 val siap=remember(foto?.uri,foto?.diubah,ukuran){foto?.let{thumbSiap(it,ukuran)}}
 val bitmap by produceState<Bitmap?>(siap,foto?.uri,foto?.diubah,ukuran){
  value=siap
  if(foto==null||siap!=null)return@produceState
  value=muatThumbnailTerbatas(ambil={
   izinThumb.withPermit{withContext(Dispatchers.IO){ambilThumb(ctx,foto,ukuran)}}
  })}
 Box(modifier.background(SkyGlass.permukaanDalam(gelap))
  .testTag(if(bitmap?.isRecycled==false)"g2-thumb-ready" else "g2-thumb-placeholder")
  .then(if(deskripsi!=null)Modifier.semantics{contentDescription=deskripsi}
   else Modifier),contentAlignment=Alignment.Center){
  val b=bitmap
  // Keep one image node when scrolling starts/stops: the old conditional
  // Crossfade rebuilt the subtree and held duplicate bitmap references.
  // Ready thumbnails remain still; selection provides immediate feedback.
  if(b!=null&&!b.isRecycled){
   Image(b.asImageBitmap(),deskripsi,Modifier.fillMaxSize(),
    contentScale=ContentScale.Crop)}
  else IkonGrid(SkyGlass.redup(gelap),22.dp)} // placeholder clean v5.12
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun GaleriNative(gelap:Boolean,onBatal:()->Unit,
 onSelesai:(List<Uri>)->Unit,maksPilih:Int=MAKS_PILIH_FOTO,
 gantiSatu:Boolean=false,
 pilihanAwal:List<Uri> =emptyList(),
 labelKembali:String="Kembali ke editor"){
 val ctx=LocalContext.current
 val galleryWidth=LocalConfiguration.current.screenWidthDp
 val density=LocalDensity.current
 val ukuranGridThumb=facetThumbSize(with(density){((galleryWidth-36).coerceAtLeast(1)/4f).dp.toPx()})
 val palet=remember(gelap){paletGaleriG2(gelap)}
 val soft=palet.pilihan
 val garis=palet.garis
 val teks=palet.teks
 val redup=palet.redup
 val aksen=palet.aksen

 var berizin by remember{mutableStateOf(izinGaleriDiberikan(ctx))}
 // Izin terbatas Android 14: galeri hanya melihat foto pilihan
 // sistem. Tombol tambah foto meminta izin ulang supaya pemilih
 // sistem membuka lagi dan foto lain bisa ditambahkan.
 var izinTerbatas by remember{mutableStateOf(
  statusIzinGaleri(ctx)==StatusIzinGaleri.TERBATAS)}
 // Naik sesudah minta izin ulang: daftar album/foto dimuat ulang
 // walau berizin sudah true sejak izin terbatas pertama.
 var muatUlangGaleri by remember{mutableIntStateOf(0)}
 var izinDitolak by remember{mutableStateOf(false)}
 var izinPermanen by remember{mutableStateOf(false)}
 var pernahMinta by remember{mutableStateOf(false)}
 val aktivitas=ctx as? android.app.Activity
 // Beri izin lewat Pengaturan sistem lalu kembali: cek ulang resume.
 DisposableEffect(aktivitas){
  val pengamat=androidx.lifecycle.LifecycleEventObserver{_,e->
   if(e==androidx.lifecycle.Lifecycle.Event.ON_RESUME){
    berizin=izinGaleriDiberikan(ctx)
    izinTerbatas=statusIzinGaleri(ctx)==StatusIzinGaleri.TERBATAS
    if(berizin){izinDitolak=false;izinPermanen=false}}}
  aktivitas?.let{(it as? androidx.lifecycle.LifecycleOwner)
   ?.lifecycle?.addObserver(pengamat)}
  onDispose{aktivitas?.let{(it as? androidx.lifecycle.LifecycleOwner)
   ?.lifecycle?.removeObserver(pengamat)}}}
 var album by remember{mutableStateOf<List<AlbumGaleri>>(emptyList())}
 var albumAktif by remember{mutableStateOf<AlbumGaleri?>(null)}
 var foto by remember{mutableStateOf<List<FotoGaleri>>(emptyList())}
 // Pilihan lama dari editor ditandai sejak galeri dibuka;
 // Selesai menerapkan pilihan ini, batal mengikuti mode
 // (awal/editor keluar ke Laporan, tambah/ganti ke editor).
 var dipilih by remember{
  mutableStateOf(pilihanAwalGaleri(pilihanAwal,maksPilih))}
 var keadaan by remember{mutableStateOf("memuat")} // memuat|kosong|error|terisi
 var urutan by remember{mutableIntStateOf(0)}
 var urutanSqlAktif by remember{mutableStateOf(urutanGaleriSql(0))}
 var panelFolder by remember{mutableStateOf(false)}
 var panelUrutan by remember{mutableStateOf(false)}
 var cariFolder by remember{mutableStateOf("")}
 var generasi by remember{mutableIntStateOf(0)}
 var adaHalamanLagi by remember{mutableStateOf(false)}
 var offsetGaleri by remember{mutableIntStateOf(0)}
 var memuatHalaman by remember{mutableStateOf(false)}
 var pesanMentok by remember{mutableStateOf(false)}
 val fokusPanelFolder=remember{FocusRequester()}
 val fokusPanelUrutan=remember{FocusRequester()}
 val fokusCariFolder=remember{FocusRequester()}
 // True hanya bila panel folder dibuka dari ikon cari: fokus
 // langsung ke bidang cari. Dari pemilih folder fokus ke judul.
 var fokusCariOtomatis by remember{mutableStateOf(false)}
 // Chevron bawah saat tertutup berputar 180 derajat jadi chevron
 // atas saat panel album terbuka. Pecahan 0..1 dengan pegas
 // teredam kritis sasaran 290ms; pegasGerak menjadi snap()
 // (langsung tanpa animasi) saat hemat gerak aktif.
 val putaranChevronFolder=animateFloatAsState(
  if(panelFolder)1f else 0f,pegasGerak(290),
  label="chevronFolder")
 val keadaanGrid=rememberLazyGridState()
 // State tray di luar cabang terisi supaya tidak lahir ulang
 // sesudah pilihan kosong lalu terisi lagi.
 val keadaanTray=rememberLazyListState()

 val mintaIzin=rememberLauncherForActivityResult(
  ActivityResultContracts.RequestMultiplePermissions()){
  berizin=izinGaleriDiberikan(ctx);izinDitolak=!berizin
  izinTerbatas=statusIzinGaleri(ctx)==StatusIzinGaleri.TERBATAS
  // Foto yang baru ditambahkan ke izin terbatas harus tampil:
  // muat ulang album walau status berizin tidak berubah.
  if(berizin)muatUlangGaleri++
  // Ditolak + rationale tidak lagi ditampilkan = permanen.
  if(!berizin&&pernahMinta&&aktivitas!=null){
   val izinUtama=if(Build.VERSION.SDK_INT>=33)
    Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE
   izinPermanen=!aktivitas.shouldShowRequestPermissionRationale(
    izinUtama)}}
 LaunchedEffect(Unit){if(!berizin){
  pernahMinta=true;mintaIzin.launch(izinGaleriDiminta())}}
 // Pemilih foto Android hanya memberi akses ke foto yang dipilih.
 // Hasil fallback ACTION_OPEN_DOCUMENT juga dibatasi secara lokal:
 // beberapa penyedia tidak menghormati batas pilihan Photo Picker.
 val pilihSatuSistem=rememberLauncherForActivityResult(
  ActivityResultContracts.PickVisualMedia()){uri->
  if(uri!=null)onSelesai(listOf(uri))}
 val pilihBanyakKontrak=remember(maksPilih){
  ActivityResultContracts.PickMultipleVisualMedia(maksPilih.coerceIn(2,10))}
 val pilihBanyakSistem=rememberLauncherForActivityResult(pilihBanyakKontrak){uris->
  val pilihan=uris.distinct().take(maksPilih.coerceIn(1,10))
  if(pilihan.isNotEmpty())onSelesai(pilihan)}
 fun bukaPemilihSistem(){
  val request=PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
  if(maksPilih<=1)pilihSatuSistem.launch(request)
  else pilihBanyakSistem.launch(request)
 }


 suspend fun bukaAlbum(a:AlbumGaleri,urut:Int){
  albumAktif=a;val gen=++generasi;keadaan="memuat"
  adaHalamanLagi=false;memuatHalaman=false;offsetGaleri=0
  try{
   val halaman=withContext(Dispatchers.IO){
    muatUrutanGaleriAwal(urut){sql->muatFoto(ctx,a,sql)}}
   if(gen!=generasi)return
   urutanSqlAktif=halaman.sql
   val hasil=halaman.hasil
   offsetGaleri=hasil.size
   foto=hasil.distinctBy{it.uri};keadaan=if(hasil.isEmpty())"kosong" else "terisi"
   adaHalamanLagi=hasil.size>=UKURAN_HALAMAN_GALERI
  }catch(e:CancellationException){throw e}
  catch(e:Exception){if(gen==generasi)keadaan="error"}}
 suspend fun muatHalamanBerikut(){
  val a=albumAktif?:return
  if(!adaHalamanLagi||memuatHalaman)return
  val gen=generasi;memuatHalaman=true
  val sql=urutanSqlAktif
  val offset=offsetGaleri
  try{
   val hasil=withContext(Dispatchers.IO){
    muatFoto(ctx,a,sql,offset=offset)}
   if(gen!=generasi)return
   // Dedupe identitas Uri bila MediaStore berubah di tengah paging.
   val sudahAda=foto.map{it.uri}.toHashSet()
   offsetGaleri+=hasil.size
   val fotoBaru=hasil.distinctBy{it.uri}.filter{it.uri !in sudahAda}
   foto=foto+fotoBaru
   // Penyedia MediaStore yang mengabaikan OFFSET tidak menyebabkan loop.
   adaHalamanLagi=hasil.size>=UKURAN_HALAMAN_GALERI&&fotoBaru.isNotEmpty()
  }catch(e:CancellationException){throw e}
  catch(e:Exception){if(gen==generasi)adaHalamanLagi=false}
  finally{if(gen==generasi)memuatHalaman=false}}
 // Ganti album/urutan selalu kembali ke atas sesudah grid terisi.
 LaunchedEffect(keadaan,albumAktif,urutan){
  if(keadaan=="terisi")keadaanGrid.scrollToItem(0)}
 // Grouping mengikuti zona tanggal perangkat; refreshing album/urut
 // membuat daftar baru, append mempertahankan key Uri dan posisi gulir.
 val indeksFoto=remember(foto){foto.mapIndexed{i,f->f.uri.toString() to i}.toMap()}
 // Paging menggunakan indeks foto asli, bukan indeks LazyGrid yang kini
 // mencakup header. Foto berikutnya dimuat sebelum ujung tercapai.
 LaunchedEffect(keadaanGrid,indeksFoto,adaHalamanLagi,generasi){
  snapshotFlow{indeksFotoTerakhirGaleri(
   keadaanGrid.layoutInfo.visibleItemsInfo.map{it.key},indeksFoto)}
   .collect{terakhir->
    if(adaHalamanLagi&&perluHalamanGaleri(foto.size,terakhir))
     muatHalamanBerikut()}}
 LaunchedEffect(berizin,muatUlangGaleri){
  if(!berizin){
   generasi++;album=emptyList();albumAktif=null;foto=emptyList()
   offsetGaleri=0;adaHalamanLagi=false;memuatHalaman=false
   bersihkanCacheThumb()
   return@LaunchedEffect
  }
  keadaan="memuat"
  try{
   val daftar=withContext(Dispatchers.IO){muatAlbum(ctx)}
   album=daftar
   val awal=daftar.firstOrNull()
   if(awal==null)keadaan="kosong" else bukaAlbum(awal,urutan)
  }catch(e:CancellationException){throw e}
  catch(e:Exception){keadaan="error"}}
 val scope=rememberCoroutineScope()
 val ctxTrim=androidx.compose.ui.platform.LocalContext.current
 DisposableEffect(ctxTrim){val cb=object:android.content.ComponentCallbacks2{override fun onTrimMemory(level:Int){onTrimMemoryGaleri(level)};override fun onConfigurationChanged(c:android.content.res.Configuration){};override fun onLowMemory(){bersihkanCacheThumb()}};ctxTrim.registerComponentCallbacks(cb);onDispose{ctxTrim.unregisterComponentCallbacks(cb)}}

 // Panel album/urutan modal bagi TalkBack: latar dihapus dari
 // pohon semantik selama panel terbuka, fokus masuk ke panel.
 val panelTerbuka=panelFolder||panelUrutan
 val latarSemantik=if(panelTerbuka)
  Modifier.clearAndSetSemantics{} else Modifier
 LaunchedEffect(dipilih.size,maksPilih){
  if(dipilih.size<maksPilih)pesanMentok=false}

 BackHandler{
  when{panelUrutan->panelUrutan=false
   panelFolder->panelFolder=false
   else->onBatal()}}

 // G2 Editorial Contact Sheet: filter satu baris, viewport foto terpisah
 // dari aksi bawah. Insets sistem ditangani di kepala dan footer.
 Box(Modifier.fillMaxSize().latarGaleriG2(palet)){
 Column(Modifier.fillMaxSize()){
  KepalaGaleriG2(gelap,palet,latarSemantik,labelKembali,albumAktif?.nama,
   panelTerbuka,panelFolder,putaranChevronFolder,izinTerbatas,
   onBatal=onBatal,
   onFolder={cari->fokusCariOtomatis=cari;cariFolder=""
    panelUrutan=false;panelFolder=true},
   onUrutan={panelFolder=false;panelUrutan=true},
   onTambahIzin={pernahMinta=true;mintaIzin.launch(izinGaleriDiminta())})
  Box(Modifier.weight(1f).fillMaxWidth()){
   Box(Modifier.fillMaxSize().then(latarSemantik)){
   when{
    !berizin->KeadaanGaleri(gelap,teks,redup,
     if(izinDitolak)"Pilih foto dengan aman" else "Memuat foto…",
     if(izinDitolak)"Gunakan pemilih sistem tanpa akses ke seluruh galeri, atau beri izin galeri." else null,
     if(izinPermanen)"Buka Pengaturan"
      else if(izinDitolak)"Izinkan Galeri" else null,
     memuat=!izinDitolak,
     aksiSekunder=if(izinDitolak)"Pilih Foto Saja" else null,
     onSekunder={bukaPemilihSistem()}){
      if(izinPermanen){
       try{ctx.startActivity(android.content.Intent(
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:"+ctx.packageName)))}
       catch(e:Exception){}}
      else{pernahMinta=true
       mintaIzin.launch(izinGaleriDiminta())}}
    keadaan=="memuat"->KeadaanGaleri(gelap,teks,redup,
     "Memuat foto…",null,null,memuat=true){}
    keadaan=="kosong"->KeadaanGaleri(gelap,teks,redup,
     "Belum ada foto",if(album.size>1)"Pilih folder lain." else "Foto baru akan muncul setelah tersedia di perangkat.",
     if(album.size>1)"Pilih Folder" else null){
      fokusCariOtomatis=false;cariFolder=""
      panelUrutan=false;panelFolder=true}
    keadaan=="error"->KeadaanGaleri(gelap,teks,redup,
     "Galeri tidak bisa dibaca",if(dipilih.isNotEmpty())"Pilihan foto tetap ada. Coba muat ulang galeri." else "Coba muat ulang galeri.",
     "Coba lagi"){scope.launch{
      val a=albumAktif
      if(a!=null)bukaAlbum(a,urutan) else{
       // Jalur album kosong menyetel memuat sebelum muatAlbum
       // sama seperti jalur album terisi lewat bukaAlbum.
       keadaan="memuat"
       try{
        val daftar=withContext(Dispatchers.IO){muatAlbum(ctx)}
        album=daftar
        val awal=daftar.firstOrNull()
        if(awal==null)keadaan="kosong" else bukaAlbum(awal,urutan)
       }catch(e:CancellationException){throw e}
       catch(e:Exception){keadaan="error"}}}}
    else->GridGaleriG2(gelap,palet,foto,dipilih,urutan,adaHalamanLagi,
     keadaanGrid,ukuranGridThumb,panelTerbuka,onPilih={uri->
      val sebelum=dipilih
      dipilih=pilihGaleri(dipilih,uri,maksPilih,gantiSatu)
      if(dipilih==sebelum&&uri !in sebelum)pesanMentok=true})
   }}
  }
  FooterGaleriG2(gelap,palet,latarSemantik,dipilih,foto,maksPilih,
   panelTerbuka,pesanMentok,keadaanTray,
   onLepas={i->dipilih=dipilih.filterIndexed{j,_->j!=i}},onSelesai=onSelesai)
 }
   // Scrim penelan sentuh panel (ketuk luar menutup, tidak memilih).
   // Progres pegas kritis satu token yang sama dengan panel dan selama
   // panel keluar sentuhan tetap ditelan lapisan ini.
   LapisanGeser(panelFolder||panelUrutan,
    durasiMasuk=MotionBallerWorks.SHEET_MS,durasiKeluar=MotionBallerWorks.SHEET_MS,penuh=true){
    val sumberScrim=remember{MutableInteractionSource()}
    Box(Modifier.fillMaxSize()
     .background(Color.Black.copy(alpha=0.35f))
     .clickable(sumberScrim,indication=null){
      panelFolder=false;panelUrutan=false}
     .semantics{contentDescription="Tutup panel";role=Role.Button})}
   // Panel folder v5.12: sheet bawah, gagang, cari folder, daftar album
   // Kenaikan IME di pembungkus panel: panel naik utuh di
   // atas keyboard dan daftar folder yang menyusut, bukan
   // padding di dalam isi yang menjepit bidang Cari folder
   // pada layar pendek (audit tumpang tindih v0.20).
   PanelGaleri(panelFolder,Modifier.align(Alignment.BottomCenter)
    .navigationBarsPadding().imePadding()){
    Column(Modifier.fillMaxWidth().facetConsoleGlass(gelap)
     .telanGestur()
     .semantics{paneTitle="Folder"}
     .padding(horizontal=12.dp,vertical=12.dp)){
     Box(Modifier.align(Alignment.CenterHorizontally).width(48.dp).height(5.dp)
      .clip(BentukKapsul).background(aksen.copy(alpha=0.55f)))
     Spacer(Modifier.height(8.dp))
     LaunchedEffect(panelFolder,fokusCariOtomatis){
      if(panelFolder)try{
       if(fokusCariOtomatis)fokusCariFolder.requestFocus()
       else fokusPanelFolder.requestFocus()}
      catch(e:Exception){}}
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     Text("Folder",color=teks,fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f)
      .focusRequester(fokusPanelFolder).focusable().semantics{heading()})
     Box(Modifier.size(48.dp).clickable{panelFolder=false}.semantics{contentDescription="Tutup folder"},
      contentAlignment=Alignment.Center){IkonTutup(redup,22.dp)}
    }
     BidangTeksBallerWorks(cariFolder,{cariFolder=it},gelap,
      Modifier.fillMaxWidth(),placeholder="Cari folder…",
      tinggi=48.dp,radius=4.dp,ukuranFont=13.sp,
      deskripsi="Cari folder",fokusRequester=fokusCariFolder)
     val tersaring=album.filter{cariFolder.isBlank()||
      it.nama.contains(cariFolder.trim(),ignoreCase=true)}
     if(tersaring.isEmpty())Text("Tidak ada folder yang cocok",
      color=redup,fontSize=13.sp,
      modifier=Modifier.align(Alignment.CenterHorizontally)
       .padding(vertical=14.dp))
     else LazyColumn(Modifier.heightIn(max=280.dp)){
      items(tersaring,key={it.id?:"terbaru"}){a->
       val aktif=a==albumAktif
       Row(Modifier.fillMaxWidth().heightIn(min=56.dp)
        .clip(BentukRadius4)
        .background(if(aktif)soft else Color.Transparent)
        // Cari folder tidak dikosongkan saat panel ditutup
        // supaya daftar tersaring tidak berkedip menjadi penuh
        // selama animasi keluar; dikosongkan saat panel dibuka lagi.
        .clickable{panelFolder=false
         scope.launch{bukaAlbum(a,urutan)}}
        .padding(horizontal=12.dp,vertical=8.dp)
        .semantics{contentDescription="Folder ${a.nama}, ${a.jumlah} foto"
         selected=aktif},
        verticalAlignment=Alignment.CenterVertically){
        ThumbGaleri(a.sampul?.let{FotoGaleri(it,a.sampulDiubah)},gelap,
         Modifier.size(40.dp).clip(BentukRadius4))
        Text(a.nama,color=teks,fontSize=15.sp,lineHeight=22.5.sp,fontWeight=FontWeight.Bold,
         maxLines=1,overflow=TextOverflow.Ellipsis,
         modifier=Modifier.weight(1f).padding(start=12.dp))
        Text(if(aktif)"Aktif · ${a.jumlah} foto" else "${a.jumlah} foto",
         color=if(aktif)aksen else redup,fontSize=12.sp,lineHeight=18.sp,
         style=TextStyle(fontFeatureSettings="tnum",
          fontFamily=FontPlusJakartaSans))
        Box(Modifier.padding(start=8.dp)){if(aktif)IkonGF(JenisIkonGF.CENTANG,aksen,18.dp) else IkonChevron(redup,18.dp)}}}}}}
   // Panel urutan dari tombol urutan toolbar atas
   PanelGaleri(panelUrutan,Modifier.align(Alignment.BottomCenter).navigationBarsPadding()){
    Column(Modifier.fillMaxWidth().facetConsoleGlass(gelap)
     .telanGestur()
     .semantics{paneTitle="Urutan"}
     .padding(horizontal=12.dp,vertical=12.dp)){
     Box(Modifier.align(Alignment.CenterHorizontally).width(48.dp).height(5.dp)
      .clip(BentukKapsul).background(aksen.copy(alpha=0.55f)))
     Spacer(Modifier.height(8.dp))
     LaunchedEffect(panelUrutan){
      if(panelUrutan)try{fokusPanelUrutan.requestFocus()}
      catch(e:Exception){}}
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     Text("Urutkan foto",color=teks,fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f)
      .focusRequester(fokusPanelUrutan).focusable().semantics{heading()})
     Box(Modifier.size(48.dp).clickable{panelUrutan=false}.semantics{contentDescription="Tutup urutan"},
      contentAlignment=Alignment.Center){IkonTutup(redup,22.dp)}
    }
     Column(Modifier.heightIn(max=380.dp)
      .verticalScroll(rememberScrollState())){
     NAMA_URUTAN_GALERI.forEachIndexed{i,nama->
      val aktif=i==urutan
      Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
       .clip(BentukRadius4)
       .background(if(aktif)soft else Color.Transparent)
       .clickable{urutan=i;panelUrutan=false
        albumAktif?.let{a->scope.launch{bukaAlbum(a,i)}}}
       .padding(horizontal=14.dp,vertical=12.dp)
       .semantics{contentDescription="Urutan $nama";selected=aktif},
       verticalAlignment=Alignment.CenterVertically){
       Text(nama,color=teks,fontSize=14.sp,lineHeight=20.sp,fontWeight=if(aktif)FontWeight.Bold else FontWeight.Medium,
        modifier=Modifier.weight(1f))
       if(aktif)IkonGF(JenisIkonGF.CENTANG,aksen,20.dp)}
      if(i<NAMA_URUTAN_GALERI.lastIndex)HorizontalDivider(color=garis.copy(alpha=.40f))}}}}
 }
}

// Separate real composable methods to avoid an oversized DEX method/register
// allocation in GaleriNative (ART VerifyError reproduced on API 30 and 34).
// Layout, styling and selection state remain owned by the existing gallery.
@Composable private fun KepalaGaleriG2(gelap:Boolean,palet:PaletGaleriG2,
 latarSemantik:Modifier,labelKembali:String,namaAlbum:String?,
 panelTerbuka:Boolean,panelFolder:Boolean,putaranChevronFolder:State<Float>,
 izinTerbatas:Boolean,onBatal:()->Unit,onFolder:(Boolean)->Unit,
 onUrutan:()->Unit,onTambahIzin:()->Unit){
 val garis=palet.garis;val teks=palet.teks;val redup=palet.redup;val aksen=palet.aksen
 val sumberKembali=remember{MutableInteractionSource()}
 val sumberFolder=remember{MutableInteractionSource()}
 val sumberCari=remember{MutableInteractionSource()}
 val sumberUrut=remember{MutableInteractionSource()}
  Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min=56.dp)
   .padding(start=4.dp,end=16.dp).then(latarSemantik),
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.spacedBy(4.dp)){
   Box(Modifier.size(48.dp)
    .clickable(sumberKembali,indication=null,enabled=!panelTerbuka){onBatal()}
    .tekanSkala(sumberKembali,0.98f)
    .semantics{role=Role.Button;contentDescription=labelKembali},
    contentAlignment=Alignment.Center){IkonChevron(teks,24.dp,kiri=true)}
   Text("Pilih Foto",color=teks,fontSize=22.sp,lineHeight=28.sp,
    fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f).semantics{heading()})}
  Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
   .panelCeramic(gelap,13.dp).then(latarSemantik),
   verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.weight(1f).heightIn(min=48.dp)
    .clickable(sumberFolder,indication=null,enabled=!panelTerbuka){
     onFolder(false)}
    .tekanSkala(sumberFolder,0.98f)
    .padding(horizontal=14.dp)
    .semantics{role=Role.Button;contentDescription="Pilih folder"
     stateDescription=if(panelFolder)"terbuka" else "tertutup"},
    contentAlignment=Alignment.CenterStart){
    Row(verticalAlignment=Alignment.CenterVertically){
     Text(namaAlbum?:"Terbaru",color=teks,
      fontSize=15.sp,fontWeight=FontWeight.Bold,maxLines=1,
      overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f,fill=false))
     Spacer(Modifier.width(8.dp))
     Box(Modifier.graphicsLayer{
      rotationZ=90f+180f*putaranChevronFolder.value}){
      IkonChevron(redup,18.dp,tebal=1.9f)}}}
   Box(Modifier.width(1.dp).height(30.dp).background(garis))
   Box(Modifier.size(56.dp,48.dp)
    .clickable(sumberCari,indication=null,enabled=!panelTerbuka){
     onFolder(true)}
    .tekanSkala(sumberCari,0.98f)
    .semantics{role=Role.Button;contentDescription="Cari folder"},
    contentAlignment=Alignment.Center){IkonGF(JenisIkonGF.CARI,teks,22.dp)}
   Box(Modifier.size(56.dp,48.dp)
    .clickable(sumberUrut,indication=null,enabled=!panelTerbuka){onUrutan()}
    .tekanSkala(sumberUrut,0.98f)
    .semantics{role=Role.Button;contentDescription="Urutkan foto"},
    contentAlignment=Alignment.Center){IkonGF(JenisIkonGF.URUT,teks,22.dp)}}
  if(izinTerbatas){
   // Jalur tambah foto izin terbatas: minta izin yang sama lagi
   // membuka pemilih foto sistem untuk menambah foto yang boleh
   // dilihat galeri, tanpa keluar ke Pengaturan.
   Row(Modifier.fillMaxWidth().then(latarSemantik)
    .padding(horizontal=16.dp,vertical=2.dp),
    verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(10.dp)){
    Text("Hanya foto pilihan yang tampil.",color=redup,
     fontSize=13.sp,lineHeight=19.5.sp,
     fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
    Box(Modifier.heightIn(min=48.dp)
     .keyCeramic(gelap,SkyGlass.RadiusKartu)
     .clickable(enabled=!panelTerbuka){
      onTambahIzin()}
     .padding(horizontal=14.dp,vertical=10.dp)
     .semantics{role=Role.Button
      contentDescription="Tambah foto dari galeri, "+
       "izin foto terbatas"},
     contentAlignment=Alignment.Center){
     Text("Tambah foto",color=aksen,fontSize=13.sp,
      lineHeight=19.5.sp,fontWeight=FontWeight.ExtraBold,
      maxLines=1)}}}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun GridGaleriG2(gelap:Boolean,palet:PaletGaleriG2,
 foto:List<FotoGaleri>,dipilih:List<Uri>,urutan:Int,adaHalamanLagi:Boolean,
 keadaanGrid:LazyGridState,ukuranGridThumb:Int,panelTerbuka:Boolean,
 onPilih:(Uri)->Unit){
 val teks=palet.teks;val redup=palet.redup;val aksen=palet.aksen;val diAksen=palet.diAksen
 val zona=ZoneId.systemDefault()
 val hariIni=LocalDate.now(zona)
 val bagianTanggal=remember(foto,urutan,zona){
  bagianTanggalGaleri(foto.map{it.tanggalMillis},urutan,zona)}
  // Lencana memakai kemunculan pertama; salinan duplikat
  // tetap tampil di tray dengan urutannya sendiri.
  val petaPilihan=remember(dipilih){
   val peta=mutableMapOf<Uri,Int>()
   dipilih.forEachIndexed{i,uri->
    if(uri !in peta)peta[uri]=i};peta}
  @Composable fun UbinFoto(i:Int,f:FotoGaleri){
   val urutanPilih=petaPilihan[f.uri]?:-1
   val bentuk=RoundedCornerShape(3.5.dp)
   Box(Modifier.aspectRatio(1f).clip(bentuk)
    .clickable(enabled=!panelTerbuka){
     onPilih(f.uri)}
    .semantics{role=Role.Button;contentDescription="Foto ${i+1}"+
     if(urutanPilih>=0)", dipilih urutan ${urutanPilih+1}"+
      ", ketuk untuk lepas pilihan" else ""
     selected=urutanPilih>=0}){
    ThumbGaleri(f,gelap,Modifier.fillMaxSize(),
     ukuran=ukuranGridThumb)
    if(urutanPilih>=0){
     Box(Modifier.fillMaxSize().border(1.5.dp,aksen,bentuk))
     Box(Modifier.align(Alignment.TopEnd).padding(5.dp)
      .size(24.dp).clip(RoundedCornerShape(8.dp)).background(aksen),
      contentAlignment=Alignment.Center){
      Text("${urutanPilih+1}",color=diAksen,fontSize=12.sp,
       fontWeight=FontWeight.Bold)}}}}
  LazyVerticalGrid(GridCells.Fixed(4),
     Modifier.fillMaxSize().testTag("facet-gallery-grid"),state=keadaanGrid,
     contentPadding=PaddingValues(start=12.dp,end=12.dp,top=8.dp,bottom=12.dp),
     horizontalArrangement=Arrangement.spacedBy(4.dp),
     verticalArrangement=Arrangement.spacedBy(4.dp)){
     if(bagianTanggal.isEmpty()){
      itemsIndexed(foto,key={_,f->f.uri.toString()},contentType={_,_->"foto"}){i,f->
       UbinFoto(i,f)}
     }else bagianTanggal.forEachIndexed{indeksBagian,bagian->
      // Header full-span tetap memakai key dari foto pertama grup;
      // tanggal sama yang berlanjut di halaman berikut tidak mengganti key.
      item(key="tanggal:${foto[bagian.awal].uri}",
       span={GridItemSpan(maxLineSpan)},contentType="tanggal"){
       val jumlah=if(adaHalamanLagi&&indeksBagian==bagianTanggal.lastIndex)
        "${bagian.jumlah}+ foto" else "${bagian.jumlah} foto"
       Row(Modifier.fillMaxWidth().padding(start=4.dp,end=4.dp,
        top=if(indeksBagian==0)3.dp else 14.dp,bottom=7.dp),
        verticalAlignment=Alignment.CenterVertically){
        Text(labelTanggalGaleri(bagian.tanggal,hariIni),color=teks,
         fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold,
         modifier=Modifier.weight(1f).semantics{heading()})
        Text(jumlah,color=redup,fontSize=12.sp,lineHeight=17.sp,
         fontWeight=FontWeight.SemiBold)}}
      items(count=bagian.jumlah,key={foto[bagian.awal+it].uri.toString()},
       contentType={"foto"}){lokal->
       val global=bagian.awal+lokal
       UbinFoto(global,foto[global])}}
    }
}

@Composable private fun FooterGaleriG2(gelap:Boolean,palet:PaletGaleriG2,
 latarSemantik:Modifier,dipilih:List<Uri>,foto:List<FotoGaleri>,
 maksPilih:Int,panelTerbuka:Boolean,pesanMentok:Boolean,keadaanTray:LazyListState,
 onLepas:(Int)->Unit,onSelesai:(List<Uri>)->Unit){
 val teks=palet.teks;val redup=palet.redup;val aksen=palet.aksen;val diAksen=palet.diAksen
 val bahaya=SkyGlass.bahayaGaleri(gelap)
  // Lookup foto tray lewat peta supaya item tray tidak memindai
  // seluruh daftar foto; kemunculan pertama menang seperti lama.
  val petaFoto=remember(foto){
   val peta=mutableMapOf<Uri,FotoGaleri>()
   foto.forEach{f->if(f.uri !in peta)peta[f.uri]=f};peta}
  // Aksi utama berada di luar LazyGrid: tidak menutupi foto atau nav bar.
  // Tray hanya masuk komposisi saat ada pilihan. Tombol tetap 48dp
  // pada kedua kondisi, termasuk teks peringatan batas maksimum.
  Column(Modifier.fillMaxWidth().trayCeramic(gelap,0.dp,flat=true)
   .then(latarSemantik).navigationBarsPadding()
   .testTag("g2-gallery-footer")){
   Column(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,
    top=if(dipilih.isEmpty())4.dp else 10.dp,bottom=8.dp)){
    if(dipilih.isNotEmpty()){
     Row(Modifier.fillMaxWidth().padding(bottom=7.dp),
      verticalAlignment=Alignment.CenterVertically){
      Text("Foto pilihan",color=teks,fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
      Text("${dipilih.size} dari $maksPilih",color=aksen,fontSize=13.sp,
       fontWeight=FontWeight.Bold,modifier=Modifier.semantics{
        contentDescription="${dipilih.size} dari $maksPilih foto dipilih"})}
     var pilihanSebelum by remember{mutableStateOf<List<Uri>>(emptyList())}
     LaunchedEffect(dipilih){
      val sebelum=pilihanSebelum
      pilihanSebelum=dipilih
      val perluGeser=dipilih.isNotEmpty()&&
       (dipilih.size>sebelum.size||
        (dipilih.size<sebelum.size&&sebelum.lastOrNull() !in dipilih))
      if(perluGeser)keadaanTray.animateScrollToItem(dipilih.lastIndex)}
     LazyRow(Modifier.fillMaxWidth().testTag("facet-selection-tray"),
      state=keadaanTray,horizontalArrangement=Arrangement.spacedBy(9.dp)){
      itemsIndexed(dipilih,key={i,uri->"$i-$uri"}){i,uri->
       val bentuk=RoundedCornerShape(5.dp)
       Box(Modifier.size(56.dp).clip(bentuk)
        .clickable(enabled=!panelTerbuka){onLepas(i)}
        .semantics{role=Role.Button
         contentDescription="Foto pilihan urutan ${i+1}, ketuk untuk lepas pilihan"}){
        ThumbGaleri(petaFoto[uri]?:FotoGaleri(uri,0L),gelap,
         Modifier.fillMaxSize().border(1.3.dp,aksen,bentuk))
        Box(Modifier.align(Alignment.TopEnd).padding(3.dp)
         .size(16.dp).clip(RoundedCornerShape(5.dp)).background(aksen),
         contentAlignment=Alignment.Center){
         Text("${i+1}",color=diAksen,fontSize=10.sp,lineHeight=12.sp,
          fontWeight=FontWeight.Bold)}}}}
     Spacer(Modifier.height(12.dp))
    }else Text("0 / $maksPilih dipilih",color=redup,fontSize=12.sp,
     lineHeight=17.sp,fontWeight=FontWeight.SemiBold,
     modifier=Modifier.padding(bottom=4.dp).semantics{
      contentDescription="0 dari $maksPilih foto dipilih"})
    if(pesanMentok&&dipilih.size>=maksPilih){
     val pesan="Sudah mentok $maksPilih foto. Lepas satu pilihan dulu untuk memilih foto lain."
     Text(pesan,color=bahaya,fontSize=13.sp,lineHeight=19.5.sp,
      fontWeight=FontWeight.Bold,modifier=Modifier.padding(bottom=8.dp)
       .semantics{liveRegion=LiveRegionMode.Polite;contentDescription=pesan})}
    val aktif=dipilih.isNotEmpty()
    val sumberSelesai=remember{MutableInteractionSource()}
    Box(Modifier.fillMaxWidth().heightIn(min=48.dp)
     .clickable(sumberSelesai,indication=null,enabled=aktif&&!panelTerbuka){onSelesai(dipilih)}
     .tekanSkala(sumberSelesai,0.98f)
     .then(if(aktif)Modifier.aksiCeramic(gelap,13.dp)
      else Modifier.fieldCeramic(gelap,RoundedCornerShape(13.dp)))
     .padding(horizontal=16.dp,vertical=6.dp)
     .testTag("g2-gallery-selesai")
     .semantics(mergeDescendants=true){role=Role.Button
      if(!aktif||panelTerbuka)disabled()
      contentDescription=if(aktif)"Selesai memilih ${dipilih.size} foto"
       else "Selesai, belum ada foto terpilih"},
     contentAlignment=Alignment.Center){
     Text("Selesai",color=if(aktif)diAksen else redup,fontSize=15.sp,
      lineHeight=21.sp,fontWeight=FontWeight.Bold)}}}
}

@Composable private fun KeadaanGaleri(gelap:Boolean,teks:Color,redup:Color,
 judul:String,sub:String?,aksi:String?,memuat:Boolean=false,
 aksiSekunder:String?=null,onSekunder:()->Unit={},onAksi:()->Unit){
 BoxWithConstraints(Modifier.fillMaxSize()){
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
  .heightIn(min=maxHeight).padding(24.dp),
  horizontalAlignment=Alignment.CenterHorizontally,
  verticalArrangement=Arrangement.Center){
  if(memuat){CircularProgressIndicator(color=SkyGlass.aksen(gelap),
   modifier=Modifier.size(40.dp));Spacer(Modifier.height(16.dp))}
  Text(judul,color=teks,fontSize=16.sp,lineHeight=24.sp,
   fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,
   modifier=Modifier.semantics{heading();liveRegion=LiveRegionMode.Polite})
  if(sub!=null){Spacer(Modifier.height(8.dp))
   Text(sub,color=redup,fontSize=13.sp,lineHeight=19.5.sp,
    textAlign=TextAlign.Center)}
  if(aksi!=null){Spacer(Modifier.height(16.dp))
   TombolKeadaanGaleri(gelap,aksi,utama=aksiSekunder==null,onKlik=onAksi)}
  if(aksiSekunder!=null){Spacer(Modifier.height(8.dp))
   TombolKeadaanGaleri(gelap,aksiSekunder,utama=true,onKlik=onSekunder)}
 }}
}

@Composable private fun TombolKeadaanGaleri(gelap:Boolean,label:String,
 utama:Boolean,onKlik:()->Unit){
 val sumber=remember{MutableInteractionSource()}
 val bentuk=RoundedCornerShape(12.dp)
 Box(Modifier.widthIn(max=240.dp).fillMaxWidth().heightIn(min=48.dp)
  .clickable(sumber,indication=null,role=Role.Button,onClick=onKlik)
  .tekanSkala(sumber,0.98f)
  .then(if(utama)Modifier.aksiCeramic(gelap,12.dp)
   else Modifier.pilihanCeramic(gelap,bentuk))
  .padding(horizontal=16.dp,vertical=10.dp)
  .semantics{contentDescription=label},
  contentAlignment=Alignment.Center){
  Text(label,color=if(utama)SkyGlass.diAksen(gelap) else SkyGlass.teks(gelap),
   fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
 }
}



// Panel bawah galeri: pegas teredam kritis, jarak pendek naik
// dan turun dengan satu progres alpha dan translasi.
@Composable private fun BoxScope.PanelGaleri(terbuka:Boolean,modifier:Modifier,
 isi:@Composable ()->Unit){
 // Alpha dan translasi graphicsLayer saja tanpa animasi ukuran.
 // Bayangan panel diturunkan supaya gerak tidak berat.
 LapisanGeser(terbuka,modifier,geserY=80.dp,
  durasiMasuk=MotionBallerWorks.SHEET_MS,durasiKeluar=MotionBallerWorks.SHEET_MS){isi()}
}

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
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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

// Bentuk tetap dipakai bersama supaya tidak dialokasikan ulang
// tiap rekomposisi; tampilannya sama persis dengan bentuk lama.
private val BentukRadiusKartu=RoundedCornerShape(SkyGlass.RadiusKartu)
private val BentukRadius4=RoundedCornerShape(10.dp)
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

/** Urutan query MediaStore persis sortOrder() GalleryActivity v5.12. */
fun urutanGaleriSql(indeks:Int):String{
 val tanggal="COALESCE(${MediaStore.Images.Media.DATE_TAKEN}," +
  "${MediaStore.Images.Media.DATE_MODIFIED}*1000)"
 return when(indeks){
  1->"$tanggal ASC, ${MediaStore.Images.Media._ID} ASC"
  2->"${MediaStore.Images.Media.DISPLAY_NAME} COLLATE NOCASE ASC, ${MediaStore.Images.Media._ID} DESC"
  3->"${MediaStore.Images.Media.DISPLAY_NAME} COLLATE NOCASE DESC, ${MediaStore.Images.Media._ID} DESC"
  4->"${MediaStore.Images.Media.SIZE} DESC, ${MediaStore.Images.Media._ID} DESC"
  5->"${MediaStore.Images.Media.SIZE} ASC, ${MediaStore.Images.Media._ID} DESC"
  else->"$tanggal DESC, ${MediaStore.Images.Media._ID} DESC"}
}

data class AlbumGaleri(val id:String?,val nama:String,val jumlah:Int,val sampul:Uri?,val sampulDiubah:Long=0L)
data class FotoGaleri(val uri:Uri,val diubah:Long)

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
private fun muatFoto(ctx:Context,album:AlbumGaleri,urutan:Int,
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
   urutanGaleriSql(urutan))
  putInt(android.content.ContentResolver.QUERY_ARG_LIMIT,batas)
  putInt(android.content.ContentResolver.QUERY_ARG_OFFSET,offset)}
 ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
  arrayOf(MediaStore.Images.Media._ID,MediaStore.Images.Media.DATE_MODIFIED),
  argumen,null)?.use{cursor->
  val idCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
  val ubahCol=cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
  while(cursor.moveToNext())hasil.add(FotoGaleri(
   Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
    cursor.getLong(idCol).toString()),cursor.getLong(ubahCol)))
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
private fun ambilThumb(ctx:Context,foto:FotoGaleri,ukuran:Int=256):Bitmap?{
 val kunci="${foto.uri}|${foto.diubah}|$ukuran"
 cacheThumb.get(kunci)?.let{return it}
 // OutOfMemoryError bukan Exception: tanpa tangkapan khusus
 // thumbnail yang kehabisan memori menjatuhkan proses. Cache
 // dikosongkan dan placeholder tampil, galeri tetap hidup.
 val bitmap=try{
  if(Build.VERSION.SDK_INT>=29)
   ctx.contentResolver.loadThumbnail(foto.uri,Size(ukuran,ukuran),null)
  else decodeSampel(ctx,foto.uri,ukuran)
 }catch(e:OutOfMemoryError){cacheThumb.evictAll();return null}
  catch(e:Exception){null}?:try{decodeSampel(ctx,foto.uri,ukuran)}
  catch(e:OutOfMemoryError){cacheThumb.evictAll();return null}
  catch(e:Exception){null}
 if(bitmap!=null)try{cacheThumb.put(kunci,bitmap)}
  catch(e:OutOfMemoryError){cacheThumb.evictAll()}
 return bitmap
}
// Batas paralel thumbnail: scroll cepat tidak membanjiri IO MediaStore.
private val izinThumb=Semaphore(4)

@Composable private fun ThumbGaleri(foto:FotoGaleri?,gelap:Boolean,
 modifier:Modifier=Modifier,deskripsi:String?=null,
 animasiMasuk:Boolean=true){
 val ctx=LocalContext.current
 val bitmap by produceState<Bitmap?>(null,foto){
  value=null
  value=if(foto==null)null else izinThumb.withPermit{
   withContext(Dispatchers.IO){ambilThumb(ctx,foto)}}}
 Box(modifier.background(SkyGlass.permukaanDalam(gelap))
  .then(if(deskripsi!=null)Modifier.semantics{contentDescription=deskripsi}
   else Modifier),contentAlignment=Alignment.Center){
  val b=bitmap
  if(b!=null&&!b.isRecycled){
   if(animasiMasuk)
    androidx.compose.animation.Crossfade(b,
     animationSpec=tween(durasiGerak(240),easing=SkyGlass.Kurva),
     label="thumb"){bm->
     Image(bm.asImageBitmap(),deskripsi,Modifier.fillMaxSize(),
      contentScale=ContentScale.Crop)}
   else Image(b.asImageBitmap(),deskripsi,Modifier.fillMaxSize(),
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
 // Aurora Glass blend: permukaan kaca bersama SkyGlass yang
 // sama dengan editor (dock untuk kepala/tray, lembar untuk
 // panel), di atas LatarSkyGlass bersama. Foto dan thumbnail
 // tetap netral tanpa aurora.
 val panelKaca=SkyGlass.permukaanDock(gelap)
 val lembarKaca=SkyGlass.permukaanLembar(gelap)
 val soft=SkyGlass.permukaanDalam(gelap)
 val garis=SkyGlass.tepiKartu(gelap)
 val teks=SkyGlass.teks(gelap)
 val redup=SkyGlass.redup(gelap)
 val aksen=if(gelap)SkyGlass.MintGridFoto else SkyGlass.aksen(gelap)
 val diAksen=if(gelap)SkyGlass.OrbNavyGridFoto else SkyGlass.diAksen(gelap)
 val bahaya=SkyGlass.bahayaGaleri(gelap)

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
   val hasil=withContext(Dispatchers.IO){muatFoto(ctx,a,urut)}
   if(gen!=generasi)return
   offsetGaleri=hasil.size
   foto=hasil.distinctBy{it.uri};keadaan=if(hasil.isEmpty())"kosong" else "terisi"
   adaHalamanLagi=hasil.size>=UKURAN_HALAMAN_GALERI
  }catch(e:CancellationException){throw e}
  catch(e:Exception){if(gen==generasi)keadaan="error"}}
 suspend fun muatHalamanBerikut(){
  val a=albumAktif?:return
  if(!adaHalamanLagi||memuatHalaman)return
  val gen=generasi;memuatHalaman=true
  try{
   val hasil=withContext(Dispatchers.IO){
    muatFoto(ctx,a,urutan,offset=offsetGaleri)}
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
 // Paging bertahap: halaman berikut dimuat sebelum ujung tercapai.
 LaunchedEffect(keadaanGrid,foto.size,adaHalamanLagi){
  snapshotFlow{keadaanGrid.layoutInfo.visibleItemsInfo
   .lastOrNull()?.index?:0}
   .collect{terakhir->
    if(adaHalamanLagi&&foto.isNotEmpty()&&
     terakhir>=foto.size-24)muatHalamanBerikut()}}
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

 // v0.237: tanpa LatarSkyGlass kedua. Latar bersama dari
 // MainActivity tampil tembus, jadi aurora tidak dobel
 // dan tidak tertutup warna rata opak.
 Box(Modifier.fillMaxSize()){
 Column(Modifier.fillMaxSize()){
  // Kepala Aurora Glass melayang: chevron keluar/kembali +
  // "Pilih foto" pada kartu kaca membulat.
  Row(Modifier.fillMaxWidth().heightIn(min=56.dp)
   .background(panelKaca)
   .padding(top=WindowInsets.statusBars.asPaddingValues()
    .calculateTopPadding(),start=8.dp,end=8.dp)
   .then(latarSemantik)
   .padding(horizontal=0.dp,vertical=4.dp),
   verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(48.dp)
    .clickable(enabled=!panelTerbuka){onBatal()}
    .semantics{contentDescription=labelKembali},
    contentAlignment=Alignment.Center){IkonChevron(teks,22.dp,kiri=true)}
   Column(Modifier.weight(1f).padding(start=6.dp)){
    Text("Pilih Foto",color=teks,fontSize=22.sp,lineHeight=29.sp,
     fontWeight=FontWeight.ExtraBold,modifier=Modifier.semantics{heading()})
    Text("Susun kolase HD",color=redup,fontSize=12.sp,lineHeight=17.sp)
   }
   Box(Modifier.clip(BentukRadiusKartu).background(SkyGlass.pilihanWorkspace(gelap))
    .padding(horizontal=12.dp,vertical=8.dp)
    .semantics{contentDescription="${dipilih.size} dari $maksPilih foto dipilih"},
    contentAlignment=Alignment.Center){
    Text("${dipilih.size}/$maksPilih",color=SkyGlass.aksen(gelap),fontSize=14.sp,
     fontWeight=FontWeight.ExtraBold,
     style=TextStyle(fontFeatureSettings="tnum",fontFamily=FontPlusJakartaSans))
   }}
  Row(Modifier.fillMaxWidth().then(latarSemantik)
   .padding(horizontal=16.dp,vertical=8.dp),
   horizontalArrangement=Arrangement.spacedBy(8.dp),
   verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.weight(1f).heightIn(min=48.dp)
    .clip(BentukRadiusKartu)
     .background(SkyGlass.permukaanSel(gelap))
    .clickable(enabled=!panelTerbuka){
     fokusCariOtomatis=false;cariFolder=""
     panelUrutan=false;panelFolder=true}
    .padding(horizontal=12.dp)
    .semantics{role=Role.Button
     contentDescription="Pilih folder"
     stateDescription=if(panelFolder)"terbuka" else "tertutup"},
    contentAlignment=Alignment.CenterStart){
    Row(verticalAlignment=Alignment.CenterVertically){
     Text(albumAktif?.nama?:"Terbaru",color=teks,
      fontSize=13.sp,fontWeight=FontWeight.ExtraBold,maxLines=2,softWrap=true,overflow=TextOverflow.Clip,
      modifier=Modifier.weight(1f))
     Spacer(Modifier.width(6.dp))
     // IkonChevron bawaan menunjuk kanan; putar 90 derajat jadi
     // chevron bawah yang jelas, tambah 180 derajat saat terbuka.
     // Nilai animasi hanya dibaca di graphicsLayer (fase gambar).
     Box(Modifier.graphicsLayer{
      rotationZ=90f+180f*putaranChevronFolder.value}){
      IkonChevron(aksen,20.dp,tebal=1.9f)}}}
   Box(Modifier.size(48.dp).clip(BentukRadiusKartu)
    .background(SkyGlass.permukaanSel(gelap))
    .border(1.dp,garis,BentukRadiusKartu)
    .clickable(enabled=!panelTerbuka){
     fokusCariOtomatis=true;cariFolder=""
     panelUrutan=false;panelFolder=true}
    .semantics{role=Role.Button
     contentDescription="Cari folder"},
    contentAlignment=Alignment.Center){
    IkonGF(JenisIkonGF.CARI,aksen,22.dp)}
   Box(Modifier.size(48.dp).clip(BentukRadiusKartu)
    .background(SkyGlass.permukaanSel(gelap))
    .border(1.dp,garis,BentukRadiusKartu)
    .clickable(enabled=!panelTerbuka){
     panelFolder=false;panelUrutan=true}
    .semantics{role=Role.Button
     contentDescription="Urutkan foto"},
    contentAlignment=Alignment.Center){
    IkonGF(JenisIkonGF.URUT,aksen,22.dp)}}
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
     .clip(BentukRadiusKartu)
     .background(SkyGlass.permukaanSel(gelap))
     .border(1.dp,garis,BentukRadiusKartu)
     .clickable(enabled=!panelTerbuka){
      pernahMinta=true;mintaIzin.launch(izinGaleriDiminta())}
     .padding(horizontal=14.dp,vertical=10.dp)
     .semantics{role=Role.Button
      contentDescription="Tambah foto dari galeri, "+
       "izin foto terbatas"},
     contentAlignment=Alignment.Center){
     Text("Tambah foto",color=aksen,fontSize=13.sp,
      lineHeight=19.5.sp,fontWeight=FontWeight.ExtraBold,
      maxLines=1)}}}
  // Lencana memakai kemunculan pertama; salinan duplikat
  // tetap tampil di tray dengan urutannya sendiri.
  val petaPilihan=remember(dipilih){
   val peta=mutableMapOf<Uri,Int>()
   dipilih.forEachIndexed{i,uri->
    if(uri !in peta)peta[uri]=i};peta}
  // Lookup foto tray lewat peta supaya item tray tidak memindai
  // seluruh daftar foto; kemunculan pertama menang seperti lama.
  val petaFoto=remember(foto){
   val peta=mutableMapOf<Uri,FotoGaleri>()
   foto.forEach{f->if(f.uri !in peta)peta[f.uri]=f};peta}
  Box(Modifier.weight(1f).fillMaxWidth()){
   Box(Modifier.fillMaxSize().then(latarSemantik)){
   when{
    !berizin->KeadaanGaleri(gelap,teks,redup,soft,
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
    keadaan=="memuat"->KeadaanGaleri(gelap,teks,redup,soft,
     "Memuat foto…",null,null,memuat=true){}
    keadaan=="kosong"->KeadaanGaleri(gelap,teks,redup,soft,
     "Belum ada foto","Pilih folder lain.",
     if(album.size>1)"Pilih Folder" else null){
      fokusCariOtomatis=false;cariFolder=""
      panelUrutan=false;panelFolder=true}
    keadaan=="error"->KeadaanGaleri(gelap,teks,redup,soft,
     "Galeri tidak bisa dibaca","Coba lagi.",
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
    else->LazyVerticalGrid(GridCells.Adaptive(minSize=92.dp),
     Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=10.dp),state=keadaanGrid,
     horizontalArrangement=Arrangement.spacedBy(8.dp),
     verticalArrangement=Arrangement.spacedBy(8.dp)){
     itemsIndexed(foto,key={_,f->f.uri.toString()}){i,f->
      val urutanPilih=petaPilihan[f.uri]?:-1
      Box(Modifier.aspectRatio(1f)
       .shadow(if(urutanPilih>=0)6.dp else 1.dp,
        BentukRadius4)
       .clip(BentukRadius4)
       .border(1.dp,garis,BentukRadius4)
       .clickable{
        if(panelFolder){panelFolder=false;return@clickable}
        if(panelUrutan){panelUrutan=false;return@clickable}
        val sebelum=dipilih
        dipilih=pilihGaleri(dipilih,f.uri,maksPilih,gantiSatu)
        if(dipilih==sebelum&&f.uri !in sebelum)pesanMentok=true}
       .semantics{contentDescription="Foto ${i+1}"+
        if(urutanPilih>=0)", dipilih urutan ${urutanPilih+1}"+
         ", ketuk untuk lepas pilihan" else ""
        selected=urutanPilih>=0}){
       ThumbGaleri(f,gelap,Modifier.fillMaxSize(),
        animasiMasuk=!keadaanGrid.isScrollInProgress)
       if(urutanPilih>=0){
        Box(Modifier.fillMaxSize().border(2.dp,aksen,BentukRadius4))
        Box(Modifier.align(Alignment.TopEnd).padding(6.dp)
         .size(28.dp)
         .clip(BentukKapsul).background(aksen),
         contentAlignment=Alignment.Center){
         Text("${urutanPilih+1}",color=diAksen,fontSize=13.sp,
          fontWeight=FontWeight.Bold)}}}}}}}
   // Scrim penelan sentuh panel (ketuk luar menutup, tidak memilih).
   // Progres pegas kritis 360ms yang sama dengan panel dan selama
   // panel keluar sentuhan tetap ditelan lapisan ini.
   LapisanGeser(panelFolder||panelUrutan,
    durasiMasuk=360,durasiKeluar=360,penuh=true){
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
    .imePadding()){
    Column(Modifier.fillMaxWidth().padding(8.dp)
     .shadow(12.dp,BentukRadiusKartu)
     .permukaanRata(SkyGlass.RadiusKartu,lembarKaca,garis)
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
     Text("Folder",color=teks,fontSize=16.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(horizontal=4.dp,vertical=8.dp)
       .focusRequester(fokusPanelFolder).focusable()
       .semantics{heading()})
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
        Box(Modifier.padding(start=8.dp)){IkonChevron(redup,18.dp)}}}}}}
   // Panel urutan dari tombol urutan toolbar atas
   PanelGaleri(panelUrutan,Modifier.align(Alignment.BottomCenter)){
    Column(Modifier.fillMaxWidth().padding(8.dp)
     .shadow(12.dp,BentukRadiusKartu)
     .permukaanRata(SkyGlass.RadiusKartu,lembarKaca,garis)
     .telanGestur()
     .semantics{paneTitle="Urutan"}
     .padding(horizontal=12.dp,vertical=12.dp)){
     Box(Modifier.align(Alignment.CenterHorizontally).width(48.dp).height(5.dp)
      .clip(BentukKapsul).background(aksen.copy(alpha=0.55f)))
     Spacer(Modifier.height(8.dp))
     LaunchedEffect(panelUrutan){
      if(panelUrutan)try{fokusPanelUrutan.requestFocus()}
      catch(e:Exception){}}
     Text("Urutan",color=teks,fontSize=16.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(horizontal=4.dp,vertical=8.dp)
       .focusRequester(fokusPanelUrutan).focusable()
       .semantics{heading()})
     Column(Modifier.heightIn(max=380.dp)
      .verticalScroll(rememberScrollState())){
     NAMA_URUTAN_GALERI.forEachIndexed{i,nama->
      val aktif=i==urutan
      Row(Modifier.fillMaxWidth().heightIn(min=52.dp)
       .clip(BentukRadius4)
       .background(if(aktif)soft else Color.Transparent)
       .border(1.dp,if(aktif)aksen else garis,BentukRadius4)
       .clickable{urutan=i;panelUrutan=false
        albumAktif?.let{a->scope.launch{bukaAlbum(a,i)}}}
       .padding(horizontal=14.dp,vertical=12.dp)
       .semantics{contentDescription="Urutan $nama";selected=aktif},
       verticalAlignment=Alignment.CenterVertically){
       Text(nama,color=teks,fontSize=15.sp,lineHeight=22.5.sp,fontWeight=FontWeight.Bold,
        modifier=Modifier.weight(1f))
       if(aktif)IkonGF(JenisIkonGF.CENTANG,aksen,20.dp)}
      Spacer(Modifier.height(6.dp))}}}}}
  if(pesanMentok&&dipilih.size>=maksPilih){
   val pesan="Sudah mentok $maksPilih foto. "+
    "Lepas satu pilihan dulu untuk memilih foto lain."
   Row(Modifier.fillMaxWidth().background(panelKaca)
    .then(latarSemantik)
    .padding(horizontal=16.dp,vertical=8.dp)
    .semantics{liveRegion=LiveRegionMode.Polite
     contentDescription=pesan}){
    Text(pesan,color=bahaya,fontSize=13.sp,lineHeight=19.5.sp,
     fontWeight=FontWeight.Bold)}}
  // Bawah hanya tray foto terpilih + Selesai pada pil kaca
  // Aurora melayang. Folder hanya di toolbar atas.
  Row(Modifier.fillMaxWidth()
   .padding(horizontal=12.dp)
   .padding(bottom=WindowInsets.navigationBars
    .asPaddingValues().calculateBottomPadding()+8.dp,top=6.dp)
   .shadow(10.dp,BentukRadiusKartu)
   .permukaanRata(SkyGlass.RadiusKartu,panelKaca,garis)
   .then(latarSemantik)
   .padding(horizontal=10.dp,vertical=10.dp),
   horizontalArrangement=Arrangement.spacedBy(10.dp),
   verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.weight(1f).heightIn(min=52.dp)
    .clip(BentukRadiusKartu)
    .background(SkyGlass.permukaanSel(gelap))
    .border(1.dp,garis,BentukRadiusKartu)
    .padding(horizontal=8.dp,vertical=4.dp),
    contentAlignment=Alignment.CenterStart){
    if(dipilih.isEmpty())
     Text("Belum ada foto terpilih",color=redup,fontSize=13.sp,
      lineHeight=19.5.sp,fontWeight=FontWeight.Bold,maxLines=1,
      overflow=TextOverflow.Ellipsis)
    else{
     // Tray otomatis menggulir foto terakhir terlihat saat
     // pilihan bertambah, dan ke terakhir baru saat yang
     // terakhir dilepas. Tray berbobot sisa lebar sehingga
     // tidak pernah menutupi tombol Selesai.
     var pilihanSebelum by remember{
      mutableStateOf<List<Uri>>(emptyList())}
     LaunchedEffect(dipilih){
      val sebelum=pilihanSebelum
      pilihanSebelum=dipilih
      val perluGeser=dipilih.isNotEmpty()&&
       (dipilih.size>sebelum.size||
        (dipilih.size<sebelum.size&&
         sebelum.lastOrNull() !in dipilih))
      if(perluGeser)keadaanTray.animateScrollToItem(
       dipilih.lastIndex)}
     LazyRow(Modifier.fillMaxWidth().padding(horizontal=4.dp),state=keadaanTray,
      horizontalArrangement=Arrangement.spacedBy(8.dp),
      verticalAlignment=Alignment.CenterVertically){
      itemsIndexed(dipilih,
       key={i,uri->"$i-$uri"}){i,uri->
       Box(Modifier.size(48.dp).clip(BentukRadius4)
        // Panel folder/urutan modal: tray tidak bisa ditekan.
        .clickable(enabled=!panelTerbuka){dipilih=dipilih.filterIndexed{j,_ ->j!=i}}
        .semantics{role=Role.Button
         contentDescription="Foto pilihan urutan ${i+1}, "+
          "ketuk untuk lepas pilihan"}){
        ThumbGaleri(FotoGaleri(uri,
         petaFoto[uri]?.diubah?:0L),gelap,
         Modifier.fillMaxSize().clip(BentukRadius4)
          .border(2.dp,aksen,BentukRadius4))
        Box(Modifier.align(Alignment.TopEnd)
         .size(22.dp)
         .clip(BentukKapsul).background(aksen),
         contentAlignment=Alignment.Center){
         Text("${i+1}",color=diAksen,fontSize=10.sp,
          fontWeight=FontWeight.ExtraBold)}}}}}}
val aktif=dipilih.isNotEmpty()
   Box(Modifier.heightIn(min=52.dp)
    .alpha(if(aktif)1f else 0.72f)
    .shadow(if(aktif)8.dp else 0.dp,BentukRadiusKartu)
    .clip(BentukRadiusKartu)
    // Terang solid GradasiKirimWaAkhir supaya teks putih tidak
    // jatuh ke ujung biru langit berkontras rendah; Gelap tetap
    // aksen mint solid seperti gradasi lama yang kedua ujungnya sama.
    .background(if(aktif)
      if(gelap)aksen else SkyGlass.GradasiKirimWaAkhir
     else soft)
    .then(if(aktif)Modifier else Modifier.border(1.dp,garis,
      BentukRadiusKartu))
    .semantics(mergeDescendants=true){role=Role.Button
     if(!aktif)disabled()
     contentDescription=if(aktif)
      "Selesai memilih ${dipilih.size} foto"
      else "Selesai, belum ada foto terpilih"}
    .clickable(enabled=aktif&&!panelTerbuka){onSelesai(dipilih)}
    .padding(horizontal=22.dp,vertical=11.dp),
    contentAlignment=Alignment.Center){
     Text(if(aktif)"Lanjut · ${dipilih.size}" else "Lanjut",
     color=if(aktif)diAksen else redup,
     fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1,
     overflow=TextOverflow.Ellipsis)}}}
 }
}

@Composable private fun KeadaanGaleri(gelap:Boolean,teks:Color,redup:Color,
 soft:Color,judul:String,sub:String?,aksi:String?,memuat:Boolean=false,
 aksiSekunder:String?=null,onSekunder:()->Unit={},onAksi:()->Unit){
 Column(Modifier.fillMaxSize().padding(24.dp),
  horizontalAlignment=Alignment.CenterHorizontally,
  verticalArrangement=Arrangement.Center){
  if(memuat){CircularProgressIndicator(color=SkyGlass.aksen(gelap),
   modifier=Modifier.size(40.dp));Spacer(Modifier.height(16.dp))}
  Text(judul,color=teks,fontSize=16.sp,lineHeight=24.sp,
   fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
  if(sub!=null){Spacer(Modifier.height(8.dp))
   Text(sub,color=redup,fontSize=13.sp,lineHeight=19.5.sp,
    textAlign=TextAlign.Center)}
  if(aksi!=null){Spacer(Modifier.height(16.dp))
   Box(Modifier.heightIn(min=48.dp).clip(BentukRadius4)
    .background(soft).clickable{onAksi()}
    .padding(horizontal=22.dp,vertical=11.dp)
    .semantics{contentDescription=aksi},contentAlignment=Alignment.Center){
    Text(aksi,color=teks,fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold)}}
  if(aksiSekunder!=null){Spacer(Modifier.height(8.dp))
   Button(onClick=onSekunder,modifier=Modifier.heightIn(min=48.dp),
    colors=ButtonDefaults.buttonColors(containerColor=SkyGlass.aksen(gelap),
     contentColor=SkyGlass.diAksen(gelap))){Text(aksiSekunder,fontWeight=FontWeight.Bold)}}}
}


// Panel bawah galeri: pegas teredam kritis sasaran 360ms naik
// dan turun dengan satu progres alpha dan translasi.
@Composable private fun BoxScope.PanelGaleri(terbuka:Boolean,modifier:Modifier,
 isi:@Composable ()->Unit){
 // Alpha dan translasi graphicsLayer saja tanpa animasi ukuran.
 // Bayangan panel diturunkan supaya gerak tidak berat.
 LapisanGeser(terbuka,modifier,geserY=460.dp,
  durasiMasuk=360,durasiKeluar=360){isi()}
}

package id.ballerworks.featuregridfoto
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * Galeri native Grid Foto — port GalleryActivity v5.12 ke Compose:
 * izin media (termasuk izin terbatas Android 14), album/folder + cari,
 * urutan 6 macam, grid 4 kolom, pilihan maks 10 berlencana urutan,
 * keadaan memuat/kosong/error/izin ditolak, thumbnail ter-cache.
 * Bukan Photo Picker sistem.
 */
val NAMA_URUTAN_GALERI=listOf("Terbaru","Terlama","Nama A–Z","Nama Z–A","Terbesar","Terkecil")
const val MAKS_PILIH_FOTO=10

/** Ketuk foto: pilih (maks 10) atau batalkan; urutan pilihan dipertahankan. */
fun <T> togglePilihan(dipilih:List<T>,item:T,maks:Int=MAKS_PILIH_FOTO):List<T> =
 if(item in dipilih)dipilih-item
 else if(dipilih.size>=maks)dipilih
 else dipilih+item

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

private fun izinGaleriDiberikan(ctx:Context):Boolean{
 if(Build.VERSION.SDK_INT>=34&&ContextCompat.checkSelfPermission(ctx,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==PackageManager.PERMISSION_GRANTED)
  return true // izin foto terbatas Android 14 diterima (v5.12)
 val izin=if(Build.VERSION.SDK_INT>=33)Manifest.permission.READ_MEDIA_IMAGES
  else Manifest.permission.READ_EXTERNAL_STORAGE
 return ContextCompat.checkSelfPermission(ctx,izin)==PackageManager.PERMISSION_GRANTED
}
private fun izinTerbatas(ctx:Context):Boolean=
 Build.VERSION.SDK_INT>=34&&
 ContextCompat.checkSelfPermission(ctx,
  Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==
  PackageManager.PERMISSION_GRANTED&&
 ContextCompat.checkSelfPermission(ctx,
  Manifest.permission.READ_MEDIA_IMAGES)!=
  PackageManager.PERMISSION_GRANTED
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
  proyeksi,null,null,MediaStore.Images.Media.DATE_ADDED+" DESC")?.use{cursor->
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
private fun muatFoto(ctx:Context,album:AlbumGaleri,urutan:Int):List<FotoGaleri>{
 val pilihan=if(album.id==null)null else MediaStore.Images.Media.BUCKET_ID+"=?"
 val argumen=if(album.id==null)null else arrayOf(album.id)
 val hasil=mutableListOf<FotoGaleri>()
 ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
  arrayOf(MediaStore.Images.Media._ID,MediaStore.Images.Media.DATE_MODIFIED),
  pilihan,argumen,urutanGaleriSql(urutan))?.use{cursor->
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
private fun ambilThumb(ctx:Context,foto:FotoGaleri,ukuran:Int=256):Bitmap?{
 val kunci="${foto.uri}|${foto.diubah}|$ukuran"
 cacheThumb.get(kunci)?.let{return it}
 val bitmap=try{
  if(Build.VERSION.SDK_INT>=29)
   ctx.contentResolver.loadThumbnail(foto.uri,Size(ukuran,ukuran),null)
  else decodeSampel(ctx,foto.uri,ukuran)
 }catch(e:Exception){null}?:try{decodeSampel(ctx,foto.uri,ukuran)}
  catch(e:Exception){null}
 if(bitmap!=null)cacheThumb.put(kunci,bitmap)
 return bitmap
}
@Composable private fun ThumbGaleri(foto:FotoGaleri?,gelap:Boolean,
 modifier:Modifier=Modifier,deskripsi:String?=null){
 val ctx=LocalContext.current
 val bitmap by produceState<Bitmap?>(null,foto){
  value=null
  value=if(foto==null)null else withContext(Dispatchers.IO){
   ambilThumb(ctx,foto)}}
 Box(modifier.background(if(gelap)Color(0xFF102A47) else Color(0xFFE4EDFB))
  .then(if(deskripsi!=null)Modifier.semantics{contentDescription=deskripsi}
   else Modifier),contentAlignment=Alignment.Center){
  val b=bitmap
  if(b!=null&&!b.isRecycled)
   androidx.compose.animation.Crossfade(b,
    animationSpec=tween(durasiGerak(200),easing=SkyGlass.Kurva),
    label="thumb"){bm->
    Image(bm.asImageBitmap(),deskripsi,Modifier.fillMaxSize(),
     contentScale=ContentScale.Crop)}
  else IkonGrid(SkyGlass.redup(gelap),22.dp)} // placeholder clean v5.12
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun GaleriNative(gelap:Boolean,onBatal:()->Unit,
 onSelesai:(List<Uri>)->Unit){
 val ctx=LocalContext.current
 // Palet GalleryActivity v5.12.
 val bg=if(gelap)Color(0xFF06101F) else Color(0xFFE8F1FE)
 val panel=if(gelap)Color(0xFF0D2138) else Color.White
 val soft=if(gelap)Color(0xFF102A47) else Color(0xFFE4EDFB)
 val garis=if(gelap)Color(0xFF285779) else Color(0xFFCBD5E1)
 val teks=if(gelap)Color(0xFFE8F4FF) else Color(0xFF0F172A)
 val redup=if(gelap)Color(0xFF9FC3DD) else Color(0xFF54678A)
 val aksen=if(gelap)SkyGlass.Cyan else SkyGlass.Ungu
 val diAksen=if(gelap)Color(0xFF06202B) else Color.White

 var berizin by remember{mutableStateOf(izinGaleriDiberikan(ctx))}
 var izinDitolak by remember{mutableStateOf(false)}
 var izinPermanen by remember{mutableStateOf(false)}
 var pernahMinta by remember{mutableStateOf(false)}
 val aktivitas=ctx as? android.app.Activity
 // Beri izin lewat Pengaturan sistem lalu kembali: cek ulang resume.
 DisposableEffect(aktivitas){
  val pengamat=androidx.lifecycle.LifecycleEventObserver{_,e->
   if(e==androidx.lifecycle.Lifecycle.Event.ON_RESUME){
    berizin=izinGaleriDiberikan(ctx)
    if(berizin){izinDitolak=false;izinPermanen=false}}}
  aktivitas?.let{(it as? androidx.lifecycle.LifecycleOwner)
   ?.lifecycle?.addObserver(pengamat)}
  onDispose{aktivitas?.let{(it as? androidx.lifecycle.LifecycleOwner)
   ?.lifecycle?.removeObserver(pengamat)}}}
 var album by remember{mutableStateOf<List<AlbumGaleri>>(emptyList())}
 var albumAktif by remember{mutableStateOf<AlbumGaleri?>(null)}
 var foto by remember{mutableStateOf<List<FotoGaleri>>(emptyList())}
 var dipilih by remember{mutableStateOf<List<Uri>>(emptyList())}
 var keadaan by remember{mutableStateOf("memuat")} // memuat|kosong|error|terisi
 var urutan by remember{mutableIntStateOf(0)}
 var panelFolder by remember{mutableStateOf(false)}
 var panelUrutan by remember{mutableStateOf(false)}
 var cariFolder by remember{mutableStateOf("")}
 var generasi by remember{mutableIntStateOf(0)}

 val mintaIzin=rememberLauncherForActivityResult(
  ActivityResultContracts.RequestMultiplePermissions()){
  berizin=izinGaleriDiberikan(ctx);izinDitolak=!berizin
  // Ditolak + rationale tidak lagi ditampilkan = permanen.
  if(!berizin&&pernahMinta&&aktivitas!=null){
   val izinUtama=if(Build.VERSION.SDK_INT>=33)
    Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE
   izinPermanen=!aktivitas.shouldShowRequestPermissionRationale(
    izinUtama)}}
 LaunchedEffect(Unit){if(!berizin){
  pernahMinta=true;mintaIzin.launch(izinGaleriDiminta())}}

 suspend fun bukaAlbum(a:AlbumGaleri,urut:Int){
  albumAktif=a;val gen=++generasi;keadaan="memuat"
  try{
   val hasil=withContext(Dispatchers.IO){muatFoto(ctx,a,urut)}
   if(gen!=generasi)return
   foto=hasil;keadaan=if(hasil.isEmpty())"kosong" else "terisi"
  }catch(e:CancellationException){throw e}
  catch(e:Exception){if(gen==generasi)keadaan="error"}}
 LaunchedEffect(berizin){
  if(!berizin)return@LaunchedEffect
  keadaan="memuat"
  try{
   val daftar=withContext(Dispatchers.IO){muatAlbum(ctx)}
   album=daftar
   val awal=daftar.firstOrNull()
   if(awal==null)keadaan="kosong" else bukaAlbum(awal,urutan)
  }catch(e:CancellationException){throw e}
  catch(e:Exception){keadaan="error"}}
 val scope=rememberCoroutineScope()

 BackHandler{
  when{panelUrutan->panelUrutan=false
   panelFolder->panelFolder=false
   else->onBatal()}}

 Column(Modifier.fillMaxSize().background(bg)){
  // Kepala 64dp v5.12: chevron kembali + "Pilih foto" 18 bold
  Row(Modifier.fillMaxWidth().heightIn(min=64.dp).background(panel)
   .padding(top=WindowInsets.statusBars.asPaddingValues()
    .calculateTopPadding())
   .padding(horizontal=16.dp,vertical=10.dp),
   verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(44.dp).clickable{onBatal()}
    .semantics{contentDescription="Kembali ke layar utama"},
    contentAlignment=Alignment.Center){IkonChevron(teks,22.dp,kiri=true)}
   Text("Pilih foto",color=teks,fontSize=18.sp,lineHeight=27.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.padding(start=12.dp).semantics{heading()})}
  val petaPilihan=remember(dipilih){
   dipilih.withIndex().associate{it.value to it.index}}
  Box(Modifier.weight(1f).fillMaxWidth()){
   when{
    !berizin->KeadaanGaleri(gelap,teks,redup,soft,
     if(izinDitolak)"Izin galeri diperlukan" else "Memuat foto…",
     when{
      izinPermanen->"Izin ditolak permanen. Buka Pengaturan aplikasi untuk mengizinkan akses foto."
      izinDitolak->"BallerWorks perlu izin membaca foto untuk Grid Foto."
      else->null},
     if(izinPermanen)"Buka Pengaturan"
      else if(izinDitolak)"Izinkan" else null,
     memuat=!izinDitolak){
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
     "Belum ada foto","Folder ini kosong. Pilih folder lain atau tambah foto dulu.",
     if(album.size>1)"Pilih Folder" else null){
      panelUrutan=false;panelFolder=true}
    keadaan=="error"->KeadaanGaleri(gelap,teks,redup,soft,
     "Galeri tidak bisa dibaca","Periksa izin galeri, lalu coba lagi.",
     "Coba lagi"){albumAktif?.let{a->scope.launch{bukaAlbum(a,urutan)}}}
    else->LazyVerticalGrid(GridCells.Fixed(4),
     Modifier.fillMaxSize().padding(8.dp),
     horizontalArrangement=Arrangement.spacedBy(6.dp),
     verticalArrangement=Arrangement.spacedBy(6.dp)){
     itemsIndexed(foto,key={_,f->f.uri.toString()}){i,f->
      val urutanPilih=petaPilihan[f.uri]?:-1
      Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
       .border(1.dp,garis,RoundedCornerShape(10.dp))
       .clickable{
        if(panelFolder){panelFolder=false;return@clickable}
        if(panelUrutan){panelUrutan=false;return@clickable}
        val baru=togglePilihan(dipilih,f.uri)
        if(baru==dipilih&&f.uri !in dipilih)
         Toast.makeText(ctx,"Maksimal 10 foto",Toast.LENGTH_SHORT).show()
        dipilih=baru}
       .semantics{contentDescription="Foto ${i+1}"+
        if(urutanPilih>=0)", dipilih urutan ${urutanPilih+1}" else ""}){
       ThumbGaleri(f,gelap,Modifier.fillMaxSize())
       if(urutanPilih>=0){
        Box(Modifier.fillMaxSize().border(2.dp,aksen,RoundedCornerShape(10.dp)))
        Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp)
         .clip(RoundedCornerShape(999.dp)).background(aksen),
         contentAlignment=Alignment.Center){
         Text("${urutanPilih+1}",color=diAksen,fontSize=13.sp,
          fontWeight=FontWeight.Bold)}}}}}}
   // Scrim penelan sentuh panel (ketuk luar menutup, tidak memilih).
   androidx.compose.animation.AnimatedVisibility(panelFolder||panelUrutan,
    enter=fadeIn(tween(durasiGerak(300),easing=SkyGlass.Kurva)),
    exit=fadeOut(tween(durasiGerak(200),easing=SkyGlass.Kurva))){
    Box(Modifier.fillMaxSize()
     .background(Color.Black.copy(alpha=0.35f))
     .clickable{panelFolder=false;panelUrutan=false}
     .semantics{contentDescription="Tutup panel"})}
   // Panel folder v5.12: sheet bawah, gagang, cari folder, daftar album
   PanelGaleri(panelFolder,Modifier.align(Alignment.BottomCenter)){
    Column(Modifier.fillMaxWidth().padding(8.dp)
     .clip(RoundedCornerShape(16.dp)).background(panel)
     .border(1.dp,garis,RoundedCornerShape(16.dp))
     .telanGestur().imePadding()
     .padding(horizontal=12.dp,vertical=12.dp)){
     Box(Modifier.align(Alignment.CenterHorizontally).width(48.dp).height(5.dp)
      .clip(RoundedCornerShape(999.dp)).background(aksen.copy(alpha=0.55f)))
     Spacer(Modifier.height(8.dp))
     Text("Folder",color=teks,fontSize=16.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(horizontal=4.dp,vertical=8.dp))
     BidangTeksBallerWorks(cariFolder,{cariFolder=it},gelap,
      Modifier.fillMaxWidth(),placeholder="Cari folder…",
      tinggi=44.dp,radius=10.dp,ukuranFont=13.sp,
      deskripsi="Cari folder")
     val tersaring=album.filter{cariFolder.isBlank()||
      it.nama.contains(cariFolder.trim(),ignoreCase=true)}
     if(tersaring.isEmpty())Text("Tidak ada folder yang cocok",
      color=redup,fontSize=13.sp,
      modifier=Modifier.align(Alignment.CenterHorizontally)
       .padding(vertical=14.dp))
     else LazyColumn(Modifier.height(280.dp)){
      items(tersaring,key={it.id?:"terbaru"}){a->
       val aktif=a==albumAktif
       Row(Modifier.fillMaxWidth().height(56.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if(aktif)soft else Color.Transparent)
        .clickable{panelFolder=false;cariFolder=""
         scope.launch{bukaAlbum(a,urutan)}}
        .padding(horizontal=12.dp,vertical=8.dp)
        .semantics{contentDescription="Folder ${a.nama}, ${a.jumlah} foto"},
        verticalAlignment=Alignment.CenterVertically){
        ThumbGaleri(a.sampul?.let{FotoGaleri(it,a.sampulDiubah)},gelap,
         Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
        Text(a.nama,color=teks,fontSize=15.sp,lineHeight=22.5.sp,fontWeight=FontWeight.Bold,
         maxLines=1,overflow=TextOverflow.Ellipsis,
         modifier=Modifier.weight(1f).padding(start=12.dp))
        Text(if(aktif)"Aktif · ${a.jumlah} foto" else "${a.jumlah} foto",
         color=if(aktif)aksen else redup,fontSize=12.sp,lineHeight=18.sp,
         style=TextStyle(fontFeatureSettings="tnum",
          fontFamily=FontPlusJakartaSans))
        Box(Modifier.padding(start=8.dp)){IkonChevron(redup,18.dp)}}}}}}
   // Panel urutan v5.12 (tekan lama dock folder)
   PanelGaleri(panelUrutan,Modifier.align(Alignment.BottomCenter)){
    Column(Modifier.fillMaxWidth().padding(8.dp)
     .clip(RoundedCornerShape(16.dp)).background(panel)
     .border(1.dp,garis,RoundedCornerShape(16.dp))
     .telanGestur()
     .padding(horizontal=12.dp,vertical=12.dp)){
     Box(Modifier.align(Alignment.CenterHorizontally).width(48.dp).height(5.dp)
      .clip(RoundedCornerShape(999.dp)).background(aksen.copy(alpha=0.55f)))
     Spacer(Modifier.height(8.dp))
     Text("Urutan",color=teks,fontSize=16.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold,
      modifier=Modifier.padding(horizontal=4.dp,vertical=8.dp))
     NAMA_URUTAN_GALERI.forEachIndexed{i,nama->
      val aktif=i==urutan
      Row(Modifier.fillMaxWidth().height(52.dp)
       .clip(RoundedCornerShape(12.dp))
       .background(if(aktif)soft else panel)
       .border(1.dp,if(aktif)aksen else garis,RoundedCornerShape(12.dp))
       .clickable{urutan=i;panelUrutan=false
        albumAktif?.let{a->scope.launch{bukaAlbum(a,i)}}}
       .padding(horizontal=14.dp,vertical=12.dp)
       .semantics{contentDescription="Urutan $nama"},
       verticalAlignment=Alignment.CenterVertically){
       Text(nama,color=teks,fontSize=15.sp,lineHeight=22.5.sp,fontWeight=FontWeight.Bold,
        modifier=Modifier.weight(1f))
       if(aktif)Text("✓",color=aksen,fontSize=16.sp,
        fontWeight=FontWeight.Bold)}
      Spacer(Modifier.height(6.dp))}}}}
  if(berizin&&izinTerbatas(ctx)){
   Row(Modifier.fillMaxWidth().background(panel)
    .padding(horizontal=16.dp,vertical=8.dp),
    verticalAlignment=Alignment.CenterVertically){
    Text("Izin foto terbatas aktif.",color=redup,fontSize=12.sp,
     lineHeight=18.sp,modifier=Modifier.weight(1f))
    val sumberTambah=remember{MutableInteractionSource()}
    Box(Modifier.heightIn(min=44.dp)
     .clip(RoundedCornerShape(999.dp)).background(soft)
     .border(1.dp,garis,RoundedCornerShape(999.dp))
     .tekanSkala(sumberTambah)
     .clickable(sumberTambah,indication=null){
      pernahMinta=true;mintaIzin.launch(izinGaleriDiminta())}
     .padding(horizontal=14.dp)
     .semantics{contentDescription="Tambah foto yang diizinkan"},
     contentAlignment=Alignment.Center){
     Text("Tambah foto yang diizinkan",color=teks,fontSize=12.sp,
      lineHeight=18.sp,fontWeight=FontWeight.Bold)}}}
  // Dock bawah 76dp v5.12: folder aktif + lencana + Selesai
  Row(Modifier.fillMaxWidth().heightIn(min=76.dp).background(panel)
   .navigationBarsPadding()
   .padding(horizontal=16.dp).padding(top=12.dp,bottom=16.dp),
   verticalAlignment=Alignment.CenterVertically){
   Row(Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
    .background(soft).border(1.dp,garis,RoundedCornerShape(13.dp))
    .combinedClickable(onClick={panelUrutan=false;panelFolder=!panelFolder},
     onLongClick={panelFolder=false;panelUrutan=true})
    .padding(horizontal=8.dp,vertical=7.dp)
    .semantics{contentDescription="Folder aktif, ketuk untuk ganti folder"},
    verticalAlignment=Alignment.CenterVertically){
    ThumbGaleri(albumAktif?.sampul?.let{FotoGaleri(it,albumAktif?.sampulDiubah?:0L)},gelap,
     Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
    Column(Modifier.weight(1f).padding(start=9.dp)){
     Text(albumAktif?.nama?:"Terbaru",color=teks,fontSize=15.sp,
      lineHeight=22.5.sp,
      fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
     Text("${albumAktif?.jumlah?:foto.size} foto",color=redup,
      fontSize=12.sp,lineHeight=18.sp,
      style=TextStyle(fontFeatureSettings="tnum",
       fontFamily=FontPlusJakartaSans))}
    // Chevron atas dock v5.12
    Box(Modifier.size(20.dp).rotate(-90f),contentAlignment=Alignment.Center){
     IkonChevron(aksen,20.dp)}}
   if(dipilih.isNotEmpty()){
    Spacer(Modifier.width(10.dp))
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(999.dp))
     .background(aksen),contentAlignment=Alignment.Center){
     Text("${dipilih.size}",color=diAksen,fontSize=13.sp,
      fontWeight=FontWeight.Bold)}}
   Spacer(Modifier.width(10.dp))
   val aktif=dipilih.isNotEmpty()
   Box(Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(999.dp))
    .background(if(aktif)Brush.horizontalGradient(
      listOf(aksen,if(gelap)aksen else SkyGlass.BiruLangit))
     else Brush.horizontalGradient(listOf(soft,soft)))
    .then(if(aktif)Modifier else Modifier.border(1.dp,garis,
      RoundedCornerShape(999.dp)))
    .clickable{
     if(dipilih.isEmpty())
      Toast.makeText(ctx,"Pilih foto dulu",Toast.LENGTH_SHORT).show()
     else onSelesai(dipilih)}
    .padding(horizontal=22.dp,vertical=11.dp)
    .semantics{contentDescription="Selesai memilih foto"},
    contentAlignment=Alignment.Center){
    Text(if(aktif)"Selesai (${dipilih.size})" else "Selesai",
     color=if(aktif)(if(gelap)Color(0xFF10240A) else Color.White) else redup,
     fontSize=14.sp,fontWeight=FontWeight.Bold)}}}
}

@Composable private fun KeadaanGaleri(gelap:Boolean,teks:Color,redup:Color,
 soft:Color,judul:String,sub:String?,aksi:String?,memuat:Boolean=false,
 onAksi:()->Unit){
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
   Box(Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(999.dp))
    .background(soft).clickable{onAksi()}
    .padding(horizontal=22.dp,vertical=11.dp)
    .semantics{contentDescription=aksi},contentAlignment=Alignment.Center){
    Text(aksi,color=teks,fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold)}}}
}


// Panel bawah galeri v5.12: meluncur naik 520ms, turun 420ms kurva sama.
@Composable private fun PanelGaleri(terbuka:Boolean,modifier:Modifier,
 isi:@Composable ()->Unit){
 val densitas=LocalDensity.current
 AnimatedVisibility(terbuka,modifier,
  enter=slideInVertically(tween(durasiGerak(520),
    easing=SkyGlass.Kurva)){with(densitas){80.dp.roundToPx()}}+
   fadeIn(tween(durasiGerak(520),easing=SkyGlass.Kurva)),
  exit=slideOutVertically(tween(durasiGerak(420),
    easing=SkyGlass.Kurva)){with(densitas){80.dp.roundToPx()}}+
   fadeOut(tween(durasiGerak(420),easing=SkyGlass.Kurva))){isi()}
}

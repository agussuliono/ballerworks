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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredesignsystem.*
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max

data class Sel(var scale:Float=1f,var off:Offset=Offset.Zero)

fun warnaHex(hex:String,jatuh:Color=Color.Black):Color=try{
 Color(android.graphics.Color.parseColor(hex))}catch(e:Exception){jatuh}
fun hexWarna(w:Color):String="#%06X".format(w.toArgb() and 0xFFFFFF)

/**
 * Grid Foto native: galeri native (GaleriNative, bukan Photo Picker),
 * pola lengkap v5.12 + favorit per jumlah foto, sheet Tata Letak
 * (Pola/Jarak/Sudut) dan Teks (Warna/Tepi/Bayangan/Kustom), setup
 * tersimpan permanen lewat Pengaturan (foto tetap mulai kosong).
 */
@Composable fun GridFotoScreen(gelap:Boolean=true,
 pengaturan:Pengaturan=Pengaturan(),
 onPengaturanBerubah:(Pengaturan)->Unit={},onKembali:()->Unit={},
 panelTerbuka:Boolean=false){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var jobMuat by remember{mutableStateOf<Job?>(null)}
 var generasiMuat by remember{mutableIntStateOf(0)}
 // Foto TIDAK dipulihkan sesudah proses mati (aturan mulai kosong
 // v5.12, P1-5); state editor disimpan saveable + layar tetap
 // terkomposisi di App sehingga pindah layar tidak menghapus edit.
 var bitmaps by remember{mutableStateOf<List<Bitmap>>(emptyList())}
 var polaKunci by rememberSaveable{mutableStateOf(polaBawaan(8).kunci)}
 val pola=polaDariKunci(polaKunci)
 fun ubahPola(p:Pola){polaKunci=p.kunci}
 var selsTersimpan by rememberSaveable{mutableStateOf("")}
 val sels=remember{mutableStateListOf<Sel>().apply{
  val bagian=selsTersimpan.split(";")
  repeat(12){i->
   val q=bagian.getOrNull(i)?.split(",")
   add(Sel(q?.getOrNull(0)?.toFloatOrNull()?:1f,
    Offset(q?.getOrNull(1)?.toFloatOrNull()?:0f,
     q?.getOrNull(2)?.toFloatOrNull()?:0f)))}}}
 fun simpanSels(){selsTersimpan=sels.joinToString(";"){
  "${it.scale},${it.off.x},${it.off.y}"}}
 var status by remember{mutableStateOf("")}
 var statusGen by remember{mutableIntStateOf(0)}
 fun tampilStatus(teks:String){status=teks;statusGen++}
 LaunchedEffect(statusGen){
  if(status.isNotEmpty()){delay(4000);status=""}}
 var tab by rememberSaveable{mutableStateOf("tata")}
 var subTata by rememberSaveable{mutableStateOf("pola")}
 var subTeks by rememberSaveable{mutableStateOf("")}
 var sheetTerbuka by rememberSaveable{mutableStateOf(false)}
 var sheetExpanded by rememberSaveable{mutableStateOf(false)}
 var langkah by rememberSaveable{mutableStateOf("pilih")}
 var galeriTerbuka by rememberSaveable{mutableStateOf(false)}
 var berkasEkspor by remember{mutableStateOf<File?>(null)}
 var eksporBerjalan by remember{mutableStateOf(false)}
 var kirimTerakhir by remember{mutableLongStateOf(0L)}
 // Setup sinkron dua arah tanpa menimpa perubahan luar (tema dll).
 var setup by remember{mutableStateOf(pengaturan)}
 var terakhirDikirim by remember{mutableStateOf<Pengaturan?>(null)}
 LaunchedEffect(pengaturan){
  if(pengaturan!=terakhirDikirim)setup=pengaturan}
 fun ubahSetup(baru:Pengaturan){setup=baru;terakhirDikirim=baru
  onPengaturanBerubah(baru)}
 var teksX by rememberSaveable{mutableFloatStateOf(0.5f)}
 var teksY by rememberSaveable{mutableFloatStateOf(0.85f)}
 val bitmapsTerkini by rememberUpdatedState(bitmaps)
 BackHandler(!panelTerbuka&&(galeriTerbuka||sheetTerbuka||
  langkah!="pilih")){
  when{
   eksporBerjalan->tampilStatus("Ekspor sedang berjalan…")
   galeriTerbuka->galeriTerbuka=false
   sheetTerbuka->{sheetTerbuka=false;sheetExpanded=false}
   langkah=="pratinjau"->langkah="editor"
   else->langkah="pilih"}}
 DisposableEffect(Unit){onDispose{bebaskanBitmaps(bitmapsTerkini)}}

 fun terimaFoto(uris:List<Uri>){
  galeriTerbuka=false;jobMuat?.cancel()
  val generasi=++generasiMuat
  jobMuat=scope.launch{tampilStatus("Memuat ${uris.size} foto…")
   val terkumpul=mutableListOf<Bitmap>()
   try{
    withContext(Dispatchers.IO){
     for(uri in uris){
      ensureActive()
      try{decodeSampel(ctx,uri)?.let{terkumpul.add(it)}}
      catch(e:CancellationException){throw e}
      catch(e:Exception){}}}
    if(generasi!=generasiMuat){bebaskanBitmaps(terkumpul);return@launch}
    if(terkumpul.isEmpty())tampilStatus("Foto gagal dimuat")
    else{val lama=bitmaps;bitmaps=terkumpul.toList()
     val fav=setup.polaFavorit(bitmaps.size)
     ubahPola(if(fav!=null&&polaDariKunci(fav).slot==bitmaps.size)
      polaDariKunci(fav) else polaBawaan(bitmaps.size))
     if(polaDariKunci(polaKunci).kunci=="custom"){
      val (k,b)=jagaSlotKustom(bitmaps.size,setup.gfKolomKustom,
       setup.gfBarisKustom)
      if(k!=setup.gfKolomKustom||b!=setup.gfBarisKustom)
       ubahSetup(setup.copy(gfKolomKustom=k,gfBarisKustom=b))}
     repeat(12){sels[it]=Sel()};simpanSels()
     langkah="editor"
     tampilStatus("${bitmaps.size} foto dimuat, pola ${polaDariKunci(polaKunci).nama}")
     bebaskanBitmaps(lama,bitmaps)}}
   catch(e:CancellationException){bebaskanBitmaps(terkumpul);throw e}
   catch(e:OutOfMemoryError){bebaskanBitmaps(terkumpul)
    if(generasi==generasiMuat)
     tampilStatus("Memori penuh, kurangi jumlah foto")}
   catch(e:Exception){bebaskanBitmaps(terkumpul)
    if(generasi==generasiMuat)
     tampilStatus("Foto gagal dimuat: ${e.message?:"kesalahan tidak dikenal"}")}}}
 fun ekspor(){
  if(eksporBerjalan)return
  eksporBerjalan=true
  // Snapshot: ubah setup/foto selama ekspor tidak ikut terbawa.
  val fotoSnap=bitmaps;val selsSnap=sels.map{it.copy()}
  val polaSnap=pola;val setupSnap=setup
  val tx=teksX;val ty=teksY
  scope.launch{tampilStatus("Ekspor…")
   val t=System.currentTimeMillis()
   try{val dir=File(ctx.cacheDir,"ekspor").apply{mkdirs()}
    val f=withContext(Dispatchers.Default){
     export(dir,fotoSnap,selsSnap,polaSnap,setupSnap,tx,ty,ctx)}
    berkasEkspor=f;langkah="pratinjau"
    tampilStatus("Ekspor ${f.name} ${f.length()/1024}KB dalam ${System.currentTimeMillis()-t}ms")}
   catch(e:OutOfMemoryError){tampilStatus("Ekspor gagal: memori penuh")}
   catch(e:Exception){
    tampilStatus("Ekspor gagal: ${e.message?:"kesalahan tidak dikenal"}")}
   finally{eksporBerjalan=false}}}
 fun kirimWa(){val f=berkasEkspor?:return
  if(System.currentTimeMillis()-kirimTerakhir<4000)return
  kirimTerakhir=System.currentTimeMillis()
  val uri=FileProvider.getUriForFile(ctx,
   "id.ballerworks.native.fileprovider",f)
  fun intentWa(paket:String?)=Intent(Intent.ACTION_SEND).apply{
   type="image/jpeg";putExtra(Intent.EXTRA_STREAM,uri)
   clipData=android.content.ClipData.newUri(
    ctx.contentResolver,"Grid Foto",uri)
   addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
   if(paket!=null)setPackage(paket)}
  try{ctx.startActivity(intentWa("com.whatsapp"))}
  catch(e:Exception){
   try{ctx.startActivity(Intent.createChooser(
    intentWa(null),"Kirim Grid Foto"))}
   catch(e2:Exception){
    tampilStatus("Tidak ada aplikasi untuk mengirim gambar")}}}

 if(galeriTerbuka){
  GaleriNative(gelap,onBatal={galeriTerbuka=false},
   onSelesai={uris->terimaFoto(uris)})
  return
 }
 val warnaTeks=SkyGlass.teks(gelap)
 val barBg=if(gelap)Color(0xFF0D2138).copy(alpha=0.96f)
  else Color.White.copy(alpha=0.94f)
 Box(Modifier.fillMaxSize().background(
  if(gelap)Color(0xFF0B1220) else Color(0xFFE8F1FE))){
 Column(Modifier.fillMaxSize()){
  // Kepala v5.12: min-56 padding 8/12 gap 8, border-bawah saja.
  Column{
   Row(Modifier.fillMaxWidth().heightIn(min=56.dp)
    .background(barBg)
    .padding(top=WindowInsets.statusBars.asPaddingValues()
     .calculateTopPadding())
    .padding(horizontal=12.dp,vertical=8.dp),
    verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(8.dp)){
    val sumberKembali=remember{MutableInteractionSource()}
    Box(Modifier.sizeIn(minWidth=44.dp,minHeight=44.dp)
     .alpha(if(eksporBerjalan)0.45f else 1f)
     .clip(RoundedCornerShape(11.dp)).tekanSkala(sumberKembali)
     .clickable(sumberKembali,indication=null,
      enabled=!eksporBerjalan){when(langkah){
       "pilih"->onKembali();"pratinjau"->langkah="editor"
       else->langkah="pilih"}}
     .semantics{contentDescription=when(langkah){
       "pilih"->"Keluar ke Laporan";"editor"->"Kembali ke Pilih Foto"
       else->"Kembali mengedit"}},
     contentAlignment=Alignment.Center){
     if(langkah=="pilih")IkonTutup(warnaTeks,20.dp)
     else IkonChevron(warnaTeks,22.dp,kiri=true,tebal=2.4f)}
    Text(when(langkah){"pilih"->"Pilih Foto";"editor"->"Grid Foto"
      else->"Hasil Akhir"},color=warnaTeks,fontSize=16.sp,
     lineHeight=24.sp,fontWeight=FontWeight.ExtraBold,maxLines=1,
     overflow=TextOverflow.Ellipsis,
     modifier=Modifier.weight(1f).semantics{heading()})
    if(langkah=="pilih"&&bitmaps.isNotEmpty()){
     val sumberLanjut=remember{MutableInteractionSource()}
     Box(Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(11.dp))
      .background(if(gelap)SkyGlass.Cyan else SkyGlass.Ungu)
      .tekanSkala(sumberLanjut)
      .clickable(sumberLanjut,indication=null){langkah="editor"}
      .padding(horizontal=16.dp)
      .semantics{contentDescription="Lanjut ke editor"},
      contentAlignment=Alignment.Center){
      Text("LANJUT",color=SkyGlass.diAksen(gelap),fontSize=14.sp,
       lineHeight=20.sp,fontWeight=FontWeight.ExtraBold)}}
    if(langkah=="editor"){
     val sumberSimpan=remember{MutableInteractionSource()}
     Box(Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(11.dp))
      .alpha(if(eksporBerjalan)0.55f else 1f)
      .background(if(gelap)SkyGlass.Lime else SkyGlass.Ungu)
      .tekanSkala(sumberSimpan)
      .clickable(sumberSimpan,indication=null,
       enabled=!eksporBerjalan){ekspor()}
      .padding(horizontal=16.dp)
      .semantics{contentDescription="Simpan, ekspor HD 4096"},
      contentAlignment=Alignment.Center){
      if(eksporBerjalan)CircularProgressIndicator(
       color=if(gelap)Color(0xFF10240A) else Color.White,
       modifier=Modifier.size(20.dp),strokeWidth=2.5.dp)
      else Text("SIMPAN",
       color=if(gelap)Color(0xFF10240A) else Color.White,
       fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.ExtraBold)}}}
   HorizontalDivider(color=SkyGlass.tepiKartu(gelap))}
  when(langkah){
  "pilih"->{
   Column(Modifier.weight(1f).widthIn(max=720.dp)
    .align(Alignment.CenterHorizontally).fillMaxWidth()
    .padding(12.dp),
    verticalArrangement=Arrangement.spacedBy(12.dp)){
    val sumberCta=remember{MutableInteractionSource()}
    Box(Modifier.fillMaxWidth().heightIn(min=68.dp)
     .clip(RoundedCornerShape(if(gelap)18.dp else 24.dp))
     .background(if(gelap)SkyGlass.Cyan else SkyGlass.Ungu)
     .tekanSkala(sumberCta,0.985f)
     .clickable(sumberCta,indication=null,
      enabled=!eksporBerjalan){galeriTerbuka=true}
     .semantics{contentDescription="Pilih foto dari galeri HP"},
     contentAlignment=Alignment.Center){
     Row(Modifier.fillMaxWidth()
      .padding(horizontal=18.dp,vertical=14.dp),
      verticalAlignment=Alignment.CenterVertically,
      horizontalArrangement=Arrangement.spacedBy(14.dp)){
      IkonGrid(SkyGlass.diAksen(gelap),28.dp)
      Column{
       Text("Pilih Foto",color=SkyGlass.diAksen(gelap),
        fontSize=16.sp,lineHeight=24.sp,
        fontWeight=FontWeight.ExtraBold)
       Text("1–10 foto dari galeri HP",
        color=SkyGlass.diAksen(gelap).copy(alpha=0.8f),
        fontSize=12.sp,lineHeight=18.sp,
        fontWeight=FontWeight.SemiBold)}}}
    if(bitmaps.isEmpty())Text(
     "Belum ada foto dipilih.\nKetuk Pilih Foto untuk mulai.",
     color=SkyGlass.redup(gelap),fontSize=13.sp,lineHeight=20.sp,
     modifier=Modifier.fillMaxWidth().padding(top=16.dp),
     textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    else LazyVerticalGrid(GridCells.Fixed(4),
     horizontalArrangement=Arrangement.spacedBy(8.dp),
     verticalArrangement=Arrangement.spacedBy(8.dp)){
     itemsIndexed(bitmaps){i,b->
      Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))
       .border(1.dp,SkyGlass.tepiKartu(gelap),
        RoundedCornerShape(12.dp))
       .semantics{contentDescription="Foto terpilih ${i+1}"}){
       Image(b.asImageBitmap(),"Foto ${i+1}",Modifier.fillMaxSize(),
        contentScale=ContentScale.Crop)
       Box(Modifier.align(Alignment.BottomStart)
        .height(24.dp).widthIn(min=24.dp)
        .clip(RoundedCornerShape(topEnd=8.dp))
        .background(SkyGlass.aksen(gelap))
        .padding(horizontal=6.dp),
        contentAlignment=Alignment.Center){
        Text("${i+1}",color=SkyGlass.diAksen(gelap),fontSize=13.sp,
         lineHeight=19.5.sp,fontWeight=FontWeight.ExtraBold,
         style=TextStyle(fontFeatureSettings="tnum",
          fontFamily=FontPlusJakartaSans))}
       val sumberHapus=remember(i){MutableInteractionSource()}
       Box(Modifier.align(Alignment.TopEnd).size(36.dp)
        .clip(RoundedCornerShape(bottomStart=10.dp))
        .background(Color.Black.copy(alpha=0.55f))
        .tekanSkala(sumberHapus,0.92f)
        .clickable(sumberHapus,indication=null,
         enabled=!eksporBerjalan){
         val lama=bitmaps[i]
         bitmaps=bitmaps.filterIndexed{j,_ ->j!=i}
         bebaskanBitmaps(listOf(lama),bitmaps)
         repeat(12){sels[it]=Sel()};simpanSels()
         if(bitmaps.isNotEmpty())
          ubahPola(polaBawaan(bitmaps.size))}
        .semantics{contentDescription="Hapus foto ${i+1}"},
        contentAlignment=Alignment.Center){
        IkonTutup(Color.White,16.dp)}}}}}
   Column{
    HorizontalDivider(color=SkyGlass.tepiKartu(gelap))
    Row(Modifier.fillMaxWidth().background(barBg)
     .navigationBarsPadding()
     .padding(horizontal=16.dp,vertical=12.dp),
     verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Text(if(bitmaps.isEmpty())"Pilih 1–10 foto"
      else "${bitmaps.size} foto dipilih",color=warnaTeks,
      fontSize=14.sp,lineHeight=20.sp,
      fontWeight=FontWeight.SemiBold,
      style=TextStyle(fontFeatureSettings="tnum",
       fontFamily=FontPlusJakartaSans),
      modifier=Modifier.weight(1f))
     val sumberBalik=remember{MutableInteractionSource()}
     Box(Modifier.sizeIn(minWidth=44.dp,minHeight=44.dp)
      .alpha(if(bitmaps.size>=2&&!eksporBerjalan)1f else 0.4f)
      .clip(RoundedCornerShape(11.dp)).tekanSkala(sumberBalik)
      .clickable(sumberBalik,indication=null,
       enabled=bitmaps.size>=2&&!eksporBerjalan){
       bitmaps=bitmaps.reversed()
       repeat(12){sels[it]=Sel()};simpanSels()
       tampilStatus("Urutan foto dibalik")}
      .semantics{contentDescription="Balik urutan foto"},
      contentAlignment=Alignment.Center){
      Text("⇅",color=SkyGlass.redup(gelap),fontSize=20.sp,
       lineHeight=30.sp,fontWeight=FontWeight.Bold)}
     val sumberHapusSemua=remember{MutableInteractionSource()}
     Box(Modifier.sizeIn(minWidth=44.dp,minHeight=44.dp)
      .alpha(if(bitmaps.isNotEmpty()&&!eksporBerjalan)1f else 0.4f)
      .clip(RoundedCornerShape(11.dp)).tekanSkala(sumberHapusSemua)
      .clickable(sumberHapusSemua,indication=null,
       enabled=bitmaps.isNotEmpty()&&!eksporBerjalan){
       val lama=bitmaps;bitmaps=emptyList()
       bebaskanBitmaps(lama);berkasEkspor=null
       repeat(12){sels[it]=Sel()};simpanSels()
       tampilStatus("Semua foto dihapus")}
      .semantics{contentDescription="Hapus semua foto"},
      contentAlignment=Alignment.Center){
      IkonSampah(SkyGlass.redup(gelap),21.dp)}}}}
  "pratinjau"->{
   val f=berkasEkspor
   var pratinjau by remember{mutableStateOf<Bitmap?>(null)}
   LaunchedEffect(f){
    val lama=pratinjau
    pratinjau=if(f==null)null else withContext(Dispatchers.IO){
     android.graphics.BitmapFactory.decodeFile(f.absolutePath,
      android.graphics.BitmapFactory.Options().apply{
       inSampleSize=4})}
    if(lama!=null&&lama!==pratinjau&&!lama.isRecycled)
     lama.recycle()}
   DisposableEffect(Unit){onDispose{
    pratinjau?.let{if(!it.isRecycled)it.recycle()}}}
   Column(Modifier.weight(1f).fillMaxWidth()
    .verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement=Arrangement.spacedBy(10.dp),
    horizontalAlignment=Alignment.CenterHorizontally){
    BoxWithConstraints(Modifier.fillMaxWidth(),
     contentAlignment=Alignment.Center){
     val sisi=minOf(maxWidth,maxHeight*0.62f+360.dp)
     if(pratinjau!=null)Image(pratinjau!!.asImageBitmap(),
      "Preview grid foto final",
      Modifier.size(sisi.coerceAtMost(560.dp))
       .clip(RoundedCornerShape(8.dp))
       .shadow(10.dp,RoundedCornerShape(8.dp)),
      contentScale=ContentScale.Crop)}
    if(f!=null)Text(
     "4096×4096 · ${f.length()/1024} KB",
     color=SkyGlass.redup(gelap),fontSize=12.5.sp,
     lineHeight=18.75.sp,
     style=TextStyle(fontFeatureSettings="tnum",
      fontFamily=FontPlusJakartaSans))}
   Column{
    HorizontalDivider(color=SkyGlass.tepiKartu(gelap))
    Column(Modifier.fillMaxWidth().background(barBg)
     .navigationBarsPadding()
     .padding(horizontal=14.dp,vertical=12.dp),
     verticalArrangement=Arrangement.spacedBy(10.dp)){
     val sumberWa=remember{MutableInteractionSource()}
     Box(Modifier.fillMaxWidth().heightIn(min=44.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0xFF14713A))
      .tekanSkala(sumberWa)
      .clickable(sumberWa,indication=null){kirimWa()}
      .semantics{contentDescription="Kirim WA"},
      contentAlignment=Alignment.Center){
      Text("Kirim WA",color=Color.White,fontSize=13.sp,
       lineHeight=19.5.sp,fontWeight=FontWeight.ExtraBold)}
     val sumberEdit=remember{MutableInteractionSource()}
     Box(Modifier.fillMaxWidth().heightIn(min=44.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(if(gelap)Color(0xFF0E1B2E) else Color.White)
      .border(1.dp,SkyGlass.tepiKartu(gelap),
       RoundedCornerShape(14.dp))
      .tekanSkala(sumberEdit)
      .clickable(sumberEdit,indication=null){langkah="editor"}
      .semantics{contentDescription="Kembali Mengedit"},
      contentAlignment=Alignment.Center){
      Text("Kembali Mengedit",color=warnaTeks,fontSize=14.sp,
       lineHeight=20.sp,fontWeight=FontWeight.SemiBold)}}}}
  else->{
   // Panggung editor: papan = min(lebar,tinggi) tersedia (B3),
   // sheet melayang di atasnya, tidak menggeser papan (P0 animasi).
   Box(Modifier.weight(1f).fillMaxWidth()){
    BoxWithConstraints(Modifier.fillMaxSize()
     .padding(horizontal=16.dp,vertical=12.dp),
     contentAlignment=Alignment.Center){
     val papan=minOf(maxWidth,maxHeight)
     val skalaPanggung by androidx.compose.animation.core
      .animateFloatAsState(if(sheetTerbuka)0.98f else 1f,
       tween(durasiGerak(450),easing=SkyGlass.Kurva),
       label="panggung")
     BoxWithConstraints(Modifier.size(papan)
      .graphicsLayer{scaleX=skalaPanggung;scaleY=skalaPanggung}
      .background(warnaHex(setup.gfBg))){
      val papanPx=with(LocalDensity.current){papan.toPx()}
      val radiusDp=(if(setup.gfTepiBulat)24f
       else setup.gfRadius.toFloat())/2400f*papan.value
      selPola(pola,setup.gfKolomKustom,setup.gfBarisKustom,
       setup.gfGap,setup.gfPad).forEachIndexed{i,sel->
       val x=papan*sel.x;val y=papan*sel.y
       val w=papan*sel.w;val h=papan*sel.h
       if(i<bitmaps.size){val selFoto=sels[i]
        Box(Modifier.offset(x,y).size(w,h)
         .clip(RoundedCornerShape(radiusDp.dp)).clipToBounds()
         .background(Color.DarkGray)
         .semantics{contentDescription=
          "Foto ${i+1} dari ${bitmaps.size}. Geser atau cubit untuk mengatur. Ketuk dua kali untuk reset"}
         .pointerInput(i,pola,papan){
          detectTapGestures(onDoubleTap={
           sels[i]=Sel();simpanSels()})}
         .pointerInput(i,pola,papan){
          detectTransformGestures{_,pan,zoom,_->
           val skalaBaru=(sels[i].scale*zoom).coerceIn(0.5f,4f)
           // Jepit offset: pada skala>=1 foto tetap menutup sel.
           val maksOff=maxOf(0f,(skalaBaru-1f)/2f)*
            (sel.w)
           val offBaru=Offset(
            (sels[i].off.x+pan.x/papanPx.coerceAtLeast(1f))
             .coerceIn(-maksOff,maksOff),
            (sels[i].off.y+pan.y/papanPx.coerceAtLeast(1f))
             .coerceIn(-maksOff,maksOff))
           sels[i]=Sel(skalaBaru,offBaru);simpanSels()}}){
         Image(bitmaps[i].asImageBitmap(),"Foto ${i+1}",
          Modifier.fillMaxSize().graphicsLayer(
           scaleX=selFoto.scale,scaleY=selFoto.scale,
           translationX=selFoto.off.x*papanPx,
           translationY=selFoto.off.y*papanPx),
          contentScale=ContentScale.Crop)}}
       else Box(Modifier.offset(x,y).size(w,h)
         .clip(RoundedCornerShape(radiusDp.dp))
         .background(if(gelap)Color(0xFF16263F)
          else Color.White.copy(alpha=0.72f))
         .semantics{contentDescription="Slot kosong"},
         contentAlignment=Alignment.Center){
         Text("Kosong",color=SkyGlass.aksen(gelap),
          fontSize=13.sp,lineHeight=19.5.sp,
          fontWeight=FontWeight.SemiBold)}}
      if(setup.gfTeks.isNotBlank()){
       val gaya=setup.gfTeksGaya
       val bayangan=when{
        gaya=="shadow"&&setup.gfBayanganOn->Shadow(
         if(setup.gfBayanganSet)warnaHex(setup.gfBayanganWarna)
         else Color(0xFF0B1220),Offset(0f,4f),12f)
        (gaya=="tepi"||gaya=="kustom")&&setup.gfTepiOn->Shadow(
         warnaHex(setup.gfTepiWarna),Offset.Zero,
         setup.gfTepiTebal/3f)
        else->null}
       // Ukuran teks dalam dp (tidak ikut fontScale) + diukur nyata
       // lewat onSizeChanged supaya tepat tengah (B12).
       var ukuranTeks by remember{mutableStateOf(
        androidx.compose.ui.unit.IntSize.Zero)}
       val densitas=LocalDensity.current
       val fontDp=setup.gfTeksUkuran*10f/4096f*papan.value
       Text(setup.gfTeks,
        color=warnaHex(setup.gfTeksWarna,Color.White),
        fontSize=(fontDp/densitas.fontScale).sp,
        lineHeight=(fontDp*1.2f/densitas.fontScale).sp,
        fontWeight=FontWeight.ExtraBold,maxLines=1,softWrap=false,
        style=TextStyle(shadow=bayangan,
         fontFamily=FontPlusJakartaSans),
        modifier=Modifier.align(Alignment.TopStart)
         .onSizeChanged{ukuranTeks=it}
         .offset(
          x=papan*teksX-with(densitas){ukuranTeks.width.toDp()}/2,
          y=papan*teksY-with(densitas){ukuranTeks.height.toDp()}/2)
         .then(if(gaya=="kustom"&&setup.gfLatarOn)
          Modifier.background(warnaHex(setup.gfLatarWarna),
           RoundedCornerShape(6.dp))
           .padding(horizontal=8.dp,vertical=2.dp) else Modifier)
         .pointerInput(papan){detectDragGestures{perubahan,seret->
           perubahan.consume()
           teksX=(teksX+seret.x/papanPx.coerceAtLeast(1f))
            .coerceIn(0f,1f)
           teksY=(teksY+seret.y/papanPx.coerceAtLeast(1f))
            .coerceIn(0f,1f)}}
         .semantics{contentDescription=
          "Teks ${setup.gfTeks}, seret untuk geser"})}}}
    // Scrim + sheet overlay 500ms; expanded geser 8dvh.
    androidx.compose.animation.AnimatedVisibility(sheetTerbuka,
     enter=fadeIn(tween(durasiGerak(500),easing=SkyGlass.Kurva)),
     exit=fadeOut(tween(durasiGerak(350),easing=SkyGlass.Kurva))){
     Box(Modifier.fillMaxSize()
      .background(Color(0xFF03060C).copy(alpha=0.55f))
      .clickable{sheetTerbuka=false;sheetExpanded=false}
      .semantics{contentDescription="Tutup sheet"})}
    androidx.compose.animation.AnimatedVisibility(sheetTerbuka,
     modifier=Modifier.align(Alignment.BottomCenter),
     enter=slideInVertically(tween(durasiGerak(500),
       easing=SkyGlass.Kurva)){it}+
      fadeIn(tween(durasiGerak(500),easing=SkyGlass.Kurva)),
     exit=slideOutVertically(tween(durasiGerak(380),
       easing=SkyGlass.Kurva)){it}+
      fadeOut(tween(durasiGerak(300),easing=SkyGlass.Kurva))){
     val tinggiLayar=LocalConfiguration.current.screenHeightDp.dp
     val geserCiut by animateDpAsState(
      if(sheetExpanded)0.dp else tinggiLayar*0.08f,
      tween(durasiGerak(500),easing=SkyGlass.Kurva),
      label="sheetCiut")
     Column(Modifier.fillMaxWidth()
      .height(tinggiLayar*0.46f)
      .offset(y=geserCiut)
      .shadow(12.dp,RoundedCornerShape(topStart=24.dp,topEnd=24.dp))
      .clip(RoundedCornerShape(topStart=24.dp,topEnd=24.dp))
      .background(if(gelap)Brush.verticalGradient(listOf(
        Color(0xFF10233B),Color(0xFF0A1626)))
       else Brush.verticalGradient(listOf(
        Color(0xFFF4F8FE),Color(0xFFEDE7FB))))
      .border(1.dp,SkyGlass.tepiKartu(gelap),
       RoundedCornerShape(topStart=24.dp,topEnd=24.dp))
      .telanGestur()
      .padding(horizontal=14.dp,vertical=2.dp)){
      var seretGagang by remember{mutableFloatStateOf(0f)}
      Box(Modifier.align(Alignment.CenterHorizontally)
       .sizeIn(minWidth=88.dp,minHeight=44.dp)
       .pointerInput(Unit){detectVerticalDragGestures(
         onDragStart={seretGagang=0f},
         onDragEnd={
          if(seretGagang<-40f)sheetExpanded=true
          else if(seretGagang>90f){
           if(sheetExpanded)sheetExpanded=false
           else sheetTerbuka=false}},
         onVerticalDrag={perubahan,d->
          perubahan.consume();seretGagang+=d})}
       .semantics{contentDescription=
        "Gagang sheet, seret untuk perluas atau tutup"},
       contentAlignment=Alignment.Center){
       Box(Modifier.width(48.dp).height(5.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(SkyGlass.aksen(gelap).copy(alpha=0.55f)))}
      Row(Modifier.heightIn(min=48.dp),
       verticalAlignment=Alignment.CenterVertically,
       horizontalArrangement=Arrangement.spacedBy(10.dp)){
       Text(if(tab=="tata")"Tata Letak" else "Teks",
        color=warnaTeks,fontSize=14.sp,lineHeight=20.sp,
        fontWeight=FontWeight.ExtraBold,
        modifier=Modifier.weight(1f).semantics{heading()})
       if(bitmaps.isNotEmpty())Box(
        Modifier.clip(RoundedCornerShape(999.dp))
         .background(if(gelap)Color(0xFF12263F)
          else Color(0xFFE4EDFB))
         .padding(horizontal=8.dp,vertical=4.dp)){
        Text("${bitmaps.size} foto",
         color=SkyGlass.aksen(gelap),fontSize=11.sp,
         lineHeight=16.5.sp,fontWeight=FontWeight.ExtraBold,
         style=TextStyle(fontFeatureSettings="tnum",
          fontFamily=FontPlusJakartaSans))}
       val sumberSelesai=remember{MutableInteractionSource()}
       Box(Modifier.heightIn(min=44.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(if(tab=="tata")SkyGlass.aksen(gelap)
         else Color.Transparent)
        .tekanSkala(sumberSelesai)
        .clickable(sumberSelesai,indication=null){
         sheetTerbuka=false;sheetExpanded=false}
        .padding(horizontal=13.dp)
        .semantics{contentDescription="Selesai, tutup sheet"},
        contentAlignment=Alignment.Center){
        Text("Selesai",
         color=if(tab=="tata")SkyGlass.diAksen(gelap)
          else SkyGlass.aksen(gelap),
         fontSize=if(tab=="tata")12.sp else 14.sp,
         lineHeight=18.sp,fontWeight=FontWeight.ExtraBold)}}
      val dTabMasuk=durasiGerak(280);val dTabKeluar=durasiGerak(160)
      AnimatedContent(tab,
       transitionSpec={
        (fadeIn(tween(dTabMasuk,easing=SkyGlass.Kurva))+
         slideInVertically(tween(dTabMasuk,
          easing=SkyGlass.Kurva)){it/12})
         .togetherWith(fadeOut(tween(dTabKeluar,
          easing=SkyGlass.Kurva)))},label="sheetTab"){tabKini->
       Column(Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(bottom=if(sheetExpanded)10.dp
         else tinggiLayar*0.08f+10.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)){
        if(tabKini=="tata")SheetTata(gelap,bitmaps.size,pola,setup,
         subTata,{subTata=it},
         onPola={p->
          ubahPola(p)
          var baru=setup
          if(p.kunci=="ref8")baru=baru.copy(gfGap=6,gfPad=0,
           gfRadius=0,gfBg="#000000",gfTepiBulat=false)
          if(p.kunci=="custom"){
           val (k,b)=jagaSlotKustom(bitmaps.size,
            baru.gfKolomKustom,baru.gfBarisKustom)
           baru=baru.copy(gfKolomKustom=k,gfBarisKustom=b)}
          ubahSetup(baru.denganPolaFavorit(bitmaps.size,p.kunci))
          tampilStatus("Pola ${p.nama}")},
         onSetup={ubahSetup(it)})
        else SheetTeks(gelap,setup,onSetup={ubahSetup(it)})
        val sumberGanti=remember{MutableInteractionSource()}
        Box(Modifier.fillMaxWidth().heightIn(min=44.dp)
         .alpha(if(eksporBerjalan)0.45f else 1f)
         .clip(RoundedCornerShape(14.dp))
         .border(1.dp,SkyGlass.tepiKartu(gelap),
          RoundedCornerShape(14.dp))
         .tekanSkala(sumberGanti)
         .clickable(sumberGanti,indication=null,
          enabled=!eksporBerjalan){galeriTerbuka=true}
         .semantics{contentDescription="Ganti Foto"},
         contentAlignment=Alignment.Center){
         Text("Ganti Foto",color=warnaTeks,fontSize=14.sp,
          lineHeight=20.sp,fontWeight=FontWeight.SemiBold)}}}}}}
   // Tabbar Tata letak | Teks v5.12: padding 8/16 gap 8, tab min-48.
   Column{
    HorizontalDivider(color=SkyGlass.tepiKartu(gelap))
    Row(Modifier.fillMaxWidth().background(barBg)
     .navigationBarsPadding()
     .padding(horizontal=16.dp,vertical=8.dp),
     horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf("tata" to "Tata letak","teks" to "Teks")
      .forEach{(k,l)->
       val aktifTab=sheetTerbuka&&tab==k
       val sumberTab=remember(k){MutableInteractionSource()}
       Column(Modifier.weight(1f).heightIn(min=48.dp)
        .clip(RoundedCornerShape(11.dp)).tekanSkala(sumberTab,0.975f)
        .selectable(aktifTab,sumberTab,indication=null,
         role=Role.Tab){
         if(sheetTerbuka&&tab==k){
          sheetTerbuka=false;sheetExpanded=false}
         else{tab=k;sheetTerbuka=true;sheetExpanded=false}}
        .semantics{contentDescription=l},
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center){
        if(k=="tata")IkonGrid(
         if(aktifTab)SkyGlass.aksen(gelap)
         else SkyGlass.redup(gelap),22.dp)
        else Text("T",
         color=if(aktifTab)SkyGlass.aksen(gelap)
          else SkyGlass.redup(gelap),
         fontSize=18.sp,lineHeight=22.sp,
         fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(l,color=if(aktifTab)SkyGlass.aksen(gelap)
         else SkyGlass.redup(gelap),
         fontSize=12.sp,lineHeight=18.sp,
         fontWeight=if(aktifTab)FontWeight.Bold
          else FontWeight.Medium)
        Box(Modifier.width(22.dp).height(2.dp)
         .clip(RoundedCornerShape(99.dp))
         .background(if(aktifTab)SkyGlass.aksen(gelap)
          else Color.Transparent))}}}}}
  }
 }
 // Toast status melayang (pengganti baris status 24dp permanen).
 androidx.compose.animation.AnimatedVisibility(status.isNotEmpty(),
  modifier=Modifier.align(Alignment.TopCenter)
   .padding(top=66.dp+
    WindowInsets.statusBars.asPaddingValues()
     .calculateTopPadding()),
  enter=fadeIn(tween(durasiGerak(220),easing=SkyGlass.Kurva))+
   slideInVertically(tween(durasiGerak(220),
    easing=SkyGlass.Kurva)){-it/3},
  exit=fadeOut(tween(durasiGerak(200),easing=SkyGlass.Kurva))){
  Text(status,color=SkyGlass.teks(gelap),fontSize=13.sp,
   lineHeight=19.5.sp,fontWeight=FontWeight.SemiBold,
   maxLines=2,overflow=TextOverflow.Ellipsis,
   modifier=Modifier.padding(horizontal=24.dp)
    .clip(RoundedCornerShape(999.dp))
    .background(if(gelap)Color(0xFF0D1B2E).copy(alpha=0.95f)
     else Color.White.copy(alpha=0.95f))
    .border(1.dp,SkyGlass.tepiKartu(gelap),
     RoundedCornerShape(999.dp))
    .padding(horizontal=16.dp,vertical=8.dp)
    .semantics{liveRegion=LiveRegionMode.Polite})}
}
}

@Composable private fun SegGridFoto(gelap:Boolean,
 opsi:List<Pair<String,String>>,aktif:String,
 onPilih:(String)->Unit){
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
  .background(if(gelap)Color(0xFF081426).copy(alpha=0.85f)
   else Color.White.copy(alpha=0.85f))
  .padding(3.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){
  opsi.forEach{(k,l)->
   val sumber=remember(k){MutableInteractionSource()}
   val latar by androidx.compose.animation.animateColorAsState(
    if(aktif==k)SkyGlass.aksen(gelap) else Color.Transparent,
    tween(durasiGerak(380),easing=SkyGlass.Kurva),label="seg")
   Box(Modifier.weight(1f).heightIn(min=44.dp)
    .clip(RoundedCornerShape(999.dp)).background(latar)
    .tekanSkala(sumber,0.97f)
    .selectable(aktif==k,sumber,indication=null,
     role=Role.RadioButton){onPilih(k)}
    .semantics{contentDescription=l},
    contentAlignment=Alignment.Center){
    Text(l,fontSize=11.5.sp,lineHeight=17.25.sp,
     fontWeight=if(aktif==k)FontWeight.ExtraBold
      else FontWeight.Bold,maxLines=1,
     overflow=TextOverflow.Ellipsis,
     color=if(aktif==k)SkyGlass.diAksen(gelap)
      else SkyGlass.redup(gelap))}}}}
@Composable private fun SliderGridFoto(gelap:Boolean,label:String,
 nilai:Float,rentang:ClosedFloatingPointRange<Float>,satuan:String,
 aktif:Boolean=true,onUbah:(Float)->Unit){
 val langkah=((rentang.endInclusive-rentang.start)).toInt()
  .coerceAtLeast(1)
 Column(Modifier.alpha(if(aktif)1f else 0.45f)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Text(label,color=SkyGlass.redup(gelap),fontSize=12.sp,
    lineHeight=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.weight(1f))
   Text("${nilai.toInt()}${if(satuan.isNotEmpty())" $satuan" else ""}",
    color=SkyGlass.redup(gelap),fontSize=12.sp,lineHeight=18.sp,
    fontWeight=FontWeight.Bold,textAlign=
     androidx.compose.ui.text.style.TextAlign.End,
    style=TextStyle(fontFeatureSettings="tnum",
     fontFamily=FontPlusJakartaSans),
    modifier=Modifier.widthIn(min=52.dp))}
  SliderBallerWorks(nilai,rentang,gelap,langkah=langkah,
   deskripsi=label,aktif=aktif){v->
   onUbah(kotlin.math.round(v).toFloat())}}}
@Composable private fun PilihanWarna(gelap:Boolean,label:String,
 hex:String,aktif:Boolean=true,onPilih:(String)->Unit){
 val warna=listOf("#ffffff","#e5e7eb","#9ca3af","#374151","#111111",
  "#fecaca","#f87171","#22d3ee","#a3e635","#facc15","#f472b6",
  "#7c3aed","#0284c7","#0B1220","#000000")
 Column(Modifier.alpha(if(aktif)1f else 0.45f),
  verticalArrangement=Arrangement.spacedBy(6.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Text(label,color=SkyGlass.redup(gelap),fontSize=12.sp,
    lineHeight=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.weight(1f))
   Text(hex.uppercase(),color=SkyGlass.redup(gelap),fontSize=12.sp,
    lineHeight=18.sp,
    style=TextStyle(fontFeatureSettings="tnum",
     fontFamily=FontPlusJakartaSans))}
  // 15 warna, 8 kolom, target 44 + gap 6 = 94dp dua baris penuh.
  LazyVerticalGrid(GridCells.Fixed(8),Modifier.height(94.dp),
   horizontalArrangement=Arrangement.spacedBy(6.dp),
   verticalArrangement=Arrangement.spacedBy(6.dp),
   userScrollEnabled=false){
   items(warna){w->
    val sumber=remember(w){MutableInteractionSource()}
    Box(Modifier.size(44.dp).tekanSkala(sumber,0.92f)
     .selectable(hex.equals(w,true),sumber,indication=null,
      role=Role.RadioButton,enabled=aktif){onPilih(w)}
     .semantics{contentDescription="Warna $w"},
     contentAlignment=Alignment.Center){
     Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
      .background(warnaHex(w))
      .border(if(hex.equals(w,true))2.dp else 1.dp,
       if(hex.equals(w,true))SkyGlass.aksen(gelap)
       else SkyGlass.tepiKartu(gelap),RoundedCornerShape(9.dp)))}}}}}
@Composable private fun SheetTata(gelap:Boolean,jumlah:Int,pola:Pola,
 setup:Pengaturan,sub:String,ubahSub:(String)->Unit,
 onPola:(Pola)->Unit,onSetup:(Pengaturan)->Unit){
 SegGridFoto(gelap,listOf("pola" to "Pola","jarak" to "Jarak",
  "sudut" to "Sudut"),sub){ubahSub(it)}
 when(sub){
 "pola"->{
  val favorit=setup.polaFavorit(jumlah)
  LazyVerticalGrid(GridCells.Fixed(4),Modifier.heightIn(max=300.dp),
   horizontalArrangement=Arrangement.spacedBy(8.dp),
   verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(polaUntuk(jumlah)){p->
    Column(Modifier.aspectRatio(0.92f).clip(RoundedCornerShape(12.dp))
     .background(if(pola==p)SkyGlass.aksen(gelap).copy(alpha=0.15f)
      else if(gelap)Color(0xFF16263F) else Color(0xFFE4EDFB))
     .border(if(pola==p)2.dp else 1.dp,
      if(pola==p)SkyGlass.aksen(gelap) else SkyGlass.tepiKartu(gelap),
      RoundedCornerShape(12.dp))
     .clickable{onPola(p)}.padding(6.dp)
     .semantics{contentDescription=p.nama+
      if(favorit==p.kunci)" (favorit)" else ""},
     horizontalAlignment=Alignment.CenterHorizontally){
     Canvas(Modifier.fillMaxWidth().weight(1f)){
      selPola(p,setup.gfKolomKustom,setup.gfBarisKustom,40,0)
       .forEach{sel->drawRoundRect(SkyGlass.aksen(gelap),
        Offset(sel.x*size.width,sel.y*size.height),
        androidx.compose.ui.geometry.Size(
         sel.w*size.width,sel.h*size.height),
        androidx.compose.ui.geometry.CornerRadius(3f,3f))}}
     Text(p.nama+(if(favorit==p.kunci)" ★" else ""),
      color=if(favorit==p.kunci)(if(gelap)Color(0xFFFACC15) else Color(0xFF854D0E))
       else SkyGlass.teks(gelap),
      fontSize=9.5.sp,lineHeight=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1)}}}
  if(pola.kunci=="custom"){
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    Column(Modifier.weight(1f)){
     SliderGridFoto(gelap,"Kolom (Kustom)",
      setup.gfKolomKustom.toFloat(),1f..5f,""){
      val (k,b)=jagaSlotKustom(jumlah,it.toInt(),setup.gfBarisKustom)
      onSetup(setup.copy(gfKolomKustom=k,gfBarisKustom=b))}}
    Column(Modifier.weight(1f)){
     SliderGridFoto(gelap,"Baris (Kustom)",
      setup.gfBarisKustom.toFloat(),1f..5f,""){
      val (k,b)=jagaSlotKustom(jumlah,setup.gfKolomKustom,it.toInt())
      onSetup(setup.copy(gfKolomKustom=k,gfBarisKustom=b))}}}
   Text("Dipakai saat pola Kustom dipilih.",
    color=SkyGlass.redup(gelap),fontSize=12.sp)}}
 "jarak"->{
  SliderGridFoto(gelap,"Jarak antar foto",setup.gfGap.toFloat(),
   0f..60f,"px"){onSetup(setup.copy(gfGap=it.toInt()))}
  SliderGridFoto(gelap,"Margin tepi",setup.gfPad.toFloat(),
   0f..80f,"px"){onSetup(setup.copy(gfPad=it.toInt()))}}
 else->{
  SliderGridFoto(gelap,"Sudut membulat",setup.gfRadius.toFloat(),
   0f..60f,"px"){onSetup(setup.copy(gfRadius=it.toInt(),
    gfTepiBulat=false))}
  Text("Tepi foto",color=SkyGlass.teks(gelap),fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)
  SegGridFoto(gelap,listOf("bulat" to "Bulat","lurus" to "Lurus"),
   if(setup.gfTepiBulat)"bulat" else "lurus"){
   onSetup(setup.copy(gfTepiBulat=it=="bulat"))}
  PilihanWarna(gelap,"Warna latar",setup.gfBg){
   onSetup(setup.copy(gfBg=it))}
  Text("Di sela & tepi foto.",color=SkyGlass.redup(gelap),
   fontSize=12.sp)}}}

@Composable private fun SheetTeks(gelap:Boolean,setup:Pengaturan,
 onSetup:(Pengaturan)->Unit){
 BidangTeksBallerWorks(setup.gfTeks,
  {onSetup(setup.copy(gfTeks=it.take(40)))},gelap,
  Modifier.fillMaxWidth().imePadding(),
  placeholder="Tulis teks…",tinggi=46.dp,radius=14.dp,
  ukuranFont=14.sp,deskripsi="Isi teks")
 Column{
  Row(verticalAlignment=Alignment.CenterVertically){
   Text("Ukuran",color=SkyGlass.redup(gelap),fontSize=12.sp,
    lineHeight=18.sp,fontWeight=FontWeight.Bold,
    modifier=Modifier.weight(1f))
   Text("${setup.gfTeksUkuran}",
    color=SkyGlass.redup(gelap),fontSize=12.sp,lineHeight=18.sp,
    fontWeight=FontWeight.Bold,
    style=TextStyle(fontFeatureSettings="tnum",
     fontFamily=FontPlusJakartaSans))}
  SliderBallerWorks(setup.gfTeksUkuran,4f..22f,gelap,langkah=36,
   deskripsi="Ukuran teks"){
   onSetup(setup.copy(gfTeksUkuran=(it*2).toInt()/2f))}}
 SegGridFoto(gelap,listOf("polos" to "Warna","tepi" to "Tepi",
  "shadow" to "Bayangan","kustom" to "Kustom"),setup.gfTeksGaya){
  onSetup(setup.copy(gfTeksGaya=it,
   gfTepiOn=if(it=="tepi"||it=="kustom")true else setup.gfTepiOn,
   gfBayanganOn=if(it=="shadow")true else setup.gfBayanganOn))}
 when(setup.gfTeksGaya){
 "polos"->PilihanWarna(gelap,"Warna",setup.gfTeksWarna){
   onSetup(setup.copy(gfTeksWarna=it))}
 "tepi"->{
  Row(verticalAlignment=Alignment.CenterVertically){
   Text("Tepi teks",color=SkyGlass.teks(gelap),fontSize=14.sp,
    modifier=Modifier.weight(1f))
   SaklarBallerWorks(setup.gfTepiOn,gelap,"Tepi teks",setup.getar){
    onSetup(setup.copy(gfTepiOn=it))}}
  PilihanWarna(gelap,"Warna huruf",setup.gfTeksWarna){
   onSetup(setup.copy(gfTeksWarna=it))}
  PilihanWarna(gelap,"Warna tepi",setup.gfTepiWarna,setup.gfTepiOn){
   onSetup(setup.copy(gfTepiWarna=it))}
  SliderGridFoto(gelap,"Tebal tepi",setup.gfTepiTebal.toFloat(),
   6f..30f,""){onSetup(setup.copy(gfTepiTebal=it.toInt()))}
  Text("Efek tepi",color=SkyGlass.teks(gelap),fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)
  SegGridFoto(gelap,listOf("off" to "Biasa","on" to "Timbul"),
   if(setup.gfTimbul)"on" else "off"){
   onSetup(setup.copy(gfTimbul=it=="on"))}}
 "shadow"->{
  Row(verticalAlignment=Alignment.CenterVertically){
   Text("Bayangan teks",color=SkyGlass.teks(gelap),fontSize=14.sp,
    modifier=Modifier.weight(1f))
   SaklarBallerWorks(setup.gfBayanganOn,gelap,"Bayangan teks",setup.getar){
    onSetup(setup.copy(gfBayanganOn=it))}}
  PilihanWarna(gelap,"Warna huruf",setup.gfTeksWarna){
   onSetup(setup.copy(gfTeksWarna=it))}
  PilihanWarna(gelap,"Warna bayangan",setup.gfBayanganWarna,setup.gfBayanganOn){
   onSetup(setup.copy(gfBayanganWarna=it,gfBayanganSet=true))}}
 else->{
  PilihanWarna(gelap,"Warna huruf",setup.gfTeksWarna){
   onSetup(setup.copy(gfTeksWarna=it))}
  PilihanWarna(gelap,"Warna tepi",setup.gfTepiWarna){
   onSetup(setup.copy(gfTepiWarna=it,gfTepiOn=true))}
  PilihanWarna(gelap,"Warna latar",setup.gfLatarWarna){
   onSetup(setup.copy(gfLatarWarna=it))}
  Text("Latar teks",color=SkyGlass.teks(gelap),fontSize=13.sp,
   fontWeight=FontWeight.SemiBold)
  SegGridFoto(gelap,listOf("off" to "Mati","on" to "Nyala"),
   if(setup.gfLatarOn)"on" else "off"){
   onSetup(setup.copy(gfLatarOn=it=="on"))}}}}

fun export(dir:File,bitmaps:List<Bitmap>,sels:List<Sel>,pola:Pola,
 setup:Pengaturan,teksX:Float=0.5f,teksY:Float=0.85f,
 ctx:android.content.Context?=null):File =
 synchronized(kunciBitmapSumber){
  require(bitmaps.none{it.isRecycled}){"Bitmap sumber sudah dibebaskan"}
  val ukuran=4096
  val out=Bitmap.createBitmap(ukuran,ukuran,Bitmap.Config.ARGB_8888)
  try{
   val c=Canvas(out)
   c.drawColor(warnaHex(setup.gfBg).toArgb())
   val radius=(if(setup.gfTepiBulat)24f else setup.gfRadius.toFloat())*
    ukuran/2400f
   selPola(pola,setup.gfKolomKustom,setup.gfBarisKustom,
    setup.gfGap,setup.gfPad).forEachIndexed{i,sel->
    if(i>=bitmaps.size)return@forEachIndexed
    val x=sel.x*ukuran;val y=sel.y*ukuran
    val w=sel.w*ukuran;val h=sel.h*ukuran
    c.save()
    val jalur=Path().apply{addRoundRect(RectF(x,y,x+w,y+h),
     radius,radius,Path.Direction.CW)}
    c.clipPath(jalur)
    val b=bitmaps[i]
    val sc=max(w/b.width,h/b.height)*sels[i].scale
    val m=Matrix();m.setScale(sc,sc)
    m.postTranslate(x+(w-b.width*sc)/2+sels[i].off.x*ukuran,
     y+(h-b.height*sc)/2+sels[i].off.y*ukuran)
    c.drawBitmap(b,m,Paint(Paint.FILTER_BITMAP_FLAG));c.restore()}
   if(setup.gfTeks.isNotBlank()){
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    p.textSize=setup.gfTeksUkuran*10f
    // Font sama dengan pratinjau (Plus Jakarta Sans ExtraBold).
    p.typeface=try{ctx?.resources?.getFont(
     id.ballerworks.coredesignsystem.R.font
      .plus_jakarta_sans_extrabold)}catch(e:Exception){null}
     ?:android.graphics.Typeface.DEFAULT_BOLD
    p.textAlign=Paint.Align.CENTER
    val tx=teksX*ukuran;val ty=teksY*ukuran
    val gaya=setup.gfTeksGaya
    if(gaya=="kustom"&&setup.gfLatarOn){
     val lebar=p.measureText(setup.gfTeks)
     p.color=warnaHex(setup.gfLatarWarna).toArgb()
     c.drawRoundRect(RectF(tx-lebar/2-36,ty-p.textSize-18,
      tx+lebar/2+36,ty+30),28f,28f,p)}
    if(gaya=="shadow"&&setup.gfBayanganOn)
     p.setShadowLayer(22f,0f,8f,
      if(setup.gfBayanganSet)warnaHex(setup.gfBayanganWarna).toArgb()
      else android.graphics.Color.argb(140,11,18,32))
    if((gaya=="tepi"||gaya=="kustom")&&setup.gfTepiOn){
     val tepi=Paint(p);tepi.style=Paint.Style.STROKE
     tepi.strokeWidth=setup.gfTepiTebal.toFloat()
     tepi.strokeJoin=Paint.Join.ROUND
     tepi.color=warnaHex(setup.gfTepiWarna).toArgb()
     if(setup.gfTimbul)tepi.setShadowLayer(6f,0f,5f,
      android.graphics.Color.argb(120,0,0,0))
     c.drawText(setup.gfTeks,tx,ty,tepi)}
    p.color=warnaHex(setup.gfTeksWarna,Color.White).toArgb()
    c.drawText(setup.gfTeks,tx,ty,p)}
   // Nama unik + tulis .part lalu rename; retensi 2 berkas terbaru.
   val f=File(dir,"grid-foto-4096-"+
    java.util.UUID.randomUUID().toString().take(8)+".jpg")
   val part=File(dir,f.name+".part")
   try{
    FileOutputStream(part).use{
     if(!out.compress(Bitmap.CompressFormat.JPEG,90,it))
      throw IOException("Kompresi JPEG ekspor gagal")}
    if(!part.renameTo(f))throw IOException("Gagal menyimpan ekspor")
   }catch(e:Exception){part.delete();throw e}
   dir.listFiles{berkas->berkas.name.startsWith("grid-foto-4096-")&&
     berkas.name.endsWith(".jpg")}
    ?.sortedByDescending{it.lastModified()}
    ?.drop(2)?.forEach{it.delete()}
   f
  }finally{if(!out.isRecycled)out.recycle()}
 }

@Composable private fun IkonSampah(warna:Color,ukuran:Dp=21.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val p=androidx.compose.ui.graphics.Path()
  p.moveTo(4f*s,6f*s);p.lineTo(20f*s,6f*s)
  p.moveTo(9f*s,6f*s);p.lineTo(9.5f*s,3.5f*s);p.lineTo(14.5f*s,3.5f*s)
  p.lineTo(15f*s,6f*s)
  p.moveTo(6f*s,6f*s);p.lineTo(7f*s,20f*s);p.lineTo(17f*s,20f*s)
  p.lineTo(18f*s,6f*s)
  p.moveTo(10f*s,10f*s);p.lineTo(10.3f*s,16f*s)
  p.moveTo(14f*s,10f*s);p.lineTo(13.7f*s,16f*s)
  drawPath(p,warna,style=Stroke(1.8f*s,cap=StrokeCap.Round,
   join=StrokeJoin.Round))}}

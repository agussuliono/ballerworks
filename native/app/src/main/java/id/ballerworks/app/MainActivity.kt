package id.ballerworks.app
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.Job
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredata.PenyimpananPengaturan
import id.ballerworks.coredata.SumberAutosave
import id.ballerworks.coredata.perbaruiGagalAutosave
import id.ballerworks.coredesignsystem.*
import id.ballerworks.featurelaporan.LaporanScreen
import id.ballerworks.featuregridfoto.GridFotoScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// Bentuk tetap dipakai bersama supaya tidak dialokasikan ulang
// tiap rekomposisi; tampilannya sama persis dengan bentuk lama.
private val BentukRadiusKartu=RoundedCornerShape(SkyGlass.RadiusKartu)
private val BentukKapsul=RoundedCornerShape(999.dp)

class MainActivity:ComponentActivity(){
 // Pintasan ikon aplikasi Laporan dan Grid Foto. Permintaan baru
 // menimpa layar tersimpan supaya pintasan selalu mendarat tepat.
 private var layarPintasan by mutableIntStateOf(0)
 private var permintaanPintasan by mutableIntStateOf(0)
 private fun bacaPintasan(intent:Intent?){
  layarPintasan=intent?.getIntExtra("layar",0)?.coerceIn(0,1)?:0
  permintaanPintasan++}
 override fun onCreate(s:Bundle?){super.onCreate(s)
  bacaPintasan(intent)
  // Bar sistem menyatu latar aplikasi, ikon mengikuti tema pilihan
  // diatur di App; edge-to-edge dengan inset ditangani per layar.
  androidx.core.view.WindowCompat.setDecorFitsSystemWindows(
   window,false)
  // Latar jendela sebelum frame pertama mengikuti tema pilihan
  // tersimpan yang sama dengan splash dan seluruh aplikasi.
  val temaAwal=PenyimpananPengaturan.muat(this).tema
  val gelapAwal=when(temaAwal){"gelap"->true;"terang"->false
   else->(resources.configuration.uiMode and
    android.content.res.Configuration.UI_MODE_NIGHT_MASK)==
    android.content.res.Configuration.UI_MODE_NIGHT_YES}
  window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(
   if(gelapAwal)0xFF071E2E.toInt() else 0xFFD9F0FE.toInt()))
  setContent{App(layarPintasan,permintaanPintasan)}}
 override fun onNewIntent(intent:Intent){
  super.onNewIntent(intent);setIntent(intent);bacaPintasan(intent)}}

@Composable fun App(layarAwal:Int=0,permintaanPintasan:Int=0){
 val ctx=LocalContext.current
 var layar by rememberSaveable(permintaanPintasan){
  mutableIntStateOf(layarAwal.coerceIn(0,1))}
 var panel by rememberSaveable(permintaanPintasan){mutableStateOf(false)}
 var pengaturanPernahDibuka by rememberSaveable{
  mutableStateOf(layar==2)}
 // Pengaturan permanen: dimuat per-kunci. Perubahan diskret antre
 // simpan segera, perubahan Grid Foto debounce 150ms di induk ini.
 // Semua commit berjalan di executor tunggal PenyimpananPengaturan
 // berurutan nomor urutan, tidak di utas utama. Flush ON_PAUSE dan
 // ON_STOP menulis nilai terakhir yang sudah diterima induk.
 // State dipegang sebagai objek supaya pengamat siklus hidup yang
 // dipasang sekali selalu membaca nilai dan status kotor terbaru,
 // bukan salinan saat komposisi pertama.
 val pengaturanState=remember{
  mutableStateOf(PenyimpananPengaturan.muat(ctx))}
 var pengaturan by pengaturanState
 val kotorState=remember{mutableStateOf(false)}
 // Naik tiap perubahan diterima induk, termasuk yang nilainya sama,
 // supaya debounce selalu terjadwal ulang dari perubahan terakhir.
 var urutanUbah by remember{mutableLongStateOf(0L)}
 // Pemberitahuan autosave gagal (audit v0.20): kegagalan commit
 // pengaturan/setup Grid Foto dan draft Laporan tidak lagi diam.
 // Status gagal dipegang PER SUMBER (bug v0.21): sukses sumber
 // lain tidak menghapus peringatan sumber yang masih gagal.
 // Banner tampil selama ada sumber gagal, sampai sumber itu
 // sukses lagi atau banner ditutup pengguna. Callback simpan
 // berjalan di utas executor/IO; kunci menjaga baca-ubah-tulis
 // himpunan dari dua sumber yang selesai bersamaan.
 var gagalAutosave by remember{
  mutableStateOf<Set<SumberAutosave>>(emptySet())}
 val kunciGagalAutosave=remember{Any()}
 val hasilPengaturan=remember{{sukses:Boolean->
  synchronized(kunciGagalAutosave){gagalAutosave=
   perbaruiGagalAutosave(gagalAutosave,
    SumberAutosave.PENGATURAN,sukses)}}}
 val hasilDraft=remember{{sukses:Boolean->
  synchronized(kunciGagalAutosave){gagalAutosave=
   perbaruiGagalAutosave(gagalAutosave,
    SumberAutosave.DRAFT,sukses)}}}
 fun simpanPengaturan(baru:Pengaturan,segera:Boolean=false){
  pengaturan=baru;urutanUbah++
  if(segera){PenyimpananPengaturan.simpan(ctx,baru,hasilPengaturan)
   kotorState.value=false}
  else kotorState.value=true}
 LaunchedEffect(urutanUbah){
  if(urutanUbah==0L||!kotorState.value)return@LaunchedEffect
  delay(150)
  // Perubahan selama delay menaikkan urutanUbah dan membatalkan
  // efek ini, jadi yang antre di sini adalah nilai terakhir.
  val urutanSaatAntre=urutanUbah
  PenyimpananPengaturan.simpan(ctx,pengaturanState.value,
   hasilPengaturan)
  if(urutanUbah==urutanSaatAntre)kotorState.value=false}
 DisposableEffect(Unit){
  val siklus=(ctx as? ComponentActivity)?.lifecycle
  val pengamat=LifecycleEventObserver{_,peristiwa->
   if(peristiwa==Lifecycle.Event.ON_PAUSE||
    peristiwa==Lifecycle.Event.ON_STOP){
    if(kotorState.value){
     // Flush diantrekan wajib tanpa memblokir utas utama (bug
     // v0.21: flush lama menunggu latch sampai 3 detik di
     // ON_PAUSE/ON_STOP). Antrean debounce yang belum jalan
     // digantikan flush nilai terakhir ini; efek debounce yang
     // menyusul hanya mengantre snapshot yang sama dan urutannya
     // tetap terjaga executor tunggal. Status kotor hanya
     // dibersihkan bila commit flush sukses DAN belum ada
     // perubahan lebih baru sesudah flush diantrekan, supaya
     // ON_STOP sesudah ON_PAUSE yang gagal mencoba lagi dan
     // perubahan sesudah resume tidak ikut terhapus statusnya.
     val snapshotFlush=pengaturanState.value
     PenyimpananPengaturan.flushAsync(ctx,snapshotFlush){sukses->
      if(sukses){
       if(pengaturanState.value===snapshotFlush)
        kotorState.value=false
       hasilPengaturan(true)}
      else{kotorState.value=true;hasilPengaturan(false)}}}
    else PenyimpananPengaturan.tungguAntreanAsync{sukses->
     if(!sukses){
      // Tulisan antrean sebelumnya gagal: tandai kotor supaya
      // peristiwa berikutnya mem-flush nilai kini dan
      // beritahukan pengguna autosave gagal.
      kotorState.value=true;hasilPengaturan(false)}}}}
  siklus?.addObserver(pengamat)
  onDispose{siklus?.removeObserver(pengamat)}}
 // Cek update otomatis jalan sejak aplikasi dibuka, tanpa
 // menunggu Pengaturan dibuka dulu. Throttle 24 jam dan gagal
 // diam tetap di UpdateApp.cek; hasil tersedia tidak menandai
 // throttle sehingga membuka Pengaturan menampilkannya.
 LaunchedEffect(pengaturan.autoUpdate){
  if(pengaturan.autoUpdate)UpdateApp.cek(ctx,false){}}
 val tema=pengaturan.tema
 val gelapSistem=isSystemInDarkTheme()
 val gelap=when(tema){"gelap"->true;"terang"->false
  else->gelapSistem}
 // Warna + ikon bar sistem per tema.
 val aktivitas=ctx as? ComponentActivity
 SideEffect{
  aktivitas?.window?.let{jendela->
   jendela.statusBarColor=android.graphics.Color.TRANSPARENT
   jendela.navigationBarColor=android.graphics.Color.TRANSPARENT
   val kontrol=androidx.core.view.WindowCompat
    .getInsetsController(jendela,jendela.decorView)
   kontrol.isAppearanceLightStatusBars=!gelap
   kontrol.isAppearanceLightNavigationBars=!gelap}}
 // Back: panel laci lapisan teratas di sini; lapisan dalam layar
 // ditangani layar masing-masing dan mati saat panel terbuka.
 // Splash tunggal persis SplashView WebView lama.
 var splash by rememberSaveable{mutableStateOf(true)}
 BackHandler(!splash&&(panel||layar!=0)){
  if(panel)panel=false else layar=0}
 TemaBallerWorks(gelap){
  val kurangi=LocalGerakKurangi.current
  LatarSkyGlass(gelap,Modifier.fillMaxSize()){
   // Panel v0.237: konten belakang hanya digelapkan scrim
   // mengikuti progres panel. Blur dinamis dihapus supaya
   // buka tutup panel tidak membangun RenderEffect tiap
   // langkah progres.
   // Callback tetap identitasnya supaya layar tidak aktif yang
   // parameternya tidak berubah dilewati rekomposisi sepenuhnya.
   // Kunci permintaanPintasan wajib: rememberSaveable di atas
   // membuat objek state panel/layar BARU tiap pintasan baru,
   // jadi callback tanpa kunci menulis state yatim lama dan
   // sentuh BallerWorks tidak membuka panel (bug Mas
   // 2026-12-11 sesudah pintasan kedua).
   val bukaPanel=remember(permintaanPintasan){{panel=true}}
   val keLaporan=remember(permintaanPintasan){{layar=0}}
   val keGrid=remember(permintaanPintasan){{layar=1}}
   val ubahDariGrid=remember{{baru:Pengaturan->
    simpanPengaturan(baru)}}
   val ubahDariPengaturan=remember{{baru:Pengaturan->
    simpanPengaturan(baru,true)}}
   // Satu progres pegas kritis 320ms menggerakkan panel dan
   // gelap scrim sekaligus supaya keduanya tidak pernah
   // beda fase, termasuk saat menutup sampai halaman utama
   // normal lagi.
   val progresPanel=remember{Animatable(if(panel)1f else 0f)}
   val progresPanelState=remember{derivedStateOf{progresPanel.value}}
   LaunchedEffect(panel,kurangi){
    if(kurangi)progresPanel.snapTo(if(panel)1f else 0f)
    else progresPanel.animateTo(if(panel)1f else 0f,
     pegasKritis320())}
   Box(Modifier.fillMaxSize()){
   Box(Modifier.fillMaxSize()
    .then(if(panel||splash)Modifier.clearAndSetSemantics{}
     else Modifier)){
    // Laporan dan Grid Foto tetap terkomposisi supaya state tidak
    // hilang. Pengaturan baru dikomposisi sesudah pertama dibuka.
    BungkusLayar(aktif=layar==0){
     LaporanScreen(gelap,onBukaPanel=bukaPanel,
      tolBawah=pengaturan.tolBawah,tolAtas=pengaturan.tolAtas,
      getar=pengaturan.getar,
      tanggalOtomatis=pengaturan.tanggalOtomatis,
      panelTerbuka=panel,onAutosaveDraft=hasilDraft,onBukaGrid=keGrid)}
    BungkusLayar(aktif=layar==1){
     GridFotoScreen(gelap,pengaturan,
      ubahDariGrid,keLaporan,panelTerbuka=panel,
      layarAktif=layar==1)}
    if(pengaturanPernahDibuka)BungkusLayar(aktif=layar==2){
     PengaturanScreen(gelap,pengaturan,
      ubahDariPengaturan,keLaporan)}}}
   // Banner pemberitahuan autosave gagal: overlay atas yang
   // tidak menggeser layout layar mana pun, terbaca TalkBack
   // sebagai live region, dan hilang sendiri saat tulisan
   // berikutnya sukses.
   if(gagalAutosave.isNotEmpty()&&!splash){
    val sumberTutupAutosave=remember{MutableInteractionSource()}
    Row(Modifier.align(Alignment.TopCenter)
     .statusBarsPadding().padding(horizontal=24.dp,vertical=16.dp)
     .widthIn(max=560.dp).fillMaxWidth()
     .clip(BentukRadiusKartu)
     .background(if(gelap)SkyGlass.WarnSoftGelap
      else SkyGlass.BannerWarnBgTerang)
     .border(1.dp,if(gelap)SkyGlass.WarnGelap
      else SkyGlass.BannerWarnTepiTerang,BentukRadiusKartu)
     .semantics{liveRegion=LiveRegionMode.Polite}
     .padding(start=14.dp,end=6.dp,top=8.dp,bottom=8.dp),
     verticalAlignment=Alignment.CenterVertically){
     Text("Penyimpanan otomatis gagal. "+
      "Perubahan terakhir mungkin tidak tersimpan.",
      color=SkyGlass.teks(gelap),fontSize=13.sp,
      lineHeight=18.2.sp,fontWeight=FontWeight.SemiBold,
      modifier=Modifier.weight(1f))
     Box(Modifier.heightIn(min=48.dp)
      .clip(BentukRadiusKartu)
      .clickable(sumberTutupAutosave,indication=null){
       synchronized(kunciGagalAutosave){
        gagalAutosave=emptySet()}}
      .semantics{contentDescription=
       "Tutup pemberitahuan penyimpanan gagal";role=Role.Button}
      .padding(horizontal=10.dp),
      contentAlignment=Alignment.Center){
      Text("Tutup",color=SkyGlass.aksen(gelap),fontSize=13.sp,
       lineHeight=18.2.sp,fontWeight=FontWeight.Bold)}}}
   // Gelap scrim: alpha lapisan LapisanGeserProgres adalah
   // progres panel itu sendiri, jadi alpha efektifnya persis
   // alphaGelapPanel(progres) dan ikut hilang saat menutup.
   // Di bawah API 31 blur tidak tersedia dan gelap ini saja
   // yang menjadi fallback-nya.
   LapisanGeserProgres(panel,progresPanelState,penuh=true){
    val sumberScrim=remember{MutableInteractionSource()}
    Box(Modifier.fillMaxSize().testTag("panel-scrim")
     .background(SkyGlass.ScrimPanel
      .copy(alpha=alphaGelapPanel(1f)))
     .telanSeret()
     .semantics{contentDescription="Tutup menu";role=Role.Button}
     .clickable(sumberScrim,indication=null){
      getarHalus(ctx,pengaturan.getar);panel=false})}
   // Panel laci v0.12: geometri tetap dan yang meluncur hanya
   // panelnya lewat graphicsLayer dengan progres yang sama.
   val konfigurasi=androidx.compose.ui.platform
    .LocalConfiguration.current
   val lebarLayar=konfigurasi.screenWidthDp.dp
   // Font besar: panel melebar mengikuti skala font supaya
   // label Grid Foto/Pengaturan tidak pecah atau terpotong
   // elipsis di lebar tetap (bug v0.21). Pada font normal
   // lebarnya persis geometri lama.
   val lebarPanel=lebarPanelDp(lebarLayar.value,
    LocalDensity.current.fontScale).dp
   val atasPanel=36.dp+WindowInsets.statusBars.asPaddingValues()
    .calculateTopPadding()
   val bawahAman=WindowInsets.navigationBars.asPaddingValues()
    .calculateBottomPadding()
   val tinggiMaks=(konfigurasi.screenHeightDp.dp-atasPanel-
    bawahAman-16.dp).coerceAtLeast(0.dp)
   // Geser panel state langsung: delta seretan ditulis seketika
   // tanpa coroutine snapTo per event yang bisa tertinggal
   // dari jari. Animasi kembali membawa kecepatan lepas.
   var geserPanelPx by remember{mutableFloatStateOf(0f)}
   var jobGeserPanel by remember{mutableStateOf<Job?>(null)}
   val lingkupPanel=androidx.compose.runtime.rememberCoroutineScope()
   val densitasGeser=LocalDensity.current
   val ambangTutup=with(densitasGeser){72.dp.toPx()}
   val ambangKecepatanTutup=with(densitasGeser){520.dp.toPx()}
   LaunchedEffect(panel){if(panel){
    jobGeserPanel?.cancel();geserPanelPx=0f}}
   val fokusPanel=remember{FocusRequester()}
   LaunchedEffect(panel){
    if(panel)try{fokusPanel.requestFocus()}catch(e:Exception){}}
   LapisanGeserProgres(panel,progresPanelState,
    geserX=-(lebarPanel+24.dp),penuh=true){
    // Jendela samping kiri sekitar 80dvh sedikit turun (final
    // v0.21 persetujuan Mas, atasPanel 36dp di bawah bar
    // status): tinggi TETAP 80 persen dibatasi area aman,
    // bukan heightIn(max) yang menyusut mengikuti isi sehingga
    // panel pendek dan garis pemisah mengambang (screenshot HP
    // Mas v0.20). Grid Foto di atas, Pengaturan menempel di
    // bawah dengan satu garis tipis tepat di atas barisnya.
    val tinggiPanel=minOf(360.dp,tinggiMaks)
    val faktorBayangan=LocalFaktorBayangan.current
    val densitasPanel=LocalDensity.current
    Column(Modifier.offset(
       x=8.dp+WindowInsets.displayCutout.asPaddingValues()
        .calculateLeftPadding(
         androidx.compose.ui.unit.LayoutDirection.Ltr),
       y=atasPanel).width(lebarPanel)
      .height(tinggiPanel)
      .graphicsLayer{
       val f=faktorBayangan.value.coerceIn(0f,1f)
       translationX=min(0f,geserPanelPx)
       // Bayangan panel dikurangi selama meluncur dan hanya
       // berubah pada langkah kasar supaya tidak diraster ulang
       // tiap frame.
       val langkah=if(f>=0.999f)1f else (f*4f).toInt()/4f
       shadowElevation=with(densitasPanel){0.dp.toPx()}*
        langkah*langkah
       shape=RoundedCornerShape(18.dp);clip=false}
      .clip(RoundedCornerShape(18.dp))
      .background(SkyGlass.permukaanPanel(gelap))
      .border(1.dp,remember(gelap){SolidColor(if(gelap)SkyGlass.TepiKacaGelapA else SkyGlass.TepiKacaTerangB)},
       RoundedCornerShape(18.dp))
      // Geser panel ke kiri untuk menutup. Seretan mengikuti jari
      // dan pegas kritis mengembalikan panel bila belum melewati
      // ambang. Ketukan baris tetap bekerja.
      .draggable(
       state=rememberDraggableState{delta->
        jobGeserPanel?.cancel()
        geserPanelPx=min(0f,geserPanelPx+delta)},
       orientation=Orientation.Horizontal,
       enabled=panel,
       onDragStopped={kecepatan->
        if(geserPanelPx<-ambangTutup||
         kecepatan<-ambangKecepatanTutup)
         panel=false
        else if(kurangi)geserPanelPx=0f
        else{
         val awalGeser=geserPanelPx
         jobGeserPanel=lingkupPanel.launch{
          androidx.compose.animation.core.animate(
           awalGeser,0f,kecepatan,pegasKritis(240)){nilai,_->
           geserPanelPx=nilai}}}})
      .telanSentuh()
      .focusRequester(fokusPanel).focusable()
      .testTag("panel-menu")
      .semantics{
       paneTitle="Menu BallerWorks"
       isTraversalGroup=true}){
      val teksPanel=if(gelap)SkyGlass.PanelTeksGelap
       else SkyGlass.PanelTeksTerang
      val garis=teksPanel.copy(alpha=if(gelap)0.10f else 0.09f)
      // Distribusi jendela 80dvh: Grid Foto di atas tanpa
      // garis, pengisi fleksibel di tengah badan panel, lalu
      // satu garis tipis tepat di atas Pengaturan di bawah.
      // Pengisi menyusut saat font besar membuat baris lebih
      // tinggi, jadi tidak ada garis mengambang dan tidak ada
      // isi terpotong. Samping 10 membuat baris 184 pada lebar
      // panel 204.
      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
       .padding(horizontal=12.dp)){
       Spacer(Modifier.height(16.dp))
       Text("BALLERWORKS",color=SkyGlass.aksen(gelap),fontSize=10.sp,
        fontWeight=FontWeight.ExtraBold,letterSpacing=1.6.sp,
        modifier=Modifier.padding(horizontal=8.dp))
       Text("Workspace",color=teksPanel,fontSize=23.sp,
        fontWeight=FontWeight.ExtraBold,
        modifier=Modifier.padding(horizontal=8.dp,vertical=5.dp).semantics{heading()})
       Spacer(Modifier.height(16.dp))
       BarisPanel(gelap,teksPanel,"Laporan",pengaturan.getar,
        {layar=0;panel=false},aktif=layar==0,subjudul="Produksi harian"){
        Canvas(Modifier.size(20.dp)){
         val c=if(gelap)SkyGlass.PanelIkonGelap else SkyGlass.PanelIkonTerang
         val w=size.width;val h=size.height;val tebal=2.dp.toPx()
         drawLine(c,Offset(w*.22f,h*.80f),Offset(w*.22f,h*.48f),tebal,StrokeCap.Round)
         drawLine(c,Offset(w*.50f,h*.80f),Offset(w*.50f,h*.26f),tebal,StrokeCap.Round)
         drawLine(c,Offset(w*.78f,h*.80f),Offset(w*.78f,h*.12f),tebal,StrokeCap.Round)
        }}
       Spacer(Modifier.height(6.dp))
       BarisPanel(gelap,teksPanel,"Grid Foto",pengaturan.getar,
        {layar=1;panel=false},aktif=layar==1,subjudul="Editor kolase HD"){
        IkonGrid(if(gelap)SkyGlass.PanelIkonGelap
         else SkyGlass.PanelIkonTerang,21.dp)}
       Spacer(Modifier.height(22.dp))
       HorizontalDivider(color=garis,thickness=1.dp,
        modifier=Modifier.padding(horizontal=0.dp))
       Spacer(Modifier.height(10.dp))
       BarisPanel(gelap,teksPanel,"Pengaturan",pengaturan.getar,
        {pengaturanPernahDibuka=true;layar=2;panel=false},aktif=layar==2,subjudul="Tema dan preferensi"){
        IkonGir(if(gelap)SkyGlass.PanelIkonGelap
         else SkyGlass.PanelIkonTerang,22.dp)}
       Spacer(Modifier.height(10.dp))}}}
   // Splash tunggal di atas semua dan melepas diri sesudah
   // animasi persis sumber lama selesai.
   if(splash)SplashBallerWorks(gelap,gelapSistem,kurangi){splash=false}
  }}}

/**
 * Lebar panel laci (dp) untuk lebar layar dan skala font.
 * Font normal: persis geometri lama, 42 persen layar dijepit
 * 204..272 dan tidak melebihi layar dikurangi 16. Font besar:
 * hanya porsi label yang melebar sebanding skala font (dijepit
 * 1..2), porsi tetap ikon/chevron/padding 100dp tidak berubah,
 * supaya label tidak pecah di lebar tetap. Batas layar tetap
 * berlaku sehingga panel tidak keluar layar.
 */
internal fun lebarPanelDp(lebarLayarDp:Float,
 fontScale:Float):Float{
 val dasar=(lebarLayarDp*0.72f).coerceIn(220f,320f)
 val fs=if(fontScale.isFinite())fontScale.coerceIn(1f,1.3f) else 1f
 val nonLabel=84f
 val labelDasar=(dasar-nonLabel).coerceAtLeast(0f)
 return minOf(nonLabel+labelDasar*fs,
  (lebarLayarDp-16f).coerceAtLeast(0f))}

/**
 * Alpha gelap efektif scrim panel dari progres panel yang
 * sama: 0 saat tertutup sampai agak gelap 0,32 saat terbuka
 * penuh, berangsur hilang mengikuti progres saat menutup.
 * Di kode scrim nilai penuhnya menjadi alpha dasar dan alpha
 * lapisan penggeser mengalikannya dengan progres, sehingga
 * hasil efektifnya persis fungsi ini. Progres di luar 0..1
 * dijepit dan nilai tidak hingga dianggap tertutup.
 */
internal fun alphaGelapPanel(progres:Float):Float{
 if(!progres.isFinite())return 0f
 return 0.32f*progres.coerceIn(0f,1f)}

/**
 * Pecahan transisi latar splash dari warna splash sistem ke
 * tema pilihan aplikasi. Splash sistem Android hanya bisa
 * mengikuti tema sistem (sumber daya values/values-night),
 * jadi bila tema pilihan berlawanan, latar splash aplikasi
 * mulai persis dari gradasi tema sistem lalu beralih halus
 * dalam 15 persen pertama animasi, bukan berkedip lawan tema
 * (bug v0.21). Tema sama: langsung 1 tanpa transisi.
 */
internal fun pecahanTransisiSplash(progres:Float,
 samaTema:Boolean):Float{
 if(samaTema)return 1f
 val x=(progres/0.15f).coerceIn(0f,1f)
 return 1f-(1f-x).pow(3f)}

/**
 * Port persis SplashView.java dari sumber WebView lama.
 * Geometri dan warna dan easing dan durasi 1100ms sama.
 * Tema mengikuti pilihan aplikasi bukan mode sistem semata.
 * Satu Animatable linier menggerakkan seluruh gambar di fase
 * gambar saja sehingga tidak ada rekomposisi tiap frame dan
 * tidak ada splash kedua. Hemat gerak menampilkan frame akhir
 * diam sebentar lalu melepas splash.
 */
@Composable private fun SplashBallerWorks(gelap:Boolean,
 gelapSistem:Boolean,kurangi:Boolean,selesai:()->Unit){
 val progres=remember{Animatable(0f)}
 // Hemat gerak: frame akhir diam, tetapi latar tetap beralih
 // warna perlahan dari tema sistem ke tema pilihan supaya
 // tidak berkedip; hanya pudar warna, tanpa gerak posisi.
 val latarHematGerak=remember{Animatable(0f)}
 LaunchedEffect(kurangi){
  if(kurangi){progres.snapTo(1f)
   if(gelap!=gelapSistem)
    latarHematGerak.snapTo(1f)
   else delay(400)}
  else progres.animateTo(1f,tween(1100,easing=LinearEasing))
  selesai()}
 val logo=ImageBitmap.imageResource(R.drawable.splash_logo)
 val catTeks=remember{android.graphics.Paint(
  android.graphics.Paint.ANTI_ALIAS_FLAG)}
 // Typeface tetap dibuat sekali; brush splash tetap dibuat per
 // frame karena bergantung progres dan ukuran dan warna animasi.
 val hurufJudulSplash=remember{android.graphics.Typeface.create(
  "sans-serif-medium",android.graphics.Typeface.NORMAL)}
 val hurufTaglineSplash=remember{android.graphics.Typeface.create(
  "sans-serif",android.graphics.Typeface.NORMAL)}
 fun jepit(v:Float)=v.coerceIn(0f,1f)
 fun easeOut(v:Float):Float{
  val x=jepit(v);return 1f-(1f-x).pow(3f)}
 fun easeInOut(v:Float):Float{
  val x=jepit(v)
  return if(x<0.5f)4f*x*x*x
   else 1f-((-2f*x+2f).pow(3f))*0.5f}
 fun alfa(warna:Color,a:Int)=warna.copy(
  alpha=a.coerceIn(0,255)/255f)
 val violet=SkyGlass.splashViolet(gelap)
 val violetLembut=SkyGlass.splashVioletLembut(gelap)
 val cyan=SkyGlass.Cyan;val teal=SkyGlass.Teal
 Canvas(Modifier.fillMaxSize().telanGestur()
  .clearAndSetSemantics{}.testTag("splash-ballerworks")){
  val w=size.width;val h=size.height
  if(w<=0f||h<=0f)return@Canvas
  val p=progres.value
  val cx=w*0.5f;val cy=h*0.44f;val unit=min(w,h)
  // Latar mulai dari gradasi tema sistem yang sama dengan
  // splash sistem lalu beralih ke tema pilihan; warna atas
  // gradasi persis splash_background sumber daya per tema
  // sistem sehingga frame pertama tidak berkedip.
  fun gradasiLatar(g:Boolean)=SkyGlass.splashLatar(g)
  val pecahanLatar=if(kurangi&&gelap!=gelapSistem)
   latarHematGerak.value
  else pecahanTransisiSplash(p,gelap==gelapSistem)
  drawRect(SolidColor(gradasiLatar(gelap).first()))
  val f=if(gelap)Color(0xFF22D3EE) else Color(0xFF0369A1)
  val reveal=easeOut(p/0.45f)
  val radius=unit*(0.42f+0.05f*reveal)
  drawCircle(SolidColor(Color.Transparent),
   radius=radius,center=Offset(cx,cy))
  val ringReveal=easeOut((p-0.08f)/0.55f)
  if(ringReveal>0f){
   val rr=unit*0.205f
   drawCircle(alfa(violetLembut,if(gelap)58 else 42),
    radius=rr,center=Offset(cx,cy),
    style=Stroke(max(1.2f,unit*0.0035f),cap=StrokeCap.Round))
   val sweep=285f*ringReveal
   val start=-90f+(1f-ringReveal)*35f
   drawArc(SolidColor(f),
    startAngle=start,sweepAngle=sweep,useCenter=false,
    topLeft=Offset(cx-rr,cy-rr),size=Size(rr*2f,rr*2f),
    style=Stroke(max(2.4f,unit*0.006f),cap=StrokeCap.Round))
   val ang=Math.toRadians((start+sweep).toDouble())
   drawCircle(teal,radius=max(3f,unit*0.008f),
    center=Offset(cx+cos(ang).toFloat()*rr,
     cy+sin(ang).toFloat()*rr))}
  val logoReveal=easeOut((p-0.05f)/0.50f)
  if(logoReveal>0f){
   val skala=0.94f+0.06f*logoReveal
   val maks=unit*0.34f
   val rasio=min(maks/logo.width,maks/logo.height)
   val dw=logo.width*rasio;val dh=logo.height*rasio
   withTransform({scale(skala,skala,Offset(cx,cy))}){
    drawImage(logo,
     dstOffset=IntOffset((cx-dw/2f).toInt(),(cy-dh/2f).toInt()),
     dstSize=IntSize(dw.toInt().coerceAtLeast(1),
      dh.toInt().coerceAtLeast(1)),
     alpha=logoReveal,
     filterQuality=androidx.compose.ui.graphics.FilterQuality.High)}}
  val wordReveal=easeOut((p-0.28f)/0.42f)
  if(wordReveal>0f){
   val titleY=cy+unit*0.255f+(1f-wordReveal)*unit*0.018f
   with(drawContext.canvas.nativeCanvas){
    catTeks.reset();catTeks.isAntiAlias=true
    catTeks.textAlign=android.graphics.Paint.Align.CENTER
    catTeks.typeface=hurufJudulSplash
    catTeks.textSize=unit*0.062f;catTeks.letterSpacing=0.015f
    catTeks.color=android.graphics.Color.argb(
     (255*wordReveal).toInt(),
     if(gelap)0xF4 else 0x0F,if(gelap)0xF7 else 0x1E,
     if(gelap)0xFF else 0x35)
    drawText("BallerWorks",cx,titleY,catTeks)
    catTeks.typeface=hurufTaglineSplash
    catTeks.textSize=unit*0.027f;catTeks.letterSpacing=0.22f
    catTeks.color=android.graphics.Color.argb(
     (230*wordReveal).toInt(),
     if(gelap)0x9F else 0x64,if(gelap)0xB0 else 0x74,
     if(gelap)0xC9 else 0x8B)
    drawText("PLAY  \u2022  CONNECT  \u2022  GROW",
     cx,titleY+unit*0.052f,catTeks)}}
  val progReveal=easeOut((p-0.35f)/0.35f)
  if(progReveal>0f){
   val lebar=unit*0.30f
   val tinggi=max(3f,unit*0.007f)
   val kiri=cx-lebar/2f;val atas=h-unit*0.115f
   drawRoundRect(alfa(violetLembut,
    ((if(gelap)42 else 34)*progReveal).toInt()),
    topLeft=Offset(kiri,atas),size=Size(lebar,tinggi),
    cornerRadius=CornerRadius(tinggi/2f,tinggi/2f))
   val isi=lebar*easeInOut((p-0.18f)/0.72f)
   if(isi>0f)drawRoundRect(SolidColor(f),
    topLeft=Offset(kiri,atas),size=Size(isi,tinggi),
    cornerRadius=CornerRadius(tinggi/2f,tinggi/2f),
    alpha=progReveal)}}}

/** Pemilik siklus hidup khusus satu layar di dalam BungkusLayar. */
private class PemilikSiklusLayar:LifecycleOwner{
 override val lifecycle:LifecycleRegistry=LifecycleRegistry(this)}

/**
 * Bungkus antarlayar: layar aktif diam penuh tanpa geser dan
 * layar tidak aktif tidak digambar bersamaan sehingga tidak ada
 * tumpukan dua layar. Gerak kenyal hanya elemen setempat di
 * dalam layar masing masing.
 *
 * Handler Back layar tidak aktif dimatikan dengan dua lapisan.
 * Pertama, LocalLayarAktif disediakan di luar isi beku sehingga
 * handler fitur yang membacanya terinvalidasi saat aktif berubah
 * walau lambda isi dibekukan. Kedua, LocalLifecycleOwner layar
 * dibatasi ke CREATED saat tidak aktif dan mengikuti siklus
 * aktivitas saat aktif. BackHandler mendaftarkan callback-nya
 * ke dispatcher dengan pemilik siklus hidup itu, dan dispatcher
 * melepas callback pada ON_STOP lalu memasangnya lagi pada
 * ON_START, jadi handler beku layar tidak aktif tidak lagi
 * menelan Back dan urutan handler layar aktif tetap di atas
 * handler induk. LocalLifecycleOwner dari ui.platform adalah
 * alias objek yang sama dengan androidx.lifecycle.compose yang
 * dibaca BackHandler, hanya ditandai deprecated.
 */
@Suppress("DEPRECATION")
@Composable private fun BungkusLayar(aktif:Boolean,
 isi:@Composable ()->Unit){
 // Siklus layar: aktif mengikuti aktivitas, tidak aktif CREATED.
 val siklusInduk=LocalLifecycleOwner.current.lifecycle
 val pemilikLayar=remember{PemilikSiklusLayar()}
 val aktifTerbaru by rememberUpdatedState(aktif)
 fun selaraskanSiklus(){
  val target=when{
   siklusInduk.currentState==Lifecycle.State.DESTROYED->
    Lifecycle.State.DESTROYED
   !aktifTerbaru->Lifecycle.State.CREATED
   siklusInduk.currentState==Lifecycle.State.INITIALIZED->
    Lifecycle.State.CREATED
   else->siklusInduk.currentState}
  if(pemilikLayar.lifecycle.currentState!=target)
   pemilikLayar.lifecycle.currentState=target}
 DisposableEffect(siklusInduk,pemilikLayar){
  val pengamat=LifecycleEventObserver{_,_->selaraskanSiklus()}
  siklusInduk.addObserver(pengamat)
  onDispose{siklusInduk.removeObserver(pengamat)}}
 // Isi dibekukan saat layar tidak aktif sehingga perubahan state
 // induk tidak merekomposisi layar yang sedang tidak tampil.
 // Lambda segar dipasang saat layar aktif dan sekali lagi tepat
 // saat layar menjadi tidak aktif, supaya parameter aktif dan
 // panelTerbuka yang terakhir diterima layar adalah nilai segar
 // (mis. flush setup Grid Foto saat meninggalkan layar berjalan),
 // sesudah itu isi kembali beku selama layar tidak tampil.
 var isiBeku by remember{mutableStateOf(isi)}
 var aktifSebelumnya by remember{mutableStateOf(aktif)}
 SideEffect{
  if(aktif||aktifSebelumnya)isiBeku=isi
  aktifSebelumnya=aktif
  selaraskanSiklus()}
 val kurangi=LocalGerakKurangi.current
 val progresMasuk=remember{Animatable(if(aktif)1f else 0f)}
 LaunchedEffect(aktif,kurangi){
  if(!aktif)progresMasuk.snapTo(0f)
  else if(kurangi)progresMasuk.snapTo(1f)
  else progresMasuk.animateTo(1f,pegasKritis(MotionBallerWorks.LAYAR_MS))
 }
 CompositionLocalProvider(
  LocalLayarAktif provides aktif,
  LocalLifecycleOwner provides pemilikLayar){
  Box(Modifier.fillMaxSize().zIndex(if(aktif)1f else 0f)
   .graphicsLayer{
    val f=if(kurangi)1f else progresMasuk.value
    alpha=MotionBallerWorks.alphaMasuk(f)
    translationY=MotionBallerWorks.geserMasuk(f).dp.toPx()
   }
   // Hanya layar aktif yang digambar dan langsung penuh;
   // state layar tidak aktif tetap terkomposisi tetapi tidak
   // pernah tampil bertumpuk dengan layar aktif.
   .drawWithContent{if(aktif)drawContent()}
   .then(if(aktif)Modifier else Modifier.clearAndSetSemantics{})){
   IsiStabil(isiBeku)
   if(!aktif)Box(Modifier.matchParentSize().telanGestur())}}}

@Composable private fun BarisPanel(gelap:Boolean,teksPanel:Color,
 label:String,getar:Boolean=true,klik:()->Unit,aktif:Boolean=false,subjudul:String="",
 ikon:@Composable ()->Unit){
 val ctx=LocalContext.current
 val sumber=remember(label){MutableInteractionSource()}
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
  .testTag("panel-"+label.lowercase().replace(" ","-"))
  .clip(BentukRadiusKartu)
  .background(if(aktif)SkyGlass.pilihanWorkspace(gelap) else Color.Transparent)
  .tekanSkala(sumber,0.98f)
  .clickable(sumber,indication=null){
   getarHalus(ctx,getar);klik()}
  .semantics(mergeDescendants=true){
   contentDescription="$label — buka $label";selected=aktif}
  .padding(horizontal=8.dp,vertical=5.dp),
  verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Box(Modifier.size(32.dp).clip(BentukKapsul)
   .background(if(gelap)SkyGlass.PanelIkonBgGelap
    else SkyGlass.PanelIkonBgTerang),
   contentAlignment=Alignment.Center){ikon()}
  // Label panel skala efektif maks 1,3x sejalan lebar panel
  // yang dibatasi, tidak membengkak di fontScale 2.
  val skalaLabel=13.5f*minOf(1f,1.3f/
   LocalDensity.current.fontScale.coerceAtLeast(0.1f))
  Column(Modifier.weight(1f)){
   Text(label,color=if(aktif)SkyGlass.aksen(gelap) else teksPanel,fontSize=skalaLabel.sp,
    lineHeight=(skalaLabel*1.35f).sp,fontWeight=FontWeight.Bold,
    maxLines=1,overflow=TextOverflow.Ellipsis)
   if(subjudul.isNotBlank())Text(subjudul,color=SkyGlass.redup(gelap),
    fontSize=10.sp,lineHeight=14.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
  }
  IkonChevron(teksPanel.copy(alpha=if(gelap)0.62f else 0.68f),18.dp)}}

// Pengaturan Tema C v0.21 pilihan Mas: premium satu kartu
// kaca tanpa garis tepi (KartuSkyGlass Preview 1), semua
// baris di dalam kartu yang sama dengan jarak lega, ikon
// baris satu keluarga garis, tema kontrol geser berikon
// bulan matahari ponsel, saklar mint, angka Toleransi
// Flexlink putih dominan, Pembaruan berisi versi dan Cek
// Update, Tentang di bawah redup. Gelap dan Terang dari
// token SkyGlass yang sama. Logika pengaturan, update,
// dan toleransi tidak berubah dari v0.20.
@Composable private fun ChipIkonPengaturan(gelap:Boolean,
 redup:Boolean=false,ikon:@Composable (Color)->Unit){
 Box(Modifier.size(36.dp).clip(BentukRadiusKartu)
  // Alas selalu opak, termasuk chip redup Tentang.
  .background(if(redup)SkyGlass.temaTrek(gelap)
   else SkyGlass.pengaturanIkonBg(gelap)),
  contentAlignment=Alignment.Center){
  ikon(if(redup)SkyGlass.redup(gelap)
   else SkyGlass.pengaturanIkon(gelap))}}

@Composable private fun JudulBarisPengaturan(gelap:Boolean,
 judul:String,ikon:@Composable (Color)->Unit){
 Row(verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(22.dp)){
  ChipIkonPengaturan(gelap,ikon=ikon)
  Text(judul,color=SkyGlass.teks(gelap),fontSize=16.sp,
   lineHeight=20.sp,fontWeight=FontWeight.Bold,
   modifier=Modifier.weight(1f))}}

// Kontrol tema geser Tema C: trek cekung tanpa garis,
// kenop terangkat bergeser satu progres pegas kritis ke
// pilihan aktif (snap saat gerak dikurangi), ikon bulan
// matahari ponsel satu keluarga dengan ikon baris.
// TalkBack: tiap pilihan RadioButton berlabel jelas
// "Tema Gelap", "Tema Terang", "Tema Sesuai Sistem"
// beserta status terpilih dari selectable, sama seperti
// pil tema lama.
@Composable private fun KontrolTemaGeser(gelap:Boolean,
 tema:String,pilih:(String)->Unit){
 val opsi=listOf("gelap" to "Gelap","terang" to "Terang",
  "sistem" to "Sistem")
 // Nilai tak dikenal mengikuti logika tema aplikasi:
 // selain gelap/terang berarti Sesuai Sistem.
 val indeksAktif=opsi.indexOfFirst{it.first==tema}
  .takeIf{it>=0}?:2
 val kurangi=LocalGerakKurangi.current
 // State animasi dibaca di graphicsLayer saja supaya kenop
 // bergerak tanpa rekomposisi tiap frame.
 val geserState=animateFloatAsState(indeksAktif.toFloat(),
  if(kurangi)snap() else pegasKritis(320),
  label="tema-geser")
 val densitas=LocalDensity.current
 // Tinggi trek ikut skala font supaya label dua baris
 // Sesuai Sistem tidak terpotong pada font besar.
 val skalaFont=densitas.fontScale.coerceIn(1f,1.5f)
 BoxWithConstraints(Modifier.fillMaxWidth()
  .height((72f*skalaFont).dp)
  .clip(BentukRadiusKartu)
  .background(SkyGlass.temaTrek(gelap)).border(1.dp,SkyGlass.tepiKartu(gelap),BentukRadiusKartu)
  .padding(4.dp)){
  val lebarSegmen=maxWidth/3 // Layout 102: maxWidth sudah di dalam padding 4dp
  // Kenop di bawah pilihan: hanya translationX dan
  // bayangan halus, tanpa garis tepi.
  Box(Modifier.width(lebarSegmen).fillMaxHeight()
   .graphicsLayer{
    translationX=geserState.value.coerceIn(0f,2f)*lebarSegmen.toPx()
    shadowElevation=with(densitas){0.dp.toPx()}
    shape=BentukRadiusKartu;clip=false
    ambientShadowColor=SkyGlass.bayanganKartu(gelap)
    spotShadowColor=SkyGlass.bayanganKartu(gelap)}
   .clip(BentukRadiusKartu)
   .background(SkyGlass.temaKenop(gelap)).border(1.dp,SkyGlass.tepiKartu(gelap),BentukRadiusKartu))
  Row(Modifier.fillMaxSize()){
   opsi.forEach{(k,l)->
    val aktif=tema==k
    val sumber=remember(k){MutableInteractionSource()}
    val warnaIkon=if(aktif)SkyGlass.pengaturanIkon(gelap)
     else SkyGlass.redup(gelap)
    Box(Modifier.weight(1f).fillMaxHeight()
     .clip(BentukRadiusKartu)
     .tekanSkala(sumber)
     .selectable(aktif,sumber,indication=null,
      role=Role.RadioButton){pilih(k)}
     .semantics{contentDescription="Tema $l"}
     .padding(horizontal=4.dp,vertical=6.dp),
     contentAlignment=Alignment.Center){
     Column(horizontalAlignment=Alignment.CenterHorizontally,
      verticalArrangement=Arrangement.spacedBy(12.dp)){
      when(k){
       "gelap"->IkonBulan(warnaIkon,21.dp)
       "terang"->IkonMatahari(warnaIkon,21.dp)
       else->IkonPonsel(warnaIkon,21.dp)}
      Text(l,fontSize=12.sp,lineHeight=15.sp,
       fontWeight=if(aktif)FontWeight.Bold
        else FontWeight.SemiBold,
       maxLines=1,softWrap=false,
       overflow=TextOverflow.Visible,
       textAlign=androidx.compose.ui.text.style.TextAlign.Center,
       color=if(aktif)SkyGlass.teks(gelap)
        else SkyGlass.redup(gelap))}}}}}}

@Composable private fun PengaturanScreen(gelap:Boolean,
 pengaturan:Pengaturan,ubah:(Pengaturan)->Unit,kembali:()->Unit){
 val teks=SkyGlass.teks(gelap)
 var tolBawah by remember(pengaturan.tolBawah){
  mutableStateOf(pengaturan.tolBawah.toString())}
 var tolAtas by remember(pengaturan.tolAtas){
  mutableStateOf(pengaturan.tolAtas.toString())}
 fun saring(v:String):String{
  val negatif=v.startsWith("-")
  val digit=v.filter{it.isDigit()}.take(3)
  return (if(negatif)"-" else "")+digit}
 fun terapkan(bawahTeks:String,atasTeks:String,akhir:Boolean,kolomBawah:Boolean=true){
  val bawah=bawahTeks.toIntOrNull()
  val atas=atasTeks.toIntOrNull()
  if(bawah==null||atas==null){
   if(akhir){tolBawah=pengaturan.tolBawah.toString()
    tolAtas=pengaturan.tolAtas.toString()}
   return}
  val b=bawah.coerceIn(-999,999);val a=atas.coerceIn(-999,999)
  if(b>a){
   // Jangan tukar diam-diam: jepit kolom yang baru diedit ke
   // nilai lawannya supaya maksud pengguna tidak berbalik.
   if(akhir){val jepitB=if(kolomBawah)a else b
    val jepitA=if(kolomBawah)a else b
    tolBawah=jepitB.toString();tolAtas=jepitA.toString()
    ubah(pengaturan.copy(tolBawah=jepitB,tolAtas=jepitA))}
   return}
  if(akhir){tolBawah=b.toString();tolAtas=a.toString()}
  ubah(pengaturan.copy(tolBawah=b,tolAtas=a))}
 Box(Modifier.fillMaxSize()){
  Column(Modifier.widthIn(max=768.dp).fillMaxSize()
   .align(Alignment.TopCenter)
   .verticalScroll(rememberScrollState()).imePadding()
   .padding(horizontal=16.dp)
   .padding(top=maxOf(18.dp,
    WindowInsets.statusBars.asPaddingValues()
     .calculateTopPadding()+12.dp),
    bottom=64.dp+WindowInsets.navigationBars.asPaddingValues()
     .calculateBottomPadding())){
   // Skala font Pengaturan dibatasi 1,15x (audit CI 152
   // kartu font besar terlalu tinggi untuk isi sedikit):
   // Beranda: fontScale 2 membuat judul dan kartu
   // membengkak untuk isi sedikit (render CI 151).
   val skalaKartu=LocalDensity.current.fontScale
    .coerceAtMost(1.3f)/LocalDensity.current.fontScale
   Row(verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    val sumberKembali=remember{MutableInteractionSource()}
    Box(Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)
     .tekanSkala(sumberKembali)
     .semantics{contentDescription="Kembali dari Pengaturan"}
     .clickable(sumberKembali,indication=null){kembali()}
     .padding(horizontal=4.dp,vertical=6.dp),
     contentAlignment=Alignment.Center){
     IkonChevron(teks,18.dp,kiri=true,tebal=2.2f)}
    Column{
     Text("Pengaturan",color=teks,fontSize=(23f*skalaKartu).sp,
      lineHeight=(30f*skalaKartu).sp,fontWeight=FontWeight.ExtraBold,
      modifier=Modifier.semantics{heading()})
     Text("Sesuaikan workspace",color=SkyGlass.redup(gelap),
      fontSize=(12f*skalaKartu).sp,lineHeight=(17f*skalaKartu).sp)
    }}
   // Kartu-kartu v5.12 berurutan: Tema, Tanggal Otomatis,
   // Getar, Toleransi Flexlink, Pembaruan, Tentang.
   @Composable fun Kelompok(label:String){
    Spacer(Modifier.height(12.dp))
    Text(label,color=SkyGlass.aksen(gelap),fontSize=(10f*skalaKartu).sp,
     fontWeight=FontWeight.ExtraBold,letterSpacing=1.1.sp,
     modifier=Modifier.padding(start=4.dp).semantics{heading()})
   }
   @Composable fun JudulKartu(judul:String){
    Text(judul,color=teks,fontSize=(14f*skalaKartu).sp,
     lineHeight=(20f*skalaKartu).sp,
     fontWeight=FontWeight.Bold)}
   @Composable fun Keterangan(teksKet:String){
    Text(teksKet,color=SkyGlass.redup(gelap),
     fontSize=(13f*skalaKartu).sp,
     lineHeight=(21f*skalaKartu).sp)}
   Kelompok("TAMPILAN")
   Spacer(Modifier.height(6.dp))
   KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
    padding=PaddingValues(14.dp)){
    JudulKartu("Tema")
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf("gelap" to "Gelap","terang" to "Terang",
      "sistem" to "Sesuai Sistem").forEach{(k,l)->
      val aktif=pengaturan.tema==k
      val sumber=remember(k){MutableInteractionSource()}
      Box(Modifier.weight(1f).heightIn(min=48.dp)
       .clip(RoundedCornerShape(8.dp))
       .background(if(aktif)SkyGlass.pilTemaAktif(gelap)
        else SkyGlass.permukaanDalam(gelap))
       .border(1.dp,if(aktif)SkyGlass.aksen(gelap)
        else SkyGlass.tepi(gelap),RoundedCornerShape(8.dp))
       .tekanSkala(sumber)
       .selectable(aktif,sumber,indication=null,
        role=Role.RadioButton){ubah(pengaturan.copy(tema=k))}
       .semantics{contentDescription="Tema $l"}
       .padding(horizontal=4.dp,vertical=4.dp),
       contentAlignment=Alignment.Center){
       // Satu baris selalu: Sesuai Sistem mengecil pas
       // lebar tombol pada font besar, tidak pecah dua
       // baris lebih tinggi dari Gelap/Terang (CI 152).
       val fontTema=13f*skalaKartu
       Text(l,color=if(aktif)SkyGlass.aksen(gelap) else teks,
        fontSize=fontTema.sp,lineHeight=(fontTema*1.3f).sp,
        fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,
        maxLines=2,softWrap=true)}}}
    Spacer(Modifier.height(8.dp))
    Keterangan("Sesuai Sistem mengikuti mode gelap/terang HP.")}
   Kelompok("ALUR KERJA")
   Spacer(Modifier.height(6.dp))
   KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
    padding=PaddingValues(14.dp)){
    JudulKartu("Tanggal Otomatis")
    Row(Modifier.padding(top=8.dp),
     verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Box(Modifier.weight(1f)){
      Keterangan("Tanggal entry mengikuti hari ini dan berganti sendiri saat hari berganti.")}
     SaklarBallerWorks(pengaturan.tanggalOtomatis,gelap,
      "Tanggal otomatis",pengaturan.getar,
      ubah={ubah(pengaturan.copy(tanggalOtomatis=it))})}}
   Spacer(Modifier.height(10.dp))
   KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
    padding=PaddingValues(12.dp)){
    JudulKartu("Getar")
    Row(Modifier.padding(top=8.dp),
     verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Box(Modifier.weight(1f)){
      Keterangan("Getar halus saat tekan numpad dan simpan.")}
     SaklarBallerWorks(pengaturan.getar,gelap,"Getar halus",
      pengaturan.getar,ubah={ubah(pengaturan.copy(getar=it))})}}
   Spacer(Modifier.height(10.dp))
   KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
    padding=PaddingValues(12.dp)){
    JudulKartu("Toleransi Flexlink")
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     BidangTeksBallerWorks(tolBawah,{v->
       tolBawah=saring(v);terapkan(tolBawah,tolAtas,false)},
      gelap,Modifier.weight(1f),tinggi=48.dp,radius=8.dp,
      ukuranFont=(16f*skalaKartu).sp,tebal=FontWeight.Bold,rataTengah=true,
      keyboard=KeyboardType.Number,
      deskripsi="Toleransi Flexlink bawah",
      onFokusHilang={terapkan(tolBawah,tolAtas,true,true)},
      warnaTeks=SkyGlass.toleransiAngka(gelap),
      warnaAlas=SkyGlass.toleransiAlas(gelap))
     BidangTeksBallerWorks(tolAtas,{v->
       tolAtas=saring(v);terapkan(tolBawah,tolAtas,false)},
      gelap,Modifier.weight(1f),tinggi=48.dp,radius=8.dp,
      ukuranFont=(16f*skalaKartu).sp,tebal=FontWeight.Bold,rataTengah=true,
      keyboard=KeyboardType.Number,
      deskripsi="Toleransi Flexlink atas",
      onFokusHilang={terapkan(tolBawah,tolAtas,true,false)},
      warnaTeks=SkyGlass.toleransiAngka(gelap),
      warnaAlas=SkyGlass.toleransiAlas(gelap))}}
   Kelompok("APLIKASI")
   Spacer(Modifier.height(6.dp))
   KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
    padding=PaddingValues(14.dp)){
    SeksiUpdate(gelap,pengaturan,skalaKartu){ubah(it)}}
   Spacer(Modifier.height(10.dp))
   KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
    padding=PaddingValues(12.dp)){
    JudulKartu("Tentang")
    Spacer(Modifier.height(4.dp))
    val ctxTentang=LocalContext.current
    Keterangan("BallerWorks — laporan produksi Baller & Stamp. Versi aplikasi ${UpdateApp.versiTerpasang(ctxTentang)}.")}}}}

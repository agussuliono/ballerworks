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
import androidx.compose.foundation.selection.selectableGroup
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
   if(gelapAwal)0xFF0B1628.toInt() else 0xFFFFFFFF.toInt()))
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
 // Splash tunggal dengan identitas visual asli v5.12.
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
    val tinggiPanel=tinggiMaks
    val faktorBayangan=LocalFaktorBayangan.current
    val densitasPanel=LocalDensity.current
    Column(Modifier.offset(
       x=8.dp+WindowInsets.displayCutout.asPaddingValues()
        .calculateLeftPadding(
         androidx.compose.ui.unit.LayoutDirection.Ltr),
       y=atasPanel).width(lebarPanel)
      .heightIn(max=tinggiPanel)
      .graphicsLayer{
       val f=faktorBayangan.value.coerceIn(0f,1f)
       translationX=min(0f,geserPanelPx)
       // Bayangan panel dikurangi selama meluncur dan hanya
       // berubah pada langkah kasar supaya tidak diraster ulang
       // tiap frame.
       val langkah=if(f>=0.999f)1f else (f*4f).toInt()/4f
       shadowElevation=with(densitasPanel){0.dp.toPx()}*
        langkah*langkah
       shape=RoundedCornerShape(22.dp);clip=false}
      .opticalGlass(gelap,22.dp,SkyGlass.permukaanPanel(gelap))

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
      Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
       .padding(horizontal=12.dp)){
       Spacer(Modifier.height(16.dp))
       Text("BALLERWORKS",color=SkyGlass.aksen(gelap),fontSize=10.sp,
        fontWeight=FontWeight.ExtraBold,letterSpacing=1.6.sp,
        modifier=Modifier.padding(horizontal=8.dp))
       Text("Menu",color=teksPanel,fontSize=21.sp,
        fontWeight=FontWeight.ExtraBold,
        modifier=Modifier.padding(horizontal=8.dp,vertical=5.dp).semantics{heading()})
       Spacer(Modifier.height(16.dp))
       BarisPanel(gelap,teksPanel,"Laporan",pengaturan.getar,
        {layar=0;panel=false},aktif=layar==0,subjudul="Produksi harian"){
        IkonFacet("laporan",if(gelap)SkyGlass.PanelIkonGelap else SkyGlass.PanelIkonTerang,20.dp)}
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
   // animasi masuk singkat selesai.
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
 * Identitas splash APK v5.12 asli: badge navy/cyan, orbit ungu-ke-teal,
 * nama dan slogan asli. Satu kemunculan singkat, tanpa progress unduh
 * palsu, titik berkilat, loop, maupun splash sistem kedua.
 */
internal const val DURASI_SPLASH_MS=820
internal const val DURASI_SPLASH_KURANGI_MS=260L

internal fun progresOrbitSplash(progres:Float):Float{
 if(!progres.isFinite())return 0f
 val x=((progres-.10f)/.52f).coerceIn(0f,1f)
 return 1f-(1f-x).pow(3f)}

@Composable private fun SplashBallerWorks(gelap:Boolean,
 gelapSistem:Boolean,kurangi:Boolean,selesai:()->Unit){
 val progres=remember{Animatable(0f)}
 LaunchedEffect(kurangi){
  if(kurangi){progres.snapTo(.62f);delay(DURASI_SPLASH_KURANGI_MS)}
  else progres.animateTo(1f,tween(DURASI_SPLASH_MS,easing=LinearEasing))
  selesai()
 }
 // PNG 1340px asli dari APK v5.12, bukan gambar logo yang digambar ulang.
 val badge=ImageBitmap.imageResource(R.drawable.splash_logo)
 val warnaAwal=if(gelap)Color(0xFF0B1628) else Color.White
 val warnaAkhir=if(gelap)Color(0xFF101E36) else Color(0xFFF5F7FC)
 val teks=if(gelap)Color(0xFFF4F7FF) else Color(0xFF0F1E35)
 val redup=if(gelap)Color(0xFF9FB0C9) else Color(0xFF64748B)
 val ungu=if(gelap)Color(0xFFA78BFA) else Color(0xFF6D28D9)
 val teal=if(gelap)Color(0xFF2DD4BF) else Color(0xFF168F88)
 fun easeOut(v:Float):Float{
  val x=v.coerceIn(0f,1f);return 1f-(1f-x).pow(3f)
 }
 Box(Modifier.fillMaxSize().telanGestur()
  .clearAndSetSemantics{testTag="splash-ballerworks"}
  .graphicsLayer{
   alpha=if(kurangi)1f else 1f-easeOut((progres.value-.76f)/.24f)
  }
  .background(if(gelapSistem)Color(0xFF0B1628) else Color.White)){
  BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer{
   alpha=if(kurangi)1f else pecahanTransisiSplash(progres.value,gelap==gelapSistem)
  }.background(Brush.verticalGradient(listOf(warnaAwal,warnaAkhir)))){
   val sisi=minOf(maxWidth,maxHeight)
   val posisiTengah=maxHeight*.44f
   // Pertahankan orbit v5.12 (41% sisi) dan badge 7% lebih kecil:
   // celah optis yang jelas antara bingkai badge dan garis orbit.
   val orbit=sisi*.41f
   val ukuranBadge=sisi*.316f
   val ukuranJudul=(sisi.value*.061f).coerceIn(19f,30f).sp
   val ukuranSlogan=(sisi.value*.027f).coerceIn(10f,12f).sp
   Canvas(Modifier.fillMaxSize()){
    val pusat=Offset(size.width*.5f,size.height*.44f)
    val radius=min(size.width,size.height)*.48f
    drawCircle(Brush.radialGradient(
     colors=listOf(ungu.copy(alpha=if(gelap).13f else .075f),
      Color.Transparent),center=pusat,radius=radius),radius,pusat)
   }
   Box(Modifier.align(Alignment.TopCenter)
    .offset(y=posisiTengah-orbit/2).size(orbit)
    .graphicsLayer{
     val f=if(kurangi)1f else easeOut(progres.value/.34f)
     alpha=f;scaleX=.98f+.02f*f;scaleY=scaleX
    },contentAlignment=Alignment.Center){
    Canvas(Modifier.fillMaxSize()){
     val tebal=1.5.dp.toPx()
     val area=Size(size.width-tebal,size.height-tebal)
     val atas=Offset(tebal/2,tebal/2)
     drawArc(ungu.copy(alpha=if(gelap).20f else .16f),
      startAngle=0f,sweepAngle=360f,useCenter=false,topLeft=atas,
      size=area,style=Stroke(tebal))
     val f=if(kurangi)1f else progresOrbitSplash(progres.value)
     if(f>0f)drawArc(
      brush=Brush.linearGradient(listOf(ungu.copy(alpha=if(gelap).68f else .64f),
       teal.copy(alpha=if(gelap).70f else .66f)),
       start=Offset(0f,0f),end=Offset(size.width,size.height)),
      startAngle=210f,sweepAngle=285f*f,useCenter=false,topLeft=atas,
      size=area,style=Stroke(tebal,cap=StrokeCap.Round))
    }
    Image(badge,contentDescription=null,modifier=Modifier.size(ukuranBadge),
     filterQuality=androidx.compose.ui.graphics.FilterQuality.High)
   }
   Column(Modifier.align(Alignment.TopCenter)
    .offset(y=posisiTengah+orbit/2+8.dp)
    .fillMaxWidth().padding(horizontal=16.dp)
    .graphicsLayer{
     val f=if(kurangi)1f else easeOut((progres.value-.10f)/.30f)
     alpha=f
    },horizontalAlignment=Alignment.CenterHorizontally){
    Text("BallerWorks",fontFamily=FontPlusJakartaSans,color=teks,
     fontSize=ukuranJudul,lineHeight=ukuranJudul*1.18f,
     fontWeight=FontWeight.ExtraBold,letterSpacing=(-.35).sp,
     textAlign=TextAlign.Center,maxLines=1)
    Spacer(Modifier.height(7.dp))
    Text("PLAY  •  CONNECT  •  GROW",fontFamily=FontPlusJakartaSans,
     color=redup,fontSize=ukuranSlogan,lineHeight=ukuranSlogan*1.35f,
     fontWeight=FontWeight.Medium,letterSpacing=1.5.sp,
     textAlign=TextAlign.Center,maxLines=1)
   }
  }
 }
}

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

// Lumen B / Lucent Duotone: kelompok jelas, satu bahasa ikon dan
// baris yang menyesuaikan font tanpa mengunci tinggi atau memotong label.
@Composable private fun BarisPengaturanLumen(
 gelap:Boolean,skala:Float,ikon:String,judul:String,keterangan:String?=null,
 akhir:(@Composable ()->Unit)?=null){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),
  verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(12.dp)){
  Box(Modifier.size(24.dp).then(if(akhir==null)Modifier.align(Alignment.Top) else Modifier),
   contentAlignment=Alignment.Center){
   IkonFacet(ikon,SkyGlass.pengaturanIkon(gelap),22.dp)}
  Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
   Text(judul,color=SkyGlass.teks(gelap),fontSize=(14f*skala).sp,
    lineHeight=(19f*skala).sp,fontWeight=FontWeight.Bold)
   if(keterangan!=null)Text(keterangan,color=SkyGlass.redup(gelap),
    fontSize=(12f*skala).sp,lineHeight=(17f*skala).sp)}
  akhir?.invoke()
 }
}

@Composable private fun TemaPengaturanLumen(gelap:Boolean,tema:String,
 skala:Float,pilih:(String)->Unit){
 val aktif=if(tema=="gelap"||tema=="terang")tema else "sistem"
 val radius=RoundedCornerShape(12.dp)
 Row(Modifier.fillMaxWidth().selectableGroup(),
  horizontalArrangement=Arrangement.spacedBy(8.dp)){
  listOf(Triple("gelap","Gelap","moon"),Triple("terang","Terang","sun"),
   Triple("sistem","Sistem","device")).forEach{(nilai,label,ikon)->
   val terpilih=aktif==nilai
   val sumber=remember(nilai){MutableInteractionSource()}
   val warna=if(terpilih)SkyGlass.pengaturanIkon(gelap) else SkyGlass.redup(gelap)
   Column(Modifier.weight(1f).heightIn(min=58.dp)
    .clip(radius)
    .background(if(terpilih)SkyGlass.pilTemaAktif(gelap) else Color.Transparent)
    .then(if(terpilih)Modifier.border(SkyGlass.LebarTepiFieldTenang,warna,radius) else Modifier)
    .tekanSkala(sumber)
    .selectable(terpilih,sumber,indication=null,role=Role.RadioButton){pilih(nilai)}
    .semantics{contentDescription=if(nilai=="sistem")"Tema Sesuai Sistem" else "Tema $label"}
    .padding(horizontal=4.dp,vertical=8.dp),
    horizontalAlignment=Alignment.CenterHorizontally,
    verticalArrangement=Arrangement.Center){
    IkonFacet(ikon,warna,22.dp)
    Spacer(Modifier.height(6.dp))
    Text(label,fontSize=(12f*skala).sp,lineHeight=(16f*skala).sp,
     color=if(terpilih)warna else SkyGlass.teks(gelap),
     fontWeight=if(terpilih)FontWeight.Bold else FontWeight.SemiBold,
     textAlign=TextAlign.Center,maxLines=1)
   }
  }
 }
}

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
   .testTag("pengaturan-screen")
   .verticalScroll(rememberScrollState()).imePadding()
   .padding(horizontal=14.dp)
   .padding(top=maxOf(18.dp,
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding()+12.dp),
    bottom=24.dp+WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())){
   // Jaga proporsi Lumen pada 320dp dan font besar. Tinggi setiap
   // baris fleksibel; teks boleh membungkus, editor tetap dapat digulir.
   val fontScale=LocalDensity.current.fontScale.coerceAtLeast(.1f)
   val skalaKartu=fontScale.coerceAtMost(1.3f)/fontScale
   Row(Modifier.offset(x=(-10).dp),verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(4.dp)){
    val sumberKembali=remember{MutableInteractionSource()}
    Box(Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)
     .tekanSkala(sumberKembali)
     .semantics{contentDescription="Kembali dari Pengaturan"}
     .clickable(sumberKembali,indication=null){kembali()},
     contentAlignment=Alignment.Center){
     IkonChevron(teks,18.dp,kiri=true,tebal=2.2f)}
    Column(Modifier.weight(1f)){
     Text("Pengaturan",color=teks,fontSize=(22f*skalaKartu).sp,
      lineHeight=(28f*skalaKartu).sp,fontWeight=FontWeight.ExtraBold,
      modifier=Modifier.semantics{heading()})
     Text("Sesuaikan workspace",color=SkyGlass.redup(gelap),
      fontSize=(12f*skalaKartu).sp,lineHeight=(17f*skalaKartu).sp)
    }}
   @Composable fun Kelompok(label:String){
    Spacer(Modifier.height(15.dp))
    Text(label,color=SkyGlass.redup(gelap),fontSize=(13f*skalaKartu).sp,
     lineHeight=(18f*skalaKartu).sp,fontWeight=FontWeight.SemiBold,
     modifier=Modifier.padding(start=2.dp).semantics{heading()})
    Spacer(Modifier.height(6.dp))
   }
   @Composable fun Pisah(){
    Spacer(Modifier.height(6.dp))
    HorizontalDivider(color=SkyGlass.workspaceDivider(gelap))
    Spacer(Modifier.height(6.dp))
   }
   @Composable fun Keterangan(label:String){
    Text(label,color=SkyGlass.redup(gelap),fontSize=(12f*skalaKartu).sp,
     lineHeight=(17f*skalaKartu).sp)
   }
   Kelompok("Tampilan")
   Column(Modifier.fillMaxWidth().testTag("pengaturan-tema")
    .workspaceGlass(gelap,17.dp,false).padding(14.dp)){
    Row(verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Box(Modifier.size(24.dp),contentAlignment=Alignment.Center){
      IkonFacet("theme",SkyGlass.pengaturanIkon(gelap),22.dp)}
     Text("Tema",fontWeight=FontWeight.Bold,color=teks,
      fontSize=(15f*skalaKartu).sp,lineHeight=(20f*skalaKartu).sp)
    }
    Spacer(Modifier.height(10.dp))
    TemaPengaturanLumen(gelap,pengaturan.tema,skalaKartu){tema->
     ubah(pengaturan.copy(tema=tema))}
    Spacer(Modifier.height(9.dp))
    Keterangan("Sistem mengikuti tema HP.")
   }
   Kelompok("Alur kerja")
   Column(Modifier.fillMaxWidth().testTag("pengaturan-alur-kerja")
    .workspaceGlass(gelap,17.dp,false).padding(14.dp)){
    BarisPengaturanLumen(gelap,skalaKartu,"calendar","Tanggal otomatis",
     "Tanggal entry mengikuti hari ini."){
     SaklarBallerWorks(pengaturan.tanggalOtomatis,gelap,
      "Tanggal otomatis",pengaturan.getar,
      ubah={ubah(pengaturan.copy(tanggalOtomatis=it))},mint=true)}
    Pisah()
    BarisPengaturanLumen(gelap,skalaKartu,"vibrate","Getar",
     "Getar halus saat mengetik dan simpan."){
     SaklarBallerWorks(pengaturan.getar,gelap,"Getar halus",
      pengaturan.getar,ubah={ubah(pengaturan.copy(getar=it))},mint=true)}
    Pisah()
    Row(verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Box(Modifier.size(24.dp),contentAlignment=Alignment.Center){
      IkonFacet("tolerance",SkyGlass.pengaturanIkon(gelap),22.dp)}
     Text("Toleransi Flexlink",color=teks,fontSize=(14f*skalaKartu).sp,
      lineHeight=(19f*skalaKartu).sp,fontWeight=FontWeight.Bold)
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Column(Modifier.weight(1f)){
      Keterangan("Batas bawah")
      Spacer(Modifier.height(5.dp))
      BidangTeksBallerWorks(tolBawah,{v->
        tolBawah=saring(v);terapkan(tolBawah,tolAtas,false)},
       gelap,Modifier.fillMaxWidth(),
       tinggi=49.dp,radius=12.dp,
       ukuranFont=(17f*skalaKartu).sp,tebal=FontWeight.Bold,rataTengah=true,
       keyboard=KeyboardType.Number,deskripsi="Toleransi Flexlink bawah",
       onFokusHilang={terapkan(tolBawah,tolAtas,true,true)},
       warnaTeks=SkyGlass.toleransiAngka(gelap),
       warnaAlas=SkyGlass.pilTemaAktif(gelap),
       warnaTepi=SkyGlass.pengaturanIkon(gelap))
     }
     Column(Modifier.weight(1f)){
      Keterangan("Batas atas")
      Spacer(Modifier.height(5.dp))
      BidangTeksBallerWorks(tolAtas,{v->
        tolAtas=saring(v);terapkan(tolBawah,tolAtas,false)},
       gelap,Modifier.fillMaxWidth(),
       tinggi=49.dp,radius=12.dp,
       ukuranFont=(17f*skalaKartu).sp,tebal=FontWeight.Bold,rataTengah=true,
       keyboard=KeyboardType.Number,deskripsi="Toleransi Flexlink atas",
       onFokusHilang={terapkan(tolBawah,tolAtas,true,false)},
       warnaTeks=SkyGlass.toleransiAngka(gelap),
       warnaAlas=SkyGlass.pilTemaAktif(gelap),
       warnaTepi=SkyGlass.pengaturanIkon(gelap))
     }
    }
   }
   Kelompok("Aplikasi")
   Column(Modifier.fillMaxWidth().testTag("pengaturan-aplikasi")
    .workspaceGlass(gelap,17.dp,false).padding(14.dp)){
    SeksiUpdate(gelap,pengaturan,skalaKartu){ubah(it)}
    Pisah()
    val ctxTentang=LocalContext.current
    BarisPengaturanLumen(gelap,skalaKartu,"info","Tentang",
     "BallerWorks · ${UpdateApp.versiTerpasang(ctxTentang)}\nLaporan produksi Baller & Stamp")
   }
  }
 }
}

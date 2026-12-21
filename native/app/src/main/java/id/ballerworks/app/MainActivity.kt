package id.ballerworks.app
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredata.PenyimpananPengaturan
import id.ballerworks.coredesignsystem.*
import id.ballerworks.featurelaporan.LaporanScreen
import id.ballerworks.featuregridfoto.GridFotoScreen
import kotlinx.coroutines.delay

class MainActivity:ComponentActivity(){
 override fun onCreate(s:Bundle?){super.onCreate(s)
  // Bar sistem menyatu latar aplikasi, ikon mengikuti tema pilihan
  // diatur di App; edge-to-edge dengan inset ditangani per layar.
  androidx.core.view.WindowCompat.setDecorFitsSystemWindows(
   window,false)
  setContent{App()}}}

@Composable fun App(){
 val ctx=LocalContext.current
 var layar by rememberSaveable{mutableIntStateOf(0)}
 var panel by rememberSaveable{mutableStateOf(false)}
 // Pengaturan permanen: dimuat per-kunci; perubahan diskret disimpan
 // SEGERA, slider Grid Foto debounce 300ms, flush saat onStop (P1-8).
 var pengaturan by remember{
  mutableStateOf(PenyimpananPengaturan.muat(ctx))}
 var pengaturanKotor by remember{mutableStateOf(false)}
 fun simpanPengaturan(baru:Pengaturan,segera:Boolean=false){
  pengaturan=baru
  if(segera){PenyimpananPengaturan.simpan(ctx,baru)
   pengaturanKotor=false}
  else pengaturanKotor=true}
 LaunchedEffect(pengaturan){
  if(pengaturanKotor){delay(300)
   PenyimpananPengaturan.simpan(ctx,pengaturan)
   pengaturanKotor=false}}
 val pengaturanTerbaru by rememberUpdatedState(pengaturan)
 DisposableEffect(Unit){
  val siklus=(ctx as? ComponentActivity)?.lifecycle
  val pengamat=LifecycleEventObserver{_,peristiwa->
   if(peristiwa==Lifecycle.Event.ON_STOP&&pengaturanKotor){
    PenyimpananPengaturan.simpan(ctx,pengaturanTerbaru)
    pengaturanKotor=false}}
  siklus?.addObserver(pengamat)
  onDispose{siklus?.removeObserver(pengamat)}}
 val tema=pengaturan.tema
 val gelap=when(tema){"gelap"->true;"terang"->false
  else->isSystemInDarkTheme()}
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
 BackHandler(panel||layar!=0){
  if(panel)panel=false else layar=0}
 // Splash Cyan Orbit Lock: reveal logo lalu pudar ke Laporan.
 var splash by rememberSaveable{mutableStateOf(true)}
 TemaBallerWorks(gelap){
  val kurangi=LocalGerakKurangi.current
  LaunchedEffect(Unit){
   delay(if(kurangi)300 else 1500);splash=false}
  LatarSkyGlass(gelap,Modifier.fillMaxSize()){
   // Full-screen blur dihapus demi performa 60fps; scrim gelap menangani pemisahan laci.
   Box(Modifier.fillMaxSize()){
    // Semua layar tetap terkomposisi: state editor Grid Foto dan
    // draft Laporan tidak hilang saat pindah layar (P1-5). Layar
    // nonaktif disembunyikan dari sentuh + TalkBack.
    BungkusLayar(aktif=layar==0){
     LaporanScreen(gelap,onBukaPanel={panel=true},
      tolBawah=pengaturan.tolBawah,tolAtas=pengaturan.tolAtas,
      getar=pengaturan.getar,
      tanggalOtomatis=pengaturan.tanggalOtomatis,
      panelTerbuka=panel)}
    BungkusLayar(aktif=layar==1){
     GridFotoScreen(gelap,pengaturan,
      {simpanPengaturan(it)},{layar=0},panelTerbuka=panel)}
    BungkusLayar(aktif=layar==2){
     PengaturanScreen(gelap,pengaturan,
      {simpanPengaturan(it,true)}){layar=0}}}
   // Scrim panel: fade saja, tidak ikut meluncur (P0 animasi).
   AnimatedVisibility(panel,
    enter=fadeIn(tween(durasiGerak(360),easing=SkyGlass.Kurva)),
    exit=fadeOut(tween(durasiGerak(240),easing=SkyGlass.Kurva))){
    Box(Modifier.fillMaxSize()
     .background(Color(0xFF030810).copy(alpha=0.32f))
     .clickable{panel=false}
     .semantics{contentDescription="Tutup menu"})}
   // Panel laci: yang meluncur hanya panelnya (lebar panel, bukan
   // lebar layar), 360ms kurva tanpa overshoot.
   AnimatedVisibility(panel,
    enter=slideInHorizontally(
     tween(durasiGerak(360),easing=SkyGlass.Kurva)){-(it+24)}+
     fadeIn(tween(durasiGerak(360),easing=SkyGlass.Kurva)),
    exit=slideOutHorizontally(
     tween(durasiGerak(280),easing=SkyGlass.Kurva)){-(it+24)}+
     fadeOut(tween(durasiGerak(200),easing=SkyGlass.Kurva))){
    val konfigurasi=androidx.compose.ui.platform
     .LocalConfiguration.current
    val lebarLayar=konfigurasi.screenWidthDp.dp
    val tinggiLayar=konfigurasi.screenHeightDp.dp
    val lebarPanel=(lebarLayar*0.42f).coerceIn(204.dp,272.dp)
    val atasPanel=36.dp+WindowInsets.statusBars.asPaddingValues()
     .calculateTopPadding()
    Column(Modifier.offset(x=8.dp,y=atasPanel).width(lebarPanel)
      .height((tinggiLayar*0.75f).coerceAtMost(
       tinggiLayar-44.dp-WindowInsets.statusBars.asPaddingValues()
        .calculateTopPadding()))
      .shadow(18.dp,RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .background(if(gelap)SkyGlass.PanelGelap
       else SkyGlass.PanelTerang)
      .then(if(gelap)Modifier else Modifier.border(1.dp,
       Color.White.copy(alpha=0.95f),RoundedCornerShape(18.dp)))
      .telanGestur()
      .semantics{contentDescription="Menu BallerWorks"}){
      val teksPanel=if(gelap)SkyGlass.PanelTeksGelap
       else SkyGlass.PanelTeksTerang
      val garis=teksPanel.copy(alpha=if(gelap)0.10f else 0.09f)
      Spacer(Modifier.height(8.dp))
      Column(Modifier.padding(horizontal=10.dp)){
       BarisPanel(gelap,teksPanel,"Grid Foto",pengaturan.getar,
        {layar=1;panel=false}){
        IkonGrid(if(gelap)SkyGlass.PanelIkonGelap
         else SkyGlass.PanelIkonTerang,21.dp)}
       Spacer(Modifier.height(8.dp));HorizontalDivider(color=garis)}
      Spacer(Modifier.weight(1f))
      Column(Modifier.padding(horizontal=10.dp)){
       HorizontalDivider(color=garis)
       BarisPanel(gelap,teksPanel,"Pengaturan",pengaturan.getar,
        {layar=2;panel=false}){
        IkonGir(if(gelap)SkyGlass.PanelIkonGelap
         else SkyGlass.PanelIkonTerang,22.dp)}
       Spacer(Modifier.height(10.dp))}}}
   // Splash di atas semua, keluar pudar.
   AnimatedVisibility(splash,
    enter=fadeIn(tween(0)),
    exit=fadeOut(tween(durasiGerak(350),easing=SkyGlass.Kurva))){
    val skala by animateFloatAsState(if(splash)1f else 0.98f,
     tween(durasiGerak(900),easing=SkyGlass.Kurva),label="splash")
    Box(Modifier.fillMaxSize()
     .background(Color(0xFF0B1220)).telanGestur()
     .clearAndSetSemantics{},
     contentAlignment=Alignment.Center){
     Image(painterResource(R.drawable.splash_logo),
      contentDescription=null,
      modifier=Modifier.size(220.dp).graphicsLayer{
       scaleX=0.94f+0.06f*skala;scaleY=0.94f+0.06f*skala
       alpha=skala})}}
  }}}

/** Bungkus transisi antarlayar: fade + naik 14dp 280ms masuk. */
@Composable private fun BungkusLayar(aktif:Boolean,
 isi:@Composable ()->Unit){
 val alfa by animateFloatAsState(if(aktif)1f else 0f,
  tween(durasiGerak(280),easing=SkyGlass.Kurva),label="layarAlfa")
 val densitas=LocalDensity.current
 val geser by animateFloatAsState(
  if(aktif)0f else with(densitas){14.dp.toPx()},
  tween(durasiGerak(280),easing=SkyGlass.Kurva),label="layarGeser")
 Box(Modifier.fillMaxSize().alpha(alfa)
  .graphicsLayer{translationY=geser}
  .then(if(aktif)Modifier else Modifier.clearAndSetSemantics{})){
  isi()
  if(!aktif)Box(Modifier.matchParentSize().telanGestur())}}

@Composable private fun BarisPanel(gelap:Boolean,teksPanel:Color,
 label:String,getar:Boolean=true,klik:()->Unit,
 ikon:@Composable ()->Unit){
 val ctx=LocalContext.current
 val sumber=remember(label){MutableInteractionSource()}
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
  .clip(RoundedCornerShape(10.dp)).tekanSkala(sumber,0.98f)
  .clickable(sumber,indication=null){
   getarHalus(ctx,getar);klik()}
  .padding(horizontal=6.dp,vertical=5.dp)
  .semantics{contentDescription="$label — buka $label"},
  verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Box(Modifier.size(34.dp).clip(RoundedCornerShape(999.dp))
   .background(if(gelap)SkyGlass.PanelIkonBgGelap
    else SkyGlass.PanelIkonBgTerang),
   contentAlignment=Alignment.Center){ikon()}
  Text(label,color=teksPanel,fontSize=14.5.sp,lineHeight=21.75.sp,
   fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
  IkonChevron(teksPanel.copy(alpha=0.55f),18.dp)}}

// Pengaturan layar penuh v5.12: chevron + judul 20 extrabold,
// seksi kartu radius 14/24 padding 13, jarak kartu clamp.
@Composable private fun PengaturanScreen(gelap:Boolean,
 pengaturan:Pengaturan,ubah:(Pengaturan)->Unit,kembali:()->Unit){
 val teks=SkyGlass.teks(gelap)
 var tolBawah by remember(pengaturan.tolBawah){
  mutableStateOf(pengaturan.tolBawah.toString())}
 var tolAtas by remember(pengaturan.tolAtas){
  mutableStateOf(pengaturan.tolAtas.toString())}
 BoxWithConstraints(Modifier.fillMaxSize()){
  val jarakKartu=(maxWidth*0.026f).coerceIn(8.dp,18.dp)
  Column(Modifier.fillMaxSize().widthIn(max=768.dp)
   .align(Alignment.TopCenter)
   .verticalScroll(rememberScrollState()).imePadding()
   .padding(horizontal=16.dp)
   .padding(top=maxOf(18.dp,
    WindowInsets.statusBars.asPaddingValues()
     .calculateTopPadding()+12.dp),
    bottom=64.dp+WindowInsets.navigationBars.asPaddingValues()
     .calculateBottomPadding())){
   Row(verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
    val sumberKembali=remember{MutableInteractionSource()}
    Box(Modifier.sizeIn(minWidth=44.dp,minHeight=44.dp)
     .clip(RoundedCornerShape(10.dp)).tekanSkala(sumberKembali)
     .clickable(sumberKembali,indication=null){kembali()}
     .padding(horizontal=4.dp,vertical=6.dp)
     .semantics{contentDescription="Kembali dari Pengaturan"},
     contentAlignment=Alignment.Center){
     IkonChevron(teks,18.dp,kiri=true)}
    Text("Pengaturan",color=teks,fontSize=20.sp,lineHeight=28.sp,
     fontWeight=FontWeight.ExtraBold,
     modifier=Modifier.semantics{heading()})}
   SeksiPengaturan(gelap,"Tema",jarakKartu){
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf("gelap" to "Gelap","terang" to "Terang",
      "sistem" to "Sesuai Sistem").forEach{(k,l)->
      val aktif=pengaturan.tema==k
      val sumber=remember(k){MutableInteractionSource()}
      Box(Modifier.weight(1f).heightIn(min=44.dp)
       .clip(RoundedCornerShape(8.dp))
       .background(if(aktif)SkyGlass.aksen(gelap).copy(alpha=0.12f)
        else if(gelap)SkyGlass.PermukaanGelap
        else SkyGlass.PermukaanTerang)
       .border(1.dp,if(aktif)SkyGlass.aksen(gelap)
        else SkyGlass.tepi(gelap),RoundedCornerShape(8.dp))
       .tekanSkala(sumber)
       .selectable(aktif,sumber,indication=null,
        role=Role.RadioButton){ubah(pengaturan.copy(tema=k))}
       .semantics{contentDescription="Tema $l"},
       contentAlignment=Alignment.Center){
       Text(l,fontSize=13.sp,lineHeight=19.5.sp,
        fontWeight=FontWeight.Bold,maxLines=1,
        overflow=TextOverflow.Ellipsis,
        color=if(aktif)SkyGlass.aksen(gelap) else teks)}}}
    Spacer(Modifier.height(8.dp))
    Text("Sesuai Sistem mengikuti mode gelap/terang HP.",
     color=SkyGlass.redup(gelap),fontSize=13.sp,
     lineHeight=21.125.sp)}
   SeksiPengaturan(gelap,"Tanggal Otomatis",jarakKartu){
    Row(verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Text("Tanggal entry mengikuti hari ini dan berganti sendiri saat hari berganti.",
      color=SkyGlass.redup(gelap),fontSize=13.sp,
      lineHeight=21.125.sp,modifier=Modifier.weight(1f))
     SaklarBallerWorks(pengaturan.tanggalOtomatis,gelap,
      "Tanggal otomatis",pengaturan.getar){
      ubah(pengaturan.copy(tanggalOtomatis=it))}}}
   SeksiPengaturan(gelap,"Getar",jarakKartu){
    Row(verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Text("Getar halus saat tekan numpad dan simpan.",
      color=SkyGlass.redup(gelap),fontSize=13.sp,
      lineHeight=21.125.sp,modifier=Modifier.weight(1f))
     SaklarBallerWorks(pengaturan.getar,gelap,"Getar halus",
      pengaturan.getar){ubah(pengaturan.copy(getar=it))}}}
   SeksiPengaturan(gelap,"Toleransi Flexlink",jarakKartu){
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     BidangTeksBallerWorks(tolBawah,{v->
       tolBawah=v.filter{c->c.isDigit()||c=='-'}.take(5)
       tolBawah.toIntOrNull()?.let{
        ubah(pengaturan.copy(tolBawah=it.coerceIn(-999,999)))}},
      gelap,Modifier.weight(1f),tinggi=44.dp,ukuranFont=16.sp,
      tebal=FontWeight.Bold,rataTengah=true,
      keyboard=KeyboardType.Number,
      deskripsi="Toleransi Flexlink bawah")
     BidangTeksBallerWorks(tolAtas,{v->
       tolAtas=v.filter{c->c.isDigit()||c=='-'}.take(5)
       tolAtas.toIntOrNull()?.let{
        ubah(pengaturan.copy(tolAtas=it.coerceIn(-999,999)))}},
      gelap,Modifier.weight(1f),tinggi=44.dp,ukuranFont=16.sp,
      tebal=FontWeight.Bold,rataTengah=true,
      keyboard=KeyboardType.Number,
      deskripsi="Toleransi Flexlink atas")}
    Spacer(Modifier.height(6.dp))
    Text("Rentang nilai: -999 hingga 999.",
     color=SkyGlass.redup(gelap),fontSize=12.sp,
     lineHeight=18.sp)}
   SeksiUpdate(gelap,jarakKartu)
   SeksiPengaturan(gelap,"Tentang",jarakKartu,jarakIsi=4.dp){
    val ctxTentang=LocalContext.current
    Text("BallerWorks — laporan produksi Baller & Stamp. Versi aplikasi v${UpdateApp.versiTerpasang(ctxTentang)}, tampilan v5.12.",
     color=SkyGlass.redup(gelap),fontSize=13.sp,
     lineHeight=21.125.sp)}}}}
@Composable private fun SeksiPengaturan(gelap:Boolean,judul:String,
 jarak:Dp=10.dp,jarakIsi:Dp=8.dp,
 isi:@Composable ColumnScope.()->Unit){
 Spacer(Modifier.height(jarak))
 KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
  padding=PaddingValues(13.dp)){
  Text(judul,color=SkyGlass.teks(gelap),fontSize=14.sp,
   lineHeight=20.sp,fontWeight=FontWeight.Bold)
  Spacer(Modifier.height(jarakIsi));isi()}}

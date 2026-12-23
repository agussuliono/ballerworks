package id.ballerworks.coredesignsystem
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp

// Font Plus Jakarta Sans terbundel (instans statis 400-800 dari
// font-pjs.woff2 variabel v5.12, OFL) — sama persis --font-sans v5.12.
val FontPlusJakartaSans=FontFamily(
 Font(R.font.plus_jakarta_sans_regular,FontWeight.Normal),
 Font(R.font.plus_jakarta_sans_medium,FontWeight.Medium),
 Font(R.font.plus_jakarta_sans_semibold,FontWeight.SemiBold),
 Font(R.font.plus_jakarta_sans_bold,FontWeight.Bold),
 Font(R.font.plus_jakarta_sans_extrabold,FontWeight.ExtraBold))

// Tipografi v5.12: Plus Jakarta Sans. Gaya Material dipertahankan
// ukurannya (bodyLarge 16/24 dst), hanya font + letterSpacing 0 +
// tanpa font padding. LocalTextStyle dibuat NETRAL (tanpa fontSize/
// lineHeight warisan) supaya Text(fontSize=X) tidak mewarisi
// lineHeight 20,8sp mutlak seperti v0.9 (A3); tiap elemen menetapkan
// lineHeight-nya sendiri mengikuti CSS v5.12.
fun tipografiBallerWorks():Typography{
 val dasar=Typography()
 fun gaya(s:TextStyle)=s.copy(fontFamily=FontPlusJakartaSans,
  letterSpacing=when{
   s.fontSize.value>=20f->(-0.3).sp
   s.fontSize.value<=11f->0.2.sp
   else->0.sp},
  platformStyle=androidx.compose.ui.text.PlatformTextStyle(
   includeFontPadding=false))
 return Typography(
  displayLarge=gaya(dasar.displayLarge),displayMedium=gaya(dasar.displayMedium),
  displaySmall=gaya(dasar.displaySmall),headlineLarge=gaya(dasar.headlineLarge),
  headlineMedium=gaya(dasar.headlineMedium),headlineSmall=gaya(dasar.headlineSmall),
  titleLarge=gaya(dasar.titleLarge),titleMedium=gaya(dasar.titleMedium),
  titleSmall=gaya(dasar.titleSmall),bodyLarge=gaya(dasar.bodyLarge),
  bodyMedium=gaya(dasar.bodyMedium),bodySmall=gaya(dasar.bodySmall),
  labelLarge=gaya(dasar.labelLarge),labelMedium=gaya(dasar.labelMedium),
  labelSmall=gaya(dasar.labelSmall))
}

/** True bila sistem mematikan animasi (ANIMATOR_DURATION_SCALE=0). */
val LocalGerakKurangi=compositionLocalOf{false}

/**
 * True hanya untuk layar yang sedang tampil. Disediakan BungkusLayar
 * di luar isi beku, jadi nilainya tetap berubah saat layar menjadi
 * tidak aktif walaupun lambda isi dibekukan: pembaca lokal ini
 * terinvalidasi dan merekomposisi walau induknya dilewati. Handler
 * Back di layar fitur WAJIB meng-AND-kan enabled-nya dengan nilai
 * ini, mis. BackHandler(LocalLayarAktif.current&&kondisiLain).
 * Bawaan true supaya layar yang dipakai sendiri tetap aktif.
 * BungkusLayar juga membatasi LocalLifecycleOwner layar tidak
 * aktif ke CREATED sehingga BackHandler yang sudah terdaftar
 * dilepas dari dispatcher; lokal ini lapisan eksplisitnya.
 */
val LocalLayarAktif=compositionLocalOf{true}

/** Spec tween kurva v5.12; jadi snap() bila reduced-motion. */
@Composable fun <T> tweenKurva(ms:Int):FiniteAnimationSpec<T> =
 if(LocalGerakKurangi.current)snap() else tween(ms,easing=SkyGlass.Kurva)
@Composable fun durasiGerak(ms:Int):Int=if(LocalGerakKurangi.current)0 else ms

/**
 * Pegas teredam kritis tanpa overshoot. Kekakuan dipilih dari
 * durasi sasaran supaya sisa gerak tinggal sekitar satu persen
 * pada durasi itu dan ekornya melunak sendiri tanpa patah.
 * Sheet memakai 340 sampai 380 dan transisi utama 220 sampai 320.
 */
fun pegasKritis(durasiMs:Int):FiniteAnimationSpec<Float>{
 val omega=6640f/durasiMs.coerceAtLeast(1)
 return spring(dampingRatio=1f,stiffness=omega*omega,
  visibilityThreshold=0.001f)}

/** Pegas kritis sasaran 320ms untuk panel dan sheet utama. */
fun pegasKritis320():FiniteAnimationSpec<Float> = pegasKritis(320)

/** Pegas kritis yang menghormati reduced-motion sistem. */
@Composable fun pegasGerak(durasiMs:Int=280):FiniteAnimationSpec<Float> =
 if(LocalGerakKurangi.current)snap() else pegasKritis(durasiMs)

/** Pegas kritis untuk warna dan bilangan bulat. */
@Composable fun <T> pegasKritisSpec(durasiMs:Int=280):FiniteAnimationSpec<T>{
 if(LocalGerakKurangi.current)return snap()
 val omega=6640f/durasiMs.coerceAtLeast(1)
 return spring(dampingRatio=1f,stiffness=omega*omega)}

/**
 * Faktor bayangan lapisan bergerak. Dibaca hanya di graphicsLayer
 * fase gambar sehingga tidak memicu rekomposisi. Bayangan
 * dikurangi selama gerak dan penuh lagi saat menetap.
 */
val LocalFaktorBayangan=compositionLocalOf<State<Float>>{
 mutableFloatStateOf(1f)}

/** Isi beku: lambda yang sama dilewati rekomposisi induk. */
@Composable fun IsiStabil(isi:@Composable ()->Unit){isi()}
@Composable fun BoxScope.IsiStabilBox(
 isi:@Composable BoxScope.()->Unit){isi()}

@Composable fun TemaBallerWorks(gelap:Boolean,isi:@Composable ()->Unit){
 val tipografi=remember{tipografiBallerWorks()}
 val ctx=LocalContext.current
 // Hemat gerak sistem dipantau langsung supaya perubahan
 // pengaturan Android berlaku tanpa aplikasi ditutup dulu.
 fun bacaGerakKurangi()=try{
  android.provider.Settings.Global.getFloat(ctx.contentResolver,
   android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f}
  catch(e:Exception){false}
 var gerakKurangi by remember{mutableStateOf(bacaGerakKurangi())}
 val bacaTerbaru by rememberUpdatedState(::bacaGerakKurangi)
 androidx.compose.runtime.DisposableEffect(ctx){
  gerakKurangi=bacaTerbaru()
  val pengamat=object:android.database.ContentObserver(
   android.os.Handler(android.os.Looper.getMainLooper())){
   override fun onChange(selfChange:Boolean){
    gerakKurangi=bacaTerbaru()}}
  try{ctx.contentResolver.registerContentObserver(
   android.provider.Settings.Global.getUriFor(
    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE),
   false,pengamat)}catch(e:Exception){}
  onDispose{try{ctx.contentResolver
   .unregisterContentObserver(pengamat)}catch(e:Exception){}}}
 // Skema Material mengikuti tema PILIHAN Mas, bukan tema sistem (A6),
 // supaya field/slider/dialog tidak berlawanan dengan layar.
 val skema=remember(gelap){if(gelap)darkColorScheme(
  primary=SkyGlass.Cyan,onPrimary=Color(0xFF06202E),
  secondary=SkyGlass.Teal,background=SkyGlass.LatarGelap,
  surface=Color(0xFF202B33),onSurface=SkyGlass.TeksGelapTema,
  onBackground=SkyGlass.TeksGelapTema,outline=SkyGlass.TepiKuatGelap,
  surfaceVariant=Color(0xFF293740),onSurfaceVariant=SkyGlass.RedupGelap,
  error=SkyGlass.WarnGelap)
 else lightColorScheme(
  primary=SkyGlass.GradasiKirimWaAkhir,onPrimary=Color.White,
  secondary=SkyGlass.Ungu,background=SkyGlass.LatarTerang,
  surface=Color.White,onSurface=SkyGlass.TeksTerang,
  onBackground=SkyGlass.TeksTerang,outline=SkyGlass.TepiTerang,
  surfaceVariant=Color(0xFFE2EAF6),onSurfaceVariant=SkyGlass.RedupTerang,
  error=SkyGlass.WarnTerang)}
 MaterialTheme(colorScheme=skema,typography=tipografi){
  CompositionLocalProvider(
   LocalGerakKurangi provides gerakKurangi,
   LocalTextStyle provides TextStyle(fontFamily=FontPlusJakartaSans,
    platformStyle=androidx.compose.ui.text.PlatformTextStyle(
     includeFontPadding=false)),
   LocalContentColor provides SkyGlass.teks(gelap),
   content=isi)}}

// Haptik halus: satu jalur untuk semua ketukan, menghormati
// saklar Getar di Pengaturan (on/off), 8ms.
fun getarHalus(ctx:android.content.Context,aktif:Boolean){
 if(!aktif)return
 try{val vib=ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE)
  as? android.os.Vibrator
  vib?.vibrate(android.os.VibrationEffect.createOneShot(
   8,android.os.VibrationEffect.DEFAULT_AMPLITUDE))}catch(e:Exception){}
}

// Token v0.32 pengukuran piksel preview Opsi C melawan render v0.31: kartu Gelap sampel #141350 dan input #18155B dan Terang kartu #EEF0FB input #ECE9FD. Koreksi material Aurora Glass target
// kedekatan 95 ke preview Opsi C (diskusi ChatGPT dan
// Gemini 2026-12-13): Gelap navy hitam pekat kartu kaca
// gelap tembus cahaya border cyan violet bercahaya dan
// Terang putih transparan aurora pastel hidup border
// bercahaya. Fill kartu digambar satu path roundRect di
// permukaanRata supaya tembus cahaya tidak ter-blend
// ganda membentuk persegi dalam v0.18.
object SkyGlass{
 val NavyGridFoto=Color(0xFF0A1F44);val NavyGridFotoBrush=Brush.verticalGradient(listOf(Color(0xFF0D2752),Color(0xFF0A1F44),Color(0xFF071633)));val MintGridFoto=Color(0xFF5FAFA5);val CyanGridFoto=Color(0xFF22C7E8)
 val LatarNavyGridFotoBrush=Brush.verticalGradient(listOf(Color(0xFF0B2148),Color(0xFF081A3A),Color(0xFF05122B)));val LatarTerangGridFotoBrush=Brush.verticalGradient(listOf(Color(0xFFF6F5F1),Color(0xFFECEBE5),Color(0xFFE2F2F0)))
 val OrbNavyGridFoto=Color(0xFF102A52);val OrbKacaGridFotoBrush=Brush.verticalGradient(listOf(Color(0xFF1B3A68),Color(0xFF0D2752)));val OrbAktifGridFotoBrush=Brush.horizontalGradient(listOf(Color(0xFF0F766E),Color(0xFF0E7490)))
 val SpektrumGridFoto=listOf(Color(0xFFC56F62),Color(0xFFD09A67),Color(0xFFD7C17B),Color(0xFF82AA83),Color(0xFF5FAFA5),Color(0xFF22C7E8),Color(0xFF668EAA),Color(0xFF647F91),Color(0xFFB7A6A0),Color(0xFFC56F62))
 // Gelap G7
 val LatarGelap=Color(0xFF151B22);val BgDalamGelap=Color(0xFF10151B)
 val BgGradCGelap=Color(0xFF26333B)
 // v0.18: semua permukaan rounded OPAK. Fill tembus cahaya
 // ter-blend ganda pada persegi dalam hasil dekomposisi
 // rounded-rect perender (inset persegi = radius kartu pada
 // bukti HP Gelap dan Terang), jadi warna di bawah adalah
 // hasil blend token lama di atas latar/kartu, dibekukan opak.
 val PermukaanGelap=Color(0xFF202B33)
 val Permukaan2Gelap=Color(0xFF293740)
 val KacaGelap=Color(0xFF202B33)
 val KacaHasilGelap=Color(0xFF26343D)
 // Preview 1 garis kartu v0.21 pilihan Mas: semua kartu dan
 // panel tanpa garis tepi terang. Token tepi di bawah kini
 // menyatu dengan permukaan kartu (kontras terhadap stop
 // gradasi kartu di bawah 1,2:1 di kedua tema, dijaga tes
 // GarisKartuV021Test) sehingga pemanggil lama yang masih
 // memasang border/divider token ini tidak lagi menggambar
 // garis terang. Kartu dibedakan gradasi lembut, bayangan
 // halus, dan highlight tipis tepi atas. Garis hanya muncul
 // sangat tipis (LebarGarisAktif) saat aktif atau fokus.
 // Nama token lama dipertahankan demi kompatibilitas
 // pemanggil feature dan app. Nilai tetap OPAK (alpha 1)
 // supaya persegi dalam blend ganda v0.18 tidak hidup lagi.
 val TepiGelap=Color(0xFF202B33)
 val TepiKuatGelap=Color(0xFF202B33)
 val SorotGelap=Color(0xFF53636A)
 val TeksGelapTema=Color(0xFFF4F5F2);val RedupGelap=Color(0xFFB8C7C4)
 val Cyan=Color(0xFF67B8B0);val Teal=Color(0xFF5FAFA5)
 val Lime=Color(0xFF9BBE9A);val LimeMuda=Color(0xFFD1E4C7)
 val OkGelap=Color(0xFF75B79E);val PeriksaGelap=Color(0xFFFF8C1A)
 val DockGelap=Color(0xFF1B252C);val PadGelap=Color(0xFF11171D)
 val RincianBgGelap=Color(0xFF19242B)
 val WarnGelap=Color(0xFFF5B942);val WarnSoftGelap=Color(0xFF2E2410)
 // Bahaya (hapus/destruktif): Gelap tetap merah muda lama yang
 // kontrasnya 5,3:1 di atas tombol 0D2A44 dan 6,8:1 di LatarGelap.
 val BahayaGelap=Color(0xFFF87171)
 val KacaGelapPekat=Color(0xFF0D1626);val AksenPerakGelap=Color(0xFFE7F0FD);val HasilGelap=AksenPerakGelap
 // Terang Sky Glass
 val LatarTerang=Color(0xFFECEBE5);val BgGradBTerang=Color(0xFFF6F5F1)
 val BgGradCTerang=Color(0xFFE5EEEA)
 val PermukaanTerang=Color(0xFFFCFBF8)
 val Permukaan2Terang=Color.White
 val KacaTerang=Color(0xFFFDFCF9)
 val KacaHasilTerang=Color(0xFFF0F2ED)
 val TepiTerang=Color(0xFFFCFBF8)
 val TepiKartuTerang=Color(0xFFFCFBF8)
 val SorotTerang=Color.White
 val TeksTerang=Color(0xFF243139);val RedupTerang=Color(0xFF4F5B60)
 val Ungu=Color(0xFF5B7285);val BiruLangit=Color(0xFF527F78);val HasilTerang=Color(0xFF527F78)
 // Ujung gradasi tombol Kirim WA Terang digelapkan dari
 // BiruLangit (putih di atasnya hanya 4,1:1) menjadi 0369A1
 // (5,9:1); ujung Ungu 5,7:1. BiruLangit lain tidak berubah.
 val GradasiKirimWaAkhir=Color(0xFF4A756E)
 val OkTerang=Color(0xFF14713A) // v0.8 kontras >=4.5 (v5.12 15803D=4.41)
 val PeriksaTerang=Color(0xFFC2410C)
 val DockTerang=Color(0xFFE1E5DE)
 val RincianBgTerang=Color(0xFFF0EFE9)
 val WarnTerang=Color(0xFF92400E);val WarnSoftTerang=Color(0xFFFEF3C7)
 // Bahaya Terang digelapkan dari F87171 lama (2,8:1 di atas putih,
 // gagal teks kecil) menjadi B91C1C: 6,5:1 di atas putih, 6,1:1 di
 // atas RincianBgTerang, 5,7:1 di atas LatarTerang, semua >=4,5:1.
 val BahayaTerang=Color(0xFFB91C1C)
 // Panel laci v5.12 (.laci-panel)
 val PanelGelap=Color(0xFF202B33)
 val PanelTerang=Color.White
 val PanelTeksGelap=Color(0xFFF1F5F9);val PanelTeksTerang=Color(0xFF243139)
 val PanelIkonBgGelap=Color(0xFF34464C)
 val PanelIkonBgTerang=Color(0xFFE4ECE7)
 val PanelIkonGelap=Color(0xFF83C5BC);val PanelIkonTerang=Color(0xFF527F78)
 // Pil editor/shift v5.12: indikator & Selesai rgba(103,215,232,.88)
 val PilAktif=Color(0xFF5FD2E6)
 // Pil Tema aktif Pengaturan v0.18: hasil blend aksen 12 persen
 // di atas kartu dibekukan opak (fill tembus cahaya membentuk
 // persegi dalam berjarak radius).
 val PilTemaAktifGelap=Color(0xFF34464C)
 val PilTemaAktifTerang=Color(0xFFDCEAE2)
 fun pilTemaAktif(gelap:Boolean)=
  if(gelap)PilTemaAktifGelap else PilTemaAktifTerang
 // Pengaturan Tema C v0.21 pilihan Mas: satu kartu kaca
 // tanpa garis tepi (KartuSkyGlass), ikon baris satu
 // keluarga garis, kontrol tema geser berikon bulan
 // matahari ponsel, saklar mint, dan angka Toleransi
 // Flexlink putih dominan. Semua permukaan di bawah OPAK
 // supaya persegi blend ganda v0.18 tidak hidup lagi dan
 // tidak ada token garis tepi yang dipakai baris ini.
 // Chip ikon: alas lembut sama untuk semua baris, ikon
 // mint/cyan Gelap dan mint pekat Terang (kontras ikon
 // terhadap alasnya di atas 3:1, PengaturanTemaCV021Test).
 val PengaturanIkonBgGelap=Color(0xFF34464C)
 val PengaturanIkonBgTerang=Color(0xFFEDE9FB)
 val PengaturanIkonGelap=Color(0xFFDAC8FF)
 val PengaturanIkonTerang=Color(0xFF527F78)
 fun pengaturanIkonBg(gelap:Boolean)=
  if(gelap)PengaturanIkonBgGelap else PengaturanIkonBgTerang
 fun pengaturanIkon(gelap:Boolean)=
  if(gelap)PengaturanIkonGelap else PengaturanIkonTerang
 // Trek kontrol geser tema cekung menyatu kartu, kenop
 // geser terangkat tanpa garis: Gelap biru kaca lebih
 // terang dari trek, Terang putih di atas trek biru muda.
 val TemaTrekGelap=Color(0xFF0B1220)
 val TemaTrekTerang=Color(0xFFD5E0F2)
 val TemaKenopGelap=Color(0xFF2B3E63)
 val TemaKenopTerang=Color.White
 fun temaTrek(gelap:Boolean)=
  if(gelap)TemaTrekGelap else TemaTrekTerang
 fun temaKenop(gelap:Boolean)=
  if(gelap)TemaKenopGelap else TemaKenopTerang
 // Saklar mint Tema C: hanya Pengaturan yang memintanya
 // lewat parameter mint SaklarBallerWorks, saklar layar
 // lain tetap aksen lama. Terang mint diperdalam supaya
 // kenop putih dan trek tetap terbaca di kartu terang.
 val SaklarMintGelap=Color(0xFF84D6C4)
 val SaklarMintTerang=Color(0xFF0E9F7A)
 fun saklarMint(gelap:Boolean)=
  if(gelap)SaklarMintGelap else SaklarMintTerang
 // Angka Toleransi Flexlink dominan: putih pekat di
 // Gelap; padanannya di Terang tinta pekat karena putih
 // di permukaan terang tidak mencapai kontras baca
 // (pola RincianPutih v0.21). Alas bidang cekung sama
 // keluarga trek tema supaya angka jadi titik fokus.
 val ToleransiAngkaGelap=Color.White
 val ToleransiAngkaTerang=Color(0xFF243139)
 fun toleransiAngka(gelap:Boolean)=
  if(gelap)ToleransiAngkaGelap else ToleransiAngkaTerang
 val ToleransiAlasGelap=Color(0xFF0B1220)
 val ToleransiAlasTerang=Color(0xFFDCE7F3)
 fun toleransiAlas(gelap:Boolean)=
  if(gelap)ToleransiAlasGelap else ToleransiAlasTerang
 fun pilAktif(gelap:Boolean)=if(gelap)PilAktif else GradasiKirimWaAkhir
 // Ikon numpad: Gelap persis v5.12; Terang digelapkan agar
 // kontras >=4.5 di atas putih kaca (pink lama 2.23, cyan lama 3.10).
 val HapusGelap=Color(0xFFB7A6A0);val HapusTerang=Color(0xFFDB2777)
 val TambahGelap=Color(0xFF78BDB4);val TambahTerang=Color(0xFF06B6D4)
 // Alias lama
 val KartuGelap=PermukaanGelap;val KartuTerang=Color.White;val TeksGelap=TeksTerang
 // Gerak v5.12: cubic-bezier(0.22,1,0.36,1)
 val Kurva=CubicBezierEasing(0.22f,1f,0.36f,1f)
 fun bahaya(gelap:Boolean)=if(gelap)BahayaGelap else BahayaTerang
 // Gerak v5.12: tween cubic-bezier tanpa overshoot, durasi per elemen
 // (band/pekan/indikator 260, laci 360, sheet 500,
 // numpad/dialog 220, melar 280, tekan 80-110). Pegas v0.9 diganti
 // karena durasinya +-300ms untuk semua + overshoot (audit animasi).
 fun warn(gelap:Boolean)=if(gelap)WarnGelap else WarnTerang
 fun warnSoft(gelap:Boolean)=if(gelap)WarnSoftGelap else WarnSoftTerang
 fun teks(gelap:Boolean)=if(gelap)TeksGelapTema else TeksTerang
 fun redup(gelap:Boolean)=if(gelap)RedupGelap else RedupTerang
 // Placeholder sel dan Nama mesin: alpha redup lama 0,55 dan
 // 0,7 hanya 2,2 sampai 4,2:1. Alpha 0,97 memberi minimal
 // 4,7:1 di permukaan sel Terang terbawah dan 6,3:1 Gelap.
 fun redupPlaceholder(gelap:Boolean)=if(gelap)RedupGelap.copy(alpha=0.97f) else Color(0xFF475569)
 fun aksen(gelap:Boolean)=if(gelap)AksenPerakGelap else GradasiKirimWaAkhir
 fun aksenKuat(gelap:Boolean)=aksen(gelap)
 fun diAksen(gelap:Boolean)=if(gelap)DiAksenGelap else Color.White
 fun tepi(gelap:Boolean)=if(gelap)TepiGelap else TepiTerang
 fun tepiKartu(gelap:Boolean)=if(gelap)TepiKuatGelap else TepiKartuTerang
 // Sekat kilatan cahaya v0.236 perintah Mas: garis sekat
 // dalam kartu diam sangat tipis, terang di tengah dan
 // memudar ke kedua ujung. Gelap cyan pucat, Terang violet
 // pucat. Posisi sekat asli tidak berubah, hanya rupanya.
 val SekatKilatGelap=Color(0x42E8F2FF)
 val SekatKilatTerang=Color(0xFF8B5CF6)
 fun brushSekatKilat(gelap:Boolean,vertikal:Boolean=false):Brush{
  val inti=if(gelap)SekatKilatGelap.copy(alpha=0.55f)
   else SekatKilatTerang.copy(alpha=0.38f)
  val warna=listOf(Color.Transparent,inti,Color.Transparent)
  return if(vertikal)Brush.verticalGradient(warna)
   else Brush.horizontalGradient(warna)}
 // Tepi sel entry cekung Preview 1 v0.21: menyatu di antara
 // warna sel cekung dan kartu sehingga sel tidak aktif tanpa
 // garis terang; aktif memakai aksen Aurora soft setipis
 // LebarGarisAktif, galat memakai warn.
 fun tepiSel(gelap:Boolean)=
  if(gelap)SelCekungGelapAtas else SelCekungTerangAtas
 // Garis satu-satunya yang boleh terlihat: aktif/fokus.
 val LebarGarisAktif=1.dp
 fun tepiAktif(gelap:Boolean)=
   if(gelap)Color(0xFF9ACBC4) else Color(0xFF35665F)
 // Aurora soft v0.20 pilihan Mas: pastel cyan mint lavender.
 // Hanya aksen terbatas angka Hasil, tombol utama, ikon aktif,
 // dan border fokus; bukan latar atau permukaan penuh.
 val AuroraSoftCyanGelap=Color(0xFF9ACBC4)
 val AuroraSoftMintGelap=Color(0xFFB4D5C6)
 val AuroraSoftLavenderGelap=Color(0xFFB8C4D2)
 val AuroraSoftCyanTerang=Color(0xFF527F78)
 val AuroraSoftMintTerang=Color(0xFF527F78)
 val AuroraSoftLavenderTerang=Color(0xFF527F78)
 private val AuroraSoftGelapBrush=Brush.horizontalGradient(listOf(
  AuroraSoftCyanGelap,AuroraSoftMintGelap,AuroraSoftLavenderGelap))
 private val AuroraSoftTerangBrush=Brush.horizontalGradient(listOf(
  AuroraSoftCyanTerang,AuroraSoftMintTerang,AuroraSoftLavenderTerang))
 fun brushAuroraSoft(gelap:Boolean)=
  if(gelap)AuroraSoftGelapBrush else AuroraSoftTerangBrush
 // Angka Violet Cyan Opsi C koreksi v0.26 dari
 // screenshot HP Mas v0.25 menyamai preview: HANYA angka hasil (Palet,
 // Case, Bal, Pres, Counter Case, Netto Pres, Output
 // Palet, Konversi ke Pack). Gelap violet diperjenuh
 // dan cyan/mint diperdalam supaya violet tidak hanya
 // di ujung kiri dan mint tidak mendominasi; Terang
 // stop tengah/akhir diganti cyan dan mint pekat
 // supaya tidak dominan violet biru. Posisi stop
 // 0/0,55/1 memberi violet ruang lebih lebar. Rentang
 // luminansi Gelap 0,040 dan Terang 0,004; kontras
 // tiap stop terhadap kartu Hasil dan lembar Rincian
 // minimal 4,5:1 kedua tema (TemaV022Test).
 val AngkaHasilVioletGelap=Color(0xFFC084FC)
 val AngkaHasilCyanGelap=Color(0xFF78BDB4)
 val AngkaHasilMintGelap=Color(0xFF5EEAD4)
 val AngkaHasilVioletTerang=Color(0xFF8B5CF6)
 val AngkaHasilCyanTerang=Color(0xFF06B6D4)
 val AngkaHasilMintTerang=Color(0xFF22C7E8)
 private val AngkaHasilGelapBrush=Brush.horizontalGradient(
  0f to AngkaHasilVioletGelap,0.45f to AngkaHasilCyanGelap,
  1f to AngkaHasilMintGelap)
 private val AngkaHasilTerangBrush=Brush.horizontalGradient(
  0f to AngkaHasilVioletTerang,0.45f to AngkaHasilCyanTerang,
  1f to AngkaHasilMintTerang)
 fun brushAngkaHasil(gelap:Boolean)=
  if(gelap)AngkaHasilGelapBrush else AngkaHasilTerangBrush
 // Glow angka sangat tipis: bayangan teks cyan/biru tanpa
 // geser, alpha rendah dan blur kecil, sama untuk semua
 // angka Hasil kedua tema. Bukan lapisan tembus cahaya di
 // atas kartu, jadi persegi blend ganda v0.18 tidak hidup.
 // v0.80: glow lebih rapat. Warna gradient angka tidak diubah;
 // hanya halo kabur yang dipersempit agar kontur glyph tetap tegas.
 val GlowAngkaHasilGelap=
  AngkaHasilCyanGelap.copy(alpha=0.58f)
 val GlowAngkaHasilTerang=
  AngkaHasilCyanTerang.copy(alpha=0.50f)
 val BlurGlowAngkaHasil=12f
 // Aksen champagne v0.24 pilihan Mas: sangat tipis
 // hanya garis Hasil Produksi, bukan permukaan lain.
 val ChampagneGelap=Color(0xFF78BDB4)
 val ChampagneTerang=Color(0xFF688C88)
 fun champagne(gelap:Boolean)=
  if(gelap)ChampagneGelap else ChampagneTerang
 private val GlowAngkaHasilGelapShadow=Shadow(
  color=GlowAngkaHasilGelap,offset=Offset.Zero,
  blurRadius=BlurGlowAngkaHasil)
 private val GlowAngkaHasilTerangShadow=Shadow(
  color=GlowAngkaHasilTerang,offset=Offset.Zero,
  blurRadius=BlurGlowAngkaHasil)
 fun glowAngkaHasil(gelap:Boolean)=
  if(gelap)GlowAngkaHasilGelapShadow
  else GlowAngkaHasilTerangShadow
 // Rincian v0.24 di atas lembar midnight/Pearl: semua
 // token angka penting kontrasnya >=4,5:1 terhadap
 // semua stop lembar dan kartu Netto kedua tema.
 // Sisa Awal, Sisa Akhir, dan Total Hasil: putih di
 // Gelap; padanannya di Terang tinta pekat karena putih
 // di lembar terang tidak mungkin mencapai 4,5:1.
 val RincianPutihGelap=Color.White
 val RincianPutihTerang=Color(0xFF243139)
 fun rincianPutih(gelap:Boolean)=
  if(gelap)RincianPutihGelap else RincianPutihTerang
 // v0.24: Counter Case sama Netto Pres dan Output
 // Palet dan Konversi ke Pack warna sama Counter Case.
 // Keempatnya membaca brushAngkaHasil Violet Cyan yang
 // sama persis, jadi tidak ada token warna terpisah
 // yang bisa menyimpang antar pemanggil.
 // Netto Pres stopnya identik angka Hasil dengan halo
 // sangat tipis (bayangan teks cyan/biru tanpa geser).
 val RincianNettoPresGelap=listOf(AngkaHasilVioletGelap,
  AngkaHasilCyanGelap,AngkaHasilMintGelap)
 val RincianNettoPresTerang=listOf(AngkaHasilVioletTerang,
  AngkaHasilCyanTerang,AngkaHasilMintTerang)
 fun brushRincianNettoPres(gelap:Boolean)=
  brushAngkaHasil(gelap)
 val HaloRincianNettoPresGelap=
  AngkaHasilCyanGelap.copy(alpha=0.34f)
 val HaloRincianNettoPresTerang=
  AngkaHasilCyanTerang.copy(alpha=0.24f)
 val BlurHaloRincian=7f
 private val HaloRincianNettoPresGelapShadow=Shadow(
  color=HaloRincianNettoPresGelap,offset=Offset.Zero,
  blurRadius=BlurHaloRincian)
 private val HaloRincianNettoPresTerangShadow=Shadow(
  color=HaloRincianNettoPresTerang,offset=Offset.Zero,
  blurRadius=BlurHaloRincian)
 fun haloRincianNettoPres(gelap:Boolean)=
  if(gelap)HaloRincianNettoPresGelapShadow
  else HaloRincianNettoPresTerangShadow
 // Pack dan Netto Hasil Produksi brush Violet Cyan yang
 // sama persis dengan Counter Case dan Netto Pres.
 val RincianPackGelap=RincianNettoPresGelap
 val RincianPackTerang=RincianNettoPresTerang
 fun brushRincianPack(gelap:Boolean)=
  brushAngkaHasil(gelap)
 // Flexlink tinggal angka mencolok: dalam toleransi mint
 // tenang glow sangat tipis, luar toleransi oranye tebal
 // glow tipis. Kolom Sisa Form Stamp memakai mint tenang
 // yang sama.
 val RincianFlexlinkDalamGelap=Color(0xFF7FE8BE)
 val RincianFlexlinkDalamTerang=Color(0xFF0B6355)
 val RincianFlexlinkLuarGelap=Color(0xFFFF9A3D)
 val RincianFlexlinkLuarTerang=Color(0xFFB33A08)
 fun rincianFlexlink(gelap:Boolean,dalam:Boolean)=when{
  gelap&&dalam->RincianFlexlinkDalamGelap
  gelap->RincianFlexlinkLuarGelap
  dalam->RincianFlexlinkDalamTerang
  else->RincianFlexlinkLuarTerang}
 fun rincianSisa(gelap:Boolean)=rincianFlexlink(gelap,true)
 val GlowRincianFlexlinkDalamGelap=
  RincianFlexlinkDalamGelap.copy(alpha=0.15f)
 val GlowRincianFlexlinkDalamTerang=
  RincianFlexlinkDalamTerang.copy(alpha=0.11f)
 val GlowRincianFlexlinkLuarGelap=
  RincianFlexlinkLuarGelap.copy(alpha=0.23f)
 val GlowRincianFlexlinkLuarTerang=
  RincianFlexlinkLuarTerang.copy(alpha=0.17f)
 val BlurGlowRincianFlexlinkDalam=5f
 val BlurGlowRincianFlexlinkLuar=6f
 fun glowRincianFlexlink(gelap:Boolean,dalam:Boolean)=
  Shadow(color=when{
    gelap&&dalam->GlowRincianFlexlinkDalamGelap
    gelap->GlowRincianFlexlinkLuarGelap
    dalam->GlowRincianFlexlinkDalamTerang
    else->GlowRincianFlexlinkLuarTerang},
   offset=Offset.Zero,
   blurRadius=if(dalam)BlurGlowRincianFlexlinkDalam
    else BlurGlowRincianFlexlinkLuar)
 // Tombol utama: gradasi Aurora soft digelapkan supaya teks
 // di atasnya tetap kontras >=4,5:1 di kedua tema.
 // v0.26: tombol sapphire ke cyan ke mint seperti
 // preview Opsi C kedua tema; teks putih kontras
 // minimal 5,3:1 di semua stop.
 // v0.40 dari basis v0.38: sampel tombol preview
 // lebih violet dari render v0.38 kedua tema, stop
 // tengah digeser cyan ke biru violet saja.
 // v0.53 satu sistem tombol dari ukur piksel crop
 // dock preview Opsi C melawan render v0.52. Nilai
 // ChatGPT tombol Terang 72 dan Gelap 79 adalah
 // kategori terlemah. Gradasi Kirim lima stop
 // mengikuti sampel preview violet pekat kiri dan
 // biru tengah dan cyan mint terang kanan. Render
 // v0.52 Gelap kiri lavender pucat #9780FA melawan
 // preview #4B1CBE dan Terang kanan teal gelap
 // #28CDC6 melawan preview cyan #5CF4FA.
 private val TombolUtamaGelapBrush=Brush.horizontalGradient(
  0f to Color(0xFFE7F0FD),1f to Color(0xFFC6DAF4))
 private val TombolUtamaTerangBrush=Brush.horizontalGradient(
  0f to Color(0xFF5B21E8),0.36f to Color(0xFF5A64F7),
  0.59f to Color(0xFF5FA5F8),0.78f to Color(0xFF5FD1FA),
  1f to Color(0xFF5CF4FA))
 val GlowTombolUtama=Color(0xFF67B8B0).copy(alpha=0.84f)
 fun brushTombolUtama(gelap:Boolean)=
  if(gelap)TombolUtamaGelapBrush else TombolUtamaTerangBrush
 // Permukaan sekunder v0.53 sampel preview. Lihat
 // Rincian Terang lavender cyan #E6DFFC ke #E6ECFF
 // melawan render putih datar #F9F8FE. Reset
 // Terang putih lavender sudah dekat preview.
 // Gelap indigo violet #1A0C53 sampai #1F145A
 // melawan render navy gelap #120D43. Alpha 0.90
 // menjaga translucency kaca di atas dock.
 private val TombolLihatTerangBrush=Brush.horizontalGradient(listOf(
  Color(0xE6E6DFFC),Color(0xE6E6ECFF)))
 private val TombolResetTerangBrush=Brush.horizontalGradient(listOf(
  Color(0xE6F4F5FC),Color(0xE6F1F1FC)))
 private val TombolLihatGelapBrush=Brush.horizontalGradient(listOf(
  Color(0xE60C1628),Color(0xE6121E33)))
 private val TombolResetGelapBrush=Brush.horizontalGradient(listOf(
  Color(0xE60C1628),Color(0xE6121E33)))
 fun brushTombolSekunder(gelap:Boolean,lihatRincian:Boolean)=when{
  gelap&&lihatRincian->TombolLihatGelapBrush
  gelap->TombolResetGelapBrush
  lihatRincian->TombolLihatTerangBrush
  else->TombolResetTerangBrush}
 // Rim tombol v0.53 menggantikan border solid
 // aksen #0369A1 Terang dan #22D3EE Gelap yang
 // membentuk bingkai kaku di tepi atas render.
 // Preview rim sorot putih cyan #EAF3FF Terang
 // dan #CAD8FF Gelap memudar masuk gradasi.
 // Sekunder rim violet ke cyan dan Gelap puncak
 // atas preview #483C90.
 private val RimTombolUtamaBrush=Brush.horizontalGradient(listOf(
  Color.White.copy(alpha=0.55f),
  Color(0xFF78BDB4).copy(alpha=0.45f)))
 private val RimTombolSekunderGelapBrush=
  Brush.horizontalGradient(listOf(
   Color(0xFF688C88).copy(alpha=0.55f),
   Color(0xFF79AAA8).copy(alpha=0.35f)))
 private val RimTombolSekunderTerangBrush=
  Brush.horizontalGradient(listOf(
   Color(0xFF688C88).copy(alpha=0.35f),
   Color(0xFF79AAA8).copy(alpha=0.28f)))
 fun brushRimTombol(gelap:Boolean,utama:Boolean)=when{
  utama->RimTombolUtamaBrush
  gelap->RimTombolSekunderGelapBrush
  else->RimTombolSekunderTerangBrush}
 // Sudut lengkung kecil koreksi v0.25 dari screenshot
 // HP Mas: kartu, panel, lembar, dialog, dan numpad
 // 7dp (dari 10dp terasa besar di v0.24). Sel entry
 // v0.52 koreksi Mas border kolom entry tidak sama
 // preview Opsi C: radius terukur preview rasio
 // 0.13 sampai 0.16 lebar sel melawan render 6dp
 // rasio 0.107 sehingga sel entry 9dp. Radius kartu
 // tidak diubah. Seragam kedua tema.
 val RadiusKartu=18.dp
 val RadiusSel=13.dp
 // Radius tombol dock v0.53 terukur lengkung tepi
 // kiri Kirim preview sekitar 32px lebar 976 atau
 // 13dp skala render melawan 7dp render v0.52.
 val RadiusTombol=13.dp
 fun radius(gelap:Boolean)=RadiusKartu
 fun hasil(gelap:Boolean)=if(gelap)HasilGelap else HasilTerang
 // Premium tenang v0.12: satu cahaya utama dari kiri atas.
 // Aksen hanya titik fokus. Permukaan kaca bertepi cahaya atas.
 val CahayaGelap=AksenPerakGelap.copy(alpha=0.18f)
 val CahayaTerang=Ungu.copy(alpha=0.22f)
 // Bayangan halus Preview 1 v0.21 memikul pembeda kartu
 // menggantikan garis tepi, jadi sedikit diperkuat dari
 // v0.20 (Gelap 0,22 ke 0,26; Terang 0,08 ke 0,12) dan
 // elevasi kartu dinaikkan dari 2/1dp menjadi 6/5dp.
 // v0.51 dari basis v0.42 tertinggi ChatGPT 93.8
 // dan 94.3: satu beda terbesar shadow kedalaman
 // kategori terlemah 91 diperkuat tuntas. Alpha
 // Terang tetap di dalam batas tes lama 0.48.
 // v0.80: bayangan kartu lembut, tidak membentuk rim kedua.
 val BayanganGelap=Color(0xFF4E6C70).copy(alpha=0.46f)
 val BayanganTerang=Color(0xFF718B88).copy(alpha=0.32f)
 val ElevasiKartuGelap=32.dp
 val ElevasiKartuTerang=28.dp
 fun elevasiKartu(gelap:Boolean)=
  if(gelap)ElevasiKartuGelap else ElevasiKartuTerang
 fun bayanganKartu(gelap:Boolean)=
  if(gelap)BayanganGelap else BayanganTerang
 // Shadow lembut v0.54 diperlebar v0.55 jalur GitHub
 // sementara laptop tidak tersedia. Warna sama
 // keluarga Bayangan kartu tanpa alpha bawaan;
 // alpha diatur gradasi elips bayanganLembutSkyGlass.
 val BayanganLembutTerang=Color(0xFF718B88)
 val BayanganLembutGelap=Color(0xFF4E6C70)
 fun bayanganLembut(gelap:Boolean)=
  if(gelap)BayanganLembutGelap else BayanganLembutTerang
 // Highlight tipis tepi atas kartu/panel: satu garis 1dp
 // memudar di kedua ujung, bukan garis keliling.
 fun sorotTepiAtas(gelap:Boolean)=
  if(gelap)AuroraSoftCyanGelap.copy(alpha=0.62f)
  else Color.White.copy(alpha=0.88f)
 // Border kaca v0.80: satu stroke gradasi cyan-violet
 // (Gelap) dan putih-lavender (Terang) di perimeter kartu.
 // v0.80: satu rim perimeter. Intensitas dijaga pada satu stroke,
 // bukan tiga lapis alpha.
 val TepiKacaGelapA=Color(0xFF78BDB4).copy(alpha=0.44f)
 val TepiKacaGelapB=Color(0xFF8A9DAB).copy(alpha=0.50f)
 val TepiKacaTerangA=Color.White.copy(alpha=0.92f)
 val TepiKacaTerangB=Color(0xFF688C88).copy(alpha=0.36f)
 // Border kolom entry v0.52 dari ukur piksel preview
 // Opsi C melawan render v0.51. Preview rim tunggal
 // di tepi sel kiri dan bawah violet dan kanan
 // bergeser cyan. Puncak bawah Gelap #654BB3 dan
 // Terang #B69CDE. Token lama alpha 0.44 sampai 0.50
 // tertutup border solid tepiSel dan glow inset
 // membentuk bingkai dalam sehingga rim tidak
 // terlihat. Gradasi horizontal violet ke cyan
 // diperkuat sampai komposit dekat puncak preview.
 val TepiInputGelapA=Color(0xFF688C88).copy(alpha=0.72f)
 val TepiInputGelapB=Color(0xFF79AAA8).copy(alpha=0.48f)
 val TepiInputTerangA=Color(0xFF688C88).copy(alpha=0.62f)
 val TepiInputTerangB=Color(0xFF4C8889).copy(alpha=0.44f)
 private val TepiInputGelapBrush=Brush.horizontalGradient(listOf(
  TepiInputGelapA,TepiInputGelapB))
 private val TepiInputTerangBrush=Brush.horizontalGradient(listOf(
  TepiInputTerangA,TepiInputTerangB))
 fun brushTepiInput(gelap:Boolean)=
  if(gelap)TepiInputGelapBrush else TepiInputTerangBrush
 private val TepiKacaGelapBrush=Brush.linearGradient(listOf(
  TepiKacaGelapA,TepiKacaGelapB))
 private val TepiKacaTerangBrush=Brush.linearGradient(listOf(
  TepiKacaTerangA,TepiKacaTerangB))
 fun brushTepiKaca(gelap:Boolean)=
  if(gelap)TepiKacaGelapBrush else TepiKacaTerangBrush
 val SorotAtasGelap=Color(0xFF526B6B)
 val SorotAtasTerang=Color.White
 // Permukaan premium satu arah cahaya dari atas.
 // Brush permukaan dibuat sekali per tema dan dipakai ulang semua
 // kartu dan panel supaya rekomposisi tidak mengalokasi gradasi baru.
 // Sel angka menyatu: hanya selangkah dari warna kartu,
 // bukan putih terang di Terang atau blok pekat di Gelap.
 // Aurora soft v0.20: warna kartu adalah hasil pra-blend
 // kaca tembus cahaya di atas aurora violet cyan, dibekukan
 // OPAK. Fill tembus cahaya sungguhan dilarang karena
 // ter-blend ganda membentuk persegi dalam (bukti HP v0.17).
 // v0.80 material utama: Gelap lebih violet dan sedikit lebih
 // terbaca sebagai kaca; Terang pearl-cool dengan bidang atas
 // lebih bersih dan transisi tengah/bawah yang tetap terlihat.
 val KartuAuroraGelapAtas=Color(0xC4161050)
 val KartuAuroraGelapTengah=Color(0x8E26363B)
 val KartuAuroraGelapBawah=Color(0xA6334548)
 val KartuAuroraTerangAtas=Color(0xD8FFFFFF)
 val KartuAuroraTerangTengah=Color(0x8EFAFBF8)
 val KartuAuroraTerangBawah=Color(0xB4E8EFEB)
 // Sel entry v0.22: Gelap cekung menyatu kartu ramping
 // (sedikit lebih gelap dari semua stop kartu midnight);
 // Terang Putih Bersih FFFFFF/F8FAFD sedikit timbul
 // bayangan halus di permukaanSelCekung. Kontras teks
 // dan redup placeholder tetap >=4,5:1 (TemaV022Test).
 val SelCekungGelapAtas=Color(0xC019262D)
 val SelCekungGelapBawah=Color(0xBF1D2B31)
 val SelCekungTerangAtas=Color(0xCCE8E7E0)
 val SelCekungTerangBawah=Color(0xC4E9E8E1)
 // Angka entry Preview Entry blend v0.21: Gelap putih
 // lembut EAF2F8 (bukan putih pekat/teks F2F6FA), Terang
 // padanannya tinta lembut 1E2E47 (bukan 0F172A) supaya
 // kontras >=4,5:1 di atas sel blend kedua tema.
 val AngkaEntryGelap=Color(0xFFEAF2F8)
 val AngkaEntryTerang=Color(0xFF7C3AED)
 fun angkaEntry(gelap:Boolean)=
  if(gelap)AngkaEntryGelap else AngkaEntryTerang
 private val SelGelap=Brush.verticalGradient(listOf(
  SelCekungGelapAtas,SelCekungGelapBawah))
 private val SelTerang=Brush.verticalGradient(listOf(
  SelCekungTerangAtas,SelCekungTerangBawah))
 // Kartu glass v0.24 gradasi diagonal midnight/Pearl
 // memenuhi seluruh kartu; kesan kaca dari gradasi
 // ini, bayangan halus, dan highlight tepi atas di
 // KartuSkyGlass, tanpa border keliling.
 private val KartuGelapBrush=Brush.linearGradient(listOf(
  KartuAuroraGelapAtas,KartuAuroraGelapTengah,
  KartuAuroraGelapBawah))
 // Stop kartu Hasil diberi nama (nilai sama persis seperti
 // sebelumnya) supaya kontras angka Hasil diuji terhadap
 // kartu Hasil sebenarnya, bukan kartu umum.
 val KartuHasilGelapAtas=Color(0x990C1526)
 val KartuHasilGelapTengah=Color(0xE60C1628)
 val KartuHasilGelapBawah=Color(0xF0050912)
 private val KartuHasilGelapBrush=Brush.linearGradient(listOf(
  KartuHasilGelapAtas,KartuHasilGelapTengah,
  KartuHasilGelapBawah))
 private val KartuTerangBrush=Brush.linearGradient(listOf(
  KartuAuroraTerangAtas,KartuAuroraTerangTengah,
  KartuAuroraTerangBawah))
 val KartuHasilTerangAtas=Color(0xE6FFFFFF)
 val KartuHasilTerangTengah=Color(0xE0F6F6FF)
 val KartuHasilTerangBawah=Color(0xE2EAF6FC)
 private val KartuHasilTerangBrush=Brush.linearGradient(listOf(
  KartuHasilTerangAtas,KartuHasilTerangTengah,
  KartuHasilTerangBawah))
 private val PanelGelapBrush=Brush.linearGradient(listOf(
  Color(0xFF0B1220),Color(0xFF08101F),Color(0xFF050914)))
 private val PanelTerangBrush=Brush.linearGradient(listOf(
  Color(0xFFFFFFFF),Color(0xFFF6F6FF),Color(0xFFEAF6FC)))
 private val DockGelapBrush=Brush.linearGradient(listOf(
  KartuAuroraGelapAtas,KartuAuroraGelapTengah,KartuAuroraGelapBawah))
 private val DockTerangBrush=Brush.linearGradient(listOf(
  KartuAuroraTerangAtas,DockTerang.copy(alpha=0.50f),KartuAuroraTerangBawah))
 private val LembarGelapBrush=Brush.linearGradient(listOf(
  Color(0xFF0B1220),Color(0xFF08101F),Color(0xFF050914)))
 private val LembarTerangBrush=Brush.linearGradient(listOf(
  Color(0xFFFFFFFF),Color(0xFFF6F6FF),Color(0xFFEAF6FC)))
 // Token pusat satu sumber v0.22 (optimasi disetujui
 // Mas): SEMUA warna tema di app/feature wajib membaca
 // token SkyGlass ini, tanpa Color(0x...) lokal. Nilai
 // di bawah persis warna pemanggil sebelumnya sehingga
 // pemusatan ini tidak mengubah tampilan selain tema.
 val DiAksenGelap=Color(0xFF06202E)
 val ScrimPanel=Color(0xFF030810)
 val BannerWarnBgTerang=Color(0xFFFFF7E6)
 val BannerWarnTepiTerang=Color(0xFFB45309)
 val SplashVioletGelap=Ungu
 val SplashVioletTerang=Color(0xFF527F78)
 val SplashVioletLembutGelap=Color(0xFF8A9DAB)
 val SplashVioletLembutTerang=Color(0xFF688C88)
 fun splashViolet(gelap:Boolean)=
  if(gelap)SplashVioletGelap else SplashVioletTerang
 fun splashVioletLembut(gelap:Boolean)=
  if(gelap)SplashVioletLembutGelap
  else SplashVioletLembutTerang
 fun splashLatar(gelap:Boolean)=listOf(
  if(gelap)BgDalamGelap else BgGradBTerang,
  if(gelap)LatarGelap else LatarTerang,
  if(gelap)BgGradCGelap else BgGradCTerang)
 val IndikatorGeserGelap=Color(0xFF0E4A5E)
 val IndikatorGeserTerang=Color(0xFFE0F2FE)
 fun indikatorGeser(gelap:Boolean)=
  if(gelap)IndikatorGeserGelap else IndikatorGeserTerang
 val GeserNonaktifGelap=Color(0xFF475569)
 val GeserNonaktifTerang=Color(0xFFD3DAE3)
 fun geserNonaktif(gelap:Boolean)=
  if(gelap)GeserNonaktifGelap else GeserNonaktifTerang
 val NumpadGelapAtas=Color(0xD91A1745)
 val NumpadGelapTengah=Color(0xD9120F33)
 val NumpadGelapBawah=Color(0xD9281E5C)
 val NumpadTerangAtas=BgGradBTerang
 val NumpadTerangTengah=KacaTerang
 val NumpadTerangBawah=Color(0xFFEDF3F1)
 fun numpadLatar(gelap:Boolean)=if(gelap)listOf(
  NumpadGelapAtas,NumpadGelapTengah,NumpadGelapBawah)
  else listOf(NumpadTerangAtas,NumpadTerangTengah,
  NumpadTerangBawah)
 val TombolNumpadTekanGelap=Color(0xFF22487A)
 val TombolNumpadGelap=PanelGelap
 val TombolNumpadSorotGelap=Color(0xFF34464C)
 val WarnTeksDiWarnGelap=Color(0xFF3A2A00)
 val KartuNettoGelap=KartuAuroraGelapAtas
 val KartuNettoTerang=KartuHasilTerangTengah
 fun kartuNetto(gelap:Boolean)=
  if(gelap)KartuNettoGelap else KartuNettoTerang
 val PilDialogGelap=PanelGelap
 val GalatBgGelap=Color(0xFF3A1620)
 val GalatBgTerang=Color(0xFFFEE2E2)
 fun galatBg(gelap:Boolean)=
  if(gelap)GalatBgGelap else GalatBgTerang
 val GalatTeksGelap=Color(0xFFFCA5A5)
 val GalatTeksTerang=Color(0xFF991B1B)
 fun galatTeks(gelap:Boolean)=
  if(gelap)GalatTeksGelap else GalatTeksTerang
 val PermukaanDalamGelap=Color(0xFF102446)
 val PermukaanDalamTerang=Color(0xFFE2EAF6)
 fun permukaanDalam(gelap:Boolean)=
  if(gelap)PermukaanDalamGelap else PermukaanDalamTerang
 val TintaFoto=Color(0xFF0C1628)
 // Celah papan Grid Foto tipis gelap netral pilihan Mas:
 // satu warna untuk celah/pad editor dan ekspor, bukan
 // warna latar mencolok yang membingkai tiap sel.
 val PapanGridNetral=Color(0xFF101318)
 val BidangGridGelap=Color(0xC2141048)
 val BidangGridTerang=Color(0x9EF9F7FF)
 fun bidangGrid(gelap:Boolean)=
  if(gelap)BidangGridGelap else BidangGridTerang
 val BidangGridDalamGelap=TemaTrekGelap
 fun bidangGridDalam(gelap:Boolean)=
  if(gelap)BidangGridDalamGelap else Color.White
 val BahayaGaleriGelap=HapusGelap
 val BahayaGaleriTerang=Color(0xFFBE185D)
 fun bahayaGaleri(gelap:Boolean)=
  if(gelap)BahayaGaleriGelap else BahayaGaleriTerang
 fun permukaanSel(gelap:Boolean)=if(gelap)SelGelap else SelTerang
 fun permukaanKartu(gelap:Boolean,hasil:Boolean=false)=when{
  gelap&&hasil->KartuHasilGelapBrush
  gelap->KartuGelapBrush
  hasil->KartuHasilTerangBrush
  else->KartuTerangBrush}
 fun permukaanPanel(gelap:Boolean)=
  if(gelap)PanelGelapBrush else PanelTerangBrush
 fun permukaanDock(gelap:Boolean)=
  if(gelap)DockGelapBrush else DockTerangBrush
 fun permukaanLembar(gelap:Boolean)=
  if(gelap)LembarGelapBrush else LembarTerangBrush
}

// Bentuk tetap dipakai bersama supaya tidak dialokasikan ulang
// tiap rekomposisi. RoundedCornerShape tidak menyimpan state
// gambar sehingga satu instans aman dipakai banyak permukaan.
private val BentukKapsul=RoundedCornerShape(999.dp)
private val BentukRadiusSel=RoundedCornerShape(SkyGlass.RadiusSel)

// Latar v0.24 midnight/Pearl: gradasi lembut plus
// cahaya sangat samar; kombinasi Aurora kuat dibatalkan Mas.
// Latar diam supaya tidak ada redraw gradasi layar penuh
// tiap frame. Tanpa backdrop blur mahal: kesan kaca
// kartu datang dari gradasi opak pra-blend di SkyGlass.
@Composable fun LatarSkyGlass(gelap:Boolean,modifier:Modifier=Modifier,isi:@Composable BoxScope.()->Unit){
 Box(modifier){
  Canvas(Modifier.fillMaxSize()){
   val w=size.width;val h=size.height
   drawRect(Brush.verticalGradient(
    0f to if(gelap)Color(0xFF151B22) else Color(0xFFF6F5F1),
    0.45f to if(gelap)SkyGlass.LatarGelap else SkyGlass.LatarTerang,
    1f to if(gelap)Color(0xFF344047) else Color(0xFFE2F2F0)))
   // Vignette bawah sangat samar untuk kedalaman tanpa ramai.
   drawRect(Brush.verticalGradient(
    0.62f to Color.Transparent,
    1f to Color.Black.copy(alpha=if(gelap)0.20f else 0.04f)))
  }
  // Aurora v0.237: tanpa blur layar penuh. Gradasi radial
  // diperlebar supaya tetap halus dan Brush dibuat sekali
  // per ukuran lewat drawWithCache, bukan tiap redraw.
  // Cahaya transparan di Gelap dilewati.
  Box(Modifier.fillMaxSize().drawWithCache{
   val w=size.width;val h=size.height
   fun androidx.compose.ui.graphics.drawscope.DrawScope.cahaya(pusat:Offset,radius:Float,warna:Color){
    drawCircle(Brush.radialGradient(
     0f to warna,
     0.55f to warna.copy(alpha=warna.alpha*0.45f),
     1f to Color.Transparent,
     center=pusat,radius=radius),
     radius=radius,center=pusat)}
   onDrawBehind{cahaya(Offset(w*0.02f,h*0.08f),w*0.95f,
    if(gelap)SkyGlass.Ungu.copy(alpha=0.26f)
    else SkyGlass.Ungu.copy(alpha=0.38f))
   // Teal Gelap dikurangi v0.29: latar navy hitam
   // violet preview, bukan teal dominan.
   cahaya(Offset(if(gelap)w*-0.08f else w*1.04f,if(gelap)h*0.42f else h*0.50f),w*0.78f,
    if(gelap)SkyGlass.Cyan.copy(alpha=0.39f)
    else Color(0xFF67B8B0).copy(alpha=0.44f))
   // Cyan kanan atas Gelap preview dan violet kiri
   // tengah Terang preview dari sampel piksel v0.37.
   cahaya(Offset(if(gelap)w*1.02f else w*-0.06f,if(gelap)h*0.06f else h*0.48f),w*0.62f,
    if(gelap)SkyGlass.Cyan.copy(alpha=0.21f)
    else Color(0xFF9AAEAA).copy(alpha=0.40f))
   // Cahaya header v0.38: sampel header preview jauh
   // lebih terang dari render v0.37 kedua tema.
   // v0.40: tepi kanan atas Terang sisa terbesar
   // tabel v0.38 terlalu pucat melawan preview
   // lavender, cahaya header Terang diganti ungu.
   cahaya(Offset(w*0.50f,h*0.01f),w*0.72f,
    if(gelap)SkyGlass.Ungu.copy(alpha=0.30f)
    else SkyGlass.Ungu.copy(alpha=0.10f))
   // v0.41: tepi kanan atas Terang preview lavender
   // #B5BAFC melawan render pucat; Gelap sudah dekat
   // jadi cahaya ini hanya Terang.
   cahaya(Offset(w*0.98f,h*0.03f),w*0.55f,
    if(gelap)Color.Transparent
    else SkyGlass.Ungu.copy(alpha=0.40f))
   cahaya(Offset(w*0.50f,h*1.02f),w*1.05f,
    if(gelap)SkyGlass.Ungu.copy(alpha=0.35f)
    else SkyGlass.Ungu.copy(alpha=0.38f))
   // Magenta aurora preview Opsi C di kanan bawah.
   cahaya(Offset(w*1.05f,h*0.78f),w*0.75f,
    if(gelap)Color(0xFFB7A6A0).copy(alpha=0.24f)
    else Color(0xFFB7A6A0).copy(alpha=0.26f))
   // Aurora lokal v0.29 di belakang kartu Hasil supaya
   // kaca tembus cahaya benar-benar memperlihatkan
   // warna di baliknya; Terang pastel lavender cyan
   // menjaga kontras angka di atasnya.
   cahaya(Offset(w*0.18f,h*0.74f),w*0.72f,
    if(gelap)SkyGlass.Ungu.copy(alpha=0.32f)
    else Color(0xFF8A9DAB).copy(alpha=0.42f))
   // v0.40: tepi kanan tengah Gelap sisa terbesar
   // tabel v0.38 terlalu terang teal melawan preview
   // gelap, cyan lokal kanan diturunkan saja.
   cahaya(Offset(w*0.88f,h*0.66f),w*0.66f,
    if(gelap)Color(0xFF67B8B0).copy(alpha=0.20f)
    else Color(0xFF78BDB4).copy(alpha=0.42f))
  }})
  isi()
 }
}

/*
 * Satu permukaan rounded: clip, fill, dan rim memakai bentuk
 * yang sama. Fill kartu memakai brush bertingkat yang telah
 * diuji pada perangkat; rim kartu memakai satu stroke gradasi
 * perimeter. Tidak ada stroke glow lebar bertumpuk.
 */
/**
 * Highlight tipis tepi atas Preview 1 v0.21: satu garis 1dp
 * di antara kedua sudut atas yang memudar di ujungnya.
 * Digambar sesudah isi supaya tidak tertutup fill, di dalam
 * clip permukaan sehingga tidak keluar bentuk membulat.
 */
fun Modifier.sorotTepiAtasSkyGlass(gelap:Boolean,
 inset:Dp=SkyGlass.RadiusKartu):Modifier=drawWithContent{
 drawContent()
 val r=inset.toPx();val y=1.dp.toPx()
 if(size.width>r*2f){
  val sorot=SkyGlass.sorotTepiAtas(gelap)
  drawLine(Brush.horizontalGradient(listOf(
    sorot.copy(alpha=0f),sorot,sorot.copy(alpha=0f)),
   startX=r,endX=size.width-r),
   Offset(r,y),Offset(size.width-r,y),
   strokeWidth=1.dp.toPx(),cap=StrokeCap.Round)}}

/**
 * True bila warna adalah token tepi kartu Preview 1.
 * Token ini penanda permukaan kartu/panel: permukaanRata
 * menerjemahkannya menjadi tanpa garis keliling plus
 * highlight tepi atas, bukan border. Pemanggil yang memang
 * butuh garis aktif/fokus wajib memakai SkyGlass.tepiAktif
 * atau aksen, bukan token ini.
 */
private fun Modifier.sorotTepiAtasBentuk(gelap:Boolean,
 bentuk:androidx.compose.ui.graphics.Shape):Modifier=drawWithContent{
 drawContent()
 val r=(bentuk as? RoundedCornerShape)?.topStart
  ?.toPx(size,this)?.coerceAtMost(size.width/2f)?:0f
 val y=1.dp.toPx()
 if(size.width>r*2f){
  val sorot=SkyGlass.sorotTepiAtas(gelap)
  drawLine(Brush.horizontalGradient(listOf(
    sorot.copy(alpha=0f),sorot,sorot.copy(alpha=0f)),
   startX=r,endX=size.width-r),
   Offset(r,y),Offset(size.width-r,y),
   strokeWidth=1.dp.toPx(),cap=StrokeCap.Round)}}

private fun tepiKartuPreview1(tepi:Color?):Boolean? =when(tepi){
 SkyGlass.tepiKartu(true)->true
 SkyGlass.tepiKartu(false)->false
 else->null}

fun Modifier.permukaanRata(bentuk:androidx.compose.ui.graphics.Shape,
 isi:Brush,tepi:Color?=null,tepiLebar:Dp=1.dp):Modifier{
 val gelapKartu=tepiKartuPreview1(tepi)
 // Fill kaca tembus cahaya digambar SATU path roundRect
 // di drawBehind, bukan background(): dekomposisi
 // rounded-rect background() mem-blend tint dua kali di
 // persegi dalam (bukti HP v0.17). Satu path tidak bisa
 // ter-blend ganda. Border kaca gradasi bercahaya 1dp
 // digambar path yang sama.
 // Outline bentuk persis: sudut asimetris (lembar
 // sudut atas saja) dan radius kapsul 999dp mengikuti
 // shape, bukan radius topStart untuk semua sudut.
 return clip(bentuk).drawBehind{
   // Path.addOutline belum ada di Compose UI 1.7 BOM
   // 2024.09; uraikan Outline per jenisnya: Rectangle
   // dan Rounded dan Generic semuanya API lama.
   val jalur=Path().apply{
    when(val garis=bentuk.createOutline(
     size,layoutDirection,this@drawBehind)){
     is Outline.Rectangle->addRect(garis.rect)
     is Outline.Rounded->addRoundRect(garis.roundRect)
     is Outline.Generic->addPath(garis.path)}}
   drawPath(jalur,isi)
   if(gelapKartu!=null){
    // v0.80: satu garis perimeter gradasi 1.15dp.
    // Tidak ada stroke lebar 16/8/4dp sehingga tidak terbentuk
    // tiga pita glow yang bertumpuk atau tepi kasar.
    drawPath(jalur,SkyGlass.brushTepiKaca(gelapKartu),
     style=Stroke(width=2.3.dp.toPx()))}}
  .then(when{
   gelapKartu!=null->Modifier.sorotTepiAtasBentuk(gelapKartu,bentuk)
   tepi!=null->Modifier.border(tepiLebar,tepi,bentuk)
   else->Modifier})}
fun Modifier.permukaanRata(radius:Dp,isi:Brush,
 tepi:Color?=null,tepiLebar:Dp=1.dp):Modifier{
 // Permukaan kecil (pil, tombol, opsi radius di bawah 16dp)
 // tetap memakai border token menyatu permukaan; kartu dan
 // panel panjang radius 7dp ke atas tanpa garis keliling.
 val gelapKartu=tepiKartuPreview1(tepi)
 val bentuk=RoundedCornerShape(radius)
 return if(gelapKartu!=null&&radius>=7.dp)
  permukaanRata(bentuk,isi,tepi,tepiLebar)
 else permukaanRata(bentuk,isi,tepi,tepiLebar)}

/**
 * Shadow eksternal kartu dan entry. Urutan parameter pemanggil:
 * kekuatan (opacity puncak), jangkauanDp (radius vertikal),
 * jariFaktor (lebar horizontal), offsetFaktor (akhir plateau radial),
 * blurFaktor (opacity plateau; bukan blur), lalu offsetDp (geser vertikal).
 *
 * v0.80: puncak alpha dan elevasi kartu diturunkan agar
 * bayangan menjadi kedalaman lembut, bukan rim kedua.
 * Argumen pemanggil tetap dipertahankan untuk kompatibilitas.
 * Entry Terang nonaktif: 0.55 / 12.5dp / 0.58 / 0.55 / 0.75;
 * entry aktif memakai kekuatan 0.63.
 * Entry Gelap nonaktif: 0.40 / 2dp / 0.46 / 0.40 / 0.88,
 * bidang=true dan offsetDp=1.5dp; entry aktif memakai kekuatan 0.55.
 *
 * Pada bidang=true, hanya jangkauanDp, kekuatan, dan offsetDp
 * memengaruhi gambar; jariFaktor, offsetFaktor, dan blurFaktor
 * dipertahankan sebagai argumen antarmuka tetapi tidak dipakai cabang itu.
 * Elevasi graphicsLayer, warna bayangan, panel, tombol, layout, dan
 * rumus drawBehind tidak diubah.
 */
fun Modifier.bayanganLembutSkyGlass(gelap:Boolean,
 kekuatan:Float,jangkauanDp:Float=12f,
 jariFaktor:Float=0.50f,offsetFaktor:Float=0.50f,
 blurFaktor:Float=0.85f,bidang:Boolean=false,
 offsetDp:Float=0f):Modifier=drawBehind{
 val jangkauan=jangkauanDp.dp.toPx()
 if(bidang){
  // Entry Gelap v0.58: shadow mengikuti batas bidang
  // sel sebagai persegi membulat berlapis yang hanya
  // menyembul tipis di tepi dan bawah sel. Bukan
  // elips horizontal terpisah di bawah angka.
  val warnaBidang=SkyGlass.bayanganLembut(gelap)
  val puncakBidang=(0.28f*kekuatan).coerceAtMost(1f)
  val lapis=6
  for(i in lapis downTo 1){
   val sebar=jangkauan*i/lapis
   val alpha=puncakBidang*0.30f*(lapis+1-i)/lapis
   drawRoundRect(warnaBidang.copy(alpha=alpha),
    topLeft=Offset(-sebar,-sebar+offsetDp.dp.toPx()),
    size=Size(size.width+sebar*2,size.height+sebar*2),
    cornerRadius=CornerRadius(
     SkyGlass.RadiusSel.toPx()+sebar))}}
 else{
 val jariX=size.width*jariFaktor
 val pusat=Offset(size.width/2f,size.height)
 val warna=SkyGlass.bayanganLembut(gelap)
 val puncak=(0.27f*kekuatan).coerceAtMost(1f)
 val plateau=(puncak*blurFaktor*0.78f).coerceAtMost(1f)
 withTransform({scale(jariX/jangkauan,1f,pusat)}){
  drawCircle(Brush.radialGradient(
   0f to warna.copy(alpha=puncak),
   0.25f to warna.copy(alpha=plateau),
   offsetFaktor to warna.copy(alpha=plateau),
   1f to Color.Transparent,
   center=pusat,radius=jangkauan),
   radius=jangkauan,center=pusat)}}}

/**
 * Panel panjang Preview 1 v0.21 untuk pemanggil baru:
 * gradasi lembut, bayangan halus, highlight tipis tepi
 * atas, tanpa garis keliling. Garis aksen sangat tipis
 * hanya bila aktif. Bayangan mengikuti faktor gerak
 * pemanggil lewat elevasi bila panel sedang bergerak.
 */
fun Modifier.permukaanPanelSkyGlass(gelap:Boolean,radius:Dp,
 isi:Brush,aktif:Boolean=false,elevasi:Dp?=null):Modifier{
 val bentuk=RoundedCornerShape(radius)
 return bayanganLembutSkyGlass(gelap,0.80f,12f)
  .graphicsLayer{
   shadowElevation=(elevasi?:SkyGlass.elevasiKartu(gelap)).toPx()
   shape=bentuk;clip=false
   ambientShadowColor=SkyGlass.bayanganKartu(gelap)
   spotShadowColor=SkyGlass.bayanganKartu(gelap)}
  .permukaanRata(bentuk,isi,
   if(aktif)SkyGlass.tepiAktif(gelap)
   else SkyGlass.tepiKartu(gelap),
   SkyGlass.LebarGarisAktif)}
/**
 * Sel entry v0.52 koreksi Mas border kolom entry
 * tidak sama preview Opsi C. Ukur piksel crop sel
 * yang sama membuktikan preview rim tunggal tepat
 * di tepi sel violet ke cyan dengan pendaran luar
 * lembut dan radius lebih besar. Render v0.51 tepi
 * terluarnya garis solid tepiSel yang menutup rim
 * gradasi dan glow inset 7dp membentuk bingkai
 * kedua di dalam sel. Satu sistem border entry
 * kini rim gradasi brushTepiInput tepat di tepi
 * dan pendaran terpusat di tepi yang separuh
 * luarnya terlihat di luar sel. Tanpa border solid
 * dan tanpa garis sorot terpisah di dalam sel.
 * Aktif rim yang sama lebih tebal dan pendaran
 * lebih kuat. Galat rim warn. Bayangan sel v0.51
 * dan isi sel dan layout tidak diubah.
 */
fun Modifier.permukaanSelCekung(gelap:Boolean,tepi:Color,
 aktif:Boolean=false):Modifier{
 val galat=tepi==SkyGlass.warn(gelap)
 val rim=if(galat)Brush.horizontalGradient(listOf(tepi,tepi))
  else SkyGlass.brushTepiInput(gelap)
 val lebarRim=when{
  galat->1.5.dp
  aktif->1.55.dp
  else->1.15.dp}
 val alphaPendaran=when{
  galat->0.14f
  aktif->0.20f
  else->0.12f}
 val bentuk=BentukRadiusSel
 // Dua tema memakai urutan gambar yang sama: shadow eksternal,
 // fill kaca satu path, lalu satu rim. Cabang sebelumnya hanya
 // mengembalikan shadow untuk Gelap sehingga material dan rim
 // entry Gelap tidak pernah digambar.
 val bayangan=if(gelap)
  bayanganLembutSkyGlass(true,
   if(aktif)0.55f else 0.38f,2.0f,0.46f,0.40f,0.88f,
   bidang=true,offsetDp=1.5f)
 else bayanganLembutSkyGlass(false,
  if(aktif)0.63f else 0.52f,12.5f,0.58f,0.55f,0.75f)
 val elevasi=when{
  aktif->if(gelap)7.dp else 8.dp
  galat->if(gelap)5.dp else 6.dp
  gelap->5.dp
  else->6.dp}
 val warnaBayangan=when{
  aktif->if(gelap)SkyGlass.AuroraSoftMintGelap
   else SkyGlass.AuroraSoftMintTerang
  else->SkyGlass.bayanganKartu(gelap)}
 return bayangan
  .graphicsLayer{
   shadowElevation=elevasi.toPx()
   shape=bentuk
   clip=false
   ambientShadowColor=warnaBayangan
   spotShadowColor=warnaBayangan}
  // Halo tunggal yang lembut, terpusat di perimeter; tidak ada
  // bingkai inset atau beberapa stroke glow yang bertumpuk.
  .drawBehind{
   drawRoundRect(rim,
    cornerRadius=CornerRadius(SkyGlass.RadiusSel.toPx()),
    style=Stroke(width=if(aktif)3.6.dp.toPx() else 2.8.dp.toPx(),
     join=StrokeJoin.Round),
    alpha=alphaPendaran)}
  .permukaanRata(bentuk,SkyGlass.permukaanSel(gelap),null)
  .drawWithContent{
   drawContent()
   val inset=(lebarRim/2).toPx()
   drawRoundRect(rim,
    topLeft=Offset(inset,inset),
    size=Size(size.width-inset*2,size.height-inset*2),
    cornerRadius=CornerRadius(
     (SkyGlass.RadiusSel-lebarRim/2).toPx()),
    style=Stroke(width=lebarRim.toPx(),join=StrokeJoin.Round))}
}
/**
 * Permukaan tombol dock v0.53 satu sistem tombol.
 * Pendaran stroke terpusat di tepi digambar sebelum
 * fill supaya separuh luarnya jadi glow menyebar
 * preview dan separuh dalam tertutup fill. Rim
 * gradasi 1dp tepat di tepi dan sorot atas memudar
 * menggantikan border solid aksen render v0.52.
 * Radius RadiusTombol 13dp terukur preview.
 */
fun Modifier.permukaanTombolDock(gelap:Boolean,
 utama:Boolean,isi:Brush):Modifier{
 val rim=SkyGlass.brushRimTombol(gelap,utama)
 return drawBehind{
   drawRoundRect(rim,
    cornerRadius=CornerRadius(SkyGlass.RadiusTombol.toPx()),
    style=Stroke(width=5.dp.toPx()),
    alpha=if(utama)0.28f else 0.16f)}
  .permukaanRata(SkyGlass.RadiusTombol,isi,null)
  .drawWithContent{
   drawContent()
   val inset=0.5.dp.toPx()
   drawRoundRect(rim,
    topLeft=Offset(inset,inset),
    size=Size(size.width-inset*2,size.height-inset*2),
    cornerRadius=CornerRadius(
     (SkyGlass.RadiusTombol-0.5.dp).toPx()),
    style=Stroke(width=1.dp.toPx()))
   val r=SkyGlass.RadiusTombol.toPx();val y=1.dp.toPx()
   if(size.width>r*2f){
    val sorot=if(utama)Color.White.copy(alpha=0.75f)
     else SkyGlass.sorotTepiAtas(gelap)
    drawLine(Brush.horizontalGradient(listOf(
      sorot.copy(alpha=0f),sorot,sorot.copy(alpha=0f)),
     startX=r,endX=size.width-r),
     Offset(r,y),Offset(size.width-r,y),
     strokeWidth=1.dp.toPx(),cap=StrokeCap.Round)}}}
fun Modifier.permukaanRata(radius:Dp,isi:Color,
 tepi:Color?=null,tepiLebar:Dp=1.dp):Modifier{
 // Sama seperti overload Brush: token tepi kartu pada
 // radius 7dp ke atas berarti panel tanpa garis keliling
 // plus highlight tepi atas, bukan border.
 val gelapKartu=tepiKartuPreview1(tepi)
 val bentuk=RoundedCornerShape(radius)
 return if(gelapKartu!=null&&radius>=7.dp)
  permukaanRata(bentuk,
   Brush.verticalGradient(listOf(isi,isi)),tepi,tepiLebar)
 else clip(bentuk)
  .background(isi,bentuk)
  .then(if(tepi!=null)Modifier.border(tepiLebar,tepi,
    bentuk) else Modifier)}

// Sekat kilatan cahaya v0.236: pengganti rupa garis sekat
// asli di posisi persisnya. Mendatar selebar pemanggil,
// tegak setinggi pemanggil, selalu 1dp dan diam.
@Composable fun SekatKilat(gelap:Boolean,
 modifier:Modifier=Modifier,vertikal:Boolean=false){
 Box(modifier.then(
  if(vertikal)Modifier.width(1.dp) else Modifier.height(1.dp))
  .background(SkyGlass.brushSekatKilat(gelap,vertikal)))}

// Kartu Preview 1 v0.21 pilihan Mas: gradasi diagonal opak
// pra-blend memenuhi seluruh kartu, radius 24 seragam Gelap
// dan Terang, TANPA garis tepi keliling. Kartu dibedakan
// gradasi lembut, bayangan halus (elevasi token SkyGlass,
// dikurangi selama gerak), dan highlight tipis tepi atas
// yang memudar di ujung. Garis aksen sangat tipis hanya
// bila aktif. Tanpa lapisan persegi di dalam.
@Composable fun KartuSkyGlass(gelap:Boolean,modifier:Modifier=Modifier,
 hasil:Boolean=false,padding:PaddingValues=PaddingValues(horizontal=14.dp,vertical=12.dp),
 penuh:Boolean=false,aktif:Boolean=false,sorotDiagonal:Boolean=false,
 isi:@Composable ColumnScope.()->Unit){
 val bentuk=remember(gelap){RoundedCornerShape(SkyGlass.radius(gelap))}
 val faktorBayangan=LocalFaktorBayangan.current
 val densitasKartu=LocalDensity.current
 Box(modifier.then(when{
   hasil&&gelap->Modifier.bayanganLembutSkyGlass(
    true,1.00f,14.5f,0.55f,0.60f,0.78f)
   hasil->Modifier.bayanganLembutSkyGlass(
    false,1.00f,16f,0.58f,0.60f,0.78f)
   gelap->Modifier.bayanganLembutSkyGlass(
    true,0.92f,15.5f,0.55f,0.55f,0.78f)
   else->Modifier.bayanganLembutSkyGlass(
    false,0.98f,14.5f,0.56f,0.60f,0.82f)})
  .graphicsLayer{
   val f=faktorBayangan.value.coerceIn(0f,1f)
   val langkah=if(f>=0.999f)1f else (f*4f).toInt()/4f
   shadowElevation=with(densitasKartu){
    SkyGlass.elevasiKartu(gelap).toPx()}*langkah*langkah
   shape=bentuk;clip=false
   ambientShadowColor=SkyGlass.bayanganKartu(gelap)
   spotShadowColor=SkyGlass.bayanganKartu(gelap)}
  .permukaanRata(bentuk,SkyGlass.permukaanKartu(gelap,hasil),
   if(aktif)SkyGlass.tepiAktif(gelap)
   else SkyGlass.tepiKartu(gelap),
   SkyGlass.LebarGarisAktif)
  .then(if(sorotDiagonal)Modifier.drawBehind{
    // Highlight diagonal header preview Opsi C: bidang
    // kaca terang dari tengah atas menyapu ke kanan,
    // ter-clip bentuk kartu oleh permukaanRata.
    val jalur=Path().apply{
     moveTo(size.width*0.52f,0f);lineTo(size.width,0f)
     lineTo(size.width,size.height);lineTo(size.width*0.38f,size.height)
     close()}
    drawPath(jalur,Brush.linearGradient(listOf(
     Color.White.copy(alpha=if(gelap)0.04f else 0.08f),
     Color(0xFF78BDB4).copy(alpha=if(gelap)0.05f else 0.08f),
     Color.Transparent)))}
   else Modifier)
  .then(if(aktif)Modifier.sorotTepiAtasSkyGlass(gelap)
   else Modifier)){
  Column((if(penuh)Modifier.fillMaxSize() else Modifier).padding(padding),content=isi)
 }
}

/**
 * Lapisan overlay v0.11: alpha+translation graphicsLayer saja,
 * TANPA animasi ukuran. AnimatedVisibility slide menganimasikan
 * ukuran konten sehingga Rincian terkompresi/tumpang tindih di
 * frame gerak run #2 (rincian-t100). Ukuran isi tetap penuh sejak
 * frame pertama; yang bergerak hanya posisi+alpha. Selama exit
 * isi tidak bisa disentuh/difokus (telan + clear semantics).
 */
@Composable fun BoxScope.LapisanGeser(terlihat:Boolean,
 modifier:Modifier=Modifier,geserX:Dp=0.dp,geserY:Dp=0.dp,
 durasiMasuk:Int=280,durasiKeluar:Int=280,penuh:Boolean=false,
 isi:@Composable BoxScope.()->Unit){
 val kurangi=LocalGerakKurangi.current
 // Satu progres pasangan untuk alpha dan geser sekaligus.
 // Pecahan TIDAK dibaca di komposisi: hanya di graphicsLayer
 // (fase gambar) supaya isi overlay tidak direkomposisi tiap frame.
 val pecahan=remember{Animatable(if(terlihat)1f else 0f)}
 LaunchedEffect(terlihat,kurangi){
  if(kurangi)pecahan.snapTo(if(terlihat)1f else 0f)
  else pecahan.animateTo(if(terlihat)1f else 0f,
   pegasKritis(if(terlihat)durasiMasuk else durasiKeluar))}
 val pecahanState=remember{derivedStateOf{pecahan.value}}
 LapisanGeserProgres(terlihat,pecahanState,modifier,geserX,geserY,penuh,isi)}

/**
 * Lapisan dengan progres dari luar supaya pasangan scrim dan panel
 * atau dock dan numpad memakai progres yang sama persis. Isi
 * dibekukan pada komposisi terakhir saat terlihat sehingga tidak
 * bermorfologi dan tidak direkomposisi selama exit. Sentuh
 * ditelan penuh selama exit dan lapisan dilepas sesudah tertutup.
 */
@Composable fun BoxScope.LapisanGeserProgres(terlihat:Boolean,
 pecahan:State<Float>,modifier:Modifier=Modifier,
 geserX:Dp=0.dp,geserY:Dp=0.dp,penuh:Boolean=false,
 isi:@Composable BoxScope.()->Unit){
 val densitas=LocalDensity.current
 var terpasang by remember{mutableStateOf(terlihat)}
 LaunchedEffect(terlihat){
  if(terlihat)terpasang=true
  else snapshotFlow{pecahan.value}.collect{f->
   if(f<=0.001f)terpasang=false}}
 var isiBeku by remember{mutableStateOf(isi)}
 SideEffect{if(terlihat)isiBeku=isi}
 if(terpasang){
  CompositionLocalProvider(LocalFaktorBayangan provides pecahan){
   Box(modifier.then(if(penuh)Modifier.fillMaxSize() else Modifier)
    .graphicsLayer{
     val f=pecahan.value.coerceIn(0f,1f)
     alpha=f
     translationX=with(densitas){geserX.toPx()}*(1f-f)
     translationY=with(densitas){geserY.toPx()}*(1f-f)}
    .drawWithContent{
     if(pecahan.value>0.001f)drawContent()}
    .then(if(terlihat)Modifier else Modifier.clearAndSetSemantics{})){
    IsiStabilBox(isiBeku)
    if(!terlihat)Box(Modifier.matchParentSize().telanGestur())}}}}

/** Telan sentuh lapisan atas (B1): clickable(enabled=false) tidak cukup. */
fun Modifier.telanSentuh():Modifier=
 this.pointerInput(Unit){detectTapGestures{}}
/** Telan juga seretan (sheet/panel) supaya tidak jatuh ke bawah. */
fun Modifier.telanGestur():Modifier=this
 .pointerInput(Unit){detectTapGestures{}}
 .pointerInput(Unit){detectDragGestures{perubahan,_->
  perubahan.consume()}}
/** Telan seretan saja supaya ketuk scrim tetap bisa menutup. */
fun Modifier.telanSeret():Modifier=this
 .pointerInput(Unit){detectDragGestures{perubahan,_->
  perubahan.consume()}}

/**
 * Lipatan band dan blok Akhir Pekan: satu progres pegas
 * menggerakkan tinggi di fase layout dan alpha di graphicsLayer.
 * Isi dibekukan selama exit sehingga tidak menyusut atau
 * bermorfologi dan tidak direkomposisi tiap frame. Tinggi diukur
 * dari isi nyata sehingga font besar tidak terpotong. Sentuh
 * ditelan selama exit dan isi dilepas sesudah tertutup.
 */
@Composable fun LipatanGeser(terlihat:Boolean,pecahan:State<Float>,
 modifier:Modifier=Modifier,isi:@Composable ()->Unit){
 var terpasang by remember{mutableStateOf(terlihat)}
 LaunchedEffect(terlihat){
  if(terlihat)terpasang=true
  else snapshotFlow{pecahan.value}.collect{f->
   if(f<=0.001f)terpasang=false}}
 var isiBeku by remember{mutableStateOf(isi)}
 SideEffect{if(terlihat)isiBeku=isi}
 if(terpasang){
  CompositionLocalProvider(LocalFaktorBayangan provides pecahan){
   Box(modifier.graphicsLayer{
     alpha=pecahan.value.coerceIn(0f,1f)
     clip=true;shape=RectangleShape}
    .layout{measurable,constraints->
     val placeable=measurable.measure(
      constraints.copy(minHeight=0))
     val tinggi=(placeable.height*
      pecahan.value.coerceIn(0f,1f)).toInt()
     layout(placeable.width,tinggi){
      placeable.placeRelative(0,0)}}
    .drawWithContent{
     if(pecahan.value>0.001f)drawContent()}
    .then(if(terlihat)Modifier else Modifier.clearAndSetSemantics{})){
    IsiStabil(isiBeku)
    if(!terlihat)Box(Modifier.matchParentSize().telanGestur())}}}}

/**
 * Skala tekan bersama v5.12: 0,97 tombol / 0,92 numpad, pegas
 * teredam kritis sasaran 220ms, tanpa ripple, mati saat reduced-motion.
 */
@Composable fun Modifier.tekanSkala(
 sumber:MutableInteractionSource,skalaTekan:Float=0.97f):Modifier{
 val ditekan by sumber.collectIsPressedAsState()
 val kurangi=LocalGerakKurangi.current
 val skala=animateFloatAsState(
  if(ditekan&&!kurangi)skalaTekan else 1f,
  if(kurangi)snap() else pegasKritis(220),label="tekan")
 return this.graphicsLayer{scaleX=skala.value;scaleY=skala.value}
}

/**
 * Bidang teks kustom v5.12 (pengganti OutlinedTextField Material 56dp
 * radius 4): tinggi 44/46, radius 8/11, padding px-12, permukaan
 * --surface. Preview 1 v0.21: tanpa garis terang saat tidak
 * fokus (token tepi menyatu permukaan), garis aksen sangat
 * tipis hanya saat fokus.
 */
@Composable fun BidangTeksBallerWorks(
 nilai:String,ubah:(String)->Unit,gelap:Boolean,
 modifier:Modifier=Modifier,placeholder:String="",
 tinggi:Dp=44.dp,radius:Dp=8.dp,ukuranFont:androidx.compose.ui.unit.TextUnit=14.sp,
 tebal:FontWeight=FontWeight.SemiBold,rataTengah:Boolean=false,
 keyboard:KeyboardType=KeyboardType.Text,deskripsi:String="",
 fokusRequester:androidx.compose.ui.focus.FocusRequester?=null,
 onFokusHilang:()->Unit={},
 // Tema C v0.21: pemanggil boleh meminta warna angka dan
 // alas khusus (Toleransi Flexlink putih dominan) tanpa
 // mengubah perilaku bidang lain yang tidak memintanya.
 warnaTeks:Color?=null,warnaAlas:Color?=null){
 var fokus by remember{mutableStateOf(false)}
 val bentuk=remember(radius){RoundedCornerShape(radius)}
 val alas=warnaAlas?:if(gelap)SkyGlass.PermukaanGelap
  else SkyGlass.PermukaanTerang
 Box(modifier.heightIn(min=tinggi)
  .permukaanRata(bentuk,Brush.verticalGradient(listOf(alas,alas)),
   // Alas khusus Tema C tanpa garis tepi saat tidak fokus;
   // garis aksen sangat tipis hanya saat fokus.
   if(fokus)SkyGlass.aksen(gelap)
   else if(warnaAlas!=null)null else SkyGlass.tepi(gelap))
  .padding(horizontal=12.dp)
  .semantics{if(deskripsi.isNotEmpty())contentDescription=deskripsi},
  contentAlignment=if(rataTengah)Alignment.Center else Alignment.CenterStart){
  if(nilai.isEmpty()&&placeholder.isNotEmpty())
   Text(placeholder,color=SkyGlass.redup(gelap),fontSize=ukuranFont,
    lineHeight=ukuranFont*1.4f,fontWeight=FontWeight.Medium,maxLines=2,
    softWrap=true,overflow=TextOverflow.Visible,
    modifier=if(rataTengah)Modifier.fillMaxWidth() else Modifier,
    textAlign=if(rataTengah)TextAlign.Center else TextAlign.Start)
  BasicTextField(nilai,ubah,singleLine=true,
   textStyle=TextStyle(color=warnaTeks?:SkyGlass.teks(gelap),
    fontSize=ukuranFont,
    fontWeight=tebal,fontFamily=FontPlusJakartaSans,
    textAlign=if(rataTengah)TextAlign.Center else TextAlign.Start,
    platformStyle=androidx.compose.ui.text.PlatformTextStyle(
     includeFontPadding=false)),
   keyboardOptions=KeyboardOptions(keyboardType=keyboard),
   cursorBrush=remember(gelap){Brush.verticalGradient(listOf(
    SkyGlass.aksen(gelap),SkyGlass.aksen(gelap)))},
   modifier=Modifier.fillMaxWidth()
    .then(if(fokusRequester!=null)
     Modifier.focusRequester(fokusRequester)
     else Modifier)
    .onFocusChanged{val baru=it.isFocused
     if(fokus&&!baru)onFokusHilang();fokus=baru})}
}

/**
 * Slider kustom v5.12 (pengganti Slider Material 48dp): trek 4dp,
 * kenop 20dp, target 44dp, nilai terkuantisasi steps, seret+ketuk.
 */
@Composable fun SliderBallerWorks(
 nilai:Float,rentang:ClosedFloatingPointRange<Float>,gelap:Boolean,
 modifier:Modifier=Modifier,langkah:Int=0,deskripsi:String="",
 aktif:Boolean=true,onUbah:(Float)->Unit){
 var ukuran by remember{mutableStateOf(IntSize.Zero)}
 // Pecahan aman: nilai/rentang tidak finite atau rentang tidak
 // valid (ujung tidak lebih besar dari awal) tidak boleh menjadi
 // NaN yang merusak layout dan gambar kenop.
 val lebarRentang=rentang.endInclusive-rentang.start
 val rentangSah=lebarRentang.isFinite()&&lebarRentang>0f
 val pecahan=when{
  !rentangSah->0f
  nilai.isNaN()->0f
  nilai==Float.POSITIVE_INFINITY->1f
  nilai==Float.NEGATIVE_INFINITY->0f
  else->((nilai-rentang.start)/lebarRentang).coerceIn(0f,1f)}
 val densitas=LocalDensity.current
 val setengahKenopPx=with(densitas){10.dp.toPx()}
 // Pusat kenop selalu di dalam trek: 10dp dari tepi kiri saat
 // nilai minimum dan 10dp dari tepi kanan saat maksimum.
 val lebarPx=ukuran.width.toFloat()
 val pusatKenopPx=if(lebarPx>0f)setengahKenopPx+pecahan*
  (lebarPx-2f*setengahKenopPx).coerceAtLeast(0f) else 0f
 val pecahanIsi=if(lebarPx>0f)
  (pusatKenopPx/lebarPx).coerceIn(0f,1f) else pecahan
 // Callback/rentang terbaru: handler gestur tidak menangkap
 // closure basi yang bisa mengembalikan setup sebelumnya.
 val ubahTerbaru by rememberUpdatedState(onUbah)
 val rentangTerbaru by rememberUpdatedState(rentang)
 val langkahTerbaru by rememberUpdatedState(langkah)
 val aktifTerbaru by rememberUpdatedState(aktif)
 val setengahKenopTerbaru by rememberUpdatedState(setengahKenopPx)
 fun dariX(x:Float){
  if(ukuran.width<=0||!aktifTerbaru||!x.isFinite())return
  val lebarTerbaru=rentangTerbaru.endInclusive-rentangTerbaru.start
  if(!lebarTerbaru.isFinite()||lebarTerbaru<=0f)return
  // Petakan sentuhan ke pusat kenop yang sama dengan gambar:
  // tepi trek adalah pusat kenop minimum/maksimum.
  val lebarGeser=ukuran.width-2f*setengahKenopTerbaru
  var f=if(lebarGeser>0f)((x-setengahKenopTerbaru)/lebarGeser)
   .coerceIn(0f,1f) else 0f
  if(langkahTerbaru>0)f=kotlin.math.round(f*langkahTerbaru)/langkahTerbaru
  ubahTerbaru(rentangTerbaru.start+f*lebarTerbaru)}
 Box(modifier.heightIn(min=44.dp)
  .onSizeChanged{ukuran=it}
  .semantics{if(deskripsi.isNotEmpty())contentDescription=deskripsi
   stateDescription=if(nilai.isFinite())nilai.toInt().toString()
    else (pecahan*100f).toInt().toString()
   progressBarRangeInfo=if(rentangSah&&nilai.isFinite())
    ProgressBarRangeInfo(nilai,rentang)
    else ProgressBarRangeInfo(pecahan,0f..1f)}
  .pointerInput(Unit){
   detectTapGestures{of->dariX(of.x)}}
  .pointerInput(Unit){
   detectDragGestures(
    onDragStart={of->dariX(of.x)},
    onDrag={perubahan,_->
     perubahan.consume();dariX(perubahan.position.x)})},
  contentAlignment=Alignment.CenterStart){
  val warnaAktif=if(aktif)SkyGlass.aksen(gelap)
   else if(gelap)Color(0xFF155E6B) else Color(0xFFB9A8E8)
  Box(Modifier.fillMaxWidth().height(4.dp)
   .permukaanRata(999.dp,
    if(gelap)Color(0xFF12263F) else Color(0xFFE4EDFB)))
  // Layout115 Gemini: thumb ring aksen, interior gelap, titik putih tengah; trek berakhir sejajar pusat kenop.
  Box(Modifier.fillMaxWidth(pecahanIsi).height(4.dp)
   .permukaanRata(999.dp,warnaAktif))
  Box(Modifier.graphicsLayer{
    translationX=pusatKenopPx-setengahKenopPx}
   .size(20.dp).shadow(1.dp,BentukKapsul)
   .permukaanRata(999.dp,
    SkyGlass.PermukaanGelap,
    if(aktif)warnaAktif else SkyGlass.redup(gelap),3.dp),contentAlignment=Alignment.Center){Box(Modifier.size(7.dp).background(Color.White,BentukKapsul))}}
}

// Saklar Pengaturan v5.12: trek 46x26, kenop 20, geser 20, satu
// progres pegas kritis untuk posisi DAN warna; toggleable Role.Switch (TalkBack
// mengumumkan nyala/mati), ripple ter-clip kapsul target 44x54.
// mint sesudah ubah supaya pemanggil lama posisional
// (Grid Foto) tidak berubah; Pengaturan Tema C memanggil
// dengan argumen bernama mint=true dan ubah={...}.
@Composable fun SaklarBallerWorks(nyala:Boolean,gelap:Boolean,label:String,getar:Boolean=true,ubah:(Boolean)->Unit,mint:Boolean=false){
 val ctx=LocalContext.current
 val kurangi=LocalGerakKurangi.current
 // Satu progres pasangan menggerakkan kenop dan kedua warna.
 val pecahan=animateFloatAsState(if(nyala)1f else 0f,
  if(kurangi)snap() else pegasKritis(280),label="saklar")
 // Warna saklar dibaca di fase gambar saja.
 val sumber=remember{MutableInteractionSource()}
 Box(Modifier.heightIn(min=44.dp).widthIn(min=54.dp)
  .clip(BentukKapsul).tekanSkala(sumber,0.97f)
  .toggleable(nyala,sumber,indication=null,role=Role.Switch){
   getarHalus(ctx,getar);ubah(it)}
  .semantics{contentDescription=label
   stateDescription=if(nyala)"nyala" else "mati"}
  .padding(horizontal=4.dp),
  contentAlignment=Alignment.Center){
  Box(Modifier.width(46.dp).height(26.dp).border(1.dp,(if(gelap)Color(0xFF93A8C7) else Color(0xFF64748B)).copy(alpha=0.55f),BentukKapsul)
   .drawBehind{
    val f=pecahan.value.coerceIn(0f,1f)
    drawRoundRect(androidx.compose.ui.graphics.lerp(
      if(gelap)Color(0xFF3A4656) else Color(0xFFD3DAE3),
      // Tema C v0.21: trek nyala mint khusus Pengaturan.
      if(mint)SkyGlass.saklarMint(gelap)
      else if(gelap)Color(0xFF64748B)else Color(0xFF475569),f),
     cornerRadius=CornerRadius(size.height/2f,size.height/2f))}){
   val densitas=LocalDensity.current
   Box(Modifier.graphicsLayer{
     val f=pecahan.value.coerceIn(0f,1f)
     translationX=with(densitas){(3.dp+20.dp*f).toPx()}
     translationY=with(densitas){3.dp.toPx()}
     // Bayangan kenop dikurangi di tengah gerak.
     shadowElevation=with(densitas){1.dp.toPx()}*
      (1f-0.7f*4f*f*(1f-f))
     shape=BentukKapsul;clip=false}
    .size(20.dp)
    .drawBehind{
     val f=pecahan.value.coerceIn(0f,1f)
     drawRoundRect(androidx.compose.ui.graphics.lerp(
       Color(0xFF71879C),Color.White,f),
      cornerRadius=CornerRadius(size.height/2f,size.height/2f))})}}
}

// Ikon v5.12 digambar ulang persis path SVG aslinya (bukan glyph teks).
@Composable fun IkonGrid(warna:Color,ukuran:Dp=21.dp){
 Canvas(Modifier.size(ukuran)){
  val skala=size.width/24f;val garis=1.6f*skala
  listOf(3.5f to 3.5f,13.5f to 3.5f,3.5f to 13.5f,13.5f to 13.5f).forEach{(x,y)->
   drawRoundRect(warna,Offset(x*skala,y*skala),Size(7f*skala,7f*skala),
    CornerRadius(1.8f*skala,1.8f*skala),style=Stroke(garis,cap=StrokeCap.Round,join=StrokeJoin.Round))}}
}
@Composable fun IkonGir(warna:Color,ukuran:Dp=22.dp){
 val path=remember{PathParser().parsePathString(
  "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.03-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z").toPath()}
 Canvas(Modifier.size(ukuran)){
  val skala=size.width/24f
  with(drawContext.canvas){save();scale(skala,skala);drawPath(path,warna,style=Stroke(1.6f,cap=StrokeCap.Round,join=StrokeJoin.Round));restore()}}
}
@Composable fun IkonChevron(warna:Color,ukuran:Dp=18.dp,kiri:Boolean=false,tebal:Float=1.6f){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val p=Path()
  if(kiri){p.moveTo(15f*s,4.5f*s);p.lineTo(7.5f*s,12f*s);p.lineTo(15f*s,19.5f*s)}
  else{p.moveTo(9f*s,4.5f*s);p.lineTo(16.5f*s,12f*s);p.lineTo(9f*s,19.5f*s)}
  drawPath(p,warna,style=Stroke(tebal*s,cap=StrokeCap.Round,join=StrokeJoin.Round))}}
@Composable fun IkonTutup(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val p=Path()
  p.moveTo(6f*s,6f*s);p.lineTo(18f*s,18f*s);p.moveTo(18f*s,6f*s);p.lineTo(6f*s,18f*s)
  drawPath(p,warna,style=Stroke(1.6f*s,cap=StrokeCap.Round))}}

// Ikon baris Pengaturan Tema C v0.21: satu keluarga garis
// yang sama persis untuk semua baris dan kontrol tema —
// kisi 24, garis 1,9, ujung dan sambungan membulat, tanpa
// isian. Bulan matahari ponsel untuk tema; kalender
// getar toleransi pembaruan info untuk baris lain.
@Composable fun IkonBulan(warna:Color,ukuran:Dp=34.dp){
 val path=remember{PathParser().parsePathString(
  "M20.5 15.2A8.7 8.7 0 1 1 8.8 3.5a7.2 7.2 0 0 0 11.7 11.7z").toPath()}
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f
  with(drawContext.canvas){save();scale(s,s)
   drawPath(path,warna,style=Stroke(1.6f,
    cap=StrokeCap.Round,join=StrokeJoin.Round));restore()}}}
@Composable fun IkonMatahari(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val garis=Stroke(1.6f*s,
   cap=StrokeCap.Round,join=StrokeJoin.Round)
  drawCircle(warna,4.1f*s,Offset(12f*s,12f*s),style=garis)
  listOf(12f to 2.8f,12f to 21.2f,2.8f to 12f,21.2f to 12f,
   5.5f to 5.5f,18.5f to 18.5f,18.5f to 5.5f,5.5f to 18.5f)
   .forEach{(x,y)->
    val dx=x-12f;val dy=y-12f
    val jauh=kotlin.math.sqrt(dx*dx+dy*dy)
    drawLine(warna,
     Offset((12f+dx/jauh*6.4f)*s,(12f+dy/jauh*6.4f)*s),
     Offset(x*s,y*s),strokeWidth=1.6f*s,cap=StrokeCap.Round)}}}
@Composable fun IkonPonsel(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val garis=Stroke(1.6f*s,
   cap=StrokeCap.Round,join=StrokeJoin.Round)
  drawRoundRect(warna,Offset(7f*s,2.6f*s),Size(10f*s,18.8f*s),
   CornerRadius(2.6f*s,2.6f*s),style=garis)
  drawLine(warna,Offset(10.4f*s,18.2f*s),Offset(13.6f*s,18.2f*s),
   strokeWidth=1.6f*s,cap=StrokeCap.Round)}}
@Composable fun IkonKalender(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val garis=Stroke(1.6f*s,
   cap=StrokeCap.Round,join=StrokeJoin.Round)
  drawRoundRect(warna,Offset(3.6f*s,5f*s),Size(16.8f*s,15.4f*s),
   CornerRadius(3f*s,3f*s),style=garis)
  drawLine(warna,Offset(3.6f*s,9.8f*s),Offset(20.4f*s,9.8f*s),
   strokeWidth=1.6f*s,cap=StrokeCap.Round)
  listOf(8f,16f).forEach{x->
   drawLine(warna,Offset(x*s,3.2f*s),Offset(x*s,6.8f*s),
    strokeWidth=1.6f*s,cap=StrokeCap.Round)}
  listOf(8f,12f,16f).forEach{x->
   drawCircle(warna,1.05f*s,Offset(x*s,14.6f*s))}}}
@Composable fun IkonGetar(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;val garis=Stroke(1.6f*s,
   cap=StrokeCap.Round,join=StrokeJoin.Round)
  drawRoundRect(warna,Offset(9.4f*s,4f*s),Size(5.2f*s,16f*s),
   CornerRadius(1.6f*s,1.6f*s),style=garis)
  listOf(5.6f,18.4f).forEach{x->
   drawLine(warna,Offset(x*s,8.4f*s),Offset(x*s,15.6f*s),
    strokeWidth=1.6f*s,cap=StrokeCap.Round)}
  listOf(2.9f,21.1f).forEach{x->
   drawLine(warna,Offset(x*s,10.2f*s),Offset(x*s,13.8f*s),
    strokeWidth=1.6f*s,cap=StrokeCap.Round)}}}
@Composable fun IkonToleransi(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f
  listOf(7f to 15.5f,12f to 8.5f,17f to 13f).forEach{(y,x)->
   drawLine(warna,Offset(3.6f*s,y*s),Offset(20.4f*s,y*s),
    strokeWidth=1.6f*s,cap=StrokeCap.Round)
   drawCircle(warna,2.5f*s,Offset(x*s,y*s),
    style=Stroke(1.6f*s,cap=StrokeCap.Round,
     join=StrokeJoin.Round))}}}
@Composable fun IkonPembaruan(warna:Color,ukuran:Dp=34.dp){
 val path=remember{PathParser().parsePathString(
  "M20.2 12a8.2 8.2 0 1 1-2.4-5.8M20.4 3.4v4.2h-4.2").toPath()}
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f
  with(drawContext.canvas){save();scale(s,s)
   drawPath(path,warna,style=Stroke(1.6f,
    cap=StrokeCap.Round,join=StrokeJoin.Round));restore()}}}
@Composable fun IkonInfo(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f
  drawCircle(warna,8.6f*s,Offset(12f*s,12f*s),
   style=Stroke(1.6f*s,cap=StrokeCap.Round,
    join=StrokeJoin.Round))
  drawCircle(warna,1.15f*s,Offset(12f*s,8.2f*s))
  drawLine(warna,Offset(12f*s,11.4f*s),Offset(12f*s,16.2f*s),
   strokeWidth=1.6f*s,cap=StrokeCap.Round)}}
@Composable fun IkonTema(warna:Color,ukuran:Dp=34.dp){
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f
  drawCircle(warna,8.6f*s,Offset(12f*s,12f*s),
   style=Stroke(1.6f*s,cap=StrokeCap.Round,
    join=StrokeJoin.Round))
  drawArc(warna,90f,180f,true,
   Offset(3.4f*s,3.4f*s),Size(17.2f*s,17.2f*s),
   style=Stroke(1.6f*s,cap=StrokeCap.Round,join=StrokeJoin.Round))}}

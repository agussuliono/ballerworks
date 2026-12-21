package id.ballerworks.coredesignsystem
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.draw.drawWithCache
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
  letterSpacing=0.sp,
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

/** Spec tween kurva v5.12; jadi snap() bila reduced-motion. */
@Composable fun <T> tweenKurva(ms:Int):FiniteAnimationSpec<T> =
 if(LocalGerakKurangi.current)snap() else tween(ms,easing=SkyGlass.Kurva)
@Composable fun durasiGerak(ms:Int):Int=if(LocalGerakKurangi.current)0 else ms

@Composable fun TemaBallerWorks(gelap:Boolean,isi:@Composable ()->Unit){
 val tipografi=remember{tipografiBallerWorks()}
 val ctx=LocalContext.current
 // Reduced-motion sistem dibaca sekali + tiap rekomposisi tema.
 val gerakKurangi=remember{
  try{android.provider.Settings.Global.getFloat(ctx.contentResolver,
   android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f}
  catch(e:Exception){false}}
 // Skema Material mengikuti tema PILIHAN Mas, bukan tema sistem (A6),
 // supaya field/slider/dialog tidak berlawanan dengan layar.
 val skema=remember(gelap){if(gelap)darkColorScheme(
  primary=SkyGlass.Cyan,onPrimary=Color(0xFF06202E),
  secondary=SkyGlass.Lime,background=SkyGlass.LatarGelap,
  surface=Color(0xFF0D1B2E),onSurface=SkyGlass.TeksGelapTema,
  onBackground=SkyGlass.TeksGelapTema,outline=SkyGlass.TepiKuatGelap,
  surfaceVariant=Color(0xFF15243A),onSurfaceVariant=SkyGlass.RedupGelap,
  error=SkyGlass.WarnGelap)
 else lightColorScheme(
  primary=SkyGlass.Ungu,onPrimary=Color.White,
  secondary=SkyGlass.BiruLangit,background=SkyGlass.LatarTerang,
  surface=Color.White,onSurface=SkyGlass.TeksTerang,
  onBackground=SkyGlass.TeksTerang,outline=SkyGlass.TepiTerang,
  surfaceVariant=Color(0xFFE4EDFB),onSurfaceVariant=SkyGlass.RedupTerang,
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

// Token persis v5.12 (style.css :root Gelap / [data-tema=terang] Terang).
object SkyGlass{
 // Gelap G7
 val LatarGelap=Color(0xFF0B1220);val BgDalamGelap=Color(0xFF04121F)
 val BgGradCGelap=Color(0xFF132A12)
 val PermukaanGelap=Color(0xFF0B1626).copy(alpha=0.58f)
 val Permukaan2Gelap=Color(0xFF15243A).copy(alpha=0.62f)
 val KacaGelap=Color(0xFF22D3EE).copy(alpha=0.07f)
 val KacaHasilGelap=Color(0xFF22D3EE).copy(alpha=0.07f)
 val TepiGelap=Color(0xFF22D3EE).copy(alpha=0.16f)
 val TepiKuatGelap=Color(0xFF22D3EE).copy(alpha=0.34f)
 val SorotGelap=Color.White.copy(alpha=0.10f)
 val TeksGelapTema=Color(0xFFF2F6FA);val RedupGelap=Color(0xFF9DB1C7)
 val Cyan=Color(0xFF22D3EE);val Lime=Color(0xFFA3E635);val LimeMuda=Color(0xFFD9F99D)
 val OkGelap=Color(0xFF3ECF8E);val PeriksaGelap=Color(0xFFFF8C1A)
 val DockGelap=Color(0xFF081826);val PadGelap=Color(0xFF03060C).copy(alpha=0.74f)
 val RincianBgGelap=Color(0xFF0C1A28).copy(alpha=0.96f)
 val WarnGelap=Color(0xFFF5B942);val WarnSoftGelap=Color(0xFF2E2410)
 val HasilGelap=Lime
 // Terang Sky Glass
 val LatarTerang=Color(0xFFE8F1FE);val BgGradBTerang=Color(0xFFEDF1FD)
 val BgGradCTerang=Color(0xFFF1E9FB)
 val PermukaanTerang=Color.White.copy(alpha=0.72f)
 val Permukaan2Terang=Color.White.copy(alpha=0.88f)
 val KacaTerang=Color.White.copy(alpha=0.65f)
 val KacaHasilTerang=Color(0xFF7C3AED).copy(alpha=0.08f)
 val TepiTerang=Color(0xFF7C3AED).copy(alpha=0.20f)
 val TepiKartuTerang=Color(0xFF7C3AED).copy(alpha=0.25f)
 val SorotTerang=Color.White.copy(alpha=0.60f)
 val TeksTerang=Color(0xFF0F172A);val RedupTerang=Color(0xFF54678A)
 val Ungu=Color(0xFF7C3AED);val BiruLangit=Color(0xFF0284C7);val HasilTerang=Color(0xFF0369A1)
 val OkTerang=Color(0xFF14713A) // v0.8 kontras >=4.5 (v5.12 15803D=4.41)
 val PeriksaTerang=Color(0xFFC2410C)
 val DockTerang=Color(0xFFE2E8F5)
 val RincianBgTerang=Color(0xFFF4F8FE).copy(alpha=0.97f)
 val WarnTerang=Color(0xFF92400E);val WarnSoftTerang=Color(0xFFFEF3C7)
 // Panel laci v5.12 (.laci-panel)
 val PanelGelap=Color(0xFF0D263A).copy(alpha=0.96f)
 val PanelTerang=Color.White.copy(alpha=0.97f)
 val PanelTeksGelap=Color(0xFFF1F5F9);val PanelTeksTerang=Color(0xFF0F1E35)
 val PanelIkonBgGelap=Color(0xFF143A5C).copy(alpha=0.55f)
 val PanelIkonBgTerang=Color(0xFFEFEAFF)
 val PanelIkonGelap=Color(0xFF7DD3FC);val PanelIkonTerang=Color(0xFF6D28D9)
 // Pil editor/shift v5.12: indikator & Selesai rgba(103,215,232,.88)
 val PilAktif=Color(0xFF67D7E8).copy(alpha=0.88f)
 // Ikon numpad: Gelap persis v5.12; Terang digelapkan agar
 // kontras >=4.5 di atas putih kaca (pink lama 2.23, cyan lama 3.10).
 val HapusGelap=Color(0xFFF472B6);val HapusTerang=Color(0xFFDB2777)
 val TambahGelap=Color(0xFF67E8F9);val TambahTerang=Color(0xFF0E7490)
 // Alias lama
 val KartuGelap=PermukaanGelap;val KartuTerang=Color.White;val TeksGelap=TeksTerang
 // Gerak v5.12: cubic-bezier(0.22,1,0.36,1)
 val Kurva=CubicBezierEasing(0.22f,1f,0.36f,1f)
 // Gerak v5.12: tween cubic-bezier tanpa overshoot, durasi per elemen
 // (band 300+fade 900, indikator/pekan 900, laci 360, sheet 500,
 // numpad/dialog 220, melar 280, tekan 80-110). Pegas v0.9 diganti
 // karena durasinya +-300ms untuk semua + overshoot (audit animasi).
 fun warn(gelap:Boolean)=if(gelap)WarnGelap else WarnTerang
 fun warnSoft(gelap:Boolean)=if(gelap)WarnSoftGelap else WarnSoftTerang
 fun teks(gelap:Boolean)=if(gelap)TeksGelapTema else TeksTerang
 fun redup(gelap:Boolean)=if(gelap)RedupGelap else RedupTerang
 fun aksen(gelap:Boolean)=if(gelap)Cyan else Ungu
 fun aksenKuat(gelap:Boolean)=aksen(gelap)
 fun diAksen(gelap:Boolean)=if(gelap)Color(0xFF06202E) else Color.White
 fun tepi(gelap:Boolean)=if(gelap)TepiGelap else TepiTerang
 fun tepiKartu(gelap:Boolean)=if(gelap)TepiGelap else TepiKartuTerang
 fun radius(gelap:Boolean)=if(gelap)14.dp else 24.dp
 fun hasil(gelap:Boolean)=if(gelap)HasilGelap else HasilTerang
}

// Latar .app-bg v5.12 persis CSS: linear-gradient(160deg, a, b 55%, c)
// + dua glow radial elips 78%x52% di sudut atas kiri/kanan, alpha
// 0,46/0,36 di KEDUA tema, berhenti transparan pada 68% elips.
// (v0.9: lingkaran radius 1,4x lebar menutupi seluruh layar hijau.)
@Composable fun LatarSkyGlass(gelap:Boolean,modifier:Modifier=Modifier,isi:@Composable BoxScope.()->Unit){
 Box(modifier){
  Spacer(Modifier.fillMaxSize().drawWithCache{
   val w=size.width;val h=size.height
   // Arah 160deg CSS: dx=sin160, dy=-cos160 (ke kanan-bawah).
   val dx=0.342f;val dy=0.940f
   val panjang=kotlin.math.abs(w*dx)+kotlin.math.abs(h*dy)
   val cx=w/2f;val cy=h/2f
   val latarBrush=Brush.linearGradient(
    0f to if(gelap)SkyGlass.BgDalamGelap else SkyGlass.LatarTerang,
    0.55f to if(gelap)SkyGlass.LatarGelap else SkyGlass.BgGradBTerang,
    1f to if(gelap)SkyGlass.BgGradCGelap else SkyGlass.BgGradCTerang,
    start=Offset(cx-dx*panjang/2f,cy-dy*panjang/2f),
    end=Offset(cx+dx*panjang/2f,cy+dy*panjang/2f))
   val glowKiri=Brush.radialGradient(
    0f to (if(gelap)SkyGlass.Cyan else SkyGlass.Ungu).copy(alpha=0.46f),
    0.68f to Color.Transparent,center=Offset.Zero,radius=1f)
   val glowKanan=Brush.radialGradient(
    0f to (if(gelap)SkyGlass.Lime else SkyGlass.BiruLangit).copy(alpha=0.36f),
    0.68f to Color.Transparent,center=Offset.Zero,radius=1f)
   val rx=w*0.78f;val ry=h*0.52f
   onDrawBehind{
    drawRect(latarBrush)
    with(drawContext.canvas){
     save();translate(0f,0f);scale(rx,ry)
     drawCircle(glowKiri,radius=1f,center=Offset.Zero)
     restore()
     save();translate(w,0f);scale(rx,ry)
     drawCircle(glowKanan,radius=1f,center=Offset.Zero)
     restore()}
   }
  })
  isi()
 }
}

// Kartu .glass v5.12: tint kaca + tepi 1px + radius 14/24 + sorotan
// inset 0 1px 0. Tanpa sheen (token --glass-sheen alpha 0). Padding
// bawaan 10/13 = px-9 py-3 CSS border-box + border 1 (A9), supaya isi
// berjarak sama dari tepi seperti v5.12.
@Composable fun KartuSkyGlass(gelap:Boolean,modifier:Modifier=Modifier,
 hasil:Boolean=false,padding:PaddingValues=PaddingValues(horizontal=10.dp,vertical=13.dp),
 penuh:Boolean=false,
 isi:@Composable ColumnScope.()->Unit){
 val bentuk=RoundedCornerShape(SkyGlass.radius(gelap))
 val tint=when{
  gelap&&hasil->SkyGlass.KacaHasilGelap
  gelap->SkyGlass.KacaGelap
  hasil->SkyGlass.KacaHasilTerang
  else->SkyGlass.KacaTerang}
 Box(modifier.clip(bentuk).background(tint,bentuk)
  .border(1.dp,SkyGlass.tepiKartu(gelap),bentuk)){
  Box(Modifier.fillMaxWidth().height(1.dp)
   .background(if(gelap)SkyGlass.SorotGelap else SkyGlass.SorotTerang))
  Column((if(penuh)Modifier.fillMaxSize() else Modifier).padding(padding),content=isi)
 }
}

/** Telan sentuh lapisan atas (B1): clickable(enabled=false) tidak cukup. */
fun Modifier.telanSentuh():Modifier=
 this.pointerInput(Unit){detectTapGestures{}}
/** Telan juga seretan (sheet/panel) supaya tidak jatuh ke bawah. */
fun Modifier.telanGestur():Modifier=this
 .pointerInput(Unit){detectTapGestures{}}
 .pointerInput(Unit){detectDragGestures{perubahan,_->
  perubahan.consume()}}

/**
 * Skala tekan bersama v5.12: 0,97 tombol / 0,92 numpad, tween
 * 90-110ms kurva, tanpa ripple, mati saat reduced-motion.
 */
@Composable fun Modifier.tekanSkala(
 sumber:MutableInteractionSource,skalaTekan:Float=0.97f):Modifier{
 val ditekan by sumber.collectIsPressedAsState()
 val kurangi=LocalGerakKurangi.current
 val skala by animateFloatAsState(
  if(ditekan&&!kurangi)skalaTekan else 1f,
  tween(if(ditekan)90 else 110,easing=SkyGlass.Kurva),label="tekan")
 return this.graphicsLayer{scaleX=skala;scaleY=skala}
}

/**
 * Bidang teks kustom v5.12 (pengganti OutlinedTextField Material 56dp
 * radius 4): tinggi 44/46, radius 8/11, padding px-12, permukaan
 * --surface, tepi --border / aksen saat fokus.
 */
@Composable fun BidangTeksBallerWorks(
 nilai:String,ubah:(String)->Unit,gelap:Boolean,
 modifier:Modifier=Modifier,placeholder:String="",
 tinggi:Dp=44.dp,radius:Dp=8.dp,ukuranFont:androidx.compose.ui.unit.TextUnit=14.sp,
 tebal:FontWeight=FontWeight.SemiBold,rataTengah:Boolean=false,
 keyboard:KeyboardType=KeyboardType.Text,deskripsi:String="",
 fokusRequester:androidx.compose.ui.focus.FocusRequester?=null){
 var fokus by remember{mutableStateOf(false)}
 val bentuk=RoundedCornerShape(radius)
 Box(modifier.heightIn(min=tinggi).clip(bentuk)
  .background(if(gelap)SkyGlass.PermukaanGelap else SkyGlass.PermukaanTerang)
  .border(1.dp,if(fokus)SkyGlass.aksen(gelap) else SkyGlass.tepi(gelap),bentuk)
  .padding(horizontal=12.dp)
  .semantics{if(deskripsi.isNotEmpty())contentDescription=deskripsi},
  contentAlignment=if(rataTengah)Alignment.Center else Alignment.CenterStart){
  if(nilai.isEmpty()&&placeholder.isNotEmpty())
   Text(placeholder,color=SkyGlass.redup(gelap),fontSize=ukuranFont,
    lineHeight=ukuranFont*1.4f,fontWeight=FontWeight.Medium,maxLines=1,
    overflow=TextOverflow.Ellipsis,
    modifier=if(rataTengah)Modifier.fillMaxWidth() else Modifier,
    textAlign=if(rataTengah)TextAlign.Center else TextAlign.Start)
  BasicTextField(nilai,ubah,singleLine=true,
   textStyle=TextStyle(color=SkyGlass.teks(gelap),fontSize=ukuranFont,
    fontWeight=tebal,fontFamily=FontPlusJakartaSans,
    textAlign=if(rataTengah)TextAlign.Center else TextAlign.Start,
    platformStyle=androidx.compose.ui.text.PlatformTextStyle(
     includeFontPadding=false)),
   keyboardOptions=KeyboardOptions(keyboardType=keyboard),
   cursorBrush=Brush.verticalGradient(listOf(
    SkyGlass.aksen(gelap),SkyGlass.aksen(gelap))),
   modifier=Modifier.fillMaxWidth()
    .then(if(fokusRequester!=null)
     Modifier.focusRequester(fokusRequester)
     else Modifier)
    .onFocusChanged{fokus=it.isFocused})}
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
 val pecahan=((nilai-rentang.start)/(rentang.endInclusive-rentang.start))
  .coerceIn(0f,1f)
 fun dariX(x:Float){
  if(ukuran.width<=0||!aktif)return
  var f=(x/ukuran.width).coerceIn(0f,1f)
  if(langkah>0)f=kotlin.math.round(f*langkah)/langkah
  onUbah(rentang.start+f*(rentang.endInclusive-rentang.start))}
 Box(modifier.heightIn(min=44.dp)
  .onSizeChanged{ukuran=it}
  .semantics{if(deskripsi.isNotEmpty())contentDescription=deskripsi
   stateDescription=nilai.toInt().toString()}
  .pointerInput(aktif,langkah){
   if(aktif)detectTapGestures{of->dariX(of.x)}}
  .pointerInput(aktif,langkah){
   if(aktif)detectDragGestures{perubahan,_->
    perubahan.consume();dariX(perubahan.position.x)}},
  contentAlignment=Alignment.CenterStart){
  val warnaAktif=SkyGlass.aksen(gelap).copy(alpha=if(aktif)1f else 0.35f)
  Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp))
   .background(if(gelap)Color(0xFF12263F) else Color(0xFFE4EDFB)))
  Box(Modifier.fillMaxWidth(pecahan.coerceAtLeast(0.001f)).height(4.dp)
   .clip(RoundedCornerShape(999.dp)).background(warnaAktif))
  val densitas=LocalDensity.current
  Box(Modifier.graphicsLayer{
    translationX=pecahan*ukuran.width-
     with(densitas){10.dp.toPx()}}
   .size(20.dp).shadow(2.dp,RoundedCornerShape(999.dp))
   .clip(RoundedCornerShape(999.dp)).background(
    if(aktif)warnaAktif else SkyGlass.redup(gelap))
   .border(2.dp,Color.White.copy(alpha=0.9f),RoundedCornerShape(999.dp)))}
}

// Saklar Pengaturan v5.12: trek 46x26, kenop 20, geser 20, 300ms
// kurva untuk posisi DAN warna; toggleable Role.Switch (TalkBack
// mengumumkan nyala/mati), ripple ter-clip kapsul target 44x54.
@Composable fun SaklarBallerWorks(nyala:Boolean,gelap:Boolean,label:String,getar:Boolean=true,ubah:(Boolean)->Unit){
 val ctx=LocalContext.current
 val spec=tweenKurva<Float>(300)
 val pecahan by animateFloatAsState(if(nyala)1f else 0f,spec,label="saklar")
 val warnaTrek by animateColorAsState(
  if(nyala)SkyGlass.aksen(gelap) else Color(0xFF9DB1C7).copy(alpha=0.25f),
  tween(durasiGerak(300),easing=SkyGlass.Kurva),label="trek")
 val warnaKenop by animateColorAsState(
  if(nyala)Color.White else Color(0xFF71879C),
  tween(durasiGerak(300),easing=SkyGlass.Kurva),label="kenop")
 val sumber=remember{MutableInteractionSource()}
 Box(Modifier.heightIn(min=44.dp).widthIn(min=54.dp)
  .clip(RoundedCornerShape(999.dp)).tekanSkala(sumber,0.97f)
  .toggleable(nyala,sumber,indication=null,role=Role.Switch){
   getarHalus(ctx,getar);ubah(it)}
  .semantics{contentDescription=label
   stateDescription=if(nyala)"nyala" else "mati"}
  .padding(horizontal=4.dp),
  contentAlignment=Alignment.Center){
  Box(Modifier.width(46.dp).height(26.dp).clip(RoundedCornerShape(999.dp))
   .background(warnaTrek)){
   val densitas=LocalDensity.current
   Box(Modifier.graphicsLayer{
     translationX=with(densitas){(3.dp+20.dp*pecahan).toPx()}
     translationY=with(densitas){3.dp.toPx()}}
    .size(20.dp).shadow(2.dp,RoundedCornerShape(999.dp))
    .clip(RoundedCornerShape(999.dp)).background(warnaKenop))}}
}

// Ikon v5.12 digambar ulang persis path SVG aslinya (bukan glyph teks).
@Composable fun IkonGrid(warna:Color,ukuran:Dp=21.dp){
 Canvas(Modifier.size(ukuran)){
  val skala=size.width/24f;val garis=2f*skala
  listOf(3.5f to 3.5f,13.5f to 3.5f,3.5f to 13.5f,13.5f to 13.5f).forEach{(x,y)->
   drawRoundRect(warna,Offset(x*skala,y*skala),Size(7f*skala,7f*skala),
    CornerRadius(1.8f*skala,1.8f*skala),style=Stroke(garis,cap=StrokeCap.Round,join=StrokeJoin.Round))}}
}
@Composable fun IkonGir(warna:Color,ukuran:Dp=22.dp){
 val path=remember{PathParser().parsePathString(
  "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.03-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z").toPath()}
 Canvas(Modifier.size(ukuran)){
  val skala=size.width/24f
  with(drawContext.canvas){save();scale(skala,skala);drawPath(path,warna);restore()}}
}
@Composable fun IkonChevron(warna:Color,ukuran:Dp=18.dp,kiri:Boolean=false,tebal:Float=2.6f){
 val p=remember{Path()}
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;p.reset()
  if(kiri){p.moveTo(15f*s,4.5f*s);p.lineTo(7.5f*s,12f*s);p.lineTo(15f*s,19.5f*s)}
  else{p.moveTo(9f*s,4.5f*s);p.lineTo(16.5f*s,12f*s);p.lineTo(9f*s,19.5f*s)}
  drawPath(p,warna,style=Stroke(tebal*s,cap=StrokeCap.Round,join=StrokeJoin.Round))}}
@Composable fun IkonTutup(warna:Color,ukuran:Dp=20.dp){
 val p=remember{Path()}
 Canvas(Modifier.size(ukuran)){
  val s=size.width/24f;p.reset()
  p.moveTo(6f*s,6f*s);p.lineTo(18f*s,18f*s);p.moveTo(18f*s,6f*s);p.lineTo(6f*s,18f*s)
  drawPath(p,warna,style=Stroke(2.2f*s,cap=StrokeCap.Round))}}

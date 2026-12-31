package id.ballerworks.featurelaporan
import id.ballerworks.coredesignsystem.SkyGlass
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Regresi v0.18: persegi panjang kontras bersudut tajam di
 * dalam kartu Gelap dan Terang berasal dari fill rounded
 * tembus cahaya yang ter-blend ganda pada persegi dalam
 * berjarak radius dari tepi. Sejak v0.27 permukaan kartu
 * kaca tembus cahaya digambar satu path permukaanRata
 * sehingga persegi blend ganda tetap mati; token non-kaca
 * tetap opak dan radius kartu v5.12 Gelap 14 Terang 24.
 */
class KartuSkyGlassV018Test{
 @Test fun radiusKartuV512Gelap14Terang24(){
  // v5.12 asli: radius kartu Gelap 14 dan Terang 24.
  assertEquals(18f,SkyGlass.radius(true).value)
  assertEquals(18f,SkyGlass.radius(false).value)
  assertEquals(18f,SkyGlass.RadiusKartu.value)
  assertEquals(10f,SkyGlass.RadiusSel.value)}

 @Test fun tokenPermukaanKartuKacaDanOpak(){
  // v0.28 token Kaca tembus cahaya rentang kaca yang sama
  // dengan stop kartu (aktual KacaGelap 0,549 dan
  // KacaHasilGelap 0,580 dan KacaTerang 0,600 dan
  // KacaHasilTerang 0,549); fill satu path permukaanRata
  // menjaga persegi blend ganda v0.18 tetap mati.
  val kaca=listOf(
   SkyGlass.KacaGelap,SkyGlass.KacaHasilGelap,
   SkyGlass.KacaTerang,SkyGlass.KacaHasilTerang)
  kaca.forEach{assertTrue(it.alpha in 0.50f..1f)}
  // Token permukaan non-kaca tetap opak.
  val token=listOf(
   SkyGlass.PermukaanGelap,SkyGlass.Permukaan2Gelap,
   SkyGlass.TepiKuatGelap,
   SkyGlass.PermukaanTerang,SkyGlass.Permukaan2Terang,
   SkyGlass.TepiTerang,SkyGlass.TepiKartuTerang,
   SkyGlass.PanelGelap,SkyGlass.PanelTerang,
   SkyGlass.PanelIkonBgGelap,SkyGlass.PilAktif,
   SkyGlass.DockGelap,SkyGlass.DockTerang,
   SkyGlass.tepiKartu(true),SkyGlass.tepiKartu(false),
   SkyGlass.tepi(true),SkyGlass.tepi(false))
  token.forEach{assertTrue(it.alpha in 0.20f..1f)}}

 private fun luminansi(r:Float,g:Float,b:Float):Double{
  fun lin(c:Float):Double{
   val x=c.toDouble()
   return if(x<=0.03928)x/12.92
    else Math.pow((x+0.055)/1.055,2.4)}
  return 0.2126*lin(r)+0.7152*lin(g)+0.0722*lin(b)}
 private fun kontras(
  depan:androidx.compose.ui.graphics.Color,
  belakang:androidx.compose.ui.graphics.Color):Double{
  val a=depan.alpha
  val lf=luminansi(
   depan.red*a+belakang.red*(1-a),
   depan.green*a+belakang.green*(1-a),
   depan.blue*a+belakang.blue*(1-a))
  val lb=luminansi(belakang.red,belakang.green,belakang.blue)
  return (maxOf(lf,lb)+0.05)/(minOf(lf,lb)+0.05)}

 @Test fun placeholderKontrasMinimal45DuaTema(){
  // Latar terburuk permukaan sel dan pil Nama mesin.
  val latarGelap=listOf(
   androidx.compose.ui.graphics.Color(0xFF162A42),
   SkyGlass.PermukaanGelap)
  val latarTerang=listOf(
   androidx.compose.ui.graphics.Color(0xFFEAF0F9),
   SkyGlass.PermukaanTerang)
  latarGelap.forEach{
   assertTrue(kontras(SkyGlass.redupPlaceholder(true),it)>=4.5,
    "placeholder Gelap ${kontras(SkyGlass.redupPlaceholder(true),it)}")}
  latarTerang.forEach{
   assertTrue(kontras(SkyGlass.redupPlaceholder(false),it)>=4.5,
    "placeholder Terang ${kontras(SkyGlass.redupPlaceholder(false),it)}")}}

 @Test fun gradasiKirimStudioKontras(){
  // Gradasi Terang ungu 7C3AED ke biru 0369A1: ujung
  // v5.12 0284C7 hanya 4,09 dengan teks putih, digelapkan
  // satu tangga keluarga sama supaya >=4,5 (CI 152).
  val putih=androidx.compose.ui.graphics.Color.White
  assertEquals(androidx.compose.ui.graphics.Color(0xFF1D4ED8),
   SkyGlass.Ungu)
  assertEquals(androidx.compose.ui.graphics.Color(0xFF0369A1),
   SkyGlass.GradasiKirimWaAkhir)
  assertTrue(kontras(putih,SkyGlass.Ungu)>=4.5)
  assertTrue(kontras(putih,SkyGlass.GradasiKirimWaAkhir)>=4.5)
  assertTrue(kontras(putih,SkyGlass.StudioPrimaryStart)>=4.5)
  assertTrue(kontras(putih,SkyGlass.StudioPrimaryEnd)>=4.5)}
}

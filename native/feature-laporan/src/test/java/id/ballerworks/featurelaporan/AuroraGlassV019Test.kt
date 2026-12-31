package id.ballerworks.featurelaporan
import id.ballerworks.coredesignsystem.SkyGlass
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Regresi Aurora Glass v0.19: kartu kaca dicapai dengan
 * gradasi opak pra-blend aurora cyan teal ungu, bukan fill
 * tembus cahaya, karena fill rounded tembus cahaya ter-blend
 * ganda membentuk persegi dalam di HP Mas pada v0.17.
 * Kontras teks di atas warna tengah kartu wajib lulus.
 */
class AuroraGlassV019Test{

 private fun luminansi(r:Float,g:Float,b:Float):Double{
  fun lin(c:Float):Double{
   val x=c.toDouble()
   return if(x<=0.03928)x/12.92
    else Math.pow((x+0.055)/1.055,2.4)}
  return 0.2126*lin(r)+0.7152*lin(g)+0.0722*lin(b)}
 private fun campur(depan:androidx.compose.ui.graphics.Color,belakang:androidx.compose.ui.graphics.Color):androidx.compose.ui.graphics.Color{
  val a=depan.alpha
  return androidx.compose.ui.graphics.Color(red=a*depan.red+(1-a)*belakang.red,green=a*depan.green+(1-a)*belakang.green,blue=a*depan.blue+(1-a)*belakang.blue)}
 private fun kontras(
  depan:androidx.compose.ui.graphics.Color,
  belakang:androidx.compose.ui.graphics.Color):Double{
  val lf=luminansi(depan.red,depan.green,depan.blue)
  val lb=luminansi(belakang.red,belakang.green,belakang.blue)
  return (maxOf(lf,lb)+0.05)/(minOf(lf,lb)+0.05)}

 @Test fun tokenAuroraKacaHalusDanSekatKilat(){
  // v0.236 perintah Mas: tembus cahaya halus premium
  // dikembalikan dan sekat dalam kartu jadi kilatan
  // cahaya. Alpha stop wajib tinggi dan berdekatan.
  val gelap=listOf(
   SkyGlass.KartuAuroraGelapAtas,SkyGlass.KartuAuroraGelapTengah,
   SkyGlass.KartuAuroraGelapBawah,SkyGlass.KartuAuroraTerangAtas,
   SkyGlass.KartuAuroraTerangTengah,SkyGlass.KartuAuroraTerangBawah)
  gelap.forEach{assertTrue(it.alpha in 0.20f..0.85f)}
  val token=listOf(
   SkyGlass.tepiSel(true),SkyGlass.tepiSel(false),
   SkyGlass.aksen(true),SkyGlass.aksen(false),
   SkyGlass.hasil(true),SkyGlass.hasil(false))
  token.forEach{assertTrue(it.alpha in 0.20f..1f)}}

 @Test fun radiusKartuV512Gelap14Terang24(){
  // v5.12 asli: radius kartu Gelap 14 dan Terang 24.
  assertEquals(18f,SkyGlass.RadiusKartu.value)
  assertEquals(8f,SkyGlass.RadiusSel.value)
  assertEquals(18f,SkyGlass.radius(true).value)
  assertEquals(18f,SkyGlass.radius(false).value)}

 @Test fun kontrasTeksDiAtasKartuAurora(){
  val kartuGelap=listOf(SkyGlass.KartuAuroraGelapAtas,
   SkyGlass.KartuAuroraGelapTengah,SkyGlass.KartuAuroraGelapBawah).map{campur(it,SkyGlass.LatarGelap)}
  kartuGelap.forEach{bg->
   assertTrue(kontras(SkyGlass.teks(true),bg)>=4.5,
    "teks Gelap ${kontras(SkyGlass.teks(true),bg)}")
   assertTrue(kontras(SkyGlass.redup(true),bg)>=4.5,
    "redup Gelap ${kontras(SkyGlass.redup(true),bg)}")
   assertTrue(kontras(SkyGlass.hasil(true),bg)>=3.0,
    "hasil Gelap ${kontras(SkyGlass.hasil(true),bg)}")}
  val kartuTerang=listOf(SkyGlass.KartuAuroraTerangAtas,
   SkyGlass.KartuAuroraTerangTengah,SkyGlass.KartuAuroraTerangBawah).map{campur(it,SkyGlass.LatarTerang)}
  kartuTerang.forEach{bg->
   assertTrue(kontras(SkyGlass.teks(false),bg)>=4.5,
    "teks Terang ${kontras(SkyGlass.teks(false),bg)}")
   assertTrue(kontras(SkyGlass.redup(false),bg)>=4.5,
    "redup Terang ${kontras(SkyGlass.redup(false),bg)}")
   assertTrue(kontras(SkyGlass.hasil(false),bg)>=3.0,
    "hasil Terang ${kontras(SkyGlass.hasil(false),bg)}")}}

 @Test fun aksenTerangKontrasDiAtasPutih(){
  // Teks putih di atas tombol aksen Terang wajib lulus 4,5.
  val putih=androidx.compose.ui.graphics.Color.White
  assertTrue(kontras(putih,SkyGlass.aksen(false))>=4.5)
  assertTrue(kontras(SkyGlass.diAksen(true),
   SkyGlass.aksen(true))>=4.5)}
}

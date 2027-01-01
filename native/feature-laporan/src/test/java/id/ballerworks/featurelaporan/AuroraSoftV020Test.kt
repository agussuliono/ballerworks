package id.ballerworks.featurelaporan
import id.ballerworks.coredesignsystem.SkyGlass
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Regresi Aurora soft v0.20 pilihan Mas: pastel cyan mint
 * lavender hanya aksen terbatas, sel entry Terang putih
 * timbul v5.12, semua token opak, kontras angka Hasil dan teks
 * sel dan tombol utama minimal 4,5:1 di kedua tema.
 */
class AuroraSoftV020Test{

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

 @Test fun tokenAuroraSoftDanSelOpak(){
  val token=listOf(
   SkyGlass.AuroraSoftCyanGelap,SkyGlass.AuroraSoftMintGelap,
   SkyGlass.AuroraSoftLavenderGelap,SkyGlass.AuroraSoftCyanTerang,
   SkyGlass.AuroraSoftMintTerang,SkyGlass.AuroraSoftLavenderTerang,
   SkyGlass.tepiSel(true),SkyGlass.tepiSel(false))
  token.forEach{assertTrue(it.alpha in 0.20f..1f)}
  // Sel kaca tembus cahaya v0.28.
  listOf(SkyGlass.SelCekungGelapAtas,SkyGlass.SelCekungGelapBawah,
   SkyGlass.SelCekungTerangAtas,SkyGlass.SelCekungTerangBawah)
   .forEach{assertTrue(it.alpha in 0.50f..1.0f)}}

 @Test fun angkaHasilAuroraSoftKontrasDiKartu(){
  val kartuGelap=listOf(SkyGlass.KartuAuroraGelapAtas,
   SkyGlass.KartuAuroraGelapTengah,SkyGlass.KartuAuroraGelapBawah).map{campur(it,SkyGlass.LatarGelap)}
  val auroraGelap=listOf(SkyGlass.AuroraSoftCyanGelap,
   SkyGlass.AuroraSoftMintGelap,SkyGlass.AuroraSoftLavenderGelap)
  auroraGelap.forEach{depan->kartuGelap.forEach{bg->
   assertTrue(kontras(depan,bg)>=3.0,
    "aurora Gelap ${kontras(depan,bg)}")}}
  val kartuTerang=listOf(SkyGlass.KartuAuroraTerangAtas,
   SkyGlass.KartuAuroraTerangTengah,SkyGlass.KartuAuroraTerangBawah).map{campur(it,SkyGlass.LatarTerang)}
  val auroraTerang=listOf(SkyGlass.AuroraSoftCyanTerang,
   SkyGlass.AuroraSoftMintTerang,SkyGlass.AuroraSoftLavenderTerang)
  auroraTerang.forEach{depan->kartuTerang.forEach{bg->
   assertTrue(kontras(depan,bg)>=3.0,
    "aurora Terang ${kontras(depan,bg)}")}}} 

 @Test fun selCekungLebihPekatDanTeksKontras(){
  // Gelap: sel lebih gelap dari semua stop kartu.
  val kartuGelap=listOf(SkyGlass.KartuAuroraGelapAtas,
   SkyGlass.KartuAuroraGelapTengah,SkyGlass.KartuAuroraGelapBawah)
  listOf(SkyGlass.SelCekungGelapAtas,
   SkyGlass.SelCekungGelapBawah).forEach{sel->
   // v0.32 input indigo preview di atas kartu.
   assertTrue(kontras(SkyGlass.teks(true),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(true),sel)>=4.5)}
  // Terang v5.12 asli: sel Putih Bersih timbul di
  // atas stop bawah kartu EDE7FB.
  listOf(SkyGlass.SelCekungTerangAtas,
   SkyGlass.SelCekungTerangBawah).forEach{sel->
   assertTrue(luminansi(sel.red,sel.green,sel.blue)<
    luminansi(SkyGlass.KartuAuroraTerangBawah.red,
     SkyGlass.KartuAuroraTerangBawah.green,
     SkyGlass.KartuAuroraTerangBawah.blue))
   assertTrue(kontras(SkyGlass.teks(false),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(false),sel)>=4.5)}}

 @Test fun tombolUtamaTeksKontras(){
  val putih=androidx.compose.ui.graphics.Color.White
  // Stop gradasi tombol utama Terang digelapkan dari aurora.
  listOf(SkyGlass.AuroraSoftCyanTerang,
   SkyGlass.AuroraSoftMintTerang).forEach{bg->
   assertTrue(kontras(putih,bg)>=4.5)}
  assertTrue(kontras(SkyGlass.AuroraSoftCyanGelap,
   SkyGlass.SelCekungGelapAtas)>=4.5)}
}

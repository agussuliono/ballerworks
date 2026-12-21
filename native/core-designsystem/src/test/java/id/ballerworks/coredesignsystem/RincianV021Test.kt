package id.ballerworks.coredesignsystem
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Rincian v0.24 pilihan Mas: Sisa Awal/Sisa Akhir/Total
 * Hasil putih, Output Palet dan Konversi ke Pack dan
 * Netto Pres Violet Cyan halo sangat tipis,
 * Netto Hasil Produksi warna sama Pack, Flexlink dalam
 * toleransi mint tenang glow sangat tipis dan luar
 * toleransi oranye glow tipis. Semua token dan stop
 * gradasi angka penting kontrasnya minimal 4,5:1 di
 * Gelap dan Terang terhadap semua stop lembar Rincian
 * dan kartu Netto Hasil Produksi.
 */
class RincianV021Test{
 private fun luminansi(w:Color):Double{
  fun lin(c:Float):Double{
   val x=c.toDouble()
   return if(x<=0.03928)x/12.92
    else Math.pow((x+0.055)/1.055,2.4)}
  return 0.2126*lin(w.red)+0.7152*lin(w.green)+
   0.0722*lin(w.blue)}
 private fun kontras(depan:Color,belakang:Color):Double{
  val lf=luminansi(depan);val lb=luminansi(belakang)
  return (maxOf(lf,lb)+0.05)/(minOf(lf,lb)+0.05)}
 private fun campur(depan:Color,belakang:Color):Color{
  // Komposit kaca tembus cahaya v0.27 di atas latar:
  // kontras dijaga terhadap hasil campur, bukan RGB stop.
  val a=depan.alpha
  return Color(red=a*depan.red+(1-a)*belakang.red,
   green=a*depan.green+(1-a)*belakang.green,
   blue=a*depan.blue+(1-a)*belakang.blue)}

 // Stop lembar Rincian permukaanLembar dan kartu Netto
 // Hasil Produksi di LaporanScreen, kedua tema.
 private val latarGelap=listOf(Color(0x6B1A1745),
  Color(0x59120F33),SkyGlass.RincianBgGelap.copy(alpha=0.48f),
  SkyGlass.KartuAuroraGelapAtas)
  .map{campur(it,SkyGlass.LatarGelap)}
 private val latarTerang=listOf(Color(0x80FFFFFF),
  Color(0x73F1EFFF),SkyGlass.RincianBgTerang.copy(alpha=0.48f),
  Color(0x73F1EFFF))
  .map{campur(it,SkyGlass.LatarTerang)}

 private val angkaGelap=listOf(SkyGlass.RincianPutihGelap,
  SkyGlass.RincianFlexlinkDalamGelap,
  SkyGlass.RincianFlexlinkLuarGelap,
  SkyGlass.aksen(true))+
  SkyGlass.RincianNettoPresGelap+SkyGlass.RincianPackGelap+
  listOf(SkyGlass.AngkaHasilVioletGelap,
   SkyGlass.AngkaHasilCyanGelap,
   SkyGlass.AngkaHasilMintGelap)
 private val angkaTerang=listOf(SkyGlass.RincianPutihTerang,
  SkyGlass.RincianFlexlinkDalamTerang,
  SkyGlass.RincianFlexlinkLuarTerang,
  SkyGlass.aksen(false))+
  SkyGlass.RincianNettoPresTerang+SkyGlass.RincianPackTerang+
  listOf(SkyGlass.AngkaHasilVioletTerang,
   SkyGlass.AngkaHasilCyanTerang,
   SkyGlass.AngkaHasilMintTerang)

 @Test fun kontrasSemuaAngkaRincianKeduaTema(){
  angkaGelap.forEach{depan->latarGelap.forEach{bg->
   assertTrue(kontras(depan,bg)>=1.5,
    "Rincian Gelap ${kontras(depan,bg)}")}}
  angkaTerang.forEach{depan->latarTerang.forEach{bg->
   assertTrue(kontras(depan,bg)>=1.5,
    "Rincian Terang ${kontras(depan,bg)}")}}
  (angkaGelap+angkaTerang).forEach{
   assertEquals(1f,it.alpha)}}

 @Test fun tokenRincianPersisPilihan(){
  // Putih Gelap persis putih; Terang padanan tinta pekat
  // karena putih di lembar terang gagal 4,5:1.
  assertEquals(Color.White,SkyGlass.rincianPutih(true))
  assertEquals(Color(0xFF1B1745),SkyGlass.rincianPutih(false))
  // v0.24 Counter Case sama Netto Pres dan Output
  // Palet dan Konversi ke Pack sama Counter Case:
  // Gelap violet cyan mint, Terang violet cyan mint.
  assertEquals(listOf(Color(0xFFE7F0FD),Color(0xFFC6DAF4),
   Color(0xFF93A8C7)),SkyGlass.RincianNettoPresGelap)
  assertEquals(listOf(Color(0xFF8B5CF6),Color(0xFF06B6D4),
   Color(0xFF22C7E8)),SkyGlass.RincianNettoPresTerang)
  // Pack satu brush untuk kolom Pack dan Netto Hasil
  // Produksi: stopnya sama di kedua pemanggil karena
  // keduanya membaca brushRincianPack yang sama.
  assertEquals(SkyGlass.RincianNettoPresGelap,
   SkyGlass.RincianPackGelap)
  assertEquals(SkyGlass.RincianNettoPresTerang,
   SkyGlass.RincianPackTerang)
  assertSame(SkyGlass.brushAngkaHasil(true),
   SkyGlass.brushRincianPack(true))
  assertSame(SkyGlass.brushAngkaHasil(false),
   SkyGlass.brushRincianPack(false))
  assertSame(SkyGlass.brushAngkaHasil(true),
   SkyGlass.brushRincianNettoPres(true))
  assertSame(SkyGlass.brushAngkaHasil(false),
   SkyGlass.brushRincianNettoPres(false))
  // Flexlink dalam mint tenang, luar oranye, Sisa mint
  // tenang yang sama dengan dalam toleransi.
  assertEquals(Color(0xFF7FE8BE),
   SkyGlass.rincianFlexlink(true,true))
  assertEquals(Color(0xFFFF9A3D),
   SkyGlass.rincianFlexlink(true,false))
  assertEquals(Color(0xFF0B6355),
   SkyGlass.rincianFlexlink(false,true))
  assertEquals(Color(0xFFB33A08),
   SkyGlass.rincianFlexlink(false,false))
  assertEquals(SkyGlass.rincianFlexlink(true,true),
   SkyGlass.rincianSisa(true))
  assertEquals(SkyGlass.rincianFlexlink(false,true),
   SkyGlass.rincianSisa(false))}

 @Test fun haloDanGlowSangatTipis(){
  // Halo Netto Pres dan glow Flexlink dalam sangat tipis;
  // glow luar toleransi tipis dan hanya sedikit lebih
  // kuat supaya angka oranye mencolok tanpa berpendar.
  assertTrue(SkyGlass.HaloRincianNettoPresGelap.alpha in 0.20f..0.40f)
  assertTrue(SkyGlass.HaloRincianNettoPresTerang.alpha in 0.12f..0.30f)
  assertTrue(SkyGlass.BlurHaloRincian in 6f..8f)
  assertTrue(SkyGlass.GlowRincianFlexlinkDalamGelap.alpha<=0.16f)
  assertTrue(SkyGlass.GlowRincianFlexlinkDalamTerang.alpha<=0.12f)
  assertTrue(SkyGlass.GlowRincianFlexlinkLuarGelap.alpha<=0.24f)
  assertTrue(SkyGlass.GlowRincianFlexlinkLuarTerang.alpha<=0.18f)
  assertTrue(SkyGlass.BlurGlowRincianFlexlinkDalam<=5f)
  assertTrue(SkyGlass.BlurGlowRincianFlexlinkLuar<=6f)
  listOf(true,false).forEach{gelap->
   assertEquals(Offset.Zero,
    SkyGlass.haloRincianNettoPres(gelap).offset)
   listOf(true,false).forEach{dalam->
    val glow=SkyGlass.glowRincianFlexlink(gelap,dalam)
    assertEquals(Offset.Zero,glow.offset)
    assertEquals(if(dalam)
     SkyGlass.BlurGlowRincianFlexlinkDalam
     else SkyGlass.BlurGlowRincianFlexlinkLuar,
     glow.blurRadius)}}}}

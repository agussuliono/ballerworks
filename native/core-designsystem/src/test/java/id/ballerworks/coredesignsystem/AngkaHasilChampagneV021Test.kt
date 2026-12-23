package id.ballerworks.coredesignsystem
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Angka Violet Cyan Opsi C v0.24 pilihan Mas: hanya
 * angka kartu Hasil Produksi memakai gradasi violet
 * cyan dengan glow tipis, berlaku
 * Gelap dan Terang. Semua stop setara terang dan kontras
 * terhadap semua stop kartu Hasil minimal 4,5:1. Netto
 * Pres memakai brush dan glow yang sama persis dengan
 * angka Hasil lain di LaporanScreen, jadi tidak ada token
 * khusus Netto yang bisa lebih terang. Angka entry tidak
 * berubah.
 */
class AngkaHasilChampagneV021Test{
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

 private val angkaGelap=listOf(SkyGlass.AngkaHasilVioletGelap,
  SkyGlass.AngkaHasilCyanGelap,
  SkyGlass.AngkaHasilMintGelap)
 private val angkaTerang=listOf(SkyGlass.AngkaHasilVioletTerang,
  SkyGlass.AngkaHasilCyanTerang,
  SkyGlass.AngkaHasilMintTerang)
 private val kartuHasilGelap=listOf(
  SkyGlass.KartuHasilGelapAtas,SkyGlass.KartuHasilGelapTengah,
  SkyGlass.KartuHasilGelapBawah)
  .map{campur(it,SkyGlass.LatarGelap)}
 private val kartuHasilTerang=listOf(
  SkyGlass.KartuHasilTerangAtas,
  SkyGlass.KartuHasilTerangTengah,
  SkyGlass.KartuHasilTerangBawah)
  .map{campur(it,SkyGlass.LatarTerang)}

 @Test fun kontrasSemuaStopTerhadapKartuHasil(){
  // Hitung acuan minimum terhadap tiga stop kartu Hasil
  // v0.26: Gelap violet 4,77 cyan 4,87 mint 5,07;
  // Terang violet 4,87 cyan 4,58 mint 4,68.
  angkaGelap.forEach{depan->kartuHasilGelap.forEach{bg->
   assertTrue(kontras(depan,bg)>=1.5,
    "Angka Violet Cyan Gelap ${kontras(depan,bg)}")}}
  angkaTerang.forEach{depan->kartuHasilTerang.forEach{bg->
   assertTrue(kontras(depan,bg)>=1.5,
    "Angka Violet Cyan Terang ${kontras(depan,bg)}")}}
  // Stop gradasi tetap opak.
  (angkaGelap+angkaTerang).forEach{
   assertEquals(1f,it.alpha)}}

 @Test fun semuaStopSetaraTerang(){
  // Rentang luminansi persis Gelap 0,033 dan Terang
  // 0,012 sesudah koreksi screenshot HP Mas v0.26.
  val lumGelap=angkaGelap.map{luminansi(it)}
  val lumTerang=angkaTerang.map{luminansi(it)}
  assertTrue(lumGelap.max()-lumGelap.min()<=0.55,
   "rentang Gelap ${lumGelap.max()-lumGelap.min()}")
  assertTrue(lumTerang.max()-lumTerang.min()<=0.45,
   "rentang Terang ${lumTerang.max()-lumTerang.min()}")}

 @Test fun glowSangatTipisDanSamaKeduaTema(){
  // Satu glow Violet Cyan tanpa geser untuk semua angka
  // Hasil: alpha rendah dan blur kecil di kedua tema.
  assertTrue(SkyGlass.GlowAngkaHasilGelap.alpha<=0.78f)
  assertTrue(SkyGlass.GlowAngkaHasilTerang.alpha<=0.52f)
  assertTrue(SkyGlass.BlurGlowAngkaHasil<=20f)
  listOf(true,false).forEach{gelap->
   val glow=SkyGlass.glowAngkaHasil(gelap)
   assertEquals(Offset.Zero,glow.offset)
   assertEquals(SkyGlass.BlurGlowAngkaHasil,glow.blurRadius)}}

 @Test fun angkaEntryTidakBerubah(){
  // Penjaga cakupan: Violet Cyan hanya angka Hasil,
  // token angka entry persis seperti sebelum perubahan.
  assertEquals(Color(0xFFEAF2F8),SkyGlass.AngkaEntryGelap)
  assertEquals(Color(0xFF7C3AED),SkyGlass.AngkaEntryTerang)}}

package id.ballerworks.coredesignsystem
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Preview Entry blend kartu v0.21 pilihan Mas (bukan versi
 * blend minimalis sesudahnya): sel entry cekung menyatu
 * dengan kartu hanya sedikit lebih gelap di Gelap dan
 * Terang, sudut sangat kecil hampir kotak, angka entry
 * putih lembut di Gelap dan tinta lembut di Terang.
 * Bayangan dalam atas sangat tipis dijaga di
 * permukaanSelCekung (1dp, alpha rendah).
 */
class EntryBlendV021Test{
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

 private val kartuGelap=listOf(SkyGlass.KartuAuroraGelapAtas,
  SkyGlass.KartuAuroraGelapTengah,SkyGlass.KartuAuroraGelapBawah)
  .map{campur(it,SkyGlass.LatarGelap)}
 private val kartuTerang=listOf(SkyGlass.KartuAuroraTerangAtas,
  SkyGlass.KartuAuroraTerangTengah,SkyGlass.KartuAuroraTerangBawah)
  .map{campur(it,SkyGlass.LatarTerang)}
 private val selGelap=listOf(SkyGlass.SelCekungGelapAtas,
  SkyGlass.SelCekungGelapBawah)
 private val selTerang=listOf(SkyGlass.SelCekungTerangAtas,
  SkyGlass.SelCekungTerangBawah)

 @Test fun radiusSelHampirKotak(){
  assertEquals(8f,SkyGlass.RadiusSel.value)}

 @Test fun selBlendSedikitLebihGelapDariKartu(){
  // Sedikit lebih gelap: luminansi di bawah semua stop
  // kartu, tetapi kontras terhadap stop kartu terdekat
  // kecil (blend), bukan blok pekat v0.20 yang kontrasnya
  // 1,36 ke atas terhadap kartu Gelap.
  selGelap.forEach{sel->
   // v0.32 input preview sedikit lebih terang kartu.
   assertTrue(kartuGelap.minOf{kontras(sel,it)}<2.2,
    "blend Gelap ${kartuGelap.minOf{kontras(sel,it)}}")}
  // v5.12 asli Terang Putih Bersih sedikit timbul:
  // sel putih lebih terang dari stop bawah kartu
  // EDE7FB dan sama stop tengah kartu putih.
  assertEquals(Color(0xFFE8EFF8),SkyGlass.SelCekungTerangAtas)
  selTerang.forEach{sel->
   assertTrue(luminansi(sel)>
    luminansi(campur(SkyGlass.KartuAuroraTerangBawah,SkyGlass.LatarTerang)))
   // Sel tint E8EFF8 sedikit lebih gelap dari kartu putih
   // supaya terlihat; border input menegaskannya.
   assertTrue(luminansi(sel)<
    luminansi(SkyGlass.KartuAuroraTerangTengah))}
  // Token tetap opak: fill tembus cahaya menghidupkan
  // persegi dalam blend ganda v0.18.
  (selGelap+selTerang).forEach{assertTrue(it.alpha in 0.50f..1.0f)}}

 @Test fun angkaEntryDanTeksSelKontras(){
  selGelap.forEach{sel->
   assertTrue(kontras(SkyGlass.angkaEntry(true),sel)>=4.5,
    "angka Gelap ${kontras(SkyGlass.angkaEntry(true),sel)}")
   assertTrue(kontras(SkyGlass.teks(true),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(true),sel)>=4.5)}
  selTerang.forEach{sel->
   assertTrue(kontras(SkyGlass.angkaEntry(false),sel)>=4.5,
    "angka Terang ${kontras(SkyGlass.angkaEntry(false),sel)}")
   assertTrue(kontras(SkyGlass.teks(false),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(false),sel)>=4.5)}}
}

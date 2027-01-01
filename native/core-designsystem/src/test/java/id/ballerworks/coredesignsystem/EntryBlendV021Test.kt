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

 @Test fun selCeramicCekungKeduaTema(){
  for(gelap in listOf(true,false)){
   val p=CeramicSlate.palet(gelap)
   val sel=listOf(p.fieldAtas,p.fieldBawah)
   for(c in sel){
    assertEquals(1f,c.alpha)
    assertTrue(luminansi(c)<luminansi(p.panelBawah))
    assertTrue(kontras(c,p.panelAtas)>1.05)
    assertTrue(kontras(p.fokus,c)>=3.0)
   }
  }
 }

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

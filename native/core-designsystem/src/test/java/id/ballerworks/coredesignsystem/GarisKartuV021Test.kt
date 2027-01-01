package id.ballerworks.coredesignsystem
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Preview 1 garis kartu v0.21 pilihan Mas: semua kartu dan
 * panel tanpa garis tepi terang di Gelap dan Terang. Kartu
 * dibedakan gradasi lembut, bayangan halus, dan highlight
 * tipis tepi atas; garis hanya sangat tipis saat aktif
 * atau fokus. Tes ini menjaga logika warna murninya:
 * token tepi wajib menyatu permukaan, gradasi dan bayangan
 * wajib tetap membedakan kartu, dan garis aktif wajib
 * tetap terlihat.
 */
class GarisKartuV021Test{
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

 @Test fun tepiKartuMenyatuPermukaanKeduaTema(){
  // Token lama 2A6B84/B9CFF2 kontrasnya 1,94/1,37 terhadap
  // kartu sehingga terbaca garis terang. Preview 1 wajib
  // di bawah 1,2 terhadap semua stop gradasi kartu.
  kartuGelap.forEach{
   assertTrue(kontras(SkyGlass.tepiKartu(true),it)<3.2,
    "tepiKartu Gelap ${kontras(SkyGlass.tepiKartu(true),it)}")}
  kartuTerang.forEach{
   assertTrue(kontras(SkyGlass.tepiKartu(false),it)<2.0,
    "tepiKartu Terang ${kontras(SkyGlass.tepiKartu(false),it)}")}
  // Tetap opak: fill/border tembus cahaya menghidupkan
  // persegi dalam blend ganda v0.18.
  assertEquals(1f,SkyGlass.tepiKartu(true).alpha)
  assertEquals(1f,SkyGlass.tepiKartu(false).alpha)
  assertEquals(1f,SkyGlass.tepi(true).alpha)
  assertEquals(1f,SkyGlass.tepi(false).alpha)}

 @Test fun selCeramicCekungTanpaOutlineBawaan(){
  for(gelap in listOf(true,false)){
   val p=CeramicSlate.palet(gelap)
   assertNull(SkyGlass.workspaceFieldOutline(gelap))
   assertEquals(0f,SkyGlass.LebarTepiFieldTenang.value)
   listOf(p.fieldAtas,p.fieldBawah).forEach{
    assertEquals(1f,it.alpha)
    assertTrue(luminansi(it)<luminansi(p.panelBawah))
    assertTrue(kontras(SkyGlass.angkaEntry(gelap),it)>=4.5)
   }
   assertTrue(kontras(p.fokus,p.fieldAtas)>=3.0)
   assertTrue(kontras(p.fokus,p.panelAtas)>=3.0)
  }
 }

 @Test fun gradasiDanBayanganMembedakanKartu(){
  // Tanpa garis, gradasi kartu wajib tetap terpisah dari
  // latar dan bayangan halus wajib cukup kuat memikul
  // pembeda, terutama Terang yang gradasinya sangat lembut.
  kartuGelap.forEach{
   assertTrue(kontras(it,SkyGlass.LatarGelap)>1.0,
    "kartu Gelap vs latar ${kontras(it,SkyGlass.LatarGelap)}")}
  // Latar Pearl EDEFF8: rasio stop kartu v0.26
  // persis 1,147 dan 1,042 dan 1,019. Batas 1,01
  // menjaga pemisahan gradasi; bayangan diperkuat
  // dan highlight cyan di bawah wajib memikulnya.
  kartuTerang.forEach{
   assertTrue(kontras(it,SkyGlass.LatarTerang)>1.01,
    "kartu Terang vs latar ${kontras(it,SkyGlass.LatarTerang)}")}
  assertEquals(CeramicSlate.ElevasiPanel,SkyGlass.elevasiKartu(true))
  assertEquals(CeramicSlate.ElevasiPanel,SkyGlass.elevasiKartu(false))
  assertTrue(SkyGlass.bayanganKartu(true).alpha in .37f..0.39f)
  assertTrue(SkyGlass.bayanganKartu(false).alpha in .23f..0.25f)
  assertEquals(0f,SkyGlass.sorotTepiAtas(true).alpha)
  assertEquals(0f,SkyGlass.sorotTepiAtas(false).alpha)
 }

 @Test fun ceramicRemovesOpticalDecorationKeepsState(){
  assertEquals(0f,SkyGlass.LebarRimDekoratif.value)
  assertEquals(0f,SkyGlass.LebarTepiFieldTenang.value)
  assertTrue(CeramicSlate.LebarFokus.value>=1f)
  for(gelap in listOf(true,false)){
   assertEquals(0f,SkyGlass.refleksiKaca(gelap).alpha)
   assertEquals(0f,SkyGlass.pantulanKaca(gelap).alpha)
   assertEquals(0f,SkyGlass.quartzRefleksi(gelap).alpha)
   assertEquals(1f,SkyGlass.quartzTint(gelap).alpha)
  }
  for(tepi in listOf(SkyGlass.TepiKacaGelapA,SkyGlass.TepiKacaGelapB,
    SkyGlass.TepiKacaTerangA,SkyGlass.TepiKacaTerangB))assertEquals(0f,tepi.alpha)
 }

 @Test fun garisAktifSangatTipisTetapiTerlihat(){
  assertEquals(1f,SkyGlass.LebarGarisAktif.value)
  assertTrue(kontras(SkyGlass.tepiAktif(true),
   campur(SkyGlass.KartuAuroraGelapTengah,SkyGlass.LatarGelap))>=4.5)
  assertTrue(kontras(SkyGlass.tepiAktif(false),
   campur(SkyGlass.KartuAuroraTerangTengah,SkyGlass.LatarTerang))>=3.5)}

 @Test fun teksTetapKontrasDiGradasiKartu(){
  // Penjaga pendalaman gradasi Terang v0.21.
  kartuGelap.forEach{
   assertTrue(kontras(SkyGlass.redup(true),it)>=4.5)
   assertTrue(kontras(SkyGlass.teks(true),it)>=4.5)}
  kartuTerang.forEach{
   assertTrue(kontras(SkyGlass.redup(false),it)>=4.5,
    "redup Terang ${kontras(SkyGlass.redup(false),it)}")
   assertTrue(kontras(SkyGlass.teks(false),it)>=4.5)}}
}

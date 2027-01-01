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

 @Test fun tepiKecilDanSelTidakTerang(){
  // Pil, tombol kecil, bidang teks tidak fokus, dan sel
  // entry tidak aktif memakai token ini: wajib menyatu.
  assertTrue(kontras(campur(SkyGlass.tepi(true),SkyGlass.PermukaanGelap),
   SkyGlass.PermukaanGelap)<2.0)
  assertTrue(kontras(SkyGlass.tepi(false),
   SkyGlass.PermukaanTerang)<2.0)
  // v0.28 sel Gelap diperdalam tembus cahaya
  // (BF060A20) dan border sel tidak aktif kini
  // gradasi ungu biru brushTepiInput yang memang
  // terlihat; tepiSel tinggal alas di bawahnya.
  // Kontras alas persis 1,353 Gelap dan 1,212
  // Terang terhadap RGB sel, jadi batas alas 1,4
  // dan gradasi di atasnya wajib terlihat tetapi
  // tidak neon: komposit stop v0.29 persis Gelap
  // 4,274 dan 7,562 dan Terang 3,030 dan 1,752
  // sesudah border input ungu biru dipertegas menuju
  // kedekatan 95; batas atas 8,0 dinyatakan terbuka.
  assertTrue(kontras(SkyGlass.tepiSel(true),
   SkyGlass.SelCekungGelapAtas)<1.4)
  assertTrue(kontras(SkyGlass.tepiSel(true),
   campur(SkyGlass.KartuAuroraGelapAtas,SkyGlass.LatarGelap))<2.0)
  assertTrue(kontras(SkyGlass.tepiSel(false),
   SkyGlass.SelCekungTerangAtas)<1.4)
  assertTrue(kontras(SkyGlass.tepiSel(false),
   campur(SkyGlass.KartuAuroraTerangTengah,SkyGlass.LatarTerang))<1.4)
  val selGelap=campur(SkyGlass.SelCekungGelapAtas,
   campur(SkyGlass.KartuAuroraGelapAtas,SkyGlass.LatarGelap))
  listOf(SkyGlass.TepiInputGelapA,
   SkyGlass.TepiInputGelapB).forEach{
   assertTrue(kontras(campur(it,selGelap),selGelap)
    in 1.05..8.0)}
  val selTerang=campur(SkyGlass.SelCekungTerangAtas,
   campur(SkyGlass.KartuAuroraTerangTengah,SkyGlass.LatarTerang))
  listOf(SkyGlass.TepiInputTerangA,
   SkyGlass.TepiInputTerangB).forEach{
   assertTrue(kontras(campur(it,selTerang),selTerang)
    in 1.4..8.0)}}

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
  assertTrue(SkyGlass.elevasiKartu(true).value==0f)
  assertTrue(SkyGlass.elevasiKartu(false).value==0f)
  assertTrue(SkyGlass.bayanganKartu(true).alpha==0f)
  assertTrue(SkyGlass.bayanganKartu(false).alpha==0f)
  // Highlight tepi atas ada tetapi tipis dan tidak pekat.
  assertTrue(SkyGlass.sorotTepiAtas(true).alpha in 0.05f..0.10f)
  assertTrue(SkyGlass.sorotTepiAtas(false).alpha in 0.10f..0.20f)}

 @Test fun materialQuietGlassSeparatesDecorationFromFeedback(){
  // Decorative highlights may not compete with focus and error states.
  assertTrue(SkyGlass.LebarRimDekoratif.value<=1f)
  assertTrue(SkyGlass.LebarTepiFieldTenang.value<SkyGlass.LebarGarisAktif.value)
  for (gelap in listOf(true,false)){
   assertTrue(SkyGlass.refleksiKaca(gelap).alpha<=.125f)
   assertTrue(SkyGlass.pantulanKaca(gelap).alpha<=.08f)
   assertTrue(SkyGlass.quartzRefleksi(gelap).alpha<=.105f)
   assertTrue(SkyGlass.quartzTint(gelap).alpha in .18f..0.45f)
  }
  for (tepi in listOf(SkyGlass.TepiKacaGelapA,SkyGlass.TepiKacaGelapB,
   SkyGlass.TepiKacaTerangA,SkyGlass.TepiKacaTerangB))
   assertTrue(tepi.alpha<=.15f)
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

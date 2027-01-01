package id.ballerworks.coredesignsystem
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Pengaturan Tema C v0.21 pilihan Mas: satu kartu kaca
 * tanpa garis tepi, ikon baris satu keluarga, kontrol
 * tema geser bulan matahari ponsel, saklar mint, angka
 * Toleransi Flexlink putih dominan, Tentang bawah redup.
 * Tes ini menjaga logika warna tokennya di Gelap dan
 * Terang: semua permukaan opak (tanpa persegi blend
 * ganda), teks dan ikon kontras, kenop geser terbaca
 * dari treknya, dan angka toleransi paling dominan.
 */
class PengaturanTemaCV021Test{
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

 @Test fun tokenTemaCOpakKeduaTema(){
  listOf(true,false).forEach{gelap->
   listOf(SkyGlass.pengaturanIkonBg(gelap),
    SkyGlass.pengaturanIkon(gelap),SkyGlass.temaTrek(gelap),
    SkyGlass.temaKenop(gelap),SkyGlass.saklarMint(gelap),
    SkyGlass.toleransiAngka(gelap),
    SkyGlass.toleransiAlas(gelap)).forEach{
    assertEquals(1f,it.alpha)}}}

 @Test fun ikonBarisKontrasDiChipnya(){
  // Ikon grafis satu keluarga wajib terbaca di alas chip
  // yang sama untuk semua baris, kedua tema.
  assertTrue(kontras(SkyGlass.pengaturanIkon(true),
   SkyGlass.pengaturanIkonBg(true))>=3.0)
  assertTrue(kontras(SkyGlass.pengaturanIkon(false),
   SkyGlass.pengaturanIkonBg(false))>=3.0)}

 @Test fun kontrolGeserTemaTerbaca(){
  // Pilihan aktif di atas kenop: ikon dan label kontras
  // teks; pilihan tidak aktif redup di trek tetap
  // mencapai 4,5:1; kenop terpisah dari trek tanpa
  // garis tepi.
  assertTrue(kontras(SkyGlass.teks(true),
   SkyGlass.temaKenop(true))>=4.5)
  assertTrue(kontras(SkyGlass.teks(false),
   SkyGlass.temaKenop(false))>=4.5)
  assertTrue(kontras(SkyGlass.pengaturanIkon(true),
   SkyGlass.temaKenop(true))>=3.0)
  assertTrue(kontras(SkyGlass.pengaturanIkon(false),
   SkyGlass.temaKenop(false))>=3.0)
  assertTrue(kontras(SkyGlass.redup(true),
   SkyGlass.temaTrek(true))>=4.5)
  assertTrue(kontras(SkyGlass.redup(false),
   SkyGlass.temaTrek(false))>=4.5,
   "redup Terang di trek "+
    kontras(SkyGlass.redup(false),SkyGlass.temaTrek(false)))
  assertTrue(kontras(SkyGlass.temaKenop(true),
   SkyGlass.temaTrek(true))>1.1)
  assertTrue(kontras(SkyGlass.temaKenop(false),
   SkyGlass.temaTrek(false))>1.1)}

 @Test fun saklarMintTerbacaDariKartu(){
  // Trek mint nyala grafis wajib terpisah dari gradasi
  // kartu; Terang mint diperdalam dari pastel Gelap.
  assertTrue(kontras(SkyGlass.saklarMint(true),
   campur(SkyGlass.KartuAuroraGelapTengah,SkyGlass.LatarGelap))>=3.0)
  assertTrue(kontras(SkyGlass.saklarMint(false),
   campur(SkyGlass.KartuAuroraTerangTengah,SkyGlass.LatarTerang))>=2.5)
  assertTrue(luminansi(SkyGlass.saklarMint(false))<
   luminansi(SkyGlass.saklarMint(true)))}

 @Test fun angkaToleransiPutihDominan(){
  // Gelap putih pekat persis; Terang padanan tinta pekat
  // karena putih di alas terang gagal kontras. Keduanya
  // jauh di atas syarat teks besar di alas cekungnya.
  assertEquals(SkyGlass.angkaEntry(true),SkyGlass.toleransiAngka(true))
  for(gelap in listOf(true,false))assertEquals(SkyGlass.pilTemaAktif(gelap),SkyGlass.toleransiAlas(gelap))
  assertTrue(kontras(SkyGlass.toleransiAngka(true),
   SkyGlass.toleransiAlas(true))>=7.0)
  assertTrue(kontras(SkyGlass.toleransiAngka(false),
   SkyGlass.toleransiAlas(false))>=7.0)}

 @Test fun tentangRedupTetapTerbaca(){
  // Tentang di bawah redup, tetapi redup tetap mencapai
  // 4,5:1 di semua stop gradasi kartu kedua tema.
  listOf(SkyGlass.KartuAuroraGelapAtas,
   SkyGlass.KartuAuroraGelapTengah,
   SkyGlass.KartuAuroraGelapBawah)
   .map{campur(it,SkyGlass.LatarGelap)}.forEach{
   assertTrue(kontras(SkyGlass.redup(true),it)>=4.5)}
  listOf(SkyGlass.KartuAuroraTerangAtas,
   SkyGlass.KartuAuroraTerangTengah,
   SkyGlass.KartuAuroraTerangBawah)
   .map{campur(it,SkyGlass.LatarTerang)}.forEach{
   assertTrue(kontras(SkyGlass.redup(false),it)>=4.5,
    "redup Terang ${kontras(SkyGlass.redup(false),it)}")}}
}

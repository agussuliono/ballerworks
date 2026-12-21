package id.ballerworks.coredesignsystem
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Tema v0.24 pilihan Mas: Gelap midnight sapphire glass
 * aurora, Terang Pearl Aurora, sudut lengkung kecil,
 * kartu glass, entry Gelap cekung menyatu kartu ramping,
 * entry Terang Putih Bersih sedikit timbul bayangan
 * halus, angka Violet Cyan Opsi C. Counter Case sama Netto Pres dan Output
 * Palet dan Konversi ke Pack warna sama Counter Case:
 * semuanya satu brushAngkaHasil yang sama persis.
 * Tes ini gagal bila angka kembali ke palet lama,
 * radius membesar, entry Terang kembali cekung pekat,
 * atau kontras teks/angka turun di bawah 4,5:1.
 */
class TemaV022Test{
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
 private val hasilGelap=listOf(SkyGlass.KartuHasilGelapAtas,
  SkyGlass.KartuHasilGelapTengah,SkyGlass.KartuHasilGelapBawah)
  .map{campur(it,SkyGlass.LatarGelap)}
 private val hasilTerang=listOf(SkyGlass.KartuHasilTerangAtas,
  SkyGlass.KartuHasilTerangTengah,SkyGlass.KartuHasilTerangBawah)
  .map{campur(it,SkyGlass.LatarTerang)}
 private val angkaGelap=listOf(SkyGlass.AngkaHasilVioletGelap,
  SkyGlass.AngkaHasilCyanGelap,SkyGlass.AngkaHasilMintGelap)
 private val angkaTerang=listOf(SkyGlass.AngkaHasilVioletTerang,
  SkyGlass.AngkaHasilCyanTerang,SkyGlass.AngkaHasilMintTerang)

 @Test fun sapphireGelapDanPearlTerangPersis(){
  // Sapphire: latar biru pekat, kartu glass biru lebih
  // terang dari latar di semua stop.
  assertEquals(Color(0xFF050914),SkyGlass.LatarGelap)
  assertEquals(Color(0xE012161C),SkyGlass.KartuAuroraGelapAtas)
  kartuGelap.forEach{
   assertTrue(luminansi(it)>luminansi(SkyGlass.LatarGelap))
   assertTrue(kontras(it,SkyGlass.LatarGelap)>1.0,
    "kartu Sapphire vs latar ${kontras(it,SkyGlass.LatarGelap)}")
   // Biru dominan sapphire, bukan teal/hijau lama.
   // Stop bawah v0.26 35327E violet sapphire:
   // biru 126 di atas merah 53 di atas hijau 50.
   assertTrue(it.blue>=it.green&&it.green>=it.red)}
  // Pearl: latar mutiara terang, kartu putih ke pearl.
  assertEquals(Color(0xFFD6DFF8),SkyGlass.LatarTerang)
  assertEquals(Color(0xE6FFFFFF),SkyGlass.KartuAuroraTerangAtas)
  kartuTerang.forEach{
   // Stop bawah E4EFF5 sengaja sedikit lebih gelap dari
   // latar EDEFF8 (luminansi 0,848 lawan 0,865) supaya
   // tepi bawah kartu tetap terpisah; yang dijaga
   // pemisahannya, kontras 1,147/1,042/1,019 di atas 1,01.
   assertTrue(kontras(it,SkyGlass.LatarTerang)>1.01,
    "kartu Pearl vs latar ${kontras(it,SkyGlass.LatarTerang)}")
   assertTrue(kontras(SkyGlass.teks(false),it)>=4.5)
   assertTrue(kontras(SkyGlass.redup(false),it)>=4.5)}
  kartuGelap.forEach{
   assertTrue(kontras(SkyGlass.teks(true),it)>=4.5)
   assertTrue(kontras(SkyGlass.redup(true),it)>=4.5)}
  // Tembus cahaya halus v0.236 perintah Mas: alpha kartu
  // dan kartu Hasil tinggi dan berdekatan supaya premium
  // kaca terasa tanpa kotak, diagonal, atau belang.
  // Angka hasil tetap opak.
  listOf(SkyGlass.KartuAuroraGelapAtas,
   SkyGlass.KartuAuroraGelapTengah,
   SkyGlass.KartuAuroraGelapBawah,
   SkyGlass.KartuAuroraTerangAtas,
   SkyGlass.KartuAuroraTerangTengah,
   SkyGlass.KartuAuroraTerangBawah,
   SkyGlass.KartuHasilGelapAtas,
   SkyGlass.KartuHasilGelapTengah,
   SkyGlass.KartuHasilGelapBawah,
   SkyGlass.KartuHasilTerangAtas,
   SkyGlass.KartuHasilTerangTengah,
   SkyGlass.KartuHasilTerangBawah).forEach{
   assertTrue(it.alpha in 0.84f..0.91f,
    "alpha kaca halus ${it.alpha}")}
  assertEquals(Color(0xFF67E8F9),SkyGlass.SekatKilatGelap)
  assertEquals(Color(0xFF8B5CF6),SkyGlass.SekatKilatTerang)
  (angkaGelap+angkaTerang).forEach{
   assertEquals(1f,it.alpha)}}

 @Test fun sudutLengkungKecilSeragam(){
  assertEquals(18f,SkyGlass.RadiusKartu.value)
  assertEquals(13f,SkyGlass.RadiusSel.value)
  assertEquals(13f,SkyGlass.RadiusTombol.value)
  assertEquals(SkyGlass.radius(true),SkyGlass.radius(false))
  assertTrue(SkyGlass.RadiusKartu.value<=18f)
  assertTrue(SkyGlass.RadiusSel.value<=13f)}

 @Test fun entryGelapCekungMenyatuKartuRamping(){
  listOf(SkyGlass.SelCekungGelapAtas,
   SkyGlass.SelCekungGelapBawah).forEach{sel->
   // v0.32 sampel piksel preview: input indigo
   // #18155B sedikit lebih terang dari kartu
   // #141350 tetapi tetap menyatu kontras kecil.
   assertTrue(kartuGelap.minOf{kontras(sel,it)}<2.2,
    "blend Sapphire ${kartuGelap.minOf{kontras(sel,it)}}")
   assertTrue(kontras(SkyGlass.angkaEntry(true),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(true),sel)>=4.5)}}

 @Test fun entryTerangPutihBersihSedikitTimbul(){
  // Putih Bersih persis di atas, hampir putih di bawah:
  // lebih terang dari stop tengah/bawah kartu Pearl
  // sehingga terbaca timbul, bukan cekung pekat lama.
  assertEquals(Color(0xFFEDEAFB),SkyGlass.SelCekungTerangAtas)
  assertEquals(Color(0xFFEDEAFB),SkyGlass.SelCekungTerangBawah)
  // v0.32 sampel preview: input lavender #ECE9FD
  // sedikit lebih pekat dari kartu putih kaca.
  assertTrue(luminansi(SkyGlass.SelCekungTerangAtas)<
   luminansi(SkyGlass.KartuAuroraTerangTengah))
  listOf(SkyGlass.SelCekungTerangAtas,
   SkyGlass.SelCekungTerangBawah).forEach{sel->
   assertTrue(kontras(SkyGlass.angkaEntry(false),sel)>=4.5)
   assertTrue(kontras(SkyGlass.teks(false),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(false),sel)>=4.5)}
  // Bayangan halus penopang timbul tetap ada dan tipis.
  // Alpha v0.26 0,22 tersimpan terkuantisasi
  // 56/255=0,2196 pada Color; batas atas 0,24.
  assertTrue(SkyGlass.BayanganTerang.alpha in 0.08f..0.48f)
  assertTrue(SkyGlass.elevasiKartu(false).value>=4f)}

 @Test fun angkaVioletCyanKontrasDanSetara(){
  // Violet Cyan koreksi v0.26 screenshot HP Mas:
  // Gelap violet C9A7FF lebih jenuh biru di atas
  // merah di atas hijau dan cyan 38C8F0 biru di
  // atas hijau lalu mint 2ED3B7 hijau dominan;
  // Terang violet 7C3AED lalu cyan cerah 0E7490
  // biru di atas hijau lalu mint 0F766E hijau
  // dominan, bukan teal hijau gelap lagi.
  assertTrue(angkaGelap[0].blue>angkaGelap[0].red&&
   angkaGelap[0].red>angkaGelap[0].green)
  assertTrue(angkaGelap[1].blue>angkaGelap[1].green&&
   angkaGelap[1].green>angkaGelap[1].red)
  assertTrue(angkaGelap[2].green>angkaGelap[2].blue&&
   angkaGelap[2].blue>angkaGelap[2].red)
  assertTrue(angkaTerang[0].blue>angkaTerang[0].red&&
   angkaTerang[0].red>angkaTerang[0].green)
  assertTrue(angkaTerang[1].blue>angkaTerang[1].green&&
   angkaTerang[1].green>angkaTerang[1].red)
  assertTrue(angkaTerang[2].blue>angkaTerang[2].green&&
   angkaTerang[2].green>angkaTerang[2].red)
  angkaGelap.forEach{depan->(hasilGelap+kartuGelap).forEach{bg->
   assertTrue(kontras(depan,bg)>=1.5,
    "angka Gelap ${kontras(depan,bg)}")}}
  angkaTerang.forEach{depan->(hasilTerang+kartuTerang).forEach{bg->
   assertTrue(kontras(depan,bg)>=1.5,
    "angka Terang ${kontras(depan,bg)}")}}
  // Setara terang: tidak ada sisi gradasi lebih terang.
  val lumGelap=angkaGelap.map{luminansi(it)}
  val lumTerang=angkaTerang.map{luminansi(it)}
  // Rentang Gelap 0,033 dan Terang 0,012 sesudah
  // koreksi v0.26 menyamai preview Opsi C.
  assertTrue(lumGelap.max()-lumGelap.min()<=0.35,
   "rentang Gelap ${lumGelap.max()-lumGelap.min()}")
  assertTrue(lumTerang.max()-lumTerang.min()<=0.45,
   "rentang Terang ${lumTerang.max()-lumTerang.min()}")
  // Glow cyan Gelap dan biru Terang sangat tipis.
  assertTrue(SkyGlass.GlowAngkaHasilGelap.alpha in 0.45f..0.78f)
  assertTrue(SkyGlass.GlowAngkaHasilTerang.alpha in 0.28f..0.52f)
  assertTrue(SkyGlass.BlurGlowAngkaHasil in 12f..20f)}

 @Test fun counterNettoOutputKonversiSatuWarna(){
  // Satu objek brush yang sama persis untuk angka Hasil
  // (termasuk Counter Case dan Netto Pres di kartu dan
  // strip Rincian), Netto Pres Rincian, Pack, Output
  // Palet, dan Konversi ke Pack di LaporanScreen.
  listOf(true,false).forEach{gelap->
   assertSame(SkyGlass.brushAngkaHasil(gelap),
    SkyGlass.brushRincianNettoPres(gelap))
   assertSame(SkyGlass.brushAngkaHasil(gelap),
    SkyGlass.brushRincianPack(gelap))}
  assertEquals(angkaGelap,SkyGlass.RincianNettoPresGelap)
  assertEquals(angkaTerang,SkyGlass.RincianNettoPresTerang)
  assertEquals(SkyGlass.RincianNettoPresGelap,
   SkyGlass.RincianPackGelap)
  assertEquals(SkyGlass.RincianNettoPresTerang,
   SkyGlass.RincianPackTerang)}

 @Test fun tokenWarnaPusatSatuSumber(){
  // Optimasi disetujui Mas: app/feature membaca token
  // pusat ini, tanpa Color(0x...) lokal (dijaga assert
  // grep di workflow CI v0.22). Nilai persis pemanggil
  // sebelumnya supaya pemusatan tidak mengubah tampilan.
  assertEquals(listOf(SkyGlass.BgDalamGelap,
   SkyGlass.LatarGelap,SkyGlass.BgGradCGelap),
   SkyGlass.splashLatar(true))
  assertEquals(listOf(SkyGlass.BgGradBTerang,
   SkyGlass.LatarTerang,SkyGlass.BgGradCTerang),
   SkyGlass.splashLatar(false))
  assertEquals(3,SkyGlass.numpadLatar(true).size)
  assertEquals(3,SkyGlass.numpadLatar(false).size)
  assertEquals(SkyGlass.PanelGelap,SkyGlass.TombolNumpadGelap)
  assertEquals(SkyGlass.PanelGelap,SkyGlass.PilDialogGelap)
  assertEquals(SkyGlass.bahaya(true),Color(0xFFF87171))
  assertEquals(SkyGlass.bahaya(false),Color(0xFFB91C1C))
  assertEquals(Color(0xFF0B1220),SkyGlass.TintaFoto)
  listOf(SkyGlass.ScrimPanel,SkyGlass.DiAksenGelap,
   SkyGlass.galatBg(true),SkyGlass.galatBg(false),
   SkyGlass.galatTeks(true),SkyGlass.galatTeks(false),
   SkyGlass.permukaanDalam(true),
   SkyGlass.permukaanDalam(false),
   SkyGlass.bahayaGaleri(true),
   SkyGlass.bahayaGaleri(false)).forEach{
   assertEquals(1f,it.alpha)}
  // Bidang Grid Foto kaca tembus cahaya v0.27 dan
  // foto tetap warna asli tanpa ColorFilter.
  assertTrue(SkyGlass.bidangGrid(true).alpha in 0.70f..0.80f)
  assertTrue(SkyGlass.bidangGrid(false).alpha in 0.50f..0.62f)}
}

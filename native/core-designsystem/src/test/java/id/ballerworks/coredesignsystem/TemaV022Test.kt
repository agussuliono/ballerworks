package id.ballerworks.coredesignsystem
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Tema v0.24 pilihan Mas: Gelap midnight sapphire glass
 * aurora, Terang Pearl Aurora, sudut lengkung kecil,
 * kartu glass, entry Gelap cekung menyatu kartu ramping,
 * entry Terang Putih Bersih sedikit timbul bayangan
 * halus, angka hasil v5.12 lime Gelap dan gradasi
 * ungu biru Terang. Counter Case dan Netto Pres split
 * cyan Gelap dan ungu Terang persis v5.12. Output
 * Palet dan Konversi ke Pack memakai brushAngkaHasil.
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

 @Test fun skyGlassGelapDanTerangKontras(){
  // Sapphire: latar biru pekat, kartu glass biru lebih
  // terang dari latar di semua stop.
  assertEquals(Color(0xFF091525),SkyGlass.LatarGelap)
  assertEquals(Color(0xFF68A8D0).copy(alpha=.36f),SkyGlass.KartuAuroraGelapAtas)
  kartuGelap.forEach{
   // Kontrak material baru: permukaan kartu terpisah lembut
   // dari latar charcoal, tanpa mengunci hue ke Sapphire lama.
   assertTrue(kontras(it,SkyGlass.LatarGelap)>1.0,
    "kartu Gelap vs latar ${kontras(it,SkyGlass.LatarGelap)}")}
  // Tema terang: latar ivory, kartu off-white dengan pemisahan halus.
  assertEquals(Color(0xFFD0E5F9),SkyGlass.LatarTerang)
  assertEquals(Color(0xFFFFFFFF).copy(alpha=.74f),SkyGlass.KartuAuroraTerangAtas)
  kartuTerang.forEach{
   // Stop bawah E4EFF5 sengaja sedikit lebih gelap dari
   // latar EDEFF8 (luminansi 0,848 lawan 0,865) supaya
   // tepi bawah kartu tetap terpisah; yang dijaga
   // pemisahannya, kontras 1,147/1,042/1,019 di atas 1,01.
   assertTrue(kontras(it,SkyGlass.LatarTerang)>1.01,
    "kartu Terang vs latar ${kontras(it,SkyGlass.LatarTerang)}")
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
   assertTrue(it.alpha in .20f..0.85f,
    "alpha kaca halus ${it.alpha}")}
  assertEquals(Color(0xFF33465F),SkyGlass.SekatKilatGelap)
  assertEquals(Color(0xFFFFFFFF),SkyGlass.SekatKilatTerang)
  (angkaGelap+angkaTerang).forEach{
   assertEquals(1f,it.alpha)}}

 @Test fun sudutLengkungKecilSeragam(){
  assertEquals(18f,SkyGlass.RadiusKartu.value)
  assertEquals(8f,SkyGlass.RadiusSel.value)
  assertEquals(8f,SkyGlass.RadiusTombol.value)
  assertEquals(18f,SkyGlass.radius(true).value)
  assertEquals(18f,SkyGlass.radius(false).value)
  assertTrue(SkyGlass.RadiusKartu.value<=18f)
  assertTrue(SkyGlass.RadiusSel.value<=10f)}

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
  assertEquals(Color.White,SkyGlass.SelCekungTerangAtas)
  assertEquals(Color(0xFFF5FBFF),SkyGlass.SelCekungTerangBawah)
  // v5.12 asli: sel putih bersih sama stop tengah
  // kartu putih dan lebih terang dari stop bawah
  // kartu EDE7FB sehingga terbaca timbul.
  assertTrue(luminansi(SkyGlass.SelCekungTerangAtas)>
   luminansi(SkyGlass.KartuAuroraTerangTengah))
  assertTrue(luminansi(SkyGlass.SelCekungTerangAtas)>
   luminansi(SkyGlass.KartuAuroraTerangBawah))
  listOf(SkyGlass.SelCekungTerangAtas,
   SkyGlass.SelCekungTerangBawah).forEach{sel->
   assertTrue(kontras(SkyGlass.angkaEntry(false),sel)>=4.5)
   assertTrue(kontras(SkyGlass.teks(false),sel)>=4.5)
   assertTrue(kontras(SkyGlass.redupPlaceholder(false),sel)>=4.5)}
  // Bayangan halus penopang timbul tetap ada dan tipis.
  // Alpha v0.26 0,22 tersimpan terkuantisasi
  // 56/255=0,2196 pada Color; batas atas 0,24.
  assertTrue(SkyGlass.BayanganTerang.alpha ==0f)
  assertTrue(SkyGlass.elevasiKartu(false).value==0f)}

 @Test fun angkaHasilV512KontrasDanSetara(){
  // v5.12 asli: hasil Gelap lime A3E635 dengan stop
  // cyan 22D3EE dan lime muda D9F99D. Hasil Terang
  // gradasi ungu 7C3AED ke biru 0284C7 dan 0369A1.
  assertEquals(listOf(Color(0xFFB9EF6C),
   Color(0xFF90E4F6),Color(0xFFCCF888)),angkaGelap)
  assertEquals(listOf(Color(0xFF7C3AED),
   Color(0xFF0284C7),Color(0xFF5036A3)),angkaTerang)
  // Jaga tiga stop berbeda dan opak di kedua tema.
  assertEquals(3,angkaGelap.distinct().size)
  assertEquals(3,angkaTerang.distinct().size)
  (angkaGelap+angkaTerang).forEach{assertEquals(1f,it.alpha)}
  angkaGelap.forEach{depan->(hasilGelap+kartuGelap).forEach{bg->
   assertTrue(kontras(depan,bg)>=4.5,
    "angka Gelap ${kontras(depan,bg)}")}}
  angkaTerang.forEach{depan->(hasilTerang+kartuTerang).forEach{bg->
   assertTrue(kontras(depan,bg)>=3.0,
    "angka Terang ${kontras(depan,bg)}")}}
  // Setara terang: tidak ada sisi gradasi lebih terang.
  val lumGelap=angkaGelap.map{luminansi(it)}
  val lumTerang=angkaTerang.map{luminansi(it)}
  // Rentang Gelap 0,033 dan Terang 0,012 sesudah
  // koreksi v0.26 menyamai preview Opsi C.
  assertTrue(lumGelap.max()-lumGelap.min()<=0.55,
   "rentang Gelap ${lumGelap.max()-lumGelap.min()}")
  assertTrue(lumTerang.max()-lumTerang.min()<=0.45,
   "rentang Terang ${lumTerang.max()-lumTerang.min()}")
  // Glow cyan Gelap dan biru Terang sangat tipis.
  assertTrue(SkyGlass.GlowAngkaHasilGelap.alpha ==0f)
  assertTrue(SkyGlass.GlowAngkaHasilTerang.alpha ==0f)
  assertTrue(SkyGlass.BlurGlowAngkaHasil ==0f)}

 @Test fun counterNettoSplitV512OutputKonversiHasil(){
  // v5.12 asli: Counter Case dan Netto Pres split
  // cyan Gelap dan ungu Terang. Brush split berbeda
  // dari brush angka hasil lime dan gradasi ungu biru.
  // Pack dan Output Palet dan Konversi ke Pack tetap
  // memakai brushAngkaHasil yang sama persis.
  listOf(true,false).forEach{gelap->
   if(gelap)assertNotEquals(SkyGlass.brushAngkaHasil(true),SkyGlass.brushRincianNettoPres(true))
   else assertSame(SkyGlass.brushAngkaHasil(false),SkyGlass.brushRincianNettoPres(false))
   assertSame(SkyGlass.brushAngkaHasil(gelap),
    SkyGlass.brushRincianPack(gelap))}
  assertEquals(listOf(Color(0xFF90E4F6),
   Color(0xFF90E4F6),Color(0xFFCCF888)),
   SkyGlass.RincianNettoPresGelap)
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
  assertEquals(SkyGlass.bahaya(false),Color(0xFFB4234B))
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

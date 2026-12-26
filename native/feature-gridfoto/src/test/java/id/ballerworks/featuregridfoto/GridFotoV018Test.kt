package id.ballerworks.featuregridfoto
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import id.ballerworks.coredata.Pengaturan
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

class GridFotoV018Test{
 private fun dekat(a:Float,b:Float){
  assertTrue(abs(a-b)<0.001f,"$a != $b")}

 @Test fun alurKembaliEditorBerurutan(){
  // Sibuk diabaikan, dialog dulu, sheet dulu, pratinjau ke
  // editor, editor berfoto ke galeri, kosong keluar.
  assertEquals(AksiKembali.ABAIKAN_SIBUK,
   aksiKembaliEditor(true,true,true,true,true))
  assertEquals(AksiKembali.TUTUP_DIALOG,
   aksiKembaliEditor(false,true,true,true,true))
  assertEquals(AksiKembali.TUTUP_SHEET,
   aksiKembaliEditor(false,false,true,true,true))
  assertEquals(AksiKembali.KE_EDITOR_DARI_PRATINJAU,
   aksiKembaliEditor(false,false,false,true,true))
  assertEquals(AksiKembali.KE_GALERI_EDITOR,
   aksiKembaliEditor(false,false,false,false,true))
  assertEquals(AksiKembali.KELUAR_GRIDFOTO,
   aksiKembaliEditor(false,false,false,false,false))}

 @Test fun batalGaleriAwalDanEditorKeluar(){
  // v0.19: galeri dari editor keluar ke Laporan, tidak loop
  // balik editor; tambah/ganti tetap kembali editor.
  assertTrue(batalGaleriKeluar(ModeGaleri.AWAL))
  assertTrue(batalGaleriKeluar(ModeGaleri.EDITOR))
  assertFalse(batalGaleriKeluar(ModeGaleri.TAMBAH))
  assertFalse(batalGaleriKeluar(ModeGaleri.GANTI_SATU))}

 @Test fun tabPosisiTidakMenghapusGaya(){
  // Gaya diturunkan saklar, bukan tab: kustom lama tetap
  // kustom, kombinasi saklar memetakan gaya dengan benar.
  assertEquals("kustom",gayaTeksDariSaklar(true,true,false))
  assertEquals("kustom",gayaTeksDariSaklar(false,false,true))
  assertEquals("tepi",gayaTeksDariSaklar(true,false,false))
  assertEquals("shadow",gayaTeksDariSaklar(false,true,false))
  assertEquals("polos",gayaTeksDariSaklar(false,false,false))
  val kustom=Pengaturan(gfTeksGaya="kustom",gfTepiOn=true,
   gfLatarOn=true,gfBayanganOn=false).ternormalisasi()
  assertEquals("kustom",kustom.gfTeksGaya)
  assertTrue(kustom.gfTepiOn);assertTrue(kustom.gfLatarOn)
  // Saklar lengket: mematikan tepi pada kustom berlatar tetap
  // kustom, mematikan latar sesudahnya turun ke bayangan.
  val tanpaTepi=kustom.denganSaklarTeks(tepi=false)
  assertEquals("kustom",tanpaTepi.gfTeksGaya)
  val bayanganSaja=tanpaTepi
   .denganSaklarTeks(latar=false,bayangan=true)
  assertEquals("shadow",bayanganSaja.gfTeksGaya)}

 @Test fun dataLamaKustomBayanganBawaanTidakMuncul(){
  // Bayangan bawaan yang dulu diabaikan render kustom tidak
  // mendadak aktif; yang eksplisit dipertahankan.
  val lama=Pengaturan(gfTeksGaya="kustom",gfTepiOn=true,
   gfBayanganOn=true,gfBayanganSet=false).ternormalisasi()
  assertFalse(lama.gfBayanganOn)
  val eksplisit=Pengaturan(gfTeksGaya="kustom",gfTepiOn=true,
   gfBayanganOn=true,gfBayanganSet=true).ternormalisasi()
  assertTrue(eksplisit.gfBayanganOn)
  // Field mati dipertahankan aman.
  val mati=Pengaturan(gfTeksFont="serif",
   gfTepiWarna="#123456").ternormalisasi()
  assertEquals("serif",mati.gfTeksFont)
  assertEquals("#123456",mati.gfTepiWarna)}

 @Test fun posisiTeksPersistenDinormalisasi(){
  val p=Pengaturan(gfTeksX=1.7f,gfTeksY=-0.2f)
   .ternormalisasi()
  dekat(1f,p.gfTeksX);dekat(0f,p.gfTeksY)
  val rusak=Pengaturan(gfTeksX=Float.NaN,
   gfTeksY=Float.POSITIVE_INFINITY).ternormalisasi()
  dekat(0.5f,rusak.gfTeksX);dekat(0.80f,rusak.gfTeksY)
  val sah=Pengaturan(gfTeksX=0.25f,gfTeksY=0.35f)
   .ternormalisasi()
  dekat(0.25f,sah.gfTeksX);dekat(0.35f,sah.gfTeksY)}

 @Test fun favoritAcuan8DanKustomPulih(){
  var p=Pengaturan().denganPolaFavorit(8,"ref8")
  assertEquals("ref8",p.polaFavorit(8))
  p=p.denganPolaKustomFavorit(6,true)
   .denganPolaKustomFavorit(8,true)
  assertTrue(p.polaKustomFavorit(6))
  assertTrue(p.polaKustomFavorit(8))
  p=p.denganPolaKustomFavorit(8,false)
  assertFalse(p.polaKustomFavorit(8))
  assertTrue(p.polaKustomFavorit(6))
  // Entri rusak dibersihkan normalisasi.
  val rusak=Pengaturan(gfPolaKustomFav="6;99;rusak;6;0")
   .ternormalisasi()
  assertEquals("6",rusak.gfPolaKustomFav)}

 @Test fun radiusEfektifBulat24(){
  assertEquals(24,radiusEfektif(
   Pengaturan(gfTepiBulat=true,gfRadius=0)))
  assertEquals(24,radiusEfektif(
   Pengaturan(gfTepiBulat=true,gfRadius=60)))
  assertEquals(17,radiusEfektif(
   Pengaturan(gfTepiBulat=false,gfRadius=17)))}

 @Test fun labelUkuranTeksRapi(){
  assertEquals("11",formatUkuranTeks(11f))
  assertEquals("11.5",formatUkuranTeks(11.5f))
  assertEquals("11.5",formatUkuranTeks(11.499999f))
  assertEquals("4",formatUkuranTeks(4.1f))
  assertEquals("22",formatUkuranTeks(22f))}

 @Test fun teksPanjangDiperkecilMuat(){
  dekat(1f,skalaTeksMuat(100f,1000f))
  dekat(0.92f,skalaTeksMuat(1000f,1000f))
  dekat(0.46f,skalaTeksMuat(2000f,1000f))
  dekat(1f,skalaTeksMuat(Float.NaN,1000f))
  assertTrue(skalaTeksMuat(100000f,1000f)>=0.2f)}

 @Test fun sliderKustomHasilNyataSemuaJumlah(){
  for(jumlah in 1..10){
   val rentangK=rentangKolomKustom(jumlah)
   for(k in rentangK){
    val (kolom,baris)=bentukKolomKustom(jumlah,k)
    // Pilihan slider adalah hasil nyata, bukan ditimpa.
    assertEquals(k,kolom,"jumlah $jumlah kolom $k")
    assertTrue(kolom*baris>=jumlah)
    assertTrue(baris in 1..5)}
   val rentangB=rentangBarisKustom(jumlah)
   for(b in rentangB){
    val (kolom,baris)=bentukBarisKustom(jumlah,b)
    assertEquals(b,baris,"jumlah $jumlah baris $b")
    assertTrue(kolom*baris>=jumlah)}}}

 @Test fun targetSnapSheet(){
  // ciut 40, tutup 400, ambang tutup 110.
  dekat(400f,targetSheetSetelahSeret(200f,40f,400f,0f,110f))
  dekat(40f,targetSheetSetelahSeret(60f,40f,400f,0f,110f))
  dekat(0f,targetSheetSetelahSeret(10f,40f,400f,0f,110f))
  dekat(0f,targetSheetSetelahSeret(60f,40f,400f,-1000f,110f))
  dekat(400f,targetSheetSetelahSeret(60f,40f,400f,1000f,110f))
  dekat(40f,targetSheetSetelahSeret(10f,40f,400f,1000f,110f))}

 @Test fun eksporBasiTerinvalidasiSetup(){
  val a=Pengaturan()
  assertFalse(setupEksporBerubah(a,a.copy(getar=false)))
  assertFalse(setupEksporBerubah(a,a.copy(tema="gelap")))
  assertTrue(setupEksporBerubah(a,a.copy(gfGap=7)))
  assertTrue(setupEksporBerubah(a,a.copy(gfTeksX=0.6f)))
  // Bawaan V06 gfLatarOn=true: perubahan nyata mematikan latar.
  assertTrue(setupEksporBerubah(a,a.copy(gfLatarOn=false)))
  assertTrue(setupEksporBerubah(a,a.copy(gfTimbul=true)))}

 @Test fun alphaBayanganBersama(){
  dekat(0.45f,ALPHA_BAYANGAN_TEKS)
  dekat(0.55f,ALPHA_POLOS_TEKS)
  dekat(0.47f,ALPHA_TIMBUL_TEKS)}

 @Test fun blendFillAlphaMenjadiOpakSetara(){
  // Fill alpha di atas latar sheet dibekukan opak dengan
  // nilai visual yang sama.
  val segGelap=warnaOpakBlend(Color(0xCC0D2A44),
   Color(0xFF0E1F32))
  dekat(1f,segGelap.alpha)
  // Toleransi satu langkah kuantisasi warna 8-bit.
  assertTrue(abs(13.2f/255f-segGelap.red)<0.01f)
  assertTrue(abs(39.8f/255f-segGelap.green)<0.01f)
  assertTrue(abs(64.4f/255f-segGelap.blue)<0.01f)
  val polaTerang=warnaOpakBlend(
   Color(0xFFFBECDE2).copy(alpha=0.12f),Color(0xFFF9FCFF))
  dekat(1f,polaTerang.alpha)
  assertTrue(polaTerang.red in 0.90f..0.93f)
  // Alpha 1 dan 0 adalah ujung persis.
  assertEquals(Color.Red,
   warnaOpakBlend(Color.Red,Color.Blue))
  assertEquals(Color.Blue,
   warnaOpakBlend(Color.Red.copy(alpha=0f),Color.Blue))}

 @Test fun pilihanAwalGaleriMempertahankanDuplikat(){
  // Duplikat dari papan tidak hilang lewat galeri editor.
  assertEquals(listOf("a","b","a","a"),
   pilihanAwalGaleri(listOf("a","b","a","a"),10))
  assertEquals(listOf("a","a"),
   pilihanAwalGaleri(listOf("a","a","b"),2))
  assertEquals(emptyList<String>(),
   pilihanAwalGaleri(listOf("a"),0))}

 @Test fun transformAksesibilitasDiDalamBatasEkspor(){
  val zoom=transformAksesibilitas(
   Sel(scale=2f,off=Offset(0.1f,-0.1f)),1.25f,Offset.Zero)
  dekat(2.5f,zoom.scale);dekat(0.1f,zoom.off.x)
  val geser=transformAksesibilitas(zoom,1f,
   Offset(-0.02f,0.02f))
  dekat(0.08f,geser.off.x);dekat(-0.08f,geser.off.y)
  // Zoom dan geser ekstrem dijepit batas ekspor aman().
  val ekstrem=transformAksesibilitas(
   Sel(scale=15f,off=Offset(0.99f,-0.99f)),4f,
   Offset(1f,-1f))
  dekat(16f,ekstrem.scale)
  dekat(1f,ekstrem.off.x);dekat(-1f,ekstrem.off.y)
  val rusak=transformAksesibilitas(Sel(),Float.NaN,
   Offset(Float.NaN,Float.POSITIVE_INFINITY))
  dekat(1f,rusak.scale);dekat(0f,rusak.off.x)
  dekat(0f,rusak.off.y)}}

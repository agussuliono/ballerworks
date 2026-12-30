package id.ballerworks.featuregridfoto
import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class GridFotoV019Test{
 private fun dekat(a:Float,b:Float,tol:Float=0.001f){
  assertTrue(abs(a-b)<tol,"$a != $b")}

 /** Skenario Mas: pilih foto -> editor -> kembali galeri ->
  * tombol keluar galeri keluar Grid Foto, tanpa loop balik
  * editor. Galeri tambahan/ganti tetap kembali editor. */
 @Test fun skenarioMasKeluarGaleriTidakLoopEditor(){
  // Editor berfoto: chevron/Back ke galeri pilihan lama.
  assertEquals(AksiKembali.KE_GALERI_EDITOR,
   aksiKembaliEditor(false,false,false,false,true))
  // Di galeri dari editor: tombol keluar/Back keluar Grid
  // Foto, BUKAN kembali editor (loop lama).
  assertTrue(batalGaleriKeluar(ModeGaleri.EDITOR))
  assertTrue(batalGaleriKeluar(ModeGaleri.AWAL))
  // Sub-alur tambah/ganti tetap kembali editor.
  assertFalse(batalGaleriKeluar(ModeGaleri.TAMBAH))
  assertFalse(batalGaleriKeluar(ModeGaleri.GANTI_SATU))
  // Sheet/dialog tutup dulu sebelum galeri/keluar.
  assertEquals(AksiKembali.TUTUP_SHEET,
   aksiKembaliEditor(false,false,true,false,true))
  assertEquals(AksiKembali.TUTUP_DIALOG,
   aksiKembaliEditor(false,true,true,false,true))
  assertEquals(AksiKembali.ABAIKAN_SIBUK,
   aksiKembaliEditor(true,false,false,false,true))}

 /** Tombol X header: langsung keluar tanpa edit, konfirmasi
  * Buang/Tetap Edit bila edit belum disimpan, dialog tutup
  * dulu, sibuk diabaikan. */
 @Test fun tombolXKeluarLangsungAtauKonfirmasi(){
  assertEquals(AksiKeluarX.KELUAR_LANGSUNG,
   aksiKeluarX(false,false,true,false))
  assertEquals(AksiKeluarX.KELUAR_LANGSUNG,
   aksiKeluarX(false,false,false,false))
  assertEquals(AksiKeluarX.KONFIRMASI_BUANG,
   aksiKeluarX(false,false,true,true))
  // Edit kotor tanpa foto tidak ada yang dibuang.
  assertEquals(AksiKeluarX.KELUAR_LANGSUNG,
   aksiKeluarX(false,false,false,true))
  assertEquals(AksiKeluarX.TUTUP_DIALOG,
   aksiKeluarX(false,true,true,true))
  assertEquals(AksiKeluarX.ABAIKAN_SIBUK,
   aksiKeluarX(true,false,true,true))}

 /** Semua sudut sel berada di dalam foto tampil sesudah
  * normalisasi Penuh: tidak ada ruang kosong. */
 private fun sudutTertutup(sel:Sel,bmpW:Int,bmpH:Int,
  selW:Float,selH:Float):Boolean{
  // Dasar cover sadar rotasi v5.12: zoom tersimpan
  // dikali dasar ini yang menutup sudut sel.
  val dasar=skalaDasarV512(true,bmpW,bmpH,selW,selH,
   sel.rotasi)
  val tampilW=bmpW*dasar*sel.scale
  val tampilH=bmpH*dasar*sel.scale
  val rad=Math.toRadians(sel.rotasi.toDouble())
  val c=cos(rad).toFloat();val s=sin(rad).toFloat()
  for(sx in listOf(-1f,1f))for(sy in listOf(-1f,1f)){
   val dx=sx*selW/2f-sel.off.x
   val dy=sy*selH/2f-sel.off.y
   val pu=dx*c+dy*s;val pv=-dx*s+dy*c
   if(abs(pu)>tampilW/2f+0.0001f)return false
   if(abs(pv)>tampilH/2f+0.0001f)return false}
  return true}

 /** Mode Penuh double touch: panorama/potret/persegi, semua
  * rotasi, transform lama (skala kecil/besar, geser ekstrem)
  * selalu menutup sel sesudah normalisasi. */
 @Test fun penuhTanpaRuangKosongSemuaRasioRotasiLama(){
  val bitmaps=listOf(4000 to 1000,1000 to 4000,2000 to 2000,
   4032 to 3024,3024 to 4032,6000 to 2000,1200 to 3000)
  val sels=listOf(1f to 1f,0.5f to 1f,1f to 0.5f,
   0.33f to 0.5f,0.5f to 0.33f,1f to 0.25f,0.25f to 1f)
  val lama=listOf(
   Sel(scale=1f,penuh=true),
   Sel(scale=0.3f,off=Offset(0.4f,-0.4f),penuh=true),
   Sel(scale=2.5f,off=Offset(-0.9f,0.9f),penuh=true),
   Sel(scale=0.01f,off=Offset(1f,1f),penuh=true))
  for((bw,bh) in bitmaps)for((sw,sh) in sels)
   for(rot in 0..345 step 15)for(awal in lama){
    val hasil=normalisasiPenuh(
     awal.copy(rotasi=rot.toFloat()),bw,bh,sw,sh)
    assertTrue(hasil.penuh)
    assertTrue(sudutTertutup(hasil,bw,bh,sw,sh),
     "kosong bmp ${bw}x$bh sel ${sw}x$sh rot $rot "+
      "awal $awal hasil $hasil")
    // Zoom v5.12 tidak pernah di bawah 1 dan zoom lama
    // yang sudah sah tidak diperkecil; yang menutup sel
    // adalah skala dasar cover sadar rotasi.
    assertTrue(hasil.scale>=1f)
    if(awal.scale>=1f)
     dekat(awal.scale,hasil.scale,0.0001f)}}

 /** Minimum cover rotasi persis: pada skala minimum satu
  * sumbu gambar rapat menutup sel (tidak longgar, tidak
  * kurang), dan rotasi 0 minimumnya tepat 1. */
 @Test fun skalaMinimumPenuhPersisCover(){
  dekat(1f,skalaRelatifPenuhMinimal(4000,1000,1f,1f,0f))
  dekat(1f,skalaRelatifPenuhMinimal(1000,4000,0.5f,1f,0f))
  dekat(1f,skalaRelatifPenuhMinimal(2000,2000,1f,0.5f,180f))
  // Panorama di sel persegi diputar 90: foto tegak, cover
  // relatif tetap 1 karena dasar Crop sudah sumbu tinggi.
  dekat(1f,skalaRelatifPenuhMinimal(4000,1000,1f,1f,90f))
  // Persegi diputar 45 di sel persegi: perlu akar 2.
  dekat(1.41421f,
   skalaRelatifPenuhMinimal(2000,2000,1f,1f,45f),0.001f)
  // Pas tidak diubah normalisasi Penuh.
  val pas=Sel(scale=0.5f,off=Offset(0.2f,0.1f),penuh=false,
   rotasi=30f)
  assertEquals(pas.aman(),
   normalisasiPenuh(pas,4000,1000,1f,1f))}

 /** Geser Penuh dijepit dalam bingkai rotasi: geser ekstrem
  * lama tidak membuka sudut, dan geser sah tidak diubah. */
 @Test fun jepitGeserPenuhBingkaiRotasi(){
  val ekstrem=normalisasiPenuh(
   Sel(scale=1f,off=Offset(0.5f,0.5f),penuh=true,
    rotasi=45f),2000,2000,1f,1f)
  assertTrue(sudutTertutup(ekstrem,2000,2000,1f,1f))
  // Zoom 2 panorama: ruang pan mendatar besar, geser kecil
  // sah dipertahankan persis.
  val sah=normalisasiPenuh(
   Sel(scale=2f,off=Offset(0.1f,0f),penuh=true),
   4000,1000,1f,1f)
  dekat(0.1f,sah.off.x);dekat(0f,sah.off.y)
  // Geser tegak panorama zoom 1 nyaris tidak punya ruang:
  // dijepit ke epsilon cover v5.12 saja.
  val tegak=normalisasiPenuh(
   Sel(scale=1f,off=Offset(0f,0.3f),penuh=true),
   4000,1000,1f,1f)
  dekat(0f,tegak.off.y,0.01f)}

 /** Slider font: rentang 4..22 langkah 1 terasa, kuantisasi
  * menjepit nilai lama/rusak, dan satu sumber ukuran untuk
  * editor dan ekspor (proporsional terhadap lebar papan). */
 @Test fun sliderFontSignifikanSatuSumber(){
  dekat(4f,UKURAN_TEKS_MIN);dekat(32f,UKURAN_TEKS_MAX)
  dekat(1f,UKURAN_TEKS_LANGKAH)
  dekat(11f,kuantisasiUkuranTeks(11.4f))
  dekat(12f,kuantisasiUkuranTeks(11.5f))
  dekat(4f,kuantisasiUkuranTeks(1f))
  dekat(32f,kuantisasiUkuranTeks(99f))
  dekat(11f,kuantisasiUkuranTeks(Float.NaN))
  // Satu langkah pada papan 360 satuan terasa >=1,4 satuan.
  val langkah=ukuranFontTeksPx(12f,360f)-
   ukuranFontTeksPx(11f,360f)
  assertTrue(langkah>=1.4f,"langkah font $langkah")
  // Bawaan 11 terbaca jelas di papan, bukan ~9,7 lama.
  assertTrue(ukuranFontTeksPx(11f,360f)>=15f)
  // Editor (papan tampil) dan ekspor (4096) proporsional
  // persis dari fungsi yang sama.
  dekat(ukuranFontTeksPx(11f,4096f)/4096f,
   ukuranFontTeksPx(11f,360f)/360f,0.000001f)
  dekat(ukuranFontTeksPx(22f,4096f),
   2f*ukuranFontTeksPx(11f,4096f),0.01f)}
 @Test fun kenaikanSheetImeTerbatas(){
  // Layar 800dp sheet Teks expanded IME 300dp: bidang teks
  // sudah di atas keyboard tanpa kenaikan, papan tidak hilang.
  val dp=2f
  assertEquals(0f,kenaikanSheetImePx(300f*dp,60f*dp,
   388f*dp,0f,112f*dp),0.001f)
  // Sheet ciut geser 40dp: bidang turun 40dp sehingga jarak
  // bidang ke bawah layar 60+388-40-112=296dp, IME 300dp
  // menutup 4dp, kenaikan tepat 4dp (bukan nol).
  assertEquals(4f*dp,kenaikanSheetImePx(300f*dp,60f*dp,
   388f*dp,40f*dp,112f*dp),0.001f)
  // IME sangat tinggi 500dp: naik hanya selisih kebutuhan.
  assertEquals(164f*dp,kenaikanSheetImePx(500f*dp,60f*dp,
   388f*dp,0f,112f*dp),0.001f)
  // Tanpa IME tidak naik.
  assertEquals(0f,kenaikanSheetImePx(0f,60f*dp,
   388f*dp,0f,112f*dp),0.001f)}
}

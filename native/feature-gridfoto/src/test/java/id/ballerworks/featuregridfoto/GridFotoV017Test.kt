package id.ballerworks.featuregridfoto
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

class GridFotoV017Test{
 private fun dekat(a:Float,b:Float){
  assertTrue(abs(a-b)<0.01f,"$a != $b")}

 @Test fun rotasiPelanLepasDariSnapKardinal(){
  var mentah=0f
  repeat(20){mentah=rotasiMentahBerikut(mentah,1f)}
  dekat(20f,mentah)
  dekat(20f,snapRotasi(mentah))
  // Di dalam zona snap tampil menempel tetapi mentah tetap jalan.
  var m2=0f;repeat(3){m2=rotasiMentahBerikut(m2,1f)}
  dekat(0f,snapRotasi(m2));dekat(3f,m2)
  m2=rotasiMentahBerikut(m2,2f)
  dekat(5f,snapRotasi(m2))}

 @Test fun masukSnapHanyaSekali(){
  assertTrue(masukSnapKardinal(86f,90f))
  assertFalse(masukSnapKardinal(90f,90f))
  assertFalse(masukSnapKardinal(90f,94f))
  assertTrue(masukSnapKardinal(3f,0f))}

 @Test fun batasPanSesudahRotasi90(){
  // Sel 400x200 foto tampil 400x800 rotasi 90 menjadi 800x400.
  val b=batasPanRotasi(400f,800f,400f,200f,90f)
  dekat(200f,b.x);dekat(100f,b.y)
  val b0=batasPanRotasi(400f,800f,400f,200f,0f)
  dekat(0f,b0.x);dekat(300f,b0.y)}

 @Test fun resetDuaJariHanyaSelSama(){
  // Urutan pointer: ketuk dua jari sel 1 lalu sel 2 cepat.
  val (reset1,state1)=hasilKetukDuaJariReset(null,1,1000L)
  assertFalse(reset1);assertEquals(1,state1?.indeksSel)
  val (resetLain,state2)=hasilKetukDuaJariReset(state1,2,1200L)
  assertFalse(resetLain)
  assertEquals(2,state2?.indeksSel)
  // Pasangan sah untuk sel 2 sesudahnya tetap reset.
  val (resetSama,state3)=hasilKetukDuaJariReset(state2,2,1500L)
  assertTrue(resetSama);assertNull(state3)
  // Lewat jendela 650ms menjadi ketuk pertama baru.
  val (resetLambat,state4)=hasilKetukDuaJariReset(
   KetukDuaJariTerakhir(3,1000L),3,1651L)
  assertFalse(resetLambat);assertEquals(1651L,state4?.waktuMs)
  // Indeks rusak membersihkan state dan tidak mereset.
  val (resetRusak,state5)=hasilKetukDuaJariReset(state4,-1,1700L)
  assertFalse(resetRusak);assertNull(state5)}

 @Test fun urutanPointerResetMenolakCubitPutarUsap(){
  assertTrue(ketukDuaJariLayakReset(180,4f,1f,1f))
  assertFalse(ketukDuaJariLayakReset(180,4f,1.2f,1f))
  assertFalse(ketukDuaJariLayakReset(180,4f,1f,12f))
  assertFalse(ketukDuaJariLayakReset(180,80f,1f,1f))
  assertFalse(ketukDuaJariLayakReset(500,4f,1f,1f))}

 @Test fun fontOverlayEditorDibatasiTanpaUbahEkspor(){
  dekat(1f,skalaFontOverlayEditor(1f))
  dekat(1.118f,skalaFontOverlayEditor(1.25f))
  dekat(1.25f,skalaFontOverlayEditor(2f))
  dekat(1.25f,skalaFontOverlayEditor(3f))
  dekat(1f,skalaFontOverlayEditor(Float.NaN))}

 @Test fun namaWarnaIndonesia(){
  assertEquals("putih",namaWarna("#ffffff"))
  assertEquals("ungu",namaWarna("#7C3AED"))
  assertEquals("cyan",namaWarna("#22d3ee"))}
}

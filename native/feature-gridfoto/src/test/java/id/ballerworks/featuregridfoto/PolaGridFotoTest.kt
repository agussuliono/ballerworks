package id.ballerworks.featuregridfoto
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

class PolaGridFotoTest{
 @Test fun polaPasJumlahFotoPlusKustomTerakhir(){
  for(jumlah in 1..10){
   val pola=polaUntuk(jumlah)
   assertEquals("custom",pola.last().kunci,"jumlah=$jumlah")
   pola.dropLast(1).forEach{
    assertEquals(jumlah,it.slot,"jumlah=$jumlah pola=${it.nama}")
    assertEquals(jumlah,selPola(it).size,"sel pola=${it.nama}")
   }
   // Bawaan v5.12 selalu memuat seluruh foto (10 foto bukan 3x3).
   assertEquals(jumlah,polaBawaan(jumlah).slot,"bawaan jumlah=$jumlah")
  }
  assertEquals("ref8",polaUntuk(8).first().kunci)
  assertEquals("grid10-5x2",polaBawaan(10).kunci)
  assertEquals("hero-left",polaBawaan(3).kunci)
 }
 @Test fun geometriSelDiDalamPapan(){
  for(pola in SEMUA_POLA){
   for(sel in selPola(pola,3,4,gapPx=60,padPx=80)){
    assertTrue(sel.x>=-0.001f&&sel.y>=-0.001f,"${pola.kunci} $sel")
    assertTrue(sel.x+sel.w<=1.001f&&sel.y+sel.h<=1.001f,"${pola.kunci} $sel")
    assertTrue(sel.w>0f&&sel.h>0f,"${pola.kunci} $sel")
   }
  }
  // Acuan 8 Foto: sel tengah atas lebih tinggi dari sel samping.
  val ref=selPola(polaDariKunci("ref8"))
  assertEquals(8,ref.size);assertTrue(ref[1].h>ref[0].h)
  // Besar Tengah: sel tengah paling lebar.
  val tengah=selPola(polaDariKunci("hero-center"))
  assertTrue(tengah[1].w>tengah[0].w&&abs(tengah[0].w-tengah[2].w)<0.001f)
 }
 @Test fun penjagaSlotKustom(){
  assertEquals(2 to 2,jagaSlotKustom(4,2,2))
  val (k,b)=jagaSlotKustom(10,2,2);assertTrue(k*b>=10)
  assertEquals(5 to 5,jagaSlotKustom(10,9,9))
 }
 @Test fun bitmapLamaYangDibebaskanHanyaYangTidakDipakaiLagi(){
  val a=Any();val b=Any();val c=Any()
  assertEquals(listOf(a,c),yangDibebaskan(listOf(a,b,c),listOf(b)))
  assertEquals(emptyList<Any>(),yangDibebaskan(listOf(a,b),listOf(a,b)))
  assertEquals(listOf(a,b),yangDibebaskan(listOf(a,b),emptyList()))
  assertEquals(listOf("x"),yangDibebaskan(listOf("x"),listOf(String(charArrayOf('x')))))
 }
 @Test fun pilihanGaleriMaksSepuluhDanUrutan(){
  var dipilih=listOf<String>()
  for(i in 1..12) dipilih=togglePilihan(dipilih,"foto$i")
  assertEquals(10,dipilih.size)
  assertEquals("foto1",dipilih.first())
  // Ketuk lagi membatalkan, urutan sisanya tetap.
  dipilih=togglePilihan(dipilih,"foto1")
  assertEquals(9,dipilih.size);assertEquals("foto2",dipilih.first())
  dipilih=togglePilihan(dipilih,"foto1")
  assertEquals("foto1",dipilih.last())
 }
 @Test fun urutanGaleriSamaV512(){
  assertEquals(listOf("Terbaru","Terlama","Nama A–Z","Nama Z–A","Terbesar","Terkecil"),
   NAMA_URUTAN_GALERI)
  assertTrue(urutanGaleriSql(0).contains("DESC"))
  assertTrue(urutanGaleriSql(2).contains("_display_name"))
  assertTrue(urutanGaleriSql(99).contains("DESC")) // indeks rusak -> Terbaru
 }
}

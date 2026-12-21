package id.ballerworks.featuregridfoto
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

class PolaGridFotoTest{
 @Test fun polaPasJumlahFotoPlusKustomTerakhir(){
  for(jumlah in 1..10){
   val pola=polaUntuk(jumlah)
   org.junit.jupiter.api.Assertions.assertEquals("custom",pola.last().kunci,"jumlah=$jumlah")
   pola.dropLast(1).forEach{
    org.junit.jupiter.api.Assertions.assertEquals(jumlah,it.slot,"jumlah=$jumlah pola=${it.nama}")
    org.junit.jupiter.api.Assertions.assertEquals(jumlah,selPola(it).size,"sel pola=${it.nama}")
   }
   // Bawaan v5.12 selalu memuat seluruh foto (10 foto bukan 3x3).
   org.junit.jupiter.api.Assertions.assertEquals(jumlah,polaBawaan(jumlah).slot,"bawaan jumlah=$jumlah")
  }
  org.junit.jupiter.api.Assertions.assertEquals("ref8",polaUntuk(8).first().kunci)
  org.junit.jupiter.api.Assertions.assertEquals("grid10-5x2",polaBawaan(10).kunci)
  org.junit.jupiter.api.Assertions.assertEquals("hero-left",polaBawaan(3).kunci)
 }
 @Test fun geometriSelDiDalamPapan(){
  for(pola in SEMUA_POLA){
   for(sel in selPola(pola,3,4,gapPx=60,padPx=80)){
    org.junit.jupiter.api.Assertions.assertTrue(sel.x>=-0.001f&&sel.y>=-0.001f,"${pola.kunci} $sel")
    org.junit.jupiter.api.Assertions.assertTrue(sel.x+sel.w<=1.001f&&sel.y+sel.h<=1.001f,"${pola.kunci} $sel")
    org.junit.jupiter.api.Assertions.assertTrue(sel.w>0f&&sel.h>0f,"${pola.kunci} $sel")
   }
  }
  // Acuan 8 Foto: sel tengah atas lebih tinggi dari sel samping.
  val ref=selPola(polaDariKunci("ref8"))
  org.junit.jupiter.api.Assertions.assertEquals(8,ref.size);org.junit.jupiter.api.Assertions.assertTrue(ref[1].h>ref[0].h)
  // Besar Tengah: sel tengah paling lebar.
  val tengah=selPola(polaDariKunci("hero-center"))
  org.junit.jupiter.api.Assertions.assertTrue(tengah[1].w>tengah[0].w&&abs(tengah[0].w-tengah[2].w)<0.001f)
 }
 @Test fun penjagaSlotKustom(){
  org.junit.jupiter.api.Assertions.assertEquals(2 to 2,jagaSlotKustom(4,2,2))
  val (k,b)=jagaSlotKustom(10,2,2);org.junit.jupiter.api.Assertions.assertTrue(k*b>=10)
  // 9x9 dijepit 5x5 lalu menyusut ke bentuk pas 10 foto.
  org.junit.jupiter.api.Assertions.assertEquals(5 to 2,jagaSlotKustom(10,9,9))
  org.junit.jupiter.api.Assertions.assertEquals(2 to 5,jagaSlotKustom(10,2,9))
 }
 @Test fun kustomMenyusutSesudahHapus(){
  // Hapus dari 10 foto bentuk 5x2: slot mengikuti jumlah nyata.
  org.junit.jupiter.api.Assertions.assertEquals(4 to 2,jagaSlotKustom(8,5,2))
  org.junit.jupiter.api.Assertions.assertEquals(4 to 2,jagaSlotKustom(7,5,2))
  org.junit.jupiter.api.Assertions.assertEquals(3 to 2,jagaSlotKustom(6,5,2))
  org.junit.jupiter.api.Assertions.assertEquals(3 to 2,jagaSlotKustom(5,5,2))
  // Tidak runtuh jadi strip bila bentuk persegi sama pasnya.
  org.junit.jupiter.api.Assertions.assertEquals(2 to 2,jagaSlotKustom(4,5,2))
  org.junit.jupiter.api.Assertions.assertEquals(1 to 1,jagaSlotKustom(1,5,5))
  org.junit.jupiter.api.Assertions.assertEquals(1 to 1,jagaSlotKustom(0,3,3))
  // Bentuk yang sudah pas tidak berubah, termasuk strip pilihan.
  org.junit.jupiter.api.Assertions.assertEquals(4 to 1,jagaSlotKustom(4,4,1))
  org.junit.jupiter.api.Assertions.assertEquals(1 to 4,jagaSlotKustom(4,1,4))
  org.junit.jupiter.api.Assertions.assertEquals(3 to 3,jagaSlotKustom(9,5,5))
  // Properti semua kombinasi: cukup slot, dalam 1..5, dan bila
  // bentuk awal sudah cukup hasil tidak melebihi bentuk awal.
  for(jumlah in 1..10)for(kolom in 1..5)for(baris in 1..5){
   val (k,b)=jagaSlotKustom(jumlah,kolom,baris)
   org.junit.jupiter.api.Assertions.assertTrue(k in 1..5&&b in 1..5,
    "jumlah=$jumlah awal=${kolom}x$baris hasil=${k}x$b")
   org.junit.jupiter.api.Assertions.assertTrue(k*b>=jumlah,
    "jumlah=$jumlah awal=${kolom}x$baris hasil=${k}x$b")
   if(kolom*baris>=jumlah)
    org.junit.jupiter.api.Assertions.assertTrue(k<=kolom&&b<=baris,
     "jumlah=$jumlah awal=${kolom}x$baris hasil=${k}x$b")}}
 @Test fun pilihanGantiSatuLangsungGanti(){
  // Mode ganti-satu: ketuk foto lain langsung mengganti pilihan.
  org.junit.jupiter.api.Assertions.assertEquals(listOf("b"),
   pilihGaleri(listOf("a"),"b",maks=1,gantiSatu=true))
  // Ketuk foto yang sama melepas pilihan.
  org.junit.jupiter.api.Assertions.assertEquals(emptyList<String>(),
   pilihGaleri(listOf("a"),"a",maks=1,gantiSatu=true))
  // Tanpa ganti-satu maks 1 tetap mentok (mis. tambah sisa 1 slot).
  org.junit.jupiter.api.Assertions.assertEquals(listOf("a"),
   pilihGaleri(listOf("a"),"b",maks=1))
  // Mentok 10 mode biasa: daftar tidak berubah.
  val penuh=(1..10).map{"foto$it"}
  org.junit.jupiter.api.Assertions.assertEquals(penuh,
   pilihGaleri(penuh,"foto11"))}
 @Test fun bitmapLamaYangDibebaskanHanyaYangTidakDipakaiLagi(){
  val a=Any();val b=Any();val c=Any()
  org.junit.jupiter.api.Assertions.assertEquals(listOf(a,c),yangDibebaskan(listOf(a,b,c),listOf(b)))
  org.junit.jupiter.api.Assertions.assertEquals(emptyList<Any>(),yangDibebaskan(listOf(a,b),listOf(a,b)))
  org.junit.jupiter.api.Assertions.assertEquals(listOf(a,b),yangDibebaskan(listOf(a,b),emptyList()))
  org.junit.jupiter.api.Assertions.assertEquals(listOf("x"),yangDibebaskan(listOf("x"),listOf(String(charArrayOf('x')))))
 }
 @Test fun pilihanGaleriMaksSepuluhDanUrutan(){
  var dipilih=listOf<String>()
  for(i in 1..12) dipilih=togglePilihan(dipilih,"foto$i")
  org.junit.jupiter.api.Assertions.assertEquals(10,dipilih.size)
  org.junit.jupiter.api.Assertions.assertEquals("foto1",dipilih.first())
  // Ketuk lagi membatalkan, urutan sisanya tetap.
  dipilih=togglePilihan(dipilih,"foto1")
  org.junit.jupiter.api.Assertions.assertEquals(9,dipilih.size);org.junit.jupiter.api.Assertions.assertEquals("foto2",dipilih.first())
  dipilih=togglePilihan(dipilih,"foto1")
  org.junit.jupiter.api.Assertions.assertEquals("foto1",dipilih.last())
 }
 @Test fun urutanGaleriSamaV512(){
  org.junit.jupiter.api.Assertions.assertEquals(listOf("Terbaru","Terlama","Nama A–Z","Nama Z–A","Terbesar","Terkecil"),
   NAMA_URUTAN_GALERI)
  org.junit.jupiter.api.Assertions.assertTrue(urutanGaleriSql(0).contains("DESC"))
  org.junit.jupiter.api.Assertions.assertTrue(urutanGaleriSql(2).contains("_display_name"))
  org.junit.jupiter.api.Assertions.assertTrue(urutanGaleriSql(99).contains("DESC")) // indeks rusak -> Terbaru
 }
 @Test fun snapRotasiKardinalDanBebas(){
  org.junit.jupiter.api.Assertions.assertEquals(0f,snapRotasi(357f))
  org.junit.jupiter.api.Assertions.assertEquals(90f,snapRotasi(93f))
  org.junit.jupiter.api.Assertions.assertEquals(180f,snapRotasi(-182f))
  org.junit.jupiter.api.Assertions.assertEquals(270f,snapRotasi(266f))
  org.junit.jupiter.api.Assertions.assertEquals(45f,snapRotasi(45f))}}

package id.ballerworks.featuregridfoto
import android.media.ExifInterface
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.ceil
import kotlin.math.max

class DecodeFotoTest{
 @Test fun sampelTidakMelewatiBatas1600(){
  // Kasus batas yang sebelumnya lolos: 1601..3199 ter-decode penuh >1600.
  for(terpanjang in listOf(1599,1600,1601,2400,3199,3200,3201,4000,4800,6400,8000,12000)){
   val sampel=hitungSampelDecode(terpanjang,terpanjang/2,1600)
   org.junit.jupiter.api.Assertions.assertTrue(ceil(terpanjang.toDouble()/sampel)<=1600,
    "terpanjang=$terpanjang sampel=$sampel hasil=${ceil(terpanjang.toDouble()/sampel)}")
   org.junit.jupiter.api.Assertions.assertTrue(sampel==1||sampel%2==0)
  }
  org.junit.jupiter.api.Assertions.assertEquals(1,hitungSampelDecode(1600,1200))
  org.junit.jupiter.api.Assertions.assertEquals(2,hitungSampelDecode(1601,1200))
  org.junit.jupiter.api.Assertions.assertEquals(2,hitungSampelDecode(3199,2000))
  org.junit.jupiter.api.Assertions.assertEquals(4,hitungSampelDecode(3201,2000))
  // Sisi tinggi yang menentukan, bukan hanya lebar.
  org.junit.jupiter.api.Assertions.assertEquals(2,hitungSampelDecode(900,3199))
 }
 @Test fun koreksiOrientasiExifLengkap(){
  org.junit.jupiter.api.Assertions.assertNull(koreksiOrientasiExif(ExifInterface.ORIENTATION_NORMAL))
  org.junit.jupiter.api.Assertions.assertNull(koreksiOrientasiExif(ExifInterface.ORIENTATION_UNDEFINED))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(90f),koreksiOrientasiExif(ExifInterface.ORIENTATION_ROTATE_90))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(180f),koreksiOrientasiExif(ExifInterface.ORIENTATION_ROTATE_180))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(270f),koreksiOrientasiExif(ExifInterface.ORIENTATION_ROTATE_270))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(0f,flipHorizontal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_FLIP_HORIZONTAL))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(0f,flipVertikal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_FLIP_VERTICAL))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(90f,flipHorizontal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_TRANSPOSE))
  org.junit.jupiter.api.Assertions.assertEquals(KoreksiOrientasi(270f,flipHorizontal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_TRANSVERSE))
 }

 @Test fun kebutuhanEksporPanoramaPenuhTidakBuram(){
  // Panorama 12000x1000 di sel persegi ekspor 2048: sumbu tinggi
  // menentukan mode Penuh. Batas sisi lama 3200 memberi sampel 4
  // (tinggi hasil 250, upscale 8x buram); kebutuhan dua sumbu
  // men-decode sumber utuh dalam batas piksel 12 MP.
  val k=kebutuhanDecodeEkspor(12000,1000,2048,2048,penuh=true)
  assertEquals(1,k.sampel)
  assertEquals(12000,k.lebarHasil);assertEquals(1000,k.tinggiHasil)
  assertTrue(k.pikselHasil<=MAKS_PIKSEL_BITMAP_EKSPOR)
  assertEquals(4,hitungSampelDecode(12000,1000,MAKS_BITMAP_EKSPOR))
  // Portrait ekstrem cerminannya sama.
  val potret=kebutuhanDecodeEkspor(1000,12000,2048,2048,penuh=true)
  assertEquals(1,potret.sampel);assertEquals(1000,potret.lebarHasil)
  assertEquals(12000,potret.tinggiHasil)
 }
 @Test fun kebutuhanEksporPasDanPenuhBedaSumbu(){
  // Pas: sumbu lebar menentukan, kebutuhan 1000x250.
  val pas=kebutuhanDecodeEkspor(4000,1000,1000,1000,penuh=false)
  assertEquals(1000,pas.lebarDibutuhkan)
  assertEquals(250,pas.tinggiDibutuhkan)
  assertTrue(pas.lebarHasil>=1000&&pas.tinggiHasil>=250)
  // Penuh sel yang sama: sumbu tinggi menentukan, kebutuhan utuh.
  val penuh=kebutuhanDecodeEkspor(4000,1000,1000,1000,penuh=true)
  assertEquals(4000,penuh.lebarDibutuhkan)
  assertEquals(1000,penuh.tinggiDibutuhkan);assertEquals(1,penuh.sampel)
  // Panorama Pas di sel persegi boleh disampel, tetap menutup sel.
  val panoPas=kebutuhanDecodeEkspor(12000,1000,2048,2048,penuh=false)
  assertEquals(2048,panoPas.lebarDibutuhkan)
  assertTrue(panoPas.lebarHasil>=2048)
  assertTrue(panoPas.pikselHasil<=MAKS_PIKSEL_BITMAP_EKSPOR)
 }
 @Test fun kebutuhanEksporRotasiMenukarSumbu(){
  val lurus=kebutuhanDecodeEkspor(4000,3000,2048,1024,penuh=true)
  assertEquals(2048,lurus.lebarDibutuhkan)
  assertEquals(1536,lurus.tinggiDibutuhkan)
  // Rotasi 90: sel efektif 1024x2048, sumbu tinggi menentukan.
  val putar=kebutuhanDecodeEkspor(4000,3000,2048,1024,penuh=true,
   rotasi=90f)
  assertEquals(2731,putar.lebarDibutuhkan)
  assertEquals(2048,putar.tinggiDibutuhkan)
  // Zoom pengguna menaikkan kebutuhan kedua sumbu.
  val zoom=kebutuhanDecodeEkspor(4000,3000,1024,1024,penuh=false,
   skala=2f)
  assertEquals(2048,zoom.lebarDibutuhkan)
  assertEquals(1536,zoom.tinggiDibutuhkan)
 }
 @Test fun anggaranExifPenuhTanpaSalinanBitmap(){
  // Koreksi EXIF dilipat ke matriks gambar ekspor, bukan
  // salinan bitmap: anggaran tidak dibagi dua lagi.
  assertEquals(MAKS_PIKSEL_BITMAP_EKSPOR,
   anggaranPikselDecodeEkspor(MAKS_PIKSEL_BITMAP_EKSPOR,false))
  assertEquals(MAKS_PIKSEL_BITMAP_EKSPOR,
   anggaranPikselDecodeEkspor(MAKS_PIKSEL_BITMAP_EKSPOR,true))
  assertEquals(1L,anggaranPikselDecodeEkspor(0L,true))
  // Portrait EXIF 3000x4000 di sel tunggal 4096: sumber utuh
  // 12 MP ter-decode, bukan 1500x2000 yang di-upscale 2,7x.
  val potret=kebutuhanDecodeEkspor(3000,4000,4096,4096,
   penuh=true)
  assertEquals(1,potret.sampel)
  assertEquals(3000,potret.lebarHasil)
  assertEquals(4000,potret.tinggiHasil)
  assertFalse(potret.presisi)}
 @Test fun kebutuhanEksporPresisiMenutupGranularitasSampel(){
  // Sumber 6000x4000 sel 4096: sampel 1 hasil 24 MP melewati
  // anggaran dan sampel 2 hasil 3000x2000 di-upscale 2x.
  // Jalur presisi men-decode strip ke kebutuhan persis dalam
  // anggaran, jadi hasil akhir menutup kebutuhan tampil.
  val k=kebutuhanDecodeEkspor(6000,4000,4096,4096,penuh=true)
  assertTrue(k.presisi)
  assertEquals(1,k.sampel)
  assertEquals(4242,k.lebarDibutuhkan)
  assertEquals(2828,k.tinggiDibutuhkan)
  assertEquals(k.lebarDibutuhkan,k.lebarHasil)
  assertEquals(k.tinggiDibutuhkan,k.tinggiHasil)
  assertTrue(k.pikselHasil<=MAKS_PIKSEL_BITMAP_EKSPOR)
  // Target strip dalam sumbu berkas mentah menukar sumbu
  // untuk rotasi EXIF 90/270.
  assertEquals(2828 to 4242,
   targetDecodePresisi(4242,2828,true))
  assertEquals(4242 to 2828,
   targetDecodePresisi(4242,2828,false))}

 @Test fun kebutuhanEksporBatasMemoriMenang(){
  // Sumber dan zoom raksasa: hasil tidak melewati batas piksel/sisi
  // walau kebutuhan ideal jauh di atasnya.
  val k=kebutuhanDecodeEkspor(20000,20000,4096,4096,penuh=true,
   skala=4f)
  assertTrue(k.pikselHasil<=MAKS_PIKSEL_BITMAP_EKSPOR,
   "piksel=${k.pikselHasil}")
  assertTrue(max(k.lebarHasil,k.tinggiHasil)<=
   MAKS_SISI_BITMAP_EKSPOR)
  // Sampel cover 4 hasil 5000x5000 melewati anggaran: jalur
  // presisi strip ke kebutuhan persis, bukan sampel 8 buram.
  assertEquals(4,k.sampel);assertTrue(k.presisi)
  assertEquals(k.lebarDibutuhkan,k.lebarHasil)
  // Batas piksel kustom kecil juga dihormati.
  val kecil=kebutuhanDecodeEkspor(12000,1000,2048,2048,penuh=true,
   maksPiksel=1_000_000L)
  assertTrue(kecil.pikselHasil<=1_000_000L)
  // Dimensi rusak tidak meledak.
  val rusak=kebutuhanDecodeEkspor(0,0,0,0,penuh=true,
   rotasi=Float.NaN,skala=Float.NaN)
  assertEquals(1,rusak.sampel)
  assertEquals(1,rusak.lebarHasil);assertEquals(1,rusak.tinggiHasil)
 }
}

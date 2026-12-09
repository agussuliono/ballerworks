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
   assertTrue(ceil(terpanjang.toDouble()/sampel)<=1600,
    "terpanjang=$terpanjang sampel=$sampel hasil=${ceil(terpanjang.toDouble()/sampel)}")
   assertTrue(sampel==1||sampel%2==0)
  }
  assertEquals(1,hitungSampelDecode(1600,1200))
  assertEquals(2,hitungSampelDecode(1601,1200))
  assertEquals(2,hitungSampelDecode(3199,2000))
  assertEquals(4,hitungSampelDecode(3201,2000))
  // Sisi tinggi yang menentukan, bukan hanya lebar.
  assertEquals(2,hitungSampelDecode(900,3199))
 }
 @Test fun koreksiOrientasiExifLengkap(){
  assertNull(koreksiOrientasiExif(ExifInterface.ORIENTATION_NORMAL))
  assertNull(koreksiOrientasiExif(ExifInterface.ORIENTATION_UNDEFINED))
  assertEquals(KoreksiOrientasi(90f),koreksiOrientasiExif(ExifInterface.ORIENTATION_ROTATE_90))
  assertEquals(KoreksiOrientasi(180f),koreksiOrientasiExif(ExifInterface.ORIENTATION_ROTATE_180))
  assertEquals(KoreksiOrientasi(270f),koreksiOrientasiExif(ExifInterface.ORIENTATION_ROTATE_270))
  assertEquals(KoreksiOrientasi(0f,flipHorizontal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_FLIP_HORIZONTAL))
  assertEquals(KoreksiOrientasi(0f,flipVertikal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_FLIP_VERTICAL))
  assertEquals(KoreksiOrientasi(90f,flipHorizontal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_TRANSPOSE))
  assertEquals(KoreksiOrientasi(270f,flipHorizontal=true),
   koreksiOrientasiExif(ExifInterface.ORIENTATION_TRANSVERSE))
 }
}

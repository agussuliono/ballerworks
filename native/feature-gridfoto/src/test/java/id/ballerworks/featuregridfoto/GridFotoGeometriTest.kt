package id.ballerworks.featuregridfoto
import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

class GridFotoGeometriTest{
 private fun dekat(a:Float,b:Float){
  org.junit.jupiter.api.Assertions.assertTrue(abs(a-b)<0.001f,"$a != $b")}

 @Test fun pusatTeksDijagaDiDalamPapan(){
  val kiriAtas=jagaPusatTeks(Offset(0f,0f),0.4f,0.2f)
  dekat(0.2f,kiriAtas.x);dekat(0.1f,kiriAtas.y)
  val kananBawah=jagaPusatTeks(Offset(1f,1f),0.4f,0.2f)
  dekat(0.8f,kananBawah.x);dekat(0.9f,kananBawah.y)
  val tengah=jagaPusatTeks(Offset(0.5f,0.85f),0.4f,0.2f)
  dekat(0.5f,tengah.x);dekat(0.85f,tengah.y)
  // Teks lebih besar dari papan dipusatkan.
  val besar=jagaPusatTeks(Offset(0.1f,0.9f),1.4f,0.2f)
  dekat(0.5f,besar.x);dekat(0.9f,besar.y)
  // Nilai rusak tidak keluar papan.
  val rusak=jagaPusatTeks(Offset(Float.NaN,Float.NaN),0.4f,0.2f)
  dekat(0.5f,rusak.x);dekat(0.5f,rusak.y)
 }

 @Test fun papanUtuhDiAtasSheet(){
  // Sheet tertutup papan tidak berubah.
  val tutup=fitPapanDiAtasSheet(700f,360f,62f,0f)
  dekat(1f,tutup.skala);dekat(0f,tutup.geserPapanY)
  dekat(0f,tutup.geserAksiY)
  // Sheet terlihat sebagian papan dan bar aksi tetap di atasnya.
  for(terlihat in listOf(100f,220f,307f,450f,600f)){
   val fit=fitPapanDiAtasSheet(700f,360f,62f,terlihat)
   val atasAwal=(700f-360f-62f)/2f
   val atasPapan=atasAwal+fit.geserPapanY
   val bawahAksi=atasPapan+360f*fit.skala+62f
   org.junit.jupiter.api.Assertions.assertTrue(atasPapan>=-0.001f,"atas $terlihat $atasPapan")
   org.junit.jupiter.api.Assertions.assertTrue(bawahAksi<=700f-terlihat+0.001f,
    "bawah $terlihat $bawahAksi")
   org.junit.jupiter.api.Assertions.assertTrue(fit.skala in 0f..1f,"skala $terlihat ${fit.skala}")
   // Bar aksi tepat di bawah papan termasuk celahnya.
   val atasAksi=atasAwal+360f+fit.geserAksiY
   dekat(atasPapan+360f*fit.skala,atasAksi)
  }
  // Makin tinggi sheet skala tidak pernah membesar.
  var skalaSebelumnya=1f
  for(terlihat in 0..650 step 25){
   val skala=fitPapanDiAtasSheet(
    700f,360f,62f,terlihat.toFloat()).skala
   org.junit.jupiter.api.Assertions.assertTrue(skala<=skalaSebelumnya+0.001f,
    "skala naik pada $terlihat")
   skalaSebelumnya=skala}
 }
}

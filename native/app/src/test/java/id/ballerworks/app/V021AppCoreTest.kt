package id.ballerworks.app
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class V021AppCoreTest{
 // Bug v0.21: cek kedua saat cek berjalan dibuang dan hasil
 // cek pertama hilang. Penggabung wajib memberi hasil yang
 // sama ke semua pemanggil tepat sekali.
 @Test fun cekBerjalanHasilnyaDibagikanKeSemuaPemanggil(){
  val gabungan=GabunganCekUpdate<String>()
  val diterima=mutableListOf<String>()
  assertTrue(gabungan.daftar{diterima.add("app:$it")})
  assertFalse(gabungan.daftar{diterima.add("pengaturan:$it")})
  assertFalse(gabungan.daftar{diterima.add("manual:$it")})
  assertTrue(gabungan.berjalan())
  val penerima=gabungan.selesai()
  assertEquals(3,penerima.size)
  penerima.forEach{it("tersedia")}
  assertEquals(listOf("app:tersedia","pengaturan:tersedia",
   "manual:tersedia"),diterima)
  // Sesudah selesai cek berikutnya mulai baru dan penerima
  // lama tidak dipanggil lagi.
  assertFalse(gabungan.berjalan())
  assertTrue(gabungan.selesai().isEmpty())
  assertTrue(gabungan.daftar{diterima.add("baru:$it")})}
 // Splash sistem mengikuti tema sistem: transisi latar mulai
 // dari warna sistem (0) dan tuntas ke tema pilihan (1)
 // dalam 15 persen pertama; tema sama tanpa transisi.
 @Test fun transisiSplashDariTemaSistemKePilihan(){
  assertEquals(0f,pecahanTransisiSplash(0f,false),0.0001f)
  assertTrue(pecahanTransisiSplash(0.075f,false) in 0.5f..1f)
  assertEquals(1f,pecahanTransisiSplash(0.15f,false),0.0001f)
  assertEquals(1f,pecahanTransisiSplash(1f,false),0.0001f)
  assertEquals(1f,pecahanTransisiSplash(0f,true),0.0001f)}
 // Font besar: panel melebar sebanding porsi label, font
 // normal persis geometri lama, tidak pernah keluar layar.
 @Test fun lebarPanelFontBesarTidakMemecahLabel(){
  assertEquals(204f,lebarPanelDp(360f,1f),0.01f)
  assertEquals(272f,lebarPanelDp(800f,1f),0.01f)
  // 100 tetap + 104 label x skala font.
  assertEquals(235.2f,lebarPanelDp(360f,1.3f),0.01f)
  assertEquals(308f,lebarPanelDp(360f,2f),0.01f)
  // Skala di atas 2 dijepit dan batas layar tetap berlaku.
  assertEquals(308f,lebarPanelDp(360f,3f),0.01f)
  assertTrue(lebarPanelDp(320f,2f)<=304f)
  assertEquals(204f,lebarPanelDp(360f,Float.NaN),0.01f)}
 // Panel final v0.21: blur kuat dan gelap konten belakang
 // mengikuti satu progres panel yang sama, termasuk saat
 // menutup sampai normal lagi.
 @Test fun blurDanGelapPanelMengikutiSatuProgres(){
  // Tertutup normal, terbuka penuh blur kuat 24dp dan agak
  // gelap 0,32.
  assertEquals(0f,radiusBlurPanelDp(0f),0.0001f)
  assertEquals(0f,alphaGelapPanel(0f),0.0001f)
  assertEquals(24f,radiusBlurPanelDp(1f),0.0001f)
  assertEquals(0.32f,alphaGelapPanel(1f),0.0001f)
  // Tengah progres: separuh blur dan separuh gelap.
  assertEquals(12f,radiusBlurPanelDp(0.5f),0.0001f)
  assertEquals(0.16f,alphaGelapPanel(0.5f),0.0001f)
  // Monoton naik saat membuka dan monoton turun saat
  // menutup, radius terkuantisasi langkah 1dp.
  var radiusSebelumnya=-1f;var alphaSebelumnya=-1f
  for(langkah in 0..100){
   val progres=langkah/100f
   val radius=radiusBlurPanelDp(progres)
   val alpha=alphaGelapPanel(progres)
   assertTrue(radius>=radiusSebelumnya)
   assertTrue(alpha>=alphaSebelumnya)
   assertEquals(radius,radius.toInt().toFloat(),0.0001f)
   radiusSebelumnya=radius;alphaSebelumnya=alpha}
  // Progres pegas yang melewati batas dijepit, nilai tidak
  // hingga dianggap tertutup.
  assertEquals(24f,radiusBlurPanelDp(1.2f),0.0001f)
  assertEquals(0.32f,alphaGelapPanel(1.2f),0.0001f)
  assertEquals(0f,radiusBlurPanelDp(-0.2f),0.0001f)
  assertEquals(0f,alphaGelapPanel(-0.2f),0.0001f)
  assertEquals(0f,radiusBlurPanelDp(Float.NaN),0.0001f)
  assertEquals(0f,alphaGelapPanel(Float.NaN),0.0001f)}}

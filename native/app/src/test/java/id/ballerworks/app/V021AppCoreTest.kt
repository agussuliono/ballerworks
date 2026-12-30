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
  assertEquals(288f,lebarPanelDp(800f,1f),0.01f)
  // 84 tetap + 120 label x skala font.
  assertEquals(240f,lebarPanelDp(360f,1.3f),0.01f)
  // Audit CI 152: skala efektif panel dibatasi 1,3x, panel
  // font besar tidak lagi 324dp mendominasi layar.
  assertEquals(240f,lebarPanelDp(360f,2f),0.01f)
  assertEquals(240f,lebarPanelDp(360f,3f),0.01f)
  assertTrue(lebarPanelDp(320f,2f)<=304f)
  assertEquals(204f,lebarPanelDp(360f,Float.NaN),0.01f)}
 // Panel v0.237: blur dinamis dihapus, gelap scrim tetap
 // mengikuti satu progres panel yang sama, termasuk saat
 // menutup sampai normal lagi.
 @Test fun gelapPanelMengikutiSatuProgres(){
  assertEquals(0f,alphaGelapPanel(0f),0.0001f)
  assertEquals(0.32f,alphaGelapPanel(1f),0.0001f)
  assertEquals(0.16f,alphaGelapPanel(0.5f),0.0001f)
  var alphaSebelumnya=-1f
  for(langkah in 0..100){
   val alpha=alphaGelapPanel(langkah/100f)
   assertTrue(alpha>=alphaSebelumnya)
   alphaSebelumnya=alpha}
  assertEquals(0.32f,alphaGelapPanel(1.2f),0.0001f)
  assertEquals(0f,alphaGelapPanel(-0.2f),0.0001f)
  assertEquals(0f,alphaGelapPanel(Float.NaN),0.0001f)}
}

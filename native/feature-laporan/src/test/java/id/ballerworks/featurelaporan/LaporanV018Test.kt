package id.ballerworks.featurelaporan
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/** Regresi perbaikan deep bug detection v0.18 area Laporan. */
class LaporanV018Test{
 @Test fun batasEkspresiNumpad23(){
  assertEquals(23,MAKS_PANJANG_EKSPRESI)
  // Empat suku lima digit plus tiga tanda tambah tepat 23.
  assertEquals(MAKS_PANJANG_EKSPRESI,
   "12345+12345+12345+12345".length)}

 @Test fun jedaKirimWaHanyaSesudahBerhasil(){
  // Belum pernah berhasil: kiriman pertama selalu boleh dan
  // kegagalan yang tidak dicatat tidak mengunci percobaan lagi.
  assertTrue(bolehKirimWA(10_000L,0L))
  assertFalse(bolehKirimWA(13_999L,10_000L))
  assertTrue(bolehKirimWA(14_000L,10_000L))}

 @Test fun cadanganBawahMengikutiTinggiAktual(){
  // Font normal: cadangan bawaan dipertahankan persis.
  assertEquals(128f,cadanganBawahDp(97f,128f,31f))
  assertEquals(320f,cadanganBawahDp(267f,320f,53f))
  // Font 200 persen: dock dan numpad aktual lebih tinggi dan
  // cadangan guliran ikut naik di atas cadangan bawaan.
  assertEquals(164f,cadanganBawahDp(133f,128f,31f))
  assertEquals(383f,cadanganBawahDp(330f,320f,53f))
  // Belum terukur: cadangan bawaan yang dipakai.
  assertEquals(128f,cadanganBawahDp(0f,128f,31f))}

 @Test fun lantaiDonorMinimal44Dp(){
  // Satuan grid layar 360dp sekitar 49,5dp: donor kosong tidak
  // menyempit di bawah target sentuh 44dp.
  assertEquals(44f,lantaiDonorDp(49.5f,"-",1f))
  assertEquals(44f,lantaiDonorDp(49.5f,"-",2f))
  // Isi donor panjang tetap muat: lantai naik sampai satuan.
  assertEquals(49.5f,lantaiDonorDp(49.5f,"123456",1f))
  // Layar sangat sempit dengan satuan di bawah 44dp: donor
  // tidak menyempit sama sekali dari lebar satuannya.
  assertEquals(39.5f,lantaiDonorDp(39.5f,"-",1f))}
}

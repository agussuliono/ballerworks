package id.ballerworks.coredata
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class PengaturanTest{
 @Test fun bawaanSamaV512(){
  val p=Pengaturan()
  org.junit.jupiter.api.Assertions.assertEquals("sistem",p.tema);org.junit.jupiter.api.Assertions.assertTrue(p.tanggalOtomatis);org.junit.jupiter.api.Assertions.assertTrue(p.getar)
  org.junit.jupiter.api.Assertions.assertEquals(-10,p.tolBawah);org.junit.jupiter.api.Assertions.assertEquals(60,p.tolAtas)
  org.junit.jupiter.api.Assertions.assertEquals(6,p.gfGap);org.junit.jupiter.api.Assertions.assertEquals(0,p.gfPad);org.junit.jupiter.api.Assertions.assertEquals("BCP G5",p.gfTeks)
  // V06: bawaan chip gelap menyala.
  org.junit.jupiter.api.Assertions.assertEquals("kustom",p.gfTeksGaya);org.junit.jupiter.api.Assertions.assertTrue(p.gfLatarOn)
 }
 @Test fun polaFavoritPerJumlahFoto(){
  var p=Pengaturan()
  p=p.denganPolaFavorit(8,"ref8").denganPolaFavorit(6,"grid6")
  org.junit.jupiter.api.Assertions.assertEquals("ref8",p.polaFavorit(8));org.junit.jupiter.api.Assertions.assertEquals("grid6",p.polaFavorit(6))
  org.junit.jupiter.api.Assertions.assertNull(p.polaFavorit(5))
  // Kustom tidak pernah jadi favorit (v5.12), jumlah di luar 1-10 ditolak.
  org.junit.jupiter.api.Assertions.assertEquals(p,p.denganPolaFavorit(8,"custom"))
  org.junit.jupiter.api.Assertions.assertEquals(p,p.denganPolaFavorit(11,"grid9"))
  // Entri rusak diabaikan, bukan crash.
  org.junit.jupiter.api.Assertions.assertEquals("grid6",Pengaturan(gfPolaFav="rusak;6=grid6;=x;9=").polaFavorit(6))
 }
 @Test fun normalisasiMenjepitNilaiRusak(){
  val p=Pengaturan(tema="aneh",gfGap=999,gfPad=-5,gfKolomKustom=99,
   gfTeksUkuran=100f,gfTeksGaya="aneh",gfTepiTebal=1).ternormalisasi()
  org.junit.jupiter.api.Assertions.assertEquals("sistem",p.tema);org.junit.jupiter.api.Assertions.assertEquals(16,p.gfGap);org.junit.jupiter.api.Assertions.assertEquals(0,p.gfPad)
  org.junit.jupiter.api.Assertions.assertEquals(5,p.gfKolomKustom);org.junit.jupiter.api.Assertions.assertEquals(32f,p.gfTeksUkuran)
  org.junit.jupiter.api.Assertions.assertEquals("shadow",p.gfTeksGaya);org.junit.jupiter.api.Assertions.assertEquals(6,p.gfTepiTebal)
 }

 @Test fun toleransiTerbalikDinormalisasi(){
  val p=Pengaturan(tolBawah=60,tolAtas=-10).ternormalisasi()
  org.junit.jupiter.api.Assertions.assertEquals(-10,p.tolBawah);org.junit.jupiter.api.Assertions.assertEquals(60,p.tolAtas)}
 @Test fun normalisasiWarnaNaNDanFavoritRusak(){
  val p=Pengaturan(gfBg="bukan-warna",gfTeksWarna="#12345",
   gfTeksUkuran=Float.NaN,
   gfPolaFav="8=ref8;99=grid9;6=custom;rusak;6=grid6").ternormalisasi()
  org.junit.jupiter.api.Assertions.assertEquals("#000000",p.gfBg);org.junit.jupiter.api.Assertions.assertEquals("#ffffff",p.gfTeksWarna)
  org.junit.jupiter.api.Assertions.assertEquals(11f,p.gfTeksUkuran)
  org.junit.jupiter.api.Assertions.assertEquals("ref8",p.polaFavorit(8));org.junit.jupiter.api.Assertions.assertEquals("grid6",p.polaFavorit(6))
  org.junit.jupiter.api.Assertions.assertNull(p.polaFavorit(99))
  org.junit.jupiter.api.Assertions.assertEquals("#A3E635",Pengaturan(gfBg="#A3E635").ternormalisasi().gfBg)
 }
 @Test fun tulisRetryTerbatasSampaiSukses(){
  var percobaan=0
  assertTrue(tulisDenganRetry(3){++percobaan>=3})
  assertEquals(3,percobaan)
  percobaan=0
  assertFalse(tulisDenganRetry(3){percobaan++;false})
  assertEquals(3,percobaan)
  // Draft flush: percobaan awal ditambah satu kali lagi.
  percobaan=0
  assertFalse(tulisDenganRetry(2){percobaan++;false})
  assertEquals(2,percobaan)
  // Pengecualian commit diperlakukan sebagai kegagalan.
  percobaan=0
  assertTrue(tulisDenganRetry(3){
   if(++percobaan<2)throw RuntimeException("commit gagal")
   true})}
 @Test fun urutanDraftFlushMenolakDebounceLama(){
  assertTrue(bolehTulisDraft(10L,9L))
  assertTrue(bolehTulisDraft(10L,10L))
  assertFalse(bolehTulisDraft(9L,10L))
  assertTrue(bolehTulisDraft(0L,10L))}
 // Bug v0.21: banner satu boolean bersama, sukses sumber
 // lain menghapus peringatan draft. Status per sumber wajib
 // hanya berubah oleh hasil sumber itu sendiri.
 @Test fun gagalAutosavePerSumberTidakSalingMenghapus(){
  var gagal=emptySet<SumberAutosave>()
  gagal=perbaruiGagalAutosave(gagal,SumberAutosave.DRAFT,false)
  assertEquals(setOf(SumberAutosave.DRAFT),gagal)
  // Pengaturan sukses sesudahnya: peringatan draft tetap ada.
  gagal=perbaruiGagalAutosave(gagal,SumberAutosave.PENGATURAN,true)
  assertEquals(setOf(SumberAutosave.DRAFT),gagal)
  gagal=perbaruiGagalAutosave(gagal,SumberAutosave.PENGATURAN,false)
  assertEquals(setOf(SumberAutosave.DRAFT,
   SumberAutosave.PENGATURAN),gagal)
  // Draft sukses hanya menghapus draft.
  gagal=perbaruiGagalAutosave(gagal,SumberAutosave.DRAFT,true)
  assertEquals(setOf(SumberAutosave.PENGATURAN),gagal)
  gagal=perbaruiGagalAutosave(gagal,SumberAutosave.PENGATURAN,true)
  assertTrue(gagal.isEmpty())}
 @Test fun migrasiChipGelapV06Sekali(){
  // Data lama tanpa penanda: sekali jadi kustom berlatar.
  val lama=Pengaturan(gfTeksGaya="shadow",gfLatarOn=false,
   gfChipGelapV06=false).ternormalisasi()
  org.junit.jupiter.api.Assertions.assertEquals("kustom",lama.gfTeksGaya)
  org.junit.jupiter.api.Assertions.assertTrue(lama.gfLatarOn)
  org.junit.jupiter.api.Assertions.assertTrue(lama.gfChipGelapV06)
  // Sesudah migrasi pengguna bebas mematikan latar.
  val mati=lama.copy(gfTeksGaya="shadow",gfLatarOn=false)
   .ternormalisasi()
  org.junit.jupiter.api.Assertions.assertEquals("shadow",mati.gfTeksGaya)
  org.junit.jupiter.api.Assertions.assertFalse(mati.gfLatarOn)}
}

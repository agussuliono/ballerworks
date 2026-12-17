package id.ballerworks.featurelaporan
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * Regresi urutan Mas: sentuh Shift, pilih Shift, sentuh Shift lagi.
 * Pil pada sentuhan kedua wajib tetap terbuka sampai pilihan baru
 * atau tutup eksplisit. Model sesi di sini meniru ubahBand:
 * sesi naik pada tiap buka, tutup, dan ganti jenis band.
 */
class ShiftBandTest{
 @Test fun bukaPilihBukaLagiTidakMenutupSendiri(){
  var band:String?=null
  var sesi=0
  var token=-1
  var jadwal=0
  fun ubahBand(jenisBaru:String?){
   if(band==jenisBaru)return
   band=jenisBaru;sesi++}
  fun effectBolehMenutup():Boolean=
   jadwal>0&&bolehTutupShiftTerjadwal(token,sesi,band)

  // Sentuhan pertama membuka pil; belum ada jadwal tutup.
  ubahBand("shift")
  assertFalse(effectBolehMenutup())

  // Memilih Shift menjadwalkan tutup untuk sesi ini saja.
  token=sesi;jadwal++
  assertTrue(effectBolehMenutup())

  // Timer sesi itu menutup band sesudah jeda.
  ubahBand(null)
  assertFalse(effectBolehMenutup())

  // Sentuhan kedua membuka lagi. LaunchedEffect jadwal lama
  // berjalan lagi saat pil masuk komposisi ulang, tetapi token
  // sesi lama wajib gugur sehingga pil tetap terbuka.
  ubahBand("shift")
  assertFalse(effectBolehMenutup())
  assertEquals("shift",band)

  // Pilihan baru pada sesi kedua tetap boleh menutup sendiri.
  token=sesi;jadwal++
  assertTrue(effectBolehMenutup())

  // Tutup eksplisit lalu buka lagi juga menggugurkan token lama.
  ubahBand(null);ubahBand("shift")
  assertFalse(effectBolehMenutup())

  // Ganti jenis lalu kembali ke Shift tidak menghidupkan timer.
  ubahBand("mesin")
  assertFalse(effectBolehMenutup())
  ubahBand("shift")
  assertFalse(effectBolehMenutup())
 }

 @Test fun flushDraftHanyaOnStop(){
  assertTrue(perluFlushDraft("ON_STOP"))
  assertFalse(perluFlushDraft("ON_PAUSE"))
  assertFalse(perluFlushDraft("ON_START"))}

 @Test fun jedaTutupShift(){
  assertEquals(300L,jedaTutupShiftMs(sama=false,kurangiGerak=false))
  assertEquals(240L,jedaTutupShiftMs(sama=true,kurangiGerak=false))
  assertEquals(0L,jedaTutupShiftMs(sama=false,kurangiGerak=true))
  assertEquals(0L,jedaTutupShiftMs(sama=true,kurangiGerak=true))
 }

 @Test fun shiftDanIndikatorDijepitKeRentangSah(){
  assertEquals(1,normalisasiShift(0))
  assertEquals(1,normalisasiShift(1))
  assertEquals(2,normalisasiShift(2))
  assertEquals(3,normalisasiShift(3))
  assertEquals(3,normalisasiShift(4))
  assertEquals(0,indeksIndikatorShift(1))
  assertEquals(1,indeksIndikatorShift(2))
  assertEquals(2,indeksIndikatorShift(3))
  assertEquals(0,indeksIndikatorShift(-9))
  assertEquals(2,indeksIndikatorShift(99))
 }

 @Test fun tinggiBandMengikutiJenis(){
  // Spacer 8 + pil Shift 50 memberi opsi sentuh 44 sesudah
  // padding 3 di tiap sisi; editor lain tetap 44.
  assertEquals(58f,tinggiBandTerbukaDp("shift"))
  assertEquals(52f,tinggiBandTerbukaDp("tanggal"))
  assertEquals(52f,tinggiBandTerbukaDp("mesin"))
  assertEquals(52f,tinggiBandTerbukaDp(null))
 }
}

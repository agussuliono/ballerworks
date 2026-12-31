package id.ballerworks.featuregridfoto

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException

class GaleriG2Test{
 private val zona=ZoneId.of("Asia/Jakarta")
 private val hariIni=LocalDate.of(2026,12,31)
 private fun millis(iso:String)=Instant.parse(iso).toEpochMilli()
 private val kemarin=millis("2026-12-30T16:59:59Z")
 private val kini=millis("2026-12-30T17:00:00Z")
 @Test fun tanggalAmbilUtamaDanFallbackDetik(){
  assertEquals(kini,tanggalGaleriMillis(kini,1000L))
  assertEquals(1_700_000_000_000L,tanggalGaleriMillis(null,1_700_000_000L))
  assertEquals(9_000L,tanggalGaleriMillis(0L,9L))
  assertEquals(9_000L,tanggalGaleriMillis(-1L,9L))
  assertEquals(0L,tanggalGaleriMillis(null,0L))
  assertEquals(0L,tanggalGaleriMillis(0L,-1L))
  assertEquals(0L,tanggalGaleriMillis(0L,Long.MAX_VALUE))
 }
 @Test fun kelompokKontiguZonaLokalDanUrutanTidakBerubah(){
  val sumber=listOf(kini+10,kini,kemarin,kemarin-500,0L)
  val bagian=bagianTanggalGaleri(sumber,0,zona)
  assertEquals(listOf(
   BagianTanggalGaleri(hariIni,0,2),
   BagianTanggalGaleri(hariIni.minusDays(1),2,2),
   BagianTanggalGaleri(null,4,1)),bagian)
  assertEquals(sumber,bagian.flatMap{sumber.subList(it.awal,it.awal+it.jumlah)})
  val terbalik=sumber.reversed()
  val naik=bagianTanggalGaleri(terbalik,1,zona)
  assertEquals(listOf(null,hariIni.minusDays(1),hariIni),naik.map{it.tanggal})
  assertEquals(terbalik,naik.flatMap{terbalik.subList(it.awal,it.awal+it.jumlah)})
 }
 @Test fun urutanNamaDanUkuranTidakMendapatHeaderTanggal(){
  for(urut in 2..5)assertTrue(bagianTanggalGaleri(listOf(kemarin,kini,0L),urut,zona).isEmpty())
  assertTrue(bagianTanggalGaleri(emptyList(),0,zona).isEmpty())
 }
 @Test fun satuGrupDapatBerlanjutHalamanDanIndeksAwalTetap(){
  val halaman1=List(118){kini+it}+listOf(kemarin,kemarin-1000L)
  val bagian1=bagianTanggalGaleri(halaman1,0,zona)
  val halaman2=halaman1+listOf(kemarin-2000L,0L)
  val bagian2=bagianTanggalGaleri(halaman2,0,zona)
  assertEquals(bagian1.first(),bagian2.first())
  assertEquals(bagian1.last().awal,bagian2[1].awal)
  assertEquals(3,bagian2[1].jumlah)
  assertEquals(BagianTanggalGaleri(null,121,1),bagian2.last())
  assertEquals(halaman2.size,bagian2.sumOf{it.jumlah})
 }
 @Test fun tanggalTidakDiketahuiDanTahunBedaDapatDibaca(){
  assertEquals("Hari ini",labelTanggalGaleri(hariIni,hariIni))
  assertEquals("Kemarin",labelTanggalGaleri(hariIni.minusDays(1),hariIni))
  assertEquals("29 Desember",labelTanggalGaleri(hariIni.minusDays(2),hariIni))
  assertEquals("1 Januari 2025",labelTanggalGaleri(LocalDate.of(2025,1,1),hariIni))
  assertEquals("Tanggal tidak diketahui",labelTanggalGaleri(null,hariIni))
 }
 @Test fun pagingTidakDihitungDariHeaderAtauJumlahBaris(){
  val indeksFoto=(0..119).associateBy{"content://media/external/images/media/$it"}
  val sebelum=listOf("tanggal:content://media/external/images/media/60",
   "content://media/external/images/media/90","content://media/external/images/media/91")
  assertEquals(91,indeksFotoTerakhirGaleri(sebelum,indeksFoto))
  assertFalse(perluHalamanGaleri(120,indeksFotoTerakhirGaleri(sebelum,indeksFoto)))
  val dekat=listOf("tanggal:content://media/external/images/media/95",
   "content://media/external/images/media/96")
  assertTrue(perluHalamanGaleri(120,indeksFotoTerakhirGaleri(dekat,indeksFoto)))
  assertFalse(perluHalamanGaleri(120,indeksFotoTerakhirGaleri(listOf("tanggal:x"),indeksFoto)))
  assertFalse(perluHalamanGaleri(0,1))
 }
 @Test fun sortMasihEnamDanTieBreakerTidakBerubah(){
  assertTrue(urutanGaleriSql(0).contains("CASE WHEN datetaken>0"))
  assertTrue(urutanGaleriSql(0).endsWith("_id DESC"))
  assertTrue(urutanGaleriSql(1).endsWith("_id ASC"))
  assertTrue(urutanGaleriSql(2).contains("_display_name COLLATE NOCASE ASC"))
  assertTrue(urutanGaleriSql(3).contains("_display_name COLLATE NOCASE DESC"))
  assertTrue(urutanGaleriSql(4).contains("_size DESC"))
  assertTrue(urutanGaleriSql(5).contains("_size ASC"))
 }
 @Test fun providerYangMenolakEkspresiTanggalMendapatFallbackKolom(){
  val mencoba=mutableListOf<String>()
  val hasil=muatUrutanGaleriAwal(0){sql->
   mencoba.add(sql)
   if(sql.contains("CASE WHEN"))throw IllegalArgumentException("sort grammar")
   listOf(1,2,3)}
  assertEquals(listOf(urutanGaleriSql(0),fallbackUrutanTanggalGaleri(0)),mencoba)
  assertEquals(listOf(1,2,3),hasil.hasil)
  assertEquals("datetaken DESC, date_modified DESC, _id DESC",hasil.sql)
  val izin=muatUrutanGaleriAwal(1){sql->
   if(sql.contains("CASE WHEN"))throw SecurityException("sort grammar")
   listOf(3,2,1)}
  assertEquals("datetaken ASC, date_modified ASC, _id ASC",izin.sql)
 }
 @Test fun fallbackTidakMenelanKesalahanIzinAtauSortYangLain(){
  assertThrows(SecurityException::class.java){
   muatUrutanGaleriAwal(0){throw SecurityException("no permission")}}
  var jumlah=0
  assertThrows(IllegalArgumentException::class.java){
   muatUrutanGaleriAwal(2){jumlah++;throw IllegalArgumentException("invalid")}}
  assertEquals(1,jumlah)
  val utama=muatUrutanGaleriAwal(0){"OK"}
  assertEquals(urutanGaleriSql(0),utama.sql)
 }
 @Test fun thumbnailSementaraPulihDenganJedaTerbatas()=runBlocking{
  var jumlah=0;val jeda=mutableListOf<Long>()
  val hasil=muatThumbnailTerbatas(ambil={
   jumlah++
   if(jumlah==3)HasilMuatThumbnail("gambar",false)
   else HasilMuatThumbnail<String>(null,true)
  },tunggu={jeda.add(it)})
  assertEquals("gambar",hasil)
  assertEquals(3,jumlah)
  assertEquals(listOf(140L,320L),jeda)
 }
 @Test fun thumbnailPermanenDanGagalBerulangTidakLoop()=runBlocking{
  var jumlah=0;val jeda=mutableListOf<Long>()
  assertNull(muatThumbnailTerbatas(ambil={
   jumlah++;HasilMuatThumbnail<String>(null,false)
  },tunggu={jeda.add(it)}))
  assertEquals(1,jumlah);assertTrue(jeda.isEmpty())
  jumlah=0
  assertNull(muatThumbnailTerbatas(ambil={
   jumlah++;HasilMuatThumbnail<String>(null,true)
  },tunggu={jeda.add(it)}))
  assertEquals(4,jumlah);assertEquals(listOf(140L,320L,720L),jeda)
 }
 @Test fun thumbnailPembatalanTidakDitelan()=runBlocking{
  var jumlah=0
  try{
   muatThumbnailTerbatas<String>(ambil={
    jumlah++;throw CancellationException("keluar galeri")
   },tunggu={fail("Tidak boleh menunggu saat dibatalkan")})
   fail("Cancellation harus diteruskan")
  }catch(_:CancellationException){assertEquals(1,jumlah)}
 }
}

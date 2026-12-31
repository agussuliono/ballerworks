package id.ballerworks.coredata

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

class RiwayatLaporanTest {
 private val tanggal=LocalDate.of(2026,12,31).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
 private val draft=DraftLaporan("8|3|88|5|6|12|357|28544||",false,tanggal,true,"G5",1,null,"Catatan")
 private val laporan=EntriRiwayat(draft,28544,356,285440,"Cocok","Laporan G5",-10,60,100)
 @Test fun duplicateExactSameSnapshotIdRegardlessOfSaveTime(){
  assertEquals(laporan.id,laporan.copy(disimpanMillis=200,draft=draft.copy(urutan=81)).id)
 }
 @Test fun revisionsAtSameDateMachineShiftNeverOverwrite(){
  assertNotEquals(laporan.id,laporan.copy(draft=draft.copy(nilai="8|3|88|5|6|13|357|28544||"),nettoPres=28545).id)
  assertNotEquals(laporan.id,laporan.copy(draft=draft.copy(catatan="Revisi")).id)
 }
 @Test fun searchDateMachineAndShift(){
  assertEquals("31/12/2026",laporan.tanggalLokal)
  assertTrue(cocokRiwayat(laporan,"G5 shift 1 31/12/2026"))
  assertTrue(cocokRiwayat(laporan,"2026-12-31"))
  assertFalse(cocokRiwayat(laporan,"G6"))
  assertFalse(cocokRiwayat(laporan,"2026-12-30"))
 }
 @Test fun savedToleranceAndOutputArePartOfIdentity(){
  assertNotEquals(laporan.id,laporan.copy(tolAtas=70).id)
  assertNotEquals(laporan.id,laporan.copy(isiPesan="Revisi teks").id)
 }
}

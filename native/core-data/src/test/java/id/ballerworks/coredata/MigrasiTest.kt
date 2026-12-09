package id.ballerworks.coredata
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
class MigrasiTest{
 @Test fun idempotentDanChecksum(){
  val p=Migrasi.buat("5.12",listOf("a","b"));val t=mutableSetOf<String>()
  assertEquals(2,Migrasi.importKe(p,t));assertEquals(0,Migrasi.importKe(p,t));assertEquals(2,t.size)
  assertThrows(IllegalArgumentException::class.java){Migrasi.importKe(p.copy(checksum="00"),mutableSetOf())}
 }
 @Test fun kosong(){val p=Migrasi.buat("5.12",emptyList());assertEquals(0,Migrasi.importKe(p,mutableSetOf()))}
}

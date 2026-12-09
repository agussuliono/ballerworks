package id.ballerworks.coredata
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class PengaturanTest{
 @Test fun bawaanSamaV512(){
  val p=Pengaturan()
  assertEquals("sistem",p.tema);assertTrue(p.tanggalOtomatis);assertTrue(p.getar)
  assertEquals(-10,p.tolBawah);assertEquals(60,p.tolAtas)
  assertEquals(6,p.gfGap);assertEquals(0,p.gfPad);assertEquals("BCP G5",p.gfTeks)
 }
 @Test fun polaFavoritPerJumlahFoto(){
  var p=Pengaturan()
  p=p.denganPolaFavorit(8,"ref8").denganPolaFavorit(6,"grid6")
  assertEquals("ref8",p.polaFavorit(8));assertEquals("grid6",p.polaFavorit(6))
  assertNull(p.polaFavorit(5))
  // Kustom tidak pernah jadi favorit (v5.12), jumlah di luar 1-10 ditolak.
  assertEquals(p,p.denganPolaFavorit(8,"custom"))
  assertEquals(p,p.denganPolaFavorit(11,"grid9"))
  // Entri rusak diabaikan, bukan crash.
  assertEquals("grid6",Pengaturan(gfPolaFav="rusak;6=grid6;=x;9=").polaFavorit(6))
 }
 @Test fun normalisasiMenjepitNilaiRusak(){
  val p=Pengaturan(tema="aneh",gfGap=999,gfPad=-5,gfKolomKustom=99,
   gfTeksUkuran=100f,gfTeksGaya="aneh",gfTepiTebal=1).ternormalisasi()
  assertEquals("sistem",p.tema);assertEquals(60,p.gfGap);assertEquals(0,p.gfPad)
  assertEquals(5,p.gfKolomKustom);assertEquals(22f,p.gfTeksUkuran)
  assertEquals("shadow",p.gfTeksGaya);assertEquals(6,p.gfTepiTebal)
 }

 @Test fun normalisasiWarnaNaNDanFavoritRusak(){
  val p=Pengaturan(gfBg="bukan-warna",gfTeksWarna="#12345",
   gfTeksUkuran=Float.NaN,
   gfPolaFav="8=ref8;99=grid9;6=custom;rusak;6=grid6").ternormalisasi()
  assertEquals("#000000",p.gfBg);assertEquals("#ffffff",p.gfTeksWarna)
  assertEquals(11f,p.gfTeksUkuran)
  assertEquals("ref8",p.polaFavorit(8));assertEquals("grid6",p.polaFavorit(6))
  assertNull(p.polaFavorit(99))
  assertEquals("#A3E635",Pengaturan(gfBg="#A3E635").ternormalisasi().gfBg)
 }
}

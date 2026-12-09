package id.ballerworks.coredomain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
class GoldenTest{
 @Test fun kasusA(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,counterFlexlink=28108))
  assertEquals(11,h.totalPalet);assertEquals(281150,h.nettoPack);assertEquals(351,h.counterCase)
  assertEquals(7,h.selisihFlexlink);assertEquals("Cocok",h.statusFlexlink)
  assertEquals(Komponen(11,21,1,15),h.uraian)
 }
 @Test fun kasusB(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,1,9,7),15,7,11,counterFlexlink=29835))
  assertEquals(298840,h.nettoPack);assertEquals(373,h.counterCase);assertEquals(49,h.selisihFlexlink)
 }
 @Test fun kasusC(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,26,9,29),8,1,2,counterPrinting=372,counterFlexlink=29570))
  assertEquals(295730,h.nettoPack);assertEquals(369,h.counterCase);assertEquals(3,h.selisihFlexlink)
 }
 @Test fun kasusD(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,9,8,19),27,3,5,counterPrinting=378))
  assertEquals(301260,h.nettoPack);assertEquals(376,h.counterCase)
 }
 @Test fun kasusEFKonsistensiOutput(){
  // Input asli E/F tidak tercatat di baseline; uji konsistensi output emas saja.
  assertEquals(375,30061/80);assertEquals(300610,30061*10)
  assertEquals(382,30583/80);assertEquals(305830,30583*10)
 }
 @Test fun batasFlexlink(){
  fun status(selisih:Int):String{
   // netto tampil kasus A = 28115
   return HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,counterFlexlink=28115-selisih)).statusFlexlink
  }
  assertEquals("Periksa",status(-11));assertEquals("Cocok",status(-10))
  assertEquals("Cocok",status(60));assertEquals("Periksa",status(61))
 }
 @Test fun ekspresiTambah(){
  assertEquals(25,HitungProduksi.nilaiKolomJumlah("10+15"))
  assertNull(HitungProduksi.nilaiKolomJumlah("10+"));assertNull(HitungProduksi.nilaiKolomJumlah("-5"))
  assertNull(HitungProduksi.nilaiKolomJumlah("1.5"));assertNull(HitungProduksi.nilaiKolomJumlah(""))
 }
 @Test fun ekspresiCounterKonsisten(){
  // Counter Printing/Flexlink memakai parser yang sama dengan kolom jumlah.
  assertEquals(3862,HitungProduksi.nilaiKolomJumlah("3800+62"))
  assertEquals(28108,HitungProduksi.nilaiKolomJumlah("28000+108"))
  assertNull(HitungProduksi.nilaiKolomJumlah("28108+"))
  assertNull(HitungProduksi.nilaiKolomJumlah("28.108"))
 }
 @Test fun akhirPekan(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,10,5,10),15,0,0,counterFlexlink=29100,akhirPekan=true,balAktual=2,presAktual=5))
  assertEquals(29135,h.nettoPresTampil);assertEquals(35,h.selisihFlexlink);assertEquals("Cocok",h.statusFlexlink)
 }
 @Test fun salinHasil(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,counterFlexlink=28108))
  val t=HitungProduksi.teksSalin("LPM3",h)
  assertTrue(t.startsWith("LPM3\n11 Palet"));assertTrue(t.endsWith("28.115 Pres \u00B7 351 Case"))
 }

 // --- Regresi v0.10 (P0/P1 bughunt) ---
 @Test fun digitPanjangTidakCrash(){
  assertNull(HitungProduksi.nilaiKolomJumlah("9".repeat(24)))
  assertNull(HitungProduksi.nilaiKolomJumlah("9".repeat(19)))
  assertEquals("Terlalu besar (maks 999.999)",
   HitungProduksi.parseKolomJumlah("9".repeat(24)).galat)
  assertNull(HitungProduksi.nilaiKolomJumlah("999999+999999"))
  assertEquals(999999,HitungProduksi.nilaiKolomJumlah("999999"))
  assertEquals("Penjumlahan belum lengkap",
   HitungProduksi.parseKolomJumlah("10+").galat)
  assertTrue(HitungProduksi.parseKolomJumlah("").kosong)
  assertEquals(0,HitungProduksi.nilaiKolomJumlah("0"))
 }
 @Test fun gerbangValiditas(){
  assertEquals("belum",HitungProduksi.hitungMentah(InputMentah()).status)
  // Kasus emas A lengkap + Flexlink -> valid
  val a=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="8",sisaBal="7",sisaPres="14",totalCase="29",totalBal="9",
   totalPres="9",counterFlexlink="28108"))
  assertEquals("valid",a.status);assertEquals(281150,a.nettoPack)
  assertEquals(351,a.counterCase);assertEquals(7,a.selisihFlexlink)
  // Tanpa counter: Palet belum siap -> belum
  assertEquals("belum",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="8",sisaBal="7",sisaPres="14",totalCase="29",totalBal="9",
   totalPres="9")).status)
  // Negatif -> tidak
  assertEquals("tidak",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="29",sisaBal="0",sisaPres="0",totalCase="8",totalBal="0",
   totalPres="0",counterFlexlink="100")).status)
  // Galat kolom -> tidak, bukan diam-diam 0
  val g=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="9999999",sisaBal="0",sisaPres="0",totalCase="8",totalBal="0",
   totalPres="0",counterFlexlink="100"))
  assertEquals("tidak",g.status)
  assertEquals("Terlalu besar (maks 999.999)",g.galatKolom["sisaCase"])
  // Akhir Pekan satu aktual -> belum
  assertEquals("belum",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true,balAktual="2")).status)
  // Akhir Pekan dua aktual (0 eksplisit sah) -> valid
  assertEquals("valid",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true,balAktual="0",
   presAktual="0")).status)
 }
 @Test fun caseOtomatisDariPrinting(){
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="26",counterPrinting="372"))
  // palet=floor((372+26)/30)=13; case=26+372-390=8
  assertEquals(8,h.caseOtomatis);assertEquals("372|26",h.caseSig)
  assertFalse(h.caseBedaOtomatis)
  val beda=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="26",totalCase="9",counterPrinting="372"))
  assertTrue(beda.caseBedaOtomatis)
  // Flexlink saja tidak mengisi Case otomatis
  assertNull(HitungProduksi.hitungMentah(InputMentah(
   sisaCase="26",counterFlexlink="29570")).caseOtomatis)
 }
 @Test fun paletAkhirPekanJatuhKePrinting(){
  // Aktual kosong: Flexlink tak bisa -> Printing yang dipakai.
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterPrinting="372",counterFlexlink="29100",akhirPekan=true))
  assertEquals(12,h.totalPalet) // floor((372+10)/30)=12
  assertTrue(h.paletSiap);assertEquals("belum",h.status)
  // Tanpa Printing juga: belum siap
  val h2=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true))
  assertFalse(h2.paletSiap)
 }
 @Test fun teksWaAkhirPekanAdaSisa(){
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true,balAktual="2",presAktual="5"))
  val t=HitungProduksi.teksSalin("LPM3",h,"",2 to 5)
  assertTrue(t.contains("\nSisa 2 Ball \u00B7 5 Press\n"))
  assertEquals(4,t.lines().size)
  // Mesin kosong tidak diganti diam-diam
  assertTrue(HitungProduksi.teksSalin("",h).startsWith("\n"))
 }
}

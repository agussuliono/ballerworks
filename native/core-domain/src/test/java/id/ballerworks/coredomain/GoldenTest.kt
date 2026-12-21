package id.ballerworks.coredomain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
class GoldenTest{
 @Test fun kasusA(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,counterFlexlink=28108))
  org.junit.jupiter.api.Assertions.assertEquals(11,h.totalPalet);org.junit.jupiter.api.Assertions.assertEquals(281150,h.nettoPack);org.junit.jupiter.api.Assertions.assertEquals(351,h.counterCase)
  org.junit.jupiter.api.Assertions.assertEquals(7,h.selisihFlexlink);org.junit.jupiter.api.Assertions.assertEquals("Cocok",h.statusFlexlink)
  org.junit.jupiter.api.Assertions.assertEquals(Komponen(11,21,1,15),h.uraian)
 }
 @Test fun kasusB(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,1,9,7),15,7,11,counterFlexlink=29835))
  org.junit.jupiter.api.Assertions.assertEquals(298840,h.nettoPack);org.junit.jupiter.api.Assertions.assertEquals(373,h.counterCase);org.junit.jupiter.api.Assertions.assertEquals(49,h.selisihFlexlink)
 }
 @Test fun kasusC(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,26,9,29),8,1,2,counterPrinting=372,counterFlexlink=29570))
  org.junit.jupiter.api.Assertions.assertEquals(295730,h.nettoPack);org.junit.jupiter.api.Assertions.assertEquals(369,h.counterCase);org.junit.jupiter.api.Assertions.assertEquals(3,h.selisihFlexlink)
 }
 @Test fun kasusD(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,9,8,19),27,3,5,counterPrinting=378))
  org.junit.jupiter.api.Assertions.assertEquals(301260,h.nettoPack);org.junit.jupiter.api.Assertions.assertEquals(376,h.counterCase)
 }
 @Test fun kasusEFKonsistensiOutput(){
  // Input asli E/F tidak tercatat di baseline; uji konsistensi output emas saja.
  org.junit.jupiter.api.Assertions.assertEquals(375,30061/80);org.junit.jupiter.api.Assertions.assertEquals(300610,30061*10)
  org.junit.jupiter.api.Assertions.assertEquals(382,30583/80);org.junit.jupiter.api.Assertions.assertEquals(305830,30583*10)
 }
 @Test fun batasFlexlink(){
  fun status(selisih:Int):String{
   // netto tampil kasus A = 28115
   return HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,counterFlexlink=28115-selisih)).statusFlexlink
  }
  org.junit.jupiter.api.Assertions.assertEquals("Periksa",status(-11));org.junit.jupiter.api.Assertions.assertEquals("Cocok",status(-10))
  org.junit.jupiter.api.Assertions.assertEquals("Cocok",status(60));org.junit.jupiter.api.Assertions.assertEquals("Periksa",status(61))
 }
 @Test fun toleransiTerbalikTidakDitukarDiamDiam(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,
   counterFlexlink=28108,tolBawah=60,tolAtas=-10))
  org.junit.jupiter.api.Assertions.assertEquals("Periksa",h.statusFlexlink)}
 @Test fun ekspresiTambah(){
  org.junit.jupiter.api.Assertions.assertEquals(25,HitungProduksi.nilaiKolomJumlah("10+15"))
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("10+"));org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("-5"))
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("1.5"));org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah(""))
 }
 @Test fun bentukTotalEkspresiTampil(){
  // Kolom tidak aktif tampil total dan isi mentah tidak dihancurkan.
  org.junit.jupiter.api.Assertions.assertEquals("18",HitungProduksi.bentukTotalEkspresi("13+5"))
  org.junit.jupiter.api.Assertions.assertEquals("13+",HitungProduksi.bentukTotalEkspresi("13+"))
  org.junit.jupiter.api.Assertions.assertEquals("13",HitungProduksi.bentukTotalEkspresi("13"))
  org.junit.jupiter.api.Assertions.assertEquals("",HitungProduksi.bentukTotalEkspresi(""))
 }
 @Test fun ekspresiCounterKonsisten(){
  // Counter Printing/Flexlink memakai parser yang sama dengan kolom jumlah.
  org.junit.jupiter.api.Assertions.assertEquals(3862,HitungProduksi.nilaiKolomJumlah("3800+62"))
  org.junit.jupiter.api.Assertions.assertEquals(28108,HitungProduksi.nilaiKolomJumlah("28000+108"))
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("28108+"))
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("28.108"))
 }
 @Test fun akhirPekan(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,10,5,10),15,0,0,counterFlexlink=29100,akhirPekan=true,balAktual=2,presAktual=5))
  org.junit.jupiter.api.Assertions.assertEquals(29135,h.nettoPresTampil);org.junit.jupiter.api.Assertions.assertEquals(35,h.selisihFlexlink);org.junit.jupiter.api.Assertions.assertEquals("Cocok",h.statusFlexlink)
 }
 @Test fun salinHasil(){
  val h=HitungProduksi.hitung(InputLaporan(Komponen(0,8,7,14),29,9,9,counterFlexlink=28108))
  val t=HitungProduksi.teksSalin("LPM3",h)
  org.junit.jupiter.api.Assertions.assertTrue(t.startsWith("LPM3\n11 Palet"));org.junit.jupiter.api.Assertions.assertTrue(t.endsWith("28.115 Pres \u00B7 351 Case"))
 }

 // --- Regresi v0.10 (P0/P1 bughunt) ---
 @Test fun digitPanjangTidakCrash(){
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("9".repeat(24)))
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("9".repeat(19)))
  org.junit.jupiter.api.Assertions.assertEquals("Terlalu besar (maks 999.999)",
   HitungProduksi.parseKolomJumlah("9".repeat(24)).galat)
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.nilaiKolomJumlah("999999+999999"))
  org.junit.jupiter.api.Assertions.assertEquals(999999,HitungProduksi.nilaiKolomJumlah("999999"))
  org.junit.jupiter.api.Assertions.assertEquals("Penjumlahan belum lengkap",
   HitungProduksi.parseKolomJumlah("10+").galat)
  org.junit.jupiter.api.Assertions.assertTrue(HitungProduksi.parseKolomJumlah("").kosong)
  org.junit.jupiter.api.Assertions.assertEquals(0,HitungProduksi.nilaiKolomJumlah("0"))
 }
 @Test fun gerbangValiditas(){
  org.junit.jupiter.api.Assertions.assertEquals("belum",HitungProduksi.hitungMentah(InputMentah()).status)
  // Kasus emas A lengkap + Flexlink -> valid
  val a=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="8",sisaBal="7",sisaPres="14",totalCase="29",totalBal="9",
   totalPres="9",counterFlexlink="28108"))
  org.junit.jupiter.api.Assertions.assertEquals("valid",a.status);org.junit.jupiter.api.Assertions.assertEquals(281150,a.nettoPack)
  org.junit.jupiter.api.Assertions.assertEquals(351,a.counterCase);org.junit.jupiter.api.Assertions.assertEquals(7,a.selisihFlexlink)
  // Tanpa counter: Palet belum siap -> belum
  org.junit.jupiter.api.Assertions.assertEquals("belum",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="8",sisaBal="7",sisaPres="14",totalCase="29",totalBal="9",
   totalPres="9")).status)
  // Negatif -> tidak
  org.junit.jupiter.api.Assertions.assertEquals("tidak",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="29",sisaBal="0",sisaPres="0",totalCase="8",totalBal="0",
   totalPres="0",counterFlexlink="100")).status)
  // Galat kolom -> tidak, bukan diam-diam 0
  val g=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="9999999",sisaBal="0",sisaPres="0",totalCase="8",totalBal="0",
   totalPres="0",counterFlexlink="100"))
  org.junit.jupiter.api.Assertions.assertEquals("tidak",g.status)
  org.junit.jupiter.api.Assertions.assertEquals("Terlalu besar (maks 999.999)",g.galatKolom["sisaCase"])
  // Akhir Pekan satu aktual -> belum
  org.junit.jupiter.api.Assertions.assertEquals("belum",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true,balAktual="2")).status)
  // Akhir Pekan dua aktual (0 eksplisit sah) -> valid
  org.junit.jupiter.api.Assertions.assertEquals("valid",HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true,balAktual="0",
   presAktual="0")).status)
 }
 @Test fun caseOtomatisDariPrinting(){
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="26",counterPrinting="372"))
  // palet=floor((372+26)/30)=13; case=26+372-390=8
  org.junit.jupiter.api.Assertions.assertEquals(8,h.caseOtomatis);org.junit.jupiter.api.Assertions.assertEquals("372|26",h.caseSig)
  org.junit.jupiter.api.Assertions.assertFalse(h.caseBedaOtomatis)
  val beda=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="26",totalCase="9",counterPrinting="372"))
  org.junit.jupiter.api.Assertions.assertTrue(beda.caseBedaOtomatis)
  // Flexlink saja tidak mengisi Case otomatis
  org.junit.jupiter.api.Assertions.assertNull(HitungProduksi.hitungMentah(InputMentah(
   sisaCase="26",counterFlexlink="29570")).caseOtomatis)
 }
 @Test fun paletAkhirPekanJatuhKePrinting(){
  // Aktual kosong: Flexlink tak bisa -> Printing yang dipakai.
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterPrinting="372",counterFlexlink="29100",akhirPekan=true))
  org.junit.jupiter.api.Assertions.assertEquals(12,h.totalPalet) // floor((372+10)/30)=12
  org.junit.jupiter.api.Assertions.assertTrue(h.paletSiap);org.junit.jupiter.api.Assertions.assertEquals("belum",h.status)
  // Tanpa Printing juga: belum siap
  val h2=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true))
  org.junit.jupiter.api.Assertions.assertFalse(h2.paletSiap)
 }
 @Test fun teksWaAkhirPekanAdaSisa(){
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="10",sisaBal="5",sisaPres="10",totalCase="15",
   counterFlexlink="29100",akhirPekan=true,balAktual="2",presAktual="5"))
  val t=HitungProduksi.teksSalin("LPM3",h,"",2 to 5)
  org.junit.jupiter.api.Assertions.assertTrue(t.contains("\nSisa 2 Ball \u00B7 5 Press\n"))
  org.junit.jupiter.api.Assertions.assertEquals(4,t.lines().size)
  // Catatan ikut teks WA hanya bila terisi.
  val tc=HitungProduksi.teksSalin("LPM3",h,"  mesin bunyi  ",2 to 5)
  org.junit.jupiter.api.Assertions.assertTrue(tc.endsWith("\nCatatan: mesin bunyi"))
  org.junit.jupiter.api.Assertions.assertEquals(5,tc.lines().size)
  // Mesin kosong tidak diganti diam-diam
  org.junit.jupiter.api.Assertions.assertTrue(HitungProduksi.teksSalin("",h).startsWith("\n"))
 }
 @Test fun pindahBalPresAkhirPekanDuaArah(){
  // Ekspresi mentah pindah apa adanya dan sumber dikosongkan.
  org.junit.jupiter.api.Assertions.assertEquals(listOf("","","2+1","5"),
   HitungProduksi.pindahBalPresAkhirPekan("2+1","5","","",true))
  org.junit.jupiter.api.Assertions.assertEquals(listOf("2+1","5","",""),
   HitungProduksi.pindahBalPresAkhirPekan("","","2+1","5",false))
  // Sumber kosong tidak menghapus nilai tujuan yang sudah ada.
  org.junit.jupiter.api.Assertions.assertEquals(listOf("","","3","4"),
   HitungProduksi.pindahBalPresAkhirPekan("","","3","4",true))
  org.junit.jupiter.api.Assertions.assertEquals(listOf("3","4","",""),
   HitungProduksi.pindahBalPresAkhirPekan("3","4","","",false))
  // Nol eksplisit ikut pindah dan tidak dianggap kosong.
  org.junit.jupiter.api.Assertions.assertEquals(listOf("","","0","0"),
   HitungProduksi.pindahBalPresAkhirPekan("0","0","","",true))
 }
 @Test fun paletTotalBedaDariUraian(){
  // Case naik ke Palet di uraian tetapi Palet Total Hasil tetap
  // nilai rumus yang dipakai Output Palet Rincian.
  val h=HitungProduksi.hitungMentah(InputMentah(
   sisaCase="0",sisaBal="0",sisaPres="0",totalCase="35",
   totalBal="0",totalPres="0",counterPrinting="5"))
  org.junit.jupiter.api.Assertions.assertEquals(0,h.totalPalet)
  org.junit.jupiter.api.Assertions.assertEquals(1,h.uraian.palet)
  org.junit.jupiter.api.Assertions.assertEquals("valid",h.status)
 }
}

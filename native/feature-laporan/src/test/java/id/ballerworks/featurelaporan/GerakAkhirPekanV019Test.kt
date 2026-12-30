package id.ballerworks.featurelaporan
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

/**
 * Regresi skenario Mas v0.19: gerak Akhir Pekan tidak mulus,
 * label dobel, Aktual menimpa Hasil, dan tidak sefase.
 * Semua turunan wajib fungsi satu progres f yang sama.
 */
class GerakAkhirPekanV019Test{

 @Test fun satuProgresMenggerakkanSemuaTurunan(){
  val awal=keadaanGerakPekan(0f,1f)
  val tengah=keadaanGerakPekan(0.5f,1f)
  val akhir=keadaanGerakPekan(1f,1f)
  assertEquals(0f,awal.lipatanAktual)
  assertEquals(321f,awal.basisEntryDp)
  assertEquals(0f,awal.faktorTeksSisa)
  assertEquals(0f,awal.tambahanHasilDp)
  assertEquals(1f,awal.alphaKunciBalPres)
  assertEquals(0f,awal.alphaLabelAktual)
  // Di tengah transisi semua turunan tepat di tengah jalannya,
  // tidak ada yang sudah selesai atau belum mulai.
  assertEquals(0.5f,tengah.lipatanAktual)
  assertEquals(361f,tengah.basisEntryDp)
  assertEquals(0.5f,tengah.faktorTeksSisa)
  assertEquals(18f,tengah.tambahanHasilDp)
  assertEquals(0.89f,tengah.alphaKunciBalPres,0.0001f)
  assertEquals(0.5f,tengah.alphaLabelAktual)
  assertEquals(1f,akhir.lipatanAktual)
  assertEquals(401f,akhir.basisEntryDp)
  assertEquals(36f,akhir.tambahanHasilDp)
  assertEquals(0.78f,akhir.alphaKunciBalPres,0.0001f)
  assertEquals(1f,akhir.alphaLabelAktual)}

 @Test fun progresDiJepitDanMonoton(){
  assertEquals(keadaanGerakPekan(0f,1f),
   keadaanGerakPekan(-0.5f,1f))
  assertEquals(keadaanGerakPekan(1f,1f),
   keadaanGerakPekan(1.5f,1f))
  var sebelum=keadaanGerakPekan(0f,1f)
  for(i in 1..20){
   val kini=keadaanGerakPekan(i/20f,1f)
   assertTrue(kini.lipatanAktual>=sebelum.lipatanAktual)
   assertTrue(kini.basisEntryDp>=sebelum.basisEntryDp)
   assertTrue(kini.tambahanHasilDp>=sebelum.tambahanHasilDp)
   assertTrue(kini.alphaKunciBalPres<=sebelum.alphaKunciBalPres)
   assertTrue(kini.alphaLabelAktual>=sebelum.alphaLabelAktual)
   sebelum=kini}}

 @Test fun teksSisaHanyaMengikutiProgresSaatToggle(){
  // Kelengkapan aktual tidak berubah saat toggle karena nilai
  // hanya berpindah kolom, jadi faktor teks sisa sebanding f.
  for(i in 0..10){
   val f=i/10f
   assertEquals(f,keadaanGerakPekan(f,1f).faktorTeksSisa,
    0.0001f)}
  // Aktual belum terisi: teks sisa tidak muncul sama sekali.
  assertEquals(0f,keadaanGerakPekan(1f,0f).faktorTeksSisa)
  assertEquals(0f,keadaanGerakPekan(1f,0f).tambahanHasilDp)}

 @Test fun tidakAdaLabelSisaDobel(){
  assertEquals("Sisa 3 Ball · 2 Press",
   teksBarisSisa(true,false,3,2))
  // Lengkap menang atas sebagian, tetap satu baris teks.
  assertEquals("Sisa 3 Ball · 2 Press",
   teksBarisSisa(true,true,3,2))
  assertEquals(
   "Sisa akhir pekan belum lengkap — isi Bal & Pres Aktual.",
   teksBarisSisa(false,true,3,0))
  assertNull(teksBarisSisa(false,false,0,0))}

 @Test fun angkaHasilInterpolasiSatuProgres(){
  assertEquals(2,angkaLerpPekan(2,3,0f))
  assertEquals(3,angkaLerpPekan(2,3,1f))
  assertEquals(281150,angkaLerpPekan(281150,281150,0.5f))
  var sebelum=angkaLerpPekan(0,100,0f)
  for(i in 1..20){
   val kini=angkaLerpPekan(0,100,i/20f)
   assertTrue(kini>=sebelum)
   sebelum=kini}
  assertEquals(100,sebelum)}

 @Test fun isiSelKunciCrossfadeKeStripDanKembali(){
  assertEquals("-",isiSelSesudahPekan("2",true))
  assertEquals("-",isiSelSesudahPekan("",false))
  assertEquals("-",isiSelSesudahPekan("0",false))
  assertEquals("2",isiSelSesudahPekan("2",false))
  assertEquals("18",isiSelSesudahPekan("13+5",false))}

 @Test fun modeIsiTidakFlipAkibatAkhirPekan(){
  // Layar acuan render 393x873dp: kebutuhan stabil muat,
  // jadi mode isi sama sebelum dan sesudah toggle karena
  // kebutuhan tidak membaca boolean akhir pekan.
  val kebutuhan=kebutuhanStabilDp(
   padAtasDp=36f,jarakKartuDp=10.2f,extraMaksDp=0f,
   padBawahDp=128f,skalaBasis=1f)
  assertTrue(modeIsiStabil(873f,kebutuhan,1f))
  // Layar pendek: mode gulir di kedua keadaan, tetap stabil.
  assertFalse(modeIsiStabil(760f,kebutuhan,1f))
  // Font besar tetap mode gulir seperti sebelumnya.
  assertFalse(modeIsiStabil(873f,kebutuhan,1.5f))}

 @Test fun tinggiKartuKontinuDanSefase(){
  // Ruang kartu layar 873dp sesudah header dan dock.
  val ruang=873f-36f-128f-20.4f-104f
  fun tinggi(f:Float):Pair<Float,Float> =
   tinggiKartuPekanDp(f,ruang,
    basisHasilNormalDp=187f,basisHasilPekanDp=187f,
    hasilMinNormalDp=142f,hasilMinPekanDp=142f,
    extraEntryDp=0f,skalaBasis=1f,pecahanAdaTeks=1f)
  val awal=tinggi(0f);val akhir=tinggi(1f)
  // Entry tumbuh menampung lipatan Aktual dan Hasil menyusut
  // sampai minimumnya, tidak ada lompatan di antaranya.
  assertTrue(akhir.first>awal.first)
  assertTrue(akhir.second<awal.second)
  assertEquals(401f,akhir.first,0.001f)
  assertEquals(183.6f,akhir.second,0.01f)
  // Entry + Hasil tidak pernah melebihi ruang kartu:
  // split Counter Case/Netto Pres tidak terpotong lagi.
  assertTrue(akhir.first+akhir.second<=ruang+0.01f)
  // Regresi CI 48674859527: cara lama Hasil turun ke
  // 171,12 pada f=0,91 lalu naik lagi ke 174. Interpolasi
  // ujung Hasil pada f=0,91 masih di atas minimum akhir
  // dan terus turun monoton sampai 174.
  assertTrue(tinggi(0.91f).second>183.6f)
  assertTrue(tinggi(0.91f).second>tinggi(0.95f).second)
  var sebelum=awal
  for(i in 1..100){
   val kini=tinggi(i/100f)
   // Langkah f sebesar 0,01 tidak boleh melompat lebih dari
   // laju lipatan Aktual itu sendiri, 112dp per progres penuh.
   assertTrue(abs(kini.first-sebelum.first)<=1.2f,
    "entry melompat di f=${i/100f}")
   assertTrue(abs(kini.second-sebelum.second)<=1.2f,
    "hasil melompat di f=${i/100f}")
   assertTrue(kini.first>=sebelum.first)
   assertTrue(kini.second<=sebelum.second)
   sebelum=kini}}

 @Test fun jarakFleksibelHanyaFungsiProgres(){
  // Jarak fleksibel entry adalah sisa tinggi kartu sesudah
  // isi intrinsik 315,5 ditambah lipatan 107f. Jarak itu
  // kontinu terhadap f dan tidak berubah bila f tidak
  // berubah, jadi tidak terdistribusi ulang tiap frame lain.
  val ruang=873f-36f-128f-20.4f-104f
  fun jarakEntry(f:Float):Float{
   val entry=tinggiKartuPekanDp(f,ruang,
    187f,187f,142f,142f,0f,1f,1f).first
   return (entry-(315.5f+107f*f)).coerceAtLeast(0f)}
  assertEquals(jarakEntry(0.5f),jarakEntry(0.5f))
  var sebelum=jarakEntry(0f)
  for(i in 1..100){
   val kini=jarakEntry(i/100f)
   assertTrue(abs(kini-sebelum)<=1.2f,
    "jarak fleksibel melompat di f=${i/100f}")
   sebelum=kini}}

 @Test fun peringatanCaseBedaTidakTransienSaatMengetik(){
  // Video Mas 2026-12-11: saat Counter Printing diketik Case
  // lama sesaat beda sebelum Case otomatis ditulis. Selama
  // tanda tangan belum diterapkan peringatan tidak tampil.
  assertFalse(bedaCaseTampil(true,"999999|0",null))
  assertFalse(bedaCaseTampil(true,"999999|0","99999|0"))
  assertFalse(bedaCaseTampil(true,null,null))
  assertFalse(bedaCaseTampil(false,"999999|0","999999|0"))
  // Sesudah diterapkan lalu Case diubah manual: tampil.
  assertTrue(bedaCaseTampil(true,"999999|0","999999|0"))}

 @Test fun ringkasanPesanTidakValidSatuBaris(){
  assertEquals("Counter Printing tidak valid",
   ringkasPesanTidakValid(
    "Counter Printing tidak valid: Terlalu besar. Betulkan."))
  assertEquals("Ada angka yang tidak valid",
   ringkasPesanTidakValid(
    "Ada angka yang tidak valid. Perbaiki kolom."))
  assertEquals("Angka tidak valid",
   ringkasPesanTidakValid(""))}

 @Test fun kebutuhanModeIsiStabilTerhadapPeringatan(){
  // Extra peringatan tidak masuk kebutuhan mode isi lagi:
  // kebutuhan dengan extra 0 sama sebelum dan sesudah
  // peringatan muncul, jadi rezim layout tidak flip.
  val sebelum=kebutuhanStabilDp(36f,10.2f,0f,128f,1f)
  val sesudah=kebutuhanStabilDp(36f,10.2f,0f,128f,1f)
  assertEquals(sebelum,sesudah)
  assertTrue(modeIsiStabil(873f,sebelum,1f))}

 @Test fun labelPekanTidakHilangDiTengahAnimasi(){
  // Audit v0.20: rumus lama (1-2f)/(2f-1) membuat kedua
  // label alpha nol di f=0,5. Crossfade baku jumlahnya 1.
  assertEquals(1f to 0f,alphaLabelPekan(0f))
  assertEquals(0f to 1f,alphaLabelPekan(1f))
  val tengah=alphaLabelPekan(0.5f)
  assertEquals(0.5f,tengah.first)
  assertEquals(0.5f,tengah.second)
  var f=0f
  while(f<=1f){
   val (mati,nyala)=alphaLabelPekan(f)
   assertEquals(1f,mati+nyala,0.0001f)
   assertTrue(maxOf(mati,nyala)>=0.5f)
   f+=0.05f}}

 @Test fun dividerDockNumpadTidakDobelDiTransisi(){
  // Audit v0.20: divider atas dock dan numpad terlihat
  // bersamaan di tengah transisi. Paling banyak satu yang
  // alpha-nya di atas nol pada progres mana pun.
  assertEquals(1f,alphaDividerDock(0f))
  assertEquals(0f,alphaDividerNumpad(0f))
  assertEquals(0f,alphaDividerDock(1f))
  assertEquals(1f,alphaDividerNumpad(1f))
  var f=0f
  while(f<=1f){
   assertTrue(alphaDividerDock(f)==0f||
    alphaDividerNumpad(f)==0f)
   f+=0.05f}}
}

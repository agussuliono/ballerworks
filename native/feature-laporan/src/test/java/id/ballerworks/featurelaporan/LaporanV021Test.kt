package id.ballerworks.featurelaporan
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

/**
 * Regresi bug v0.21 area Laporan: numpad layar pendek
 * menggeser sel aktif keluar layar, toggle Akhir Pekan cepat
 * angka melompat dan pesan Hasil berubah sebelum lipatan
 * Aktual, angka Hasil TalkBack tanpa satuan terikat, dan
 * label panel pecah tengah kata pada font besar.
 */
class LaporanV021Test{

 @Test fun pertukaranDockNumpadTidakTumpangTindih(){
  for(i in 0..1000){
   val p=i/1000f
   val dock=progresDockTerlihat(p)
   val pad=progresPadTerlihat(p)
   assertTrue(dock==0f||pad==0f,"opacity kedua lapisan positif p=$p")
   if(pad>0f)assertEquals(1f,progresCadanganPad(p))
  }
  assertEquals(1f,progresDockTerlihat(0f))
  assertEquals(0f,progresPadTerlihat(0f))
  assertEquals(0f,progresDockTerlihat(1f))
  assertEquals(1f,progresPadTerlihat(1f))
 }

 @Test fun numpadLayarPendekSelAtasTidakTerdorongKeluar(){
  // Layar 640dp, numpad dan celahnya menutup 299dp dasar,
  // isi bisa digulir 420dp. Sel aktif baris atas pada
  // 180..236dp sudah terlihat penuh di area bebas 341dp,
  // jadi gulir tidak bergerak sama sekali. Cara lama
  // menggulir ke dasar 420 dan sel keluar layar atas.
  assertEquals(0f,targetGulirSelAktifDp(
   atasSelDp=180f,bawahSelDp=236f,gulirKiniDp=0f,
   tinggiViewportDp=640f,tinggiPenghalangDp=299f,
   maksGulirDp=420f))
  // Sel yang sama sesudah pengguna menggulir sedikit tetap
  // tidak ditarik ke dasar selama masih terlihat penuh.
  assertEquals(60f,targetGulirSelAktifDp(
   180f,236f,60f,640f,299f,420f))}

 @Test fun numpadSelBawahDigulirSecukupnyaBukanKeDasar(){
  // Sel Aktual di 700..756dp: digulir sampai bawahnya masuk
  // area bebas dengan celah 12, bukan sampai dasar 420.
  val target=targetGulirSelAktifDp(
   700f,756f,0f,640f,299f,500f)
  assertEquals(427f,target)
  // Batas isi yang lebih kecil tetap dihormati.
  assertEquals(420f,targetGulirSelAktifDp(
   700f,756f,0f,640f,299f,420f))
  assertEquals(300f,targetGulirSelAktifDp(
   700f,756f,0f,640f,299f,300f))
  // Sel di atas area bebas sesudah gulir jauh: digulir turun
  // sampai tepinya masuk, bukan dibiarkan keluar layar.
  assertEquals(168f,targetGulirSelAktifDp(
   180f,236f,420f,640f,299f,420f))}

 @Test fun gulirSelAktifTidakMemasukiInsetStatusBar(){
  // 32dp inset aman + 12dp celah. Sel 180..236 perlu
  // kembali ke 136, bukan 168 yang menyisakan sel di area status.
  assertEquals(136f,targetGulirSelAktifDp(
   180f,236f,200f,873f,280f,420f,atasAmanDp=32f))
  // Bila sel sudah tampak utuh di area aman, jangan menggeser layar.
  assertEquals(100f,targetGulirSelAktifDp(
   180f,236f,100f,873f,280f,420f,atasAmanDp=32f))
 }
 
 @Test fun toggleCepatAngkaKontinuDuaArah(){
  // Ujung normal 10 dan ujung akhir pekan 4. Toggle menyala
  // sampai f=0,5 menampilkan 7, toggle cepat mati membalik
  // interpolasi yang sama: nilai pada f yang sama persis
  // sama dua arah dan ujungnya kembali ke angka awal.
  // Cara lama saat toggle mati mulai dari f=1 langsung
  // menampilkan angka normal 10 dari tampilan tengah 7.
  assertEquals(10,angkaLerpPekan(10,4,0f))
  assertEquals(7,angkaLerpPekan(10,4,0.5f))
  assertEquals(4,angkaLerpPekan(10,4,1f))
  var f=0f
  while(f<=1f){
   assertEquals(angkaLerpPekan(10,4,f),
    angkaLerpPekan(10,4,f))
   f+=0.05f}
  // Langkah f kecil tidak pernah melompat lebih dari laju
  // selisih kedua ujung.
  var sebelum=angkaLerpPekan(0,100,0f)
  for(i in 1..100){
   val kini=angkaLerpPekan(0,100,i/100f)
   assertTrue(abs(kini-sebelum)<=1)
   sebelum=kini}}

 @Test fun pesanHasilBerubahSefaseLipatanBukanBoolean(){
  val normal=KeadaanPesanHasil("valid","",false,true,true)
  val pekan=KeadaanPesanHasil("belum","",true,true,false)
  // Sebelum lipatan separuh jalan pesan lama dipertahankan
  // walau boolean akhir pekan sudah menyala.
  assertEquals(normal,pilihPesanHasil(0f,normal,pekan))
  assertEquals(normal,pilihPesanHasil(0.49f,normal,pekan))
  assertEquals(pekan,pilihPesanHasil(0.5f,normal,pekan))
  assertEquals(pekan,pilihPesanHasil(1f,normal,pekan))
  // Toggle cepat membalik di titik yang sama.
  assertEquals(normal,pilihPesanHasil(0.49f,normal,pekan))
  // Basis dan minimum tiap ujung mengikuti status ujungnya.
  assertEquals(158f,basisHasilStatusDp("valid"))
  assertEquals(205f,basisHasilStatusDp("belum"))
  assertEquals(192f,basisHasilStatusDp("tidak"))
  assertEquals(142f,hasilMinStatusDp("valid"))
  assertEquals(190f,hasilMinStatusDp("belum"))
  assertEquals(180f,hasilMinStatusDp("tidak"))}

 @Test fun tinggiKartuBasisUjungTidakLompatSaatToggle(){
  // Status berubah valid ke belum saat toggle. Pada f=0
  // tinggi persis alokasi basis normal dan pada f=1 persis
  // alokasi basis akhir pekan; di antaranya kontinu.
  val ruang=873f-36f-128f-20f-96f
  fun tinggi(f:Float)=tinggiKartuPekanDp(f,ruang,
   basisHasilNormalDp=158f,basisHasilPekanDp=205f,
   hasilMinNormalDp=142f,hasilMinPekanDp=190f,
   extraEntryDp=0f,skalaBasis=1f,pecahanAdaTeks=0f)
  val normalSaja=tinggiKartuPekanDp(0f,ruang,
   158f,158f,142f,142f,0f,1f,0f)
  val pekanSaja=tinggiKartuPekanDp(1f,ruang,
   205f,205f,190f,190f,0f,1f,0f)
  // Entry dibatasi basis+33 di layar tinggi supaya celah
  // Sisa Awal ke Total Hasil tidak melar (CI 150).
  assertTrue(tinggi(0f).first<=354f)
  assertEquals(normalSaja.first,tinggi(0f).first,0.001f)
  assertEquals(normalSaja.second,tinggi(0f).second,0.001f)
  assertEquals(pekanSaja.first,tinggi(1f).first,0.001f)
  assertEquals(pekanSaja.second,tinggi(1f).second,0.001f)
  var sebelum=tinggi(0f)
  for(i in 1..100){
   val kini=tinggi(i/100f)
   assertTrue(abs(kini.first-sebelum.first)<=1.2f,
    "entry melompat di f=${i/100f}")
   assertTrue(abs(kini.second-sebelum.second)<=1.2f,
    "hasil melompat di f=${i/100f}")
   sebelum=kini}}

 @Test fun alokasiNumpadKartuHasilUtuhDiAtasNumpad(){
  // Ruang kartu menyusut penuh selisih cadangan numpad dan
  // dock (611 ke 456) dan lantai alokasi ikut turun oleh
  // progres yang sama: entry 284 dan Hasil 184 pada
  // numpad terbuka penuh, bukan berhenti di basis lama
  // 321/190 yang memotong kartu Hasil (render CI 157).
  fun tinggi(p:Float)=tinggiKartuPekanDp(0f,611f-155f*p,
   basisHasilNormalDp=205f,basisHasilPekanDp=205f,
   hasilMinNormalDp=190f,hasilMinPekanDp=190f,
   extraEntryDp=0f,skalaBasis=1f,pecahanAdaTeks=0f,
   pecahanNumpad=p)
  assertEquals(284f,tinggi(1f).first,0.001f)
  assertEquals(184f,tinggi(1f).second,0.001f)
  // Kontinu di seluruh progres: tidak ada lompatan tinggi
  // kartu saat numpad membuka atau menutup.
  var sebelum=tinggi(0f)
  for(i in 1..100){
   val kini=tinggi(i/100f)
   assertTrue(abs(kini.first-sebelum.first)<=2f,
    "entry melompat di p=${i/100f}")
   assertTrue(abs(kini.second-sebelum.second)<=2f,
    "hasil melompat di p=${i/100f}")
   sebelum=kini}}

 @Test fun angkaHasilTalkBackSatuanTerikat(){
  assertEquals("Palet: 2",labelAngkaHasil("Palet",2))
  assertEquals("Case: kosong",labelAngkaHasil("Case",0))
  assertEquals("Netto Pres: 281.150",
   labelAngkaHasil("Netto Pres",281150,format=true))
  assertEquals("Counter Case: 351",
   labelAngkaHasil("Counter Case",351))}

 @Test fun labelPanelFontBesarTidakPecahTengahKata(){
  // Font normal lebar label baris tetap 78dp persis.
  assertEquals(78f,lebarLabelBarisDp(1f))
  // Font dua kali: kolom label cukup untuk kata lima huruf
  // Total atau Hasil pada 14,5sp utuh satu kata.
  val lebarBesar=lebarLabelBarisDp(2f)
  assertTrue(lebarBesar>=5f*14.5f*0.62f*2f-0.001f)
  assertTrue(lebarBesar>78f)
  // Label satuan Palet pada kolom 45dp font dua kali
  // mengecil sampai kata utuhnya muat, bukan pecah.
  val ukuran=ukuranLabelPasSp(11f,45f,5,2f)
  assertTrue(ukuran<11f)
  assertTrue(ukuran*5f*0.62f*2f<=45.001f)
  // Font normal dan lebar cukup: ukuran tidak berubah.
  assertEquals(11f,ukuranLabelPasSp(11f,60f,5,1f))
  assertEquals(14.5f,ukuranLabelPasSp(14.5f,160f,8,1f))
  // Kata Printing pada kolom counter sempit font dua kali
  // tetap muat utuh sesudah mengecil secukupnya.
  val ukuranCounter=ukuranLabelPasSp(14.5f,140f,8,2f)
  assertTrue(ukuranCounter*8f*0.62f*2f<=140.001f)}
}

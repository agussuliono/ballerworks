package id.ballerworks.featurelaporan
import id.ballerworks.coredomain.HitungProduksi
import kotlin.math.roundToInt

/**
 * Gerak Akhir Pekan v0.19: SATU progres f (0 normal, 1 akhir
 * pekan) dari satu Animatable menggerakkan semua turunan di
 * bawah ini. Tidak ada spring terpisah untuk lipatan Aktual,
 * tinggi kartu entry dan Hasil, teks sisa, kunci Bal dan Pres,
 * serta angka dan label yang memudar, sehingga tidak ada
 * pasangan yang beda fase, label dobel, atau blok Aktual yang
 * menimpa Hasil. Fungsi murni supaya skenario Mas bisa diuji
 * sebagai tes regresi JVM tanpa emulator.
 */
internal data class KeadaanGerakPekan(
 /** Pecahan lipatan blok Bal dan Pres Aktual. */
 val lipatanAktual:Float,
 /** Basis tinggi kartu entry sebelum extra galat, dp. */
 val basisEntryDp:Float,
 /** Faktor teks sisa: f dikali pecahan kelengkapan aktual. */
 val faktorTeksSisa:Float,
 /** Tambahan basis dan minimum kartu Hasil dari teks sisa, dp. */
 val tambahanHasilDp:Float,
 /** Alpha sel Bal dan Pres Total Hasil yang terkunci. */
 val alphaKunciBalPres:Float,
 /** Alpha label dan sel Bal dan Pres Aktual. */
 val alphaLabelAktual:Float)

/**
 * Turunan satu progres. [pecahanAdaTeks] adalah pecahan
 * kelengkapan aktual dari nilai kolom (bukan dari boolean
 * akhirPekan): nilainya tidak berubah saat toggle karena nilai
 * Bal dan Pres hanya berpindah kolom, jadi selama transisi
 * Akhir Pekan faktor teks sisa persis sebanding dengan f.
 * Pecahan itu hanya bergerak saat pengguna mengisi atau
 * mengosongkan aktual di tengah mode akhir pekan.
 */
internal fun keadaanGerakPekan(fMentah:Float,
 pecahanAdaTeks:Float):KeadaanGerakPekan{
 val f=fMentah.coerceIn(0f,1f)
 val faktor=f*pecahanAdaTeks.coerceIn(0f,1f)
 return KeadaanGerakPekan(
  lipatanAktual=f,
  // 321 basis normal dan lipatan Aktual 112 termasuk celah
  // 12 di atasnya, dikurangi memampat sel 56 ke 48 pada
  // empat baris entry (32dp) mengikuti progres yang sama:
  // tanpa itu entry 433 + minimum Hasil 194 melebihi ruang
  // kartu dan angka split terpotong dasar kartu Hasil
  // (render CI 158 Akhir Pekan terisi).
  basisEntryDp=321f+80f*f,
  faktorTeksSisa=faktor,
  // Baris teks sisa 19,5 ditambah celah 12 dan napas 4,5:
  // 36dp persis isi barisnya. Nilai lama 52 membuat total
  // alokasi melebihi ruang kartu pada Akhir Pekan terisi.
  tambahanHasilDp=36f*faktor,
  alphaKunciBalPres=1f-0.22f*f,
  alphaLabelAktual=f)}

/**
 * Peringatan Case beda hanya sah sesudah tanda tangan Case
 * otomatis diterapkan. Selama pengguna mengetik Counter
 * Printing, Case lama sesaat beda dari Case otomatis baru
 * sebelum LaunchedEffect menulisnya; menampilkan peringatan
 * pada frame itu membuat label Total Hasil melompat dan
 * mode isi flip (video Mas 2026-12-11 08.18).
 */
internal fun bedaCaseTampil(caseBeda:Boolean,
 caseSig:String?,caseSigRef:String?):Boolean=
 caseBeda&&caseSig!=null&&caseSig==caseSigRef

/**
 * Ringkasan satu baris pesan tidak valid untuk layar utama.
 * Pesan lengkap tetap di Rincian dan contentDescription.
 */
internal fun ringkasPesanTidakValid(pesan:String):String=
 pesan.substringBefore(":").substringBefore(".")
  .ifBlank{"Angka tidak valid"}

/** Angka Hasil selama transisi: interpolasi lurus oleh f. */
internal fun angkaLerpPekan(dari:Int,ke:Int,fMentah:Float):Int{
 val f=fMentah.coerceIn(0f,1f)
 return (dari+(ke-dari)*f).roundToInt()}

/**
 * Isi sel Bal dan Pres Total Hasil sesudah toggle untuk
 * crossfade angka lama ke angka baru oleh f yang sama. Saat
 * akhir pekan menyala sel terkunci menampilkan strip, saat
 * mati nilai yang kembali ditampilkan sebagai total ekspresi
 * persis tampilan sel tidak aktif.
 */
internal fun isiSelSesudahPekan(mentah:String,
 akhirPekan:Boolean):String{
 if(akhirPekan||mentah.isEmpty())return "-"
 val total=HitungProduksi.nilaiKolomJumlah(mentah)
 return when{
  total==null->mentah
  total==0->"-"
  else->HitungProduksi.bentukTotalEkspresi(mentah)}}

/**
 * Baris teks sisa tunggal: lengkap dan sebagian tidak pernah
 * tampil bersamaan sehingga tidak ada label dobel di Hasil.
 */
internal fun teksBarisSisa(lengkap:Boolean,sebagian:Boolean,
 balAktual:Int,presAktual:Int):String?=when{
 lengkap->"Sisa ${HitungProduksi.fmt(balAktual)} Ball · "+
  "${HitungProduksi.fmt(presAktual)} Press"
 sebagian->"Sisa akhir pekan belum lengkap — "+
  "isi Bal & Pres Aktual."
 else->null}

/**
 * Kebutuhan tinggi mode isi yang STABIL terhadap toggle Akhir
 * Pekan: basis entry normal dan basis Hasil terbesar 229,
 * tanpa membaca boolean akhirPekan sama sekali. Mode isi
 * karena itu tidak pernah flip seketika akibat toggle; saat
 * akhir pekan kebutuhan nyata melebihi layar, kartu Hasil
 * menyusut sampai minimumnya lalu wadah menggulir, semuanya
 * digerakkan f yang sama.
 */
internal fun kebutuhanStabilDp(padAtasDp:Float,
 jarakKartuDp:Float,extraMaksDp:Float,padBawahDp:Float,
 skalaBasis:Float):Float=
 padAtasDp+96f+jarakKartuDp*2f+
  (321f+extraMaksDp)*skalaBasis+205f*skalaBasis+padBawahDp

/** Mode isi hanya fungsi tinggi layar, kebutuhan stabil, font. */
internal fun modeIsiStabil(tinggiLayarDp:Float,
 kebutuhanDp:Float,skalaFont:Float):Boolean=
 tinggiLayarDp>=kebutuhanDp&&skalaFont<=1.3f

/**
 * Tinggi kartu entry dan Hasil dalam dp sebagai fungsi murni
 * satu progres f. Alokasi dihitung di kedua ujung transisi
 * (normal dan akhir pekan) lalu diinterpolasi lurus oleh f
 * yang sama. Cara lama menghitung alokasi dari basis sesaat
 * membuat Hasil menyusut sampai 171,12dp pada f=0,91 lalu
 * tumbuh lagi ke minimum 174dp di akhir karena minimum teks
 * sisa naik 32dp sementara entry mengikuti basis lipatan:
 * gerak balik yang terlihat tidak mulus (bukti CI run
 * 48674859527 baris 131). Interpolasi ujung menjamin entry
 * monoton naik dan Hasil monoton turun, dan karena basis
 * entry serta minimum Hasil juga lurus terhadap f, tinggi
 * interpolasi tidak pernah di bawah basis atau minimum
 * sesaatnya. Basis dan minimum Hasil yang masuk adalah
 * komponen status tanpa tambahan teks sisa; tambahan ujung
 * akhir pekan adalah 32dp dikali pecahan kelengkapan teks.
 */
internal fun tinggiKartuPekanDp(fMentah:Float,
 ruangKartuDp:Float,basisHasilNormalDp:Float,
 basisHasilPekanDp:Float,hasilMinNormalDp:Float,
 hasilMinPekanDp:Float,extraEntryDp:Float,skalaBasis:Float,
 pecahanAdaTeks:Float,pecahanNumpad:Float=0f):Pair<Float,Float>{
 val f=fMentah.coerceIn(0f,1f)
 // Numpad terbuka: lantai basis dan minimum kedua kartu
 // turun mengikuti progres numpad yang sama (entry -37,
 // basis Hasil -21, minimum Hasil -6) seiring sel entry
 // memampat 56 ke 48 dan celah Hasil menyusut, supaya
 // kartu Hasil utuh di atas numpad dan Counter Case serta
 // Netto Pres tetap di dalam kartunya (render CI 157
 // kartu terpotong kepala numpad). Tanpa penurunan lantai
 // ini alokasi berhenti di basis lama walau ruang menyusut.
 val pNumpad=pecahanNumpad.coerceIn(0f,1f)
 fun alokasiUjung(ujung:Float):Pair<Float,Float>{
  // Memampat sel Akhir Pekan dan numpad tidak dobel:
  // ujung akhir pekan selnya sudah 48, jadi pengurangan
  // numpad tinggal sisa celahnya saja.
  val basisEntryDp=(keadaanGerakPekan(ujung,0f).basisEntryDp+
   extraEntryDp-(37f-32f*ujung)*pNumpad)*skalaBasis
  val tambahanDp=keadaanGerakPekan(ujung,pecahanAdaTeks)
   .tambahanHasilDp*skalaBasis
  // Basis dan minimum Hasil tiap ujung memakai status ujung
  // itu sendiri. Cara lama memakai basis status sesudah
  // toggle untuk kedua ujung sehingga tinggi kartu berubah
  // seketika sebelum lipatan Aktual bergerak.
  val basisHasilUjung=(if(ujung==0f)basisHasilNormalDp
   else basisHasilPekanDp)+tambahanDp-21f*pNumpad*skalaBasis
  val hasilMinUjung=(if(ujung==0f)hasilMinNormalDp
   else hasilMinPekanDp)+tambahanDp-6f*pNumpad*skalaBasis
  // Proporsi v5.12: Entry tidak ikut memanjang tanpa batas
  // di layar tinggi (render CI 150 celah Sisa Awal ke Total
  // Hasil melar jauh). Kelebihan ruang di atas basis+33
  // (celah antarbagian acuan +-32) dialihkan ke Hasil yang
  // memang memakai mt-auto, jadi Entry tetap ringkas.
  val entryDp=minOf(
   ((ruangKartuDp+basisEntryDp-basisHasilUjung)/2f)
    .coerceIn(basisEntryDp,
     maxOf(basisEntryDp,ruangKartuDp-basisHasilUjung)),
   basisEntryDp+33f*skalaBasis)
  val hasilDp=maxOf(hasilMinUjung,ruangKartuDp-entryDp)
  return entryDp to hasilDp}
 val awal=alokasiUjung(0f);val akhir=alokasiUjung(1f)
 return (awal.first+(akhir.first-awal.first)*f) to
  (awal.second+(akhir.second-awal.second)*f)}

/**
 * Alpha crossfade label kapsul Akhir Pekan: label mati dan
 * label nyala. Rumus lama (1-2f) dan (2f-1) membuat KEDUA
 * label alpha nol persis di tengah animasi f=0,5 sehingga
 * label hilang sesaat (temuan audit v0.20). Crossfade baku
 * 1-f dan f membuat jumlah alpha selalu 1 dan label tidak
 * pernah hilang di frame mana pun.
 */
internal fun alphaLabelPekan(fMentah:Float):Pair<Float,Float>{
 val f=fMentah.coerceIn(0f,1f)
 return (1f-f) to f}

/**
 * Alpha divider atas dock dan numpad selama transisi satu
 * progres f (0 dock, 1 numpad). Kedua lapisan sama-sama
 * punya divider atas dan alpha silang lapisan membuat
 * keduanya terlihat bersamaan di tengah transisi sebagai
 * divider dobel (temuan audit v0.20). Divider dock padam
 * penuh di paruh pertama dan divider numpad baru menyala
 * di paruh kedua, jadi pada f mana pun paling banyak satu
 * divider yang terlihat.
 */
internal fun alphaDividerDock(fMentah:Float):Float=
 ((0.5f-fMentah.coerceIn(0f,1f))*2f).coerceIn(0f,1f)
internal fun alphaDividerNumpad(fMentah:Float):Float=
 ((fMentah.coerceIn(0f,1f)-0.5f)*2f).coerceIn(0f,1f)

/**
 * Target gulir supaya sel aktif terlihat di atas numpad pada
 * layar pendek, bukan selalu dasar isi. Cara lama menggulir ke
 * maxValue setiap numpad terbuka sehingga sel aktif baris atas
 * terdorong keluar layar atas dan sel yang baru dipilih lewat
 * panah tidak pernah dikejar. Di sini gulir hanya bergerak
 * sejauh perlu: sel yang sudah terlihat penuh di area bebas
 * numpad tidak menggeser isi sama sekali, sel di bawah area
 * bebas digulir sampai tepinya masuk, sel di atas digulir
 * turun sampai tepinya masuk. Semua satuan dp dalam koordinat
 * isi guliran. [tinggiPenghalangDp] adalah tinggi numpad
 * ditambah celahnya yang menutupi dasar viewport.
 */
internal fun targetGulirSelAktifDp(atasSelDp:Float,
 bawahSelDp:Float,gulirKiniDp:Float,tinggiViewportDp:Float,
 tinggiPenghalangDp:Float,maksGulirDp:Float,
 celahDp:Float=12f,atasAmanDp:Float=0f):Float{
 val maks=maksGulirDp.coerceAtLeast(0f)
 val kini=gulirKiniDp.coerceIn(0f,maks)
 val tinggiBebas=(tinggiViewportDp-tinggiPenghalangDp)
  .coerceAtLeast(0f)
 // Sel lebih tinggi dari area bebas: tepi atasnya yang
 // diprioritaskan terlihat, bukan dasar isi.
 val batasAtas=atasAmanDp.coerceAtLeast(0f)+celahDp
 if(bawahSelDp-atasSelDp>tinggiBebas-batasAtas-celahDp)
  return (atasSelDp-batasAtas).coerceIn(0f,maks)
 val atasBebas=kini+batasAtas
 val bawahBebas=kini+tinggiBebas-celahDp
 return when{
  atasSelDp<atasBebas->(atasSelDp-batasAtas).coerceIn(0f,maks)
  bawahSelDp>bawahBebas->
   (bawahSelDp-tinggiBebas+celahDp).coerceIn(0f,maks)
  else->kini}}

/**
 * Lebar kolom label baris entry yang tumbuh mengikuti skala
 * font supaya kata terpanjang label (Total/Hasil/Sisa/Awal,
 * lima huruf pada 14,5sp) tidak pecah di tengah kata pada
 * font besar. Lebar bawaan 78dp dipertahankan pada font
 * normal; perkiraan lebar huruf 0,62 kali ukuran font sama
 * dengan perkiraan angka hero.
 */
internal fun lebarLabelBarisDp(skalaFont:Float):Float=
 maxOf(78f,5f*14.5f*0.62f*skalaFont.coerceAtLeast(1f))

/**
 * Ukuran font label yang mengecil hanya bila kata
 * terpanjangnya tidak muat pada lebar tersedia, supaya label
 * satuan dan counter membungkus di spasi atau tetap satu
 * baris utuh dan tidak pernah pecah di tengah kata pada font
 * besar. Lantai 7sp menjaga label tetap terbaca; pada skala
 * font dua kali ukuran visualnya tetap dua kali lantai itu.
 */
internal fun ukuranLabelPasSp(basisSp:Float,lebarDp:Float,
 panjangKataTerpanjang:Int,skalaFont:Float):Float{
 if(lebarDp<=0f||panjangKataTerpanjang<=0)return basisSp
 val pas=lebarDp/(panjangKataTerpanjang*0.62f*
  skalaFont.coerceAtLeast(0.1f))
 return minOf(basisSp,pas).coerceAtLeast(7f)}

/**
 * Label TalkBack satu node untuk angka Hasil beserta satuan
 * terikatnya, supaya angka tidak dibaca lepas dari satuannya
 * dan label satuan tidak jadi node terpisah sesudahnya.
 */
internal fun labelAngkaHasil(satuan:String,angka:Int,
 format:Boolean=false):String=
 "$satuan: "+if(angka==0)"kosong"
  else if(format)HitungProduksi.fmt(angka) else "$angka"

/**
 * Keadaan pesan Hasil pada satu ujung transisi Akhir Pekan.
 * Pesan, status, basis dan minimum kartu Hasil adalah fungsi
 * ujung normal dan ujung akhir pekan yang dipilih oleh
 * progres lipatan yang sama, bukan boolean akhirPekan yang
 * flip seketika saat toggle sehingga pesan berubah sebelum
 * lipatan Aktual bergerak.
 */
internal data class KeadaanPesanHasil(val status:String,
 val pesanTidakValid:String,val aktualKurang:Boolean,
 val paletSiap:Boolean,val lengkap:Boolean)

/** Basis tinggi kartu Hasil per status, sebelum skala basis. */
internal fun basisHasilStatusDp(status:String):Float=when(status){
 "belum"->205f;"tidak"->192f;else->158f}
/** Minimum tinggi kartu Hasil per status, sebelum skala. */
internal fun hasilMinStatusDp(status:String):Float=when(status){
 "belum"->190f;"tidak"->180f;else->142f}

/**
 * Pesan yang tampil pada progres f: ujung normal selama
 * lipatan belum separuh jalan dan ujung akhir pekan sesudah
 * separuh, dua arah sama. Toggle cepat membalik f sehingga
 * pesan ikut berbalik di titik yang sama tanpa lompatan baru.
 */
internal fun pilihPesanHasil(fMentah:Float,
 normal:KeadaanPesanHasil,
 pekan:KeadaanPesanHasil):KeadaanPesanHasil=
 if(fMentah.coerceIn(0f,1f)>=0.5f)pekan else normal

/**
 * Kedua ujung transisi Akhir Pekan yang dibekukan saat toggle.
 * Angka dan isi sel adalah pasangan ujung normal (f=0) dan
 * ujung akhir pekan (f=1) sehingga interpolasi oleh f absolut
 * kontinu dua arah termasuk toggle cepat di tengah jalan:
 * cara lama menyimpan hanya angka sebelum toggle lalu
 * menginterpolasi ke angka kini oleh f absolut, yang saat
 * toggle mati mulai dari f=1 langsung menampilkan angka baru
 * dan saat toggle cepat menimpa snapshot dengan angka akhir
 * yang belum tampil.
 */
internal data class UjungTransisiPekan(
 val angkaNormal:List<Int>,val angkaPekan:List<Int>,
 val isiBalNormal:String,val isiBalPekan:String,
 val isiPresNormal:String,val isiPresPekan:String,
 val pesanNormal:KeadaanPesanHasil,
 val pesanPekan:KeadaanPesanHasil)

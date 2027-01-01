package id.ballerworks.coredata
import android.content.Context
import java.util.concurrent.Executors

/**
 * Pengaturan permanen BallerWorks: disimpan di SharedPreferences
 * "ballerworks" — nama berkas yang sama dengan yang dibaca galeri v5.12
 * (kunci "tema") — supaya tema/tanggal otomatis/getar/toleransi Flexlink
 * dan setup Grid Foto selamat dari aplikasi ditutup, bukan hanya sesi.
 * Foto Grid Foto TIDAK disimpan (aturan v5.12: foto mulai kosong).
 */
data class Pengaturan(
 val tema:String="sistem",            // gelap|terang|sistem
 val tanggalOtomatis:Boolean=true,
 val getar:Boolean=true,
 val autoUpdate:Boolean=true,
 val tolBawah:Int=-10,
 val tolAtas:Int=60,
 // Setup Grid Foto (autosave v5.12 tanpa data foto)
 val gfGap:Int=6, val gfPad:Int=0, val gfRadius:Int=0,
 val gfBg:String="#000000", val gfTepiBulat:Boolean=false,
 val gfKolomKustom:Int=2, val gfBarisKustom:Int=2,
 val gfTeks:String="BCP G5", val gfTeksUkuran:Float=11f,
 val gfTeksGaya:String="kustom",      // polos|tepi|shadow|kustom
 val gfTeksWarna:String="#ffffff",
 val gfTepiOn:Boolean=false, val gfTepiWarna:String="#050E1E",
 val gfTepiTebal:Int=15, val gfTimbul:Boolean=false,
 val gfBayanganOn:Boolean=true, val gfBayanganWarna:String="#050E1E",
 val gfBayanganSet:Boolean=false,val gfBayanganLembut:Int=10,
 val gfLatarOn:Boolean=true, val gfLatarWarna:String="#050E1E",
 /** Migrasi V06 chip gelap sudah diterapkan (1.0.9). */
 val gfChipGelapV06:Boolean=true,
 /** Pola favorit per jumlah foto (gfPolaFav v5.12): "8=ref8;6=grid6". */
 val gfPolaFav:String="",
 val gfPetunjukSembunyi:Boolean=false,
 val gfTeksFont:String="jakarta",
 /** Posisi pusat teks pecahan papan 0..1 (persisten v0.18). */
 val gfTeksX:Float=0.5f,val gfTeksY:Float=0.80f,
 /** Jumlah foto yang pola favoritnya Kustom, mis. "6;8".
  * Terpisah dari gfPolaFav karena Kustom bukan pola slot tetap;
  * memilih pola lain untuk jumlah itu menghapus entri ini. */
 val gfPolaKustomFav:String="",
 /** Rotasi teks dalam derajat, 0 untuk setup lama. */
 val gfTeksRotasi:Float=0f
){
 fun polaFavorit(jumlah:Int):String? =
  gfPolaFav.split(';').firstNotNullOfOrNull{ entri ->
   val p=entri.split('=',limit=2)
   if(p.size==2&&p[0].toIntOrNull()==jumlah&&p[1].isNotBlank())p[1] else null }
 fun denganPolaFavorit(jumlah:Int,kunci:String):Pengaturan{
  if(jumlah !in 1..10||kunci=="custom"||kunci.isBlank())return this
  val peta=gfPolaFav.split(';').mapNotNull{ entri ->
   val p=entri.split('=',limit=2)
   val n=p.getOrNull(0)?.toIntOrNull()
   if(n!=null&&p.size==2&&p[1].isNotBlank())n to p[1] else null }.toMap().toMutableMap()
  peta[jumlah]=kunci
  return copy(gfPolaFav=peta.entries.sortedBy{it.key}
   .joinToString(";"){"${it.key}=${it.value}"})
 }
 fun polaKustomFavorit(jumlah:Int):Boolean=
  gfPolaKustomFav.split(';').any{it.toIntOrNull()==jumlah}
 fun denganPolaKustomFavorit(jumlah:Int,aktif:Boolean):Pengaturan{
  if(jumlah !in 1..10)return this
  val daftar=gfPolaKustomFav.split(';')
   .mapNotNull{it.toIntOrNull()}.filter{it in 1..10}
   .toMutableSet()
  if(aktif)daftar.add(jumlah) else daftar.remove(jumlah)
  return copy(gfPolaKustomFav=daftar.sorted()
   .joinToString(";"))}
 private fun warnaSah(hex:String,bawaan:String):String=
  if(hex.matches(Regex("#[0-9a-fA-F]{6}")))hex else bawaan
 /** Nilai dijepit ke rentang v5.12 agar data rusak tidak merusak layar. */
 fun ternormalisasi():Pengaturan{
  // V06 (disetujui Mas 2026-12-18): latar chip gelap jadi
  // bawaan supaya tulisan tengah tetap terbaca di
  // persimpangan batas pola. Data lama tanpa penanda migrasi
  // sekali diubah ke kustom berlatar; sesudah penanda
  // tersimpan saklar Latar teks bebas dimatikan pengguna.
  val gaya=if(!gfChipGelapV06)"kustom"
   else if(gfTeksGaya in setOf("polos","tepi","shadow","kustom"))
   gfTeksGaya else "shadow"
  // Saklar lengket dikanonikkan mengikuti gaya tersimpan supaya
  // data lama tidak tiba-tiba mendapat efek yang dulu diabaikan
  // render: polos tanpa tepi/bayangan/latar, tepi tanpa
  // bayangan/latar, shadow tanpa tepi/latar. Kustom lama hanya
  // mempertahankan bayangan bila pernah diatur eksplisit
  // (gfBayanganSet); bayangan bawaan yang dulu diabaikan pada
  // kustom tidak mendadak muncul. gfTeksFont dan gfTepiWarna
  // dipertahankan apa adanya (font terkunci Plus Jakarta Sans
  // dan warna tepi otomatis kontras) agar data lama aman.
  val tepiOn=gfTepiOn&&(gaya=="tepi"||gaya=="kustom")
  val bayanganOn=gfBayanganOn&&
   (gaya=="shadow"||(gaya=="kustom"&&gfBayanganSet))
  val latarOn=(gfLatarOn||!gfChipGelapV06)&&gaya=="kustom"
  fun pecahan(v:Float,bawaan:Float)=
   if(v.isNaN()||v.isInfinite())bawaan else v.coerceIn(0f,1f)
  return copy(
  tema=if(tema in setOf("gelap","terang","sistem"))tema else "sistem",
  // Toleransi lama yang terbalik ditukar sekali saat normalisasi
  // supaya yang tersimpan dan tampil selalu bawah tidak melebihi atas.
  tolBawah=minOf(tolBawah,tolAtas).coerceIn(-999,999),
  tolAtas=maxOf(tolBawah,tolAtas).coerceIn(-999,999),
  // Papan penuh rapi (bukti HP Mas 2026-12-11): jarak
  // dan margin lama yang besar dijepit maksimal 16px
  // kanvas 2400 supaya tidak ada bidang kosong mencolok.
  gfGap=gfGap.coerceIn(0,16), gfPad=gfPad.coerceIn(0,16),
  gfRadius=gfRadius.coerceIn(0,60),
  gfKolomKustom=gfKolomKustom.coerceIn(1,5),
  gfBarisKustom=gfBarisKustom.coerceIn(1,5),
  gfTeks=gfTeks.take(40),
  gfTeksUkuran=if(gfTeksUkuran.isNaN()||gfTeksUkuran.isInfinite())11f
   else gfTeksUkuran.coerceIn(4f,32f),
  gfTeksGaya=gaya,gfTepiOn=tepiOn,
  gfBayanganOn=bayanganOn,gfLatarOn=latarOn,gfChipGelapV06=true,
  gfTeksX=pecahan(gfTeksX,0.5f),gfTeksY=pecahan(gfTeksY,0.80f),
  gfTeksRotasi=normalisasiRotasiTeks(gfTeksRotasi),
  gfPolaKustomFav=gfPolaKustomFav.split(';')
   .mapNotNull{it.toIntOrNull()}.filter{it in 1..10}
   .distinct().sorted().joinToString(";"),
  gfTepiTebal=gfTepiTebal.coerceIn(6,30),gfBayanganLembut=gfBayanganLembut.coerceIn(0,30),
  gfBg=warnaSah(gfBg,"#000000"),gfTeksWarna=warnaSah(gfTeksWarna,"#ffffff"),
  gfTepiWarna=warnaSah(gfTepiWarna,"#050E1E"),
  gfBayanganWarna=warnaSah(gfBayanganWarna,"#050E1E"),
  gfLatarWarna=warnaSah(gfLatarWarna,"#050E1E"),
  gfTeksFont=if(gfTeksFont in setOf("jakarta","serif","mono"))gfTeksFont else "jakarta",
  gfPolaFav=gfPolaFav.split(';').mapNotNull{entri->
   val q=entri.split('=',limit=2);val n=q.getOrNull(0)?.toIntOrNull()
   if(n!=null&&n in 1..10&&q.size==2&&q[1].isNotBlank()&&q[1]!="custom")
    "$n=${q[1]}" else null}.distinct().take(10).joinToString(";"))
 }
}

/** Satu normalisasi untuk data lama, gestur, editor dan ekspor. */
fun normalisasiRotasiTeks(v:Float):Float=if(v.isFinite())((v%360f)+360f)%360f else 0f

/** Ulangi tulis sampai sukses, paling banyak [maksPercobaan] kali. */
internal fun tulisDenganRetry(maksPercobaan:Int,
 tulis:()->Boolean):Boolean{
 var sisa=maksPercobaan.coerceAtLeast(1)
 while(true){
  val sukses=try{tulis()}catch(e:Exception){false}
  if(sukses)return true
  if(--sisa<=0)return false}}

/**
 * Sumber autosave untuk banner kegagalan. Keberhasilan satu
 * sumber tidak boleh menghapus peringatan sumber lain yang
 * masih gagal (bug v0.21: satu boolean bersama membuat sukses
 * pengaturan menghapus peringatan draft Laporan).
 */
enum class SumberAutosave{PENGATURAN,DRAFT}

/** Himpunan sumber yang sedang gagal sesudah hasil [sumber]. */
fun perbaruiGagalAutosave(gagal:Set<SumberAutosave>,
 sumber:SumberAutosave,sukses:Boolean):Set<SumberAutosave>{
 return if(sukses)gagal-sumber else gagal+sumber}

object PenyimpananPengaturan{
 private const val BERKAS="ballerworks"
 // Semua tulis pengaturan lewat satu executor berutas tunggal
 // dengan nomor urutan yang diberikan atomik saat antre. Urutan
 // commit di berkas karena itu sama dengan urutan perubahan yang
 // diterima, dan commit tidak pernah berjalan di utas utama.
 // Snapshot lama yang belum sempat ditulis dilewati bila snapshot
 // lebih baru sudah antre (tiap tulis adalah snapshot penuh),
 // kecuali tulis flush yang selalu dijalankan.
 private val kunciAntrean=Any()
 @Volatile private var urutanBerikut=0L
 @Volatile private var urutanTertulis=0L
 // Snapshot terakhir yang diterima antrean dalam proses ini.
 // muat membaca ini lebih dulu sehingga tidak perlu memblokir
 // utas pemanggil menunggu executor dan tidak membaca nilai
 // disk lama yang lalu menimpa snapshot antre yang lebih baru.
 @Volatile private var terakhirDiterima:Pengaturan?=null
 private val pelaksana=Executors.newSingleThreadExecutor{runnable->
  Thread(runnable,"ballerworks-pengaturan").apply{isDaemon=true}}
 /**
  * Muat per-kunci (P1-8): satu kunci bertipe salah/rusak hanya kunci
  * itu yang kembali bawaan; kunci lain tidak ikut hilang dan tidak
  * tertimpa default saat simpan berikutnya.
  */
 fun muat(ctx:Context):Pengaturan{
  // Snapshot antre terakhir adalah nilai otoritatif dalam proses
  // ini walau commit-nya belum selesai; membacanya tidak
  // memblokir utas utama (bug v0.21 flush/tunggu sampai 3 detik
  // di ON_PAUSE dan muat ulang). Proses baru membaca disk.
  terakhirDiterima?.let{return it}
  val p=ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE)
  val b=Pengaturan()
  fun teks(k:String,d:String)=try{p.getString(k,d)?:d}catch(e:Exception){d}
  fun bool(k:String,d:Boolean)=try{p.getBoolean(k,d)}catch(e:Exception){d}
  fun angka(k:String,d:Int)=try{p.getInt(k,d)}catch(e:Exception){d}
  fun desimal(k:String,d:Float)=try{p.getFloat(k,d)}catch(e:Exception){d}
  return Pengaturan(
   tema=teks("tema",b.tema),
   tanggalOtomatis=bool("tanggalOtomatis",b.tanggalOtomatis),
   getar=bool("getar",b.getar),
   autoUpdate=bool("autoUpdate",b.autoUpdate),
   tolBawah=angka("tolBawah",b.tolBawah),tolAtas=angka("tolAtas",b.tolAtas),
   gfGap=angka("gfGap",b.gfGap),gfPad=angka("gfPad",b.gfPad),
   gfRadius=angka("gfRadius",b.gfRadius),gfBg=teks("gfBg",b.gfBg),
   gfTepiBulat=bool("gfTepiBulat",b.gfTepiBulat),
   gfKolomKustom=angka("gfKolomKustom",b.gfKolomKustom),
   gfBarisKustom=angka("gfBarisKustom",b.gfBarisKustom),
   gfTeks=teks("gfTeks",b.gfTeks),
   gfTeksUkuran=desimal("gfTeksUkuran",b.gfTeksUkuran),
   gfTeksGaya=teks("gfTeksGaya",b.gfTeksGaya),
   gfTeksWarna=teks("gfTeksWarna",b.gfTeksWarna),
   gfTepiOn=bool("gfTepiOn",b.gfTepiOn),
   gfTepiWarna=teks("gfTepiWarna",b.gfTepiWarna),
   gfTepiTebal=angka("gfTepiTebal",b.gfTepiTebal),
   gfTimbul=bool("gfTimbul",b.gfTimbul),
   gfBayanganOn=bool("gfBayanganOn",b.gfBayanganOn),
   gfBayanganWarna=teks("gfBayanganWarna",b.gfBayanganWarna),
   gfBayanganSet=bool("gfBayanganSet",b.gfBayanganSet),gfBayanganLembut=angka("gfBayanganLembut",b.gfBayanganLembut),
   gfLatarOn=bool("gfLatarOn",b.gfLatarOn),
   gfLatarWarna=teks("gfLatarWarna",b.gfLatarWarna),
   gfChipGelapV06=bool("gfChipGelapV06",false),
   gfPolaFav=teks("gfPolaFav",""),
   gfPetunjukSembunyi=bool("gfPetunjukSembunyi",b.gfPetunjukSembunyi),
   gfTeksFont=teks("gfTeksFont",b.gfTeksFont),
   gfTeksX=desimal("gfTeksX",b.gfTeksX),
   gfTeksY=desimal("gfTeksY",b.gfTeksY),
   gfTeksRotasi=desimal("gfTeksRotasi",b.gfTeksRotasi),
   gfPolaKustomFav=teks("gfPolaKustomFav","")
  ).ternormalisasi()
 }
 /**
  * Antrekan snapshot untuk ditulis executor tunggal. Tidak
  * memblokir pemanggil dan commit tidak berjalan di utas utama.
  * Snapshot yang lebih lama dari antrean terbaru dilewati saat
  * gilirannya tiba karena snapshot penuh yang lebih baru sudah
  * menggantikannya, kecuali [wajib] untuk flush.
  */
 private fun antre(ctx:Context,p:Pengaturan,
  wajib:Boolean,
  onHasil:((Boolean)->Unit)?=null){
  val konteksAplikasi=ctx.applicationContext
  val n=p.ternormalisasi()
  synchronized(kunciAntrean){
   val urutan=++urutanBerikut
   terakhirDiterima=n
   pelaksana.execute{
    var hasil=false
    try{
     if(wajib||urutan>=urutanBerikut){
      // Commit gagal diulang paling banyak dua kali di executor
      // yang sama supaya urutan snapshot tidak pernah berubah.
      // urutanTertulis hanya naik bila commit benar-benar sukses;
      // kegagalan tetap terlihat oleh flush dan tunggu antrean.
      hasil=tulisDenganRetry(3){tulis(konteksAplikasi,n)}
      if(hasil&&urutan>urutanTertulis)urutanTertulis=urutan}
     else hasil=true // dilewati: snapshot lebih baru antre
    }catch(e:Exception){
     // Gagal tulis autosave tidak boleh mematikan aplikasi atau
     // executor; snapshot berikutnya tetap antre dan ditulis.
    }finally{
     // Hasil tulis dilaporkan ke pemanggil supaya kegagalan
     // autosave bisa diberitahukan ke pengguna, bukan diam
     // (temuan audit v0.20). Snapshot yang dilewati karena
     // snapshot lebih baru antre dihitung sukses: snapshot
     // baru itu melaporkan hasilnya sendiri sesudah ini.
     try{onHasil?.invoke(hasil)}catch(e:Exception){}}}}}
 /**
  * Simpan asinkron berurutan; aman dipanggil dari utas utama.
  * [onHasil] dipanggil di utas executor sesudah commit selesai
  * atau gagal sesudah retry; false berarti autosave gagal dan
  * pemanggil wajib memberitahukan pengguna.
  */
 fun simpan(ctx:Context,p:Pengaturan,
  onHasil:((Boolean)->Unit)?=null){
  antre(ctx,p,wajib=false,onHasil=onHasil)}
 /**
  * Antrekan snapshot ini sebagai tulis wajib lalu laporkan
  * hasilnya lewat [onHasil] di utas executor. Tidak pernah
  * memblokir pemanggil: flush ON_PAUSE/ON_STOP lama menunggu
  * latch sampai 3 detik di utas utama (bug v0.21). Urutan
  * commit tetap sama dengan urutan antre karena executor
  * tunggal, dan snapshot ini juga menjadi terakhirDiterima
  * sehingga muat ulang dalam proses tidak kembali ke nilai lama.
  */
 fun flushAsync(ctx:Context,p:Pengaturan,
  onHasil:(Boolean)->Unit){
  antre(ctx,p,wajib=true,onHasil=onHasil)}
 /**
  * Laporkan lewat [onHasil] apakah semua tulisan yang sudah
  * antre sebelum panggilan ini benar-benar tertulis, tanpa
  * menulis snapshot baru dan tanpa memblokir pemanggil.
  * [onHasil] berjalan di utas executor, kecuali antrean sudah
  * tuntas saat dipanggil maka ia berjalan di utas pemanggil.
  */
 fun tungguAntreanAsync(onHasil:(Boolean)->Unit){
  val target=synchronized(kunciAntrean){
   if(urutanBerikut<=urutanTertulis)0L
   else{val t=urutanBerikut
    pelaksana.execute{
     try{onHasil(urutanTertulis>=t)}catch(e:Exception){}}
    t}}
  if(target==0L)onHasil(true)}
 private fun tulis(ctx:Context,n:Pengaturan):Boolean=

  ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE).edit()
   .putString("tema",n.tema)
   .putBoolean("tanggalOtomatis",n.tanggalOtomatis)
   .putBoolean("getar",n.getar)
   .putBoolean("autoUpdate",n.autoUpdate)
   .putInt("tolBawah",n.tolBawah).putInt("tolAtas",n.tolAtas)
   .putInt("gfGap",n.gfGap).putInt("gfPad",n.gfPad)
   .putInt("gfRadius",n.gfRadius).putString("gfBg",n.gfBg)
   .putBoolean("gfTepiBulat",n.gfTepiBulat)
   .putInt("gfKolomKustom",n.gfKolomKustom)
   .putInt("gfBarisKustom",n.gfBarisKustom)
   .putString("gfTeks",n.gfTeks).putFloat("gfTeksUkuran",n.gfTeksUkuran)
   .putString("gfTeksGaya",n.gfTeksGaya)
   .putString("gfTeksWarna",n.gfTeksWarna)
   .putBoolean("gfTepiOn",n.gfTepiOn)
   .putString("gfTepiWarna",n.gfTepiWarna)
   .putInt("gfTepiTebal",n.gfTepiTebal)
   .putBoolean("gfTimbul",n.gfTimbul)
   .putBoolean("gfBayanganOn",n.gfBayanganOn)
   .putString("gfBayanganWarna",n.gfBayanganWarna)
   .putBoolean("gfBayanganSet",n.gfBayanganSet).putInt("gfBayanganLembut",n.gfBayanganLembut)
   .putBoolean("gfLatarOn",n.gfLatarOn)
   .putString("gfLatarWarna",n.gfLatarWarna)
   .putBoolean("gfChipGelapV06",n.gfChipGelapV06)
   .putString("gfPolaFav",n.gfPolaFav)
   .putBoolean("gfPetunjukSembunyi",n.gfPetunjukSembunyi)
   .putString("gfTeksFont",n.gfTeksFont)
   .putFloat("gfTeksX",n.gfTeksX).putFloat("gfTeksY",n.gfTeksY)
   .putFloat("gfTeksRotasi",n.gfTeksRotasi)
   .putString("gfPolaKustomFav",n.gfPolaKustomFav)
   .commit()
}

/**
 * Draft entry Laporan persisten (P1-6, cermin simpanDraft v5.12):
 * nilai kolom, Akhir Pekan, tanggal+manual, mesin, shift, dan
 * Catatan yang dikembalikan pada v0.13 ikut pola draft yang sama
 * supaya tidak hilang saat aplikasi ditutup.
 */
data class DraftLaporan(
 val nilai:String="",            // 10 kolom dipisah |
 val akhirPekan:Boolean=false,
 val tanggalMillis:Long=0L,val tanggalManual:Boolean=false,
 val mesin:String="",val shift:Int=1,val caseSig:String?=null,
 val catatan:String="",
 /** Urutan simpan dalam proses untuk menolak tulisan IO lama. */
 val urutan:Long=0L)

/** Tulisan draft lama tidak boleh menimpa flush yang lebih baru. */
fun bolehTulisDraft(urutan:Long,urutanTerakhir:Long):Boolean=
 urutan<=0L||urutan>=urutanTerakhir

object PenyimpananDraft{
 private const val BERKAS="ballerworks"
 private var urutanTerakhir=0L
 private val kunciAntre=Any()
 @Volatile private var terakhirDiterima:DraftLaporan?=null
 @Volatile private var urutanTertulisDraft=0L
 private var pembersihBerjalan=false
 private var callbackTerbaru:((Boolean)->Unit)?=null
 private val pelaksana=Executors.newSingleThreadExecutor{runnable->
  Thread(runnable,"ballerworks-draft").apply{isDaemon=true}}
 fun muat(ctx:Context):DraftLaporan?{
  terakhirDiterima?.takeIf{it.urutan>urutanTertulisDraft}?.let{return it}
  val p=ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE)
  if(!p.contains("draftNilai"))return null
  fun teks(k:String,d:String)=try{p.getString(k,d)?:d}catch(e:Exception){d}
  fun bool(k:String,d:Boolean)=try{p.getBoolean(k,d)}catch(e:Exception){d}
  return DraftLaporan(
   nilai=teks("draftNilai",""),
   akhirPekan=bool("draftAkhirPekan",false),
   tanggalMillis=try{p.getLong("draftTanggal",0L)}catch(e:Exception){0L},
   tanggalManual=bool("draftTanggalManual",false),
   mesin=teks("draftMesin",teks("mesinTerakhir","")),
   shift=(try{p.getInt("draftShift",1)}catch(e:Exception){1}).coerceIn(1,3),
   caseSig=try{p.getString("draftCaseSig",null)}catch(e:Exception){null},
   catatan=teks("draftCatatan",""))
 }
 /**
  * Simpan sinkron dan aman dipanggil dari IO. Tulisan berurutan
  * lebih lama dari yang sudah tersimpan ditolak sehingga flush
  * terakhir tidak ditimpa debounce lama yang terlambat selesai.
  */
 fun simpan(ctx:Context,d:DraftLaporan):Boolean{
  synchronized(this){
   if(!bolehTulisDraft(d.urutan,urutanTerakhir))return true
   if(d.urutan>urutanTerakhir)urutanTerakhir=d.urutan
   return simpanTerkunci(ctx,d)}}
 /**
  * Antre snapshot terbaru, tanpa menunggu disk atau kunci commit di
  * thread UI. Urutan yang terlambat tidak dapat menimpa snapshot baru.
  * Disk gagal dicoba ulang; hasil dikirim hanya untuk snapshot yang
  * masih terbaru supaya sukses lama tidak menyembunyikan kegagalan baru.
  */
 fun simpanAsync(ctx:Context,d:DraftLaporan,onHasil:(Boolean)->Unit){
  val app=ctx.applicationContext
  synchronized(kunciAntre){
   val lama=terakhirDiterima
   if(lama!=null&&!bolehTulisDraft(d.urutan,lama.urutan))return
   terakhirDiterima=d;callbackTerbaru=onHasil
   if(pembersihBerjalan)return
   pembersihBerjalan=true
   // At most one worker; coalesce a burst of rapid taps to the newest
   // snapshot instead of committing an old disk entry for every keystroke.
   pelaksana.execute{
    while(true){
     val snapshot=synchronized(kunciAntre){terakhirDiterima}
     if(snapshot==null){synchronized(kunciAntre){pembersihBerjalan=false};break}
     val hasil=try{flush(app,snapshot)}catch(e:Exception){false}
     if(hasil)urutanTertulisDraft=maxOf(urutanTertulisDraft,snapshot.urutan)
     val selesai=synchronized(kunciAntre){
      if(terakhirDiterima===snapshot){
       val callback=callbackTerbaru
       callbackTerbaru=null;pembersihBerjalan=false
       true to callback
      }else false to null
     }
     if(selesai.first){
      if(terakhirDiterima===snapshot)try{selesai.second?.invoke(hasil)}catch(_:Exception){}
      return@execute
     }
    }
   }
  }
 }
 /** Flush sinkron hanya untuk pemanggil background. */
 fun flush(ctx:Context,d:DraftLaporan):Boolean{
  synchronized(this){
   if(!bolehTulisDraft(d.urutan,urutanTerakhir))return true
   if(d.urutan>urutanTerakhir)urutanTerakhir=d.urutan
   return tulisDenganRetry(2){simpanTerkunci(ctx,d)}}}
 private fun simpanTerkunci(ctx:Context,d:DraftLaporan):Boolean=

  ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE).edit()
   .putString("draftNilai",d.nilai)
   .putBoolean("draftAkhirPekan",d.akhirPekan)
   .putLong("draftTanggal",d.tanggalMillis)
   .putBoolean("draftTanggalManual",d.tanggalManual)
   .putString("draftMesin",d.mesin)
   .putString("mesinTerakhir",d.mesin)
   .putInt("draftShift",d.shift)
   .putString("draftCaseSig",d.caseSig)
   .putString("draftCatatan",d.catatan)
   .commit()
 fun mesinTerakhir(ctx:Context):String=
  try{ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE)
   .getString("mesinTerakhir","")?:""}catch(e:Exception){""}
}

package id.ballerworks.app
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredesignsystem.IkonPembaruan
import id.ballerworks.coredesignsystem.SaklarBallerWorks
import id.ballerworks.coredesignsystem.SkyGlass
import id.ballerworks.coredesignsystem.permukaanRata
import id.ballerworks.coredesignsystem.tekanSkala
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.Executors

// Bentuk tetap dipakai bersama supaya tidak dialokasikan ulang
// tiap rekomposisi; tampilannya sama persis dengan bentuk lama.
private val BentukRadiusKartu=RoundedCornerShape(SkyGlass.RadiusKartu)

// Auto update: cek GitHub Releases agussuliono/ballerworks,
// unduh APK, verifikasi SHA-256 + paket + versionCode + tanda tangan,
// lalu tombol Instal langsung. Tanpa token (repo publik), tanpa
// dependensi baru. Play Protect tetap memeriksa saat instal.
data class InfoUpdate(val tag:String,val namaApk:String,val urlApk:String,
 val ukuran:Long,val urlSha:String?,val digest:String?)
sealed interface HasilCek{
 data class Terbaru(val versi:String):HasilCek
 data class Tersedia(val info:InfoUpdate):HasilCek
 data class Gagal(val pesan:String):HasilCek}

/**
 * Penggabung cek update yang sedang berjalan. Pemanggil yang
 * datang saat cek berjalan ikut menunggu hasil cek yang sama
 * alih-alih menerima null dan kehilangan hasilnya (bug v0.21:
 * cek otomatis level App masih berjalan saat Pengaturan dibuka,
 * cek SeksiUpdate dibuang, hasil cek pertama masuk callback
 * kosong App, dan update tersedia tidak pernah tampil).
 * Aman dari banyak utas; selesai mengembalikan semua callback
 * yang menunggu tepat sekali.
 */
internal class GabunganCekUpdate<T>{
 private val menunggu=mutableListOf<(T)->Unit>()
 /** True bila pemanggil memulai cek baru, false bila ikut cek berjalan. */
 @Synchronized fun daftar(cb:(T)->Unit):Boolean{
  val mulaiBaru=menunggu.isEmpty()
  menunggu.add(cb)
  return mulaiBaru}
 /** Ambil semua callback menunggu dan kosongkan untuk cek berikutnya. */
 @Synchronized fun selesai():List<(T)->Unit>{
  val hasil=menunggu.toList();menunggu.clear();return hasil}
 @Synchronized fun berjalan():Boolean=menunggu.isNotEmpty()}

object UpdateApp{
 private const val API=
  "https://api.github.com/repos/agussuliono/ballerworks/releases?per_page=10"
 private const val MAKS=150L*1024*1024
 private val io=Executors.newSingleThreadExecutor()
 // Cek otomatis dipicu level App dan SeksiUpdate; pemanggil
 // kedua saat cek berjalan ikut hasil cek yang sama lewat
 // penggabung ini, bukan dibuang dan bukan menggandakan
 // permintaan jaringan.
 private val gabunganCek=GabunganCekUpdate<HasilCek>()
 private val main=Handler(Looper.getMainLooper())

 @Suppress("DEPRECATION")
 private fun infoTerpasang(ctx:Context):PackageInfo=
  ctx.packageManager.getPackageInfo(ctx.packageName,flagTandaTangan())
 @Suppress("DEPRECATION")
 private fun kodeVersi(p:PackageInfo):Long=
  if(Build.VERSION.SDK_INT>=28)p.longVersionCode else p.versionCode.toLong()
 fun versiTerpasang(ctx:Context):String=infoTerpasang(ctx).versionName?:"?"
 private fun buka(url:String):HttpURLConnection=
  (URL(url).openConnection() as HttpURLConnection).apply{
   connectTimeout=10_000;readTimeout=30_000;instanceFollowRedirects=false
   setRequestProperty("Accept","application/vnd.github+json")
   setRequestProperty("X-GitHub-Api-Version","2022-11-28")
   setRequestProperty("User-Agent","BallerWorks-Android")}
 private fun bukaAset(url:String,tag:String,nama:String):HttpURLConnection{
  if(!KebijakanUpdate.urlRilisSah(url,tag,nama))
   throw IOException("Alamat aset rilis tidak sah")
  var alamat=url
  repeat(6){
   if(!KebijakanUpdate.hostUnduhanSah(alamat))
    throw IOException("Alamat unduhan tidak dikenal")
   val c=buka(alamat)
   try{
    val kode=c.responseCode
    if(kode !in setOf(301,302,303,307,308))return c
    val lokasi=c.getHeaderField("Location")?:throw IOException("Redirect tanpa alamat")
    alamat=URL(URL(alamat),lokasi).toString()
   }catch(e:Exception){c.disconnect();throw e}
   c.disconnect()
  }
  throw IOException("Terlalu banyak redirect")
 }
 private fun wajib200(c:HttpURLConnection){
  val kode=c.responseCode
  if(kode==403||kode==429)
   throw IOException("Batas permintaan GitHub tercapai, coba lagi nanti")
  if(kode !in 200..299)throw IOException("GitHub menjawab HTTP $kode")}
 private fun bacaTeks(c:HttpURLConnection,maks:Int):String{
  val buf=ByteArray(8192);val out=java.io.ByteArrayOutputStream()
  c.inputStream.use{s->while(true){val n=s.read(buf);if(n<0)break
   out.write(buf,0,n)
   if(out.size()>maks)throw IOException("Respons terlalu besar")}}
  return out.toString("UTF-8")}
 private fun pesanGagal(e:Exception):String=when(e){
  is UnknownHostException->"Tidak ada koneksi internet"
  is SocketTimeoutException->"Koneksi ke GitHub kehabisan waktu"
  else->e.message?:"Terjadi kesalahan"}

 fun cek(ctx:Context,paksa:Boolean,cb:(HasilCek?)->Unit){
  if(ctx.packageName.endsWith(".preview")){
   cb(if(paksa)HasilCek.Gagal("Preview tidak memakai pembaruan otomatis") else null)
   return
  }
  val prefs=ctx.getSharedPreferences("update",Context.MODE_PRIVATE)
  // Cek yang sedang berjalan selalu diikuti hasilnya, termasuk
  // pemanggil otomatis yang sebenarnya kena throttle: hasilnya
  // segar dan membuangnya adalah bug v0.21. Throttle hanya
  // menolak memulai cek baru.
  if(!gabunganCek.berjalan()&&!paksa&&
   System.currentTimeMillis()-prefs.getLong("cek_terakhir",0)
   <24L*3600*1000){cb(null);return}
  if(!gabunganCek.daftar{hasil->cb(hasil)})return
  io.execute{
   var koneksiCek:HttpURLConnection?=null
   val hasil:HasilCek=try{
    val conn=buka(API);koneksiCek=conn;wajib200(conn)
    val rilis=JSONArray(bacaTeks(conn,512*1024))
    val terpasang=versiTerpasang(ctx)
    var terbaik:InfoUpdate?=null
    var adaRilisNative=false
    for(i in 0 until rilis.length()){
     val r=rilis.getJSONObject(i)
     if(r.optBoolean("draft")||r.optBoolean("prerelease"))continue
     val tag=r.optString("tag_name")
     // Aset tepat saja. Nama berkas dan tag wajib menyebut versi
     // yang sama persis supaya APK lain di rilis yang sama dan
     // aset debug atau arsitektur lain tidak pernah terpilih.
     val namaSah=KebijakanUpdate.namaApk(tag)
     if(namaSah.isEmpty())continue
     val aset=r.optJSONArray("assets")?:continue
     val peta=(0 until aset.length()).mapNotNull{
      aset.optJSONObject(it)}.associateBy{it.optString("name")}
     val a=namaSah.firstNotNullOfOrNull{peta[it]}?:continue
     adaRilisNative=true
     val namaApk=a.optString("name")
     val urlApk=a.optString("browser_download_url")
     if(!KebijakanUpdate.urlRilisSah(urlApk,tag,namaApk))continue
     val urlSha=peta["$namaApk.sha256"]?.optString("browser_download_url")
     if(urlSha!=null&&!KebijakanUpdate.urlRilisSah(urlSha,tag,"$namaApk.sha256"))continue
     val digest=KebijakanUpdate.digestGitHub(a.optString("digest"))
     if(digest==null&&urlSha==null)continue
     if(a.optLong("size")<=0L||a.optLong("size")>MAKS)continue
     val calon=InfoUpdate(tag,a.optString("name"),urlApk,a.optLong("size"),
      urlSha,digest)
     // Hasil terbaru dipilih dari versi tertinggi di semua rilis
     // yang diperiksa bukan sekadar rilis pertama dari GitHub.
     if(terbaik==null||KebijakanUpdate.lebihBaru(calon.tag,terbaik!!.tag))
      terbaik=calon}
    val pilih=terbaik
    when{
     pilih==null&&adaRilisNative->
      HasilCek.Gagal("Rilis native belum punya SHA-256 wajib")
     pilih==null->HasilCek.Gagal("Belum ada rilis native di GitHub")
     !KebijakanUpdate.lebihBaru(pilih.tag,terpasang)->HasilCek.Terbaru(terpasang)
     else->HasilCek.Tersedia(pilih)}
   }catch(e:Exception){HasilCek.Gagal(pesanGagal(e))}
   finally{koneksiCek?.disconnect()}
   // Throttle 24 jam hanya untuk hasil Terbaru: update tersedia
   // tidak boleh hilang dari perhatian selama sehari (P2-6).
   if(hasil is HasilCek.Terbaru)
    prefs.edit().putLong("cek_terakhir",System.currentTimeMillis()).apply()
   val penerima=gabunganCek.selesai()
   main.post{penerima.forEach{
    try{it(hasil)}catch(e:Exception){}}}}}

 fun unduh(ctx:Context,info:InfoUpdate,progres:(Int)->Unit,
  cb:(File?,String?)->Unit){
  io.execute{
   var part:File?=null
   var koneksiApk:HttpURLConnection?=null
   try{
    // SHA wajib sebelum satu byte APK diunduh. Bila digest
    // GitHub dan berkas pendamping sama-sama ada keduanya wajib
    // sama persis dan salah satunya tidak boleh kosong atau rusak.
    val shaBerkas:String?=info.urlSha?.let{u->
     val c=bukaAset(u,info.tag,"${info.namaApk}.sha256")
     try{wajib200(c)
      KebijakanUpdate.shaPendamping(bacaTeks(c,4096),info.namaApk)
       ?:throw IOException("Berkas SHA-256 tidak sah")}
     finally{c.disconnect()}}
    val shaDigest=info.digest?.lowercase()
     ?.takeIf{it.matches(Regex("[0-9a-f]{64}"))}
    if(shaBerkas!=null&&shaDigest!=null&&shaBerkas!=shaDigest)
     throw IOException("SHA-256 rilis tidak konsisten")
    val shaHarap=shaBerkas?:shaDigest
     ?:throw IOException("SHA-256 wajib tidak tersedia")
    val dir=File(ctx.cacheDir,"updates").apply{mkdirs()}
    // Nama aset disanitasi: basename pola aman saja.
    val namaAman=File(info.namaApk).name
     .replace(Regex("[^A-Za-z0-9._-]"),"_")
    require(namaAman.endsWith(".apk",true)){"Nama APK tidak sah"}
    part=File(dir,namaAman+".part")
    val tujuan=File(dir,namaAman)
    val conn=bukaAset(info.urlApk,info.tag,info.namaApk);koneksiApk=conn;wajib200(conn)
    val md=MessageDigest.getInstance("SHA-256")
    var total=0L;var persenTerakhir=-1
    conn.inputStream.use{s->part.outputStream().use{o->
     val buf=ByteArray(64*1024)
     while(true){val n=s.read(buf);if(n<0)break
      total+=n;if(total>MAKS||total>info.ukuran)throw IOException("APK melebihi ukuran rilis")
      md.update(buf,0,n);o.write(buf,0,n)
      if(info.ukuran>0){val p=(total*100/info.ukuran).toInt().coerceIn(0,100)
       if(p!=persenTerakhir){persenTerakhir=p;main.post{progres(p)}}}}}}
    if(info.ukuran>0&&total!=info.ukuran)
     throw IOException("Unduhan tidak utuh")
    val sha=md.digest().joinToString(""){"%02x".format(it)}
    if(sha!=shaHarap)throw IOException("SHA-256 tidak cocok, unduhan dibuang")
    verifikasiArsip(ctx,part)
    if(!part.renameTo(tujuan))throw IOException("Gagal menyimpan APK")
    main.post{cb(tujuan,null)}
   }catch(e:Exception){part?.delete()
    main.post{cb(null,pesanGagal(e))}}
   finally{koneksiApk?.disconnect()}}}

 @Suppress("DEPRECATION")
 private fun verifikasiArsip(ctx:Context,apk:File){
  val arsip=ctx.packageManager.getPackageArchiveInfo(
   apk.absolutePath,flagTandaTangan())
   ?:throw IOException("Berkas bukan APK yang valid")
  if(arsip.packageName!=ctx.packageName)
   throw IOException("APK untuk aplikasi lain")
  if(kodeVersi(arsip)<=kodeVersi(infoTerpasang(ctx)))
   throw IOException("APK bukan versi lebih baru")
  val milik=tandaTangan(infoTerpasang(ctx))
  if(!KebijakanUpdate.penandaSama(milik,tandaTangan(arsip)))
   throw IOException("Tanda tangan APK berbeda dari yang terpasang")}
 @Suppress("DEPRECATION")
 private fun flagTandaTangan():Int=
  if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES
  else PackageManager.GET_SIGNATURES
 @Suppress("DEPRECATION")
 private fun tandaTangan(p:PackageInfo):Set<String>{
  val sigs=if(Build.VERSION.SDK_INT>=28)
   p.signingInfo?.apkContentsSigners else p.signatures
  return sigs?.map{s->MessageDigest.getInstance("SHA-256")
   .digest(s.toByteArray()).joinToString(""){"%02x".format(it)}}
   ?.toSet()?:emptySet()}

 fun instal(ctx:Context,apk:File):Boolean{
  if(!apk.exists()||apk.length()==0L)return false
  if(!ctx.packageManager.canRequestPackageInstalls())return false
  return try{
   val uri=FileProvider.getUriForFile(ctx,
    ctx.packageName+".fileprovider",apk)
   ctx.startActivity(Intent(Intent.ACTION_VIEW).apply{
    setDataAndType(uri,"application/vnd.android.package-archive")
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
     Intent.FLAG_ACTIVITY_NEW_TASK)})
   true}catch(e:Exception){false}}
 fun bukaIzinInstal(ctx:Context){
  try{ctx.startActivity(Intent(
   Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
   Uri.parse("package:"+ctx.packageName))
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
  catch(e:Exception){}}
}

// Baris Pembaruan Tema C v0.21 di dalam satu kartu kaca
// Pengaturan (tanpa kartu dan garis tepi sendiri): ikon
// satu keluarga, versi sekarang, saklar mint cek otomatis
// tersimpan, dan tombol Cek Update tanpa garis tepi.
// Logika update tidak berubah: cek otomatis diam-diam,
// pemberitahuan hanya bila versi baru, Unduh dan Instal
// tombol terpisah, persen unduh kecil, galat singkat
// inline hanya saat gagal.
@Composable fun SeksiUpdate(gelap:Boolean,
 pengaturan:Pengaturan,skalaKartu:Float=1f,
 ubah:(Pengaturan)->Unit){
 val ctx=LocalContext.current
 var info by remember{mutableStateOf<InfoUpdate?>(null)}
 var apkSiap by remember{mutableStateOf<File?>(null)}
 var sibukCek by remember{mutableStateOf(false)}
 var persen by remember{mutableStateOf<Int?>(null)}
 var galat by remember{mutableStateOf<String?>(null)}
 var statusTerbaru by remember{mutableStateOf<String?>(null)}
 fun instal(){
  val apk=apkSiap?:return
  if(!apk.exists()||apk.length()==0L){
   // Berkas cache hilang bukan soal izin: minta unduh lagi.
   apkSiap=null;galat="Berkas update hilang. Unduh lagi.";return}
  if(!UpdateApp.instal(ctx,apk)){
   if(!ctx.packageManager.canRequestPackageInstalls()){
    galat="Izinkan instal aplikasi"
    UpdateApp.bukaIzinInstal(ctx)
   }else galat="Tidak bisa membuka pemasang APK. Coba lagi."}}
 fun unduh(){
  val i=info?:return
  if(persen!=null)return
  galat=null;persen=0
  UpdateApp.unduh(ctx,i,{p->persen=p}){f,err->
   persen=null
   if(f!=null)apkSiap=f else galat=err}}
 fun cek(paksa:Boolean){
  if(sibukCek||persen!=null)return
  sibukCek=true;if(paksa){galat=null;statusTerbaru=null}
  UpdateApp.cek(ctx,paksa){hasil->
   sibukCek=false
   when(hasil){
    is HasilCek.Tersedia->{info=hasil.info;apkSiap=null
     statusTerbaru=null;galat=null}
    is HasilCek.Terbaru->{info=null;apkSiap=null;galat=null
     statusTerbaru="Sudah versi terbaru v${hasil.versi}"}
    is HasilCek.Gagal->if(paksa)galat=hasil.pesan
    else->Unit}}}
 LaunchedEffect(pengaturan.autoUpdate){
  if(pengaturan.autoUpdate)cek(false)}
 Column(Modifier.padding(vertical=0.dp)){
  Row(verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.spacedBy(12.dp)){
   Box(Modifier.size(34.dp).clip(BentukRadiusKartu)
    .background(SkyGlass.pengaturanIkonBg(gelap)),
    contentAlignment=Alignment.Center){
    IkonPembaruan(SkyGlass.pengaturanIkon(gelap),20.dp)}
   Column(Modifier.weight(1f)){
    Text("Pembaruan",color=SkyGlass.teks(gelap),fontSize=(14f*skalaKartu).sp,
     lineHeight=(20f*skalaKartu).sp,fontWeight=FontWeight.Bold)
    Text("Versi ${UpdateApp.versiTerpasang(ctx)} · Cek otomatis",
     color=SkyGlass.redup(gelap),fontSize=(12.5f*skalaKartu).sp,lineHeight=(17f*skalaKartu).sp)
    if(statusTerbaru!=null)
     Text(statusTerbaru?:"",
      color=SkyGlass.redup(gelap),fontSize=(12.5f*skalaKartu).sp,lineHeight=(17f*skalaKartu).sp,
      fontWeight=FontWeight.Bold,
      modifier=Modifier.semantics{
       liveRegion=androidx.compose.ui.semantics.LiveRegionMode.Polite})
    if(info!=null&&apkSiap==null)
     Text("Versi baru ${info?.tag}",
      color=SkyGlass.aksen(gelap),fontSize=(12.5f*skalaKartu).sp,lineHeight=(17f*skalaKartu).sp,
      fontWeight=FontWeight.Bold,
      modifier=Modifier.semantics{
       liveRegion=androidx.compose.ui.semantics.LiveRegionMode.Polite})}
   SaklarBallerWorks(pengaturan.autoUpdate,gelap,
    "Cek update otomatis",pengaturan.getar,
    ubah={ubah(pengaturan.copy(autoUpdate=it))},mint=true)}
  Spacer(Modifier.height(12.dp))
  // Tombol mulai tepi isi kartu supaya Cek Update dan
  // Unduh/Instal tetap muat berdampingan di layar sempit.
  Row(
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.spacedBy(8.dp)){
   @Composable fun TombolUpdate(label:String,utama:Boolean,
    aktif:Boolean,aksi:()->Unit){
    val sumber=remember(label){MutableInteractionSource()}
    Box(Modifier.heightIn(min=48.dp).widthIn(min=48.dp)
     .alpha(if(aktif)1f else 0.45f)
     // Pil tanpa garis tepi Tema C: alas cekung untuk
     // Cek Update, aksen untuk Unduh/Instal.
     // Cek Update aktif wajib terlihat aktif: alas trek
     // plus tepi aksen, bukan abu pucat seperti mati
     // di tema Terang (audit CI 152).
     .permukaanRata(999.dp,if(utama)SkyGlass.aksen(gelap)
      else SkyGlass.temaTrek(gelap),
      if(utama)null else SkyGlass.aksen(gelap))
     .tekanSkala(sumber)
     .clickable(sumber,indication=null,enabled=aktif){aksi()}
     .padding(horizontal=18.dp,vertical=10.dp)
     .semantics{contentDescription=label},
     contentAlignment=Alignment.Center){
     Text(label,fontSize=(13f*skalaKartu).sp,lineHeight=(19.5f*skalaKartu).sp,
      fontWeight=FontWeight.Bold,maxLines=2,softWrap=true,
      overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,
      textAlign=androidx.compose.ui.text.style.TextAlign.Center,
      color=if(utama)SkyGlass.diAksen(gelap)
       else SkyGlass.aksen(gelap))}}
   TombolUpdate(if(sibukCek)"Memeriksa…" else "Cek Update",false,!sibukCek&&persen==null){cek(true)}
   if(apkSiap!=null)TombolUpdate("Instal",true,true){instal()}
   else if(info!=null)
    TombolUpdate("Unduh",true,persen==null&&!sibukCek){unduh()}
   }
  persen?.let{nilai->
   Spacer(Modifier.height(8.dp))
   LinearProgressIndicator(progress={nilai.coerceIn(0,100)/100f},
    modifier=Modifier.fillMaxWidth().semantics{contentDescription="Mengunduh pembaruan"},
    color=SkyGlass.aksen(gelap),trackColor=SkyGlass.permukaanDalam(gelap))
   Text("Mengunduh $nilai%",color=SkyGlass.redup(gelap),
    fontSize=(12f*skalaKartu).sp,lineHeight=(18f*skalaKartu).sp)
  }
  if(galat!=null)Text(galat?:"",
   color=SkyGlass.warn(gelap),fontSize=(12f*skalaKartu).sp,lineHeight=(16f*skalaKartu).sp,
   fontWeight=FontWeight.SemiBold,
   modifier=Modifier.padding(top=8.dp).semantics{
    liveRegion=androidx.compose.ui.semantics.LiveRegionMode.Polite})}}

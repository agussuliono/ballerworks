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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import id.ballerworks.coredesignsystem.KartuSkyGlass
import id.ballerworks.coredesignsystem.SkyGlass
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

object UpdateApp{
 private const val API=
  "https://api.github.com/repos/agussuliono/ballerworks/releases?per_page=10"
 private const val AWALAN=
  "https://github.com/agussuliono/ballerworks/releases/download/"
 private const val MAKS=150L*1024*1024
 private val io=Executors.newSingleThreadExecutor()
 private val main=Handler(Looper.getMainLooper())

 @Suppress("DEPRECATION")
 private fun infoTerpasang(ctx:Context):PackageInfo=
  ctx.packageManager.getPackageInfo(ctx.packageName,flagTandaTangan())
 @Suppress("DEPRECATION")
 private fun kodeVersi(p:PackageInfo):Long=
  if(Build.VERSION.SDK_INT>=28)p.longVersionCode else p.versionCode.toLong()
 fun versiTerpasang(ctx:Context):String=infoTerpasang(ctx).versionName?:"?"
 private fun angkaVersi(s:String)=Regex("\\d+").findAll(s).map{it.value.toInt()}.toList()
 private fun lebihBaru(tag:String,terpasang:String):Boolean{
  val a=angkaVersi(tag);val b=angkaVersi(terpasang)
  for(i in 0 until maxOf(a.size,b.size)){
   val x=a.getOrElse(i){0};val y=b.getOrElse(i){0}
   if(x!=y)return x>y}
  return false}
 private fun buka(url:String):HttpURLConnection=
  (URL(url).openConnection() as HttpURLConnection).apply{
   connectTimeout=10_000;readTimeout=30_000;instanceFollowRedirects=true
   setRequestProperty("Accept","application/vnd.github+json")
   setRequestProperty("X-GitHub-Api-Version","2022-11-28")
   setRequestProperty("User-Agent","BallerWorks-Android")}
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
  val prefs=ctx.getSharedPreferences("update",Context.MODE_PRIVATE)
  if(!paksa&&System.currentTimeMillis()-prefs.getLong("cek_terakhir",0)
   <24L*3600*1000){cb(null);return}
  io.execute{
   val hasil:HasilCek=try{
    val conn=buka(API)
    val rilis=try{wajib200(conn);JSONArray(bacaTeks(conn,512*1024))}
     finally{conn.disconnect()}
    var ketemu:HasilCek?=null
    for(i in 0 until rilis.length()){
     val r=rilis.getJSONObject(i)
     if(r.optBoolean("draft")||r.optBoolean("prerelease"))continue
     val tag=r.optString("tag_name")
     val aset=r.optJSONArray("assets")?:continue
     var apk:org.json.JSONObject?=null;var urlSha:String?=null
     val shaPerNama=mutableMapOf<String,String>()
     for(j in 0 until aset.length()){
      val a=aset.getJSONObject(j);val nama=a.optString("name")
      if(nama.endsWith(".apk.sha256",true))
       shaPerNama[nama.removeSuffix(".sha256")]=
        a.optString("browser_download_url")}
     for(j in 0 until aset.length()){
      val a=aset.getJSONObject(j);val nama=a.optString("name")
      if(nama.endsWith(".apk",true)&&!nama.contains("debug",true)){
       apk=a;urlSha=shaPerNama[nama]}}
     val a=apk?:continue;val namaApk=a.optString("name")
     if(!tag.contains("native",true)&&!namaApk.contains("native",true))continue
     val urlApk=a.optString("browser_download_url")
     if(!urlApk.startsWith(AWALAN))continue
     ketemu=if(!lebihBaru(tag,versiTerpasang(ctx)))
      HasilCek.Terbaru(versiTerpasang(ctx))
     else HasilCek.Tersedia(InfoUpdate(tag,namaApk,urlApk,a.optLong("size"),
      urlSha?.takeIf{it.startsWith(AWALAN)},
      a.optString("digest").removePrefix("sha256:").lowercase()
       .takeIf{it.matches(Regex("[0-9a-f]{64}"))}))
     break}
    ketemu?:HasilCek.Gagal("Belum ada rilis native di GitHub")
   }catch(e:Exception){HasilCek.Gagal(pesanGagal(e))}
   // Throttle 24 jam hanya untuk hasil Terbaru: update tersedia
   // tidak boleh hilang dari perhatian selama sehari (P2-6).
   if(hasil is HasilCek.Terbaru)
    prefs.edit().putLong("cek_terakhir",System.currentTimeMillis()).apply()
   main.post{cb(hasil)}}}

 fun unduh(ctx:Context,info:InfoUpdate,progres:(Int)->Unit,
  cb:(File?,String?)->Unit){
  io.execute{
   var part:File?=null
   try{
    val shaHarap:String?=info.urlSha?.let{u->
     val c=buka(u)
     try{wajib200(c)
     if(c.url.host !in setOf("github.com",
       "objects.githubusercontent.com",
       "release-assets.githubusercontent.com"))
      throw IOException("Alamat SHA tidak dikenal")
     Regex("[0-9a-fA-F]{64}").find(bacaTeks(c,4096))?.value?.lowercase()
     }finally{c.disconnect()}}
     ?:info.digest
    val dir=File(ctx.cacheDir,"updates").apply{mkdirs()}
    // Nama aset disanitasi: basename pola aman saja.
    val namaAman=File(info.namaApk).name
     .replace(Regex("[^A-Za-z0-9._-]"),"_")
    require(namaAman.endsWith(".apk",true)){"Nama APK tidak sah"}
    part=File(dir,namaAman+".part")
    val tujuan=File(dir,namaAman)
    val md=MessageDigest.getInstance("SHA-256")
    var total=0L;var persenTerakhir=-1
    val conn=buka(info.urlApk)
    try{wajib200(conn)
    if(conn.url.host !in setOf("github.com",
      "objects.githubusercontent.com","release-assets.githubusercontent.com"))
     throw IOException("Alamat unduhan tidak dikenal")
    conn.inputStream.use{s->part.outputStream().use{o->
     val buf=ByteArray(64*1024)
     while(true){val n=s.read(buf);if(n<0)break
      total+=n;if(total>MAKS)throw IOException("APK terlalu besar")
      md.update(buf,0,n);o.write(buf,0,n)
      if(info.ukuran>0){val p=(total*100/info.ukuran).toInt().coerceIn(0,100)
       if(p!=persenTerakhir){persenTerakhir=p;main.post{progres(p)}}}}}}
    }finally{conn.disconnect()}
    if(info.ukuran>0&&total!=info.ukuran)
     throw IOException("Unduhan tidak utuh")
    if(shaHarap!=null){
     val sha=md.digest().joinToString(""){"%02x".format(it)}
     if(sha!=shaHarap)throw IOException("SHA-256 tidak cocok, unduhan dibuang")}
    verifikasiArsip(ctx,part)
    if(!part.renameTo(tujuan))throw IOException("Gagal menyimpan APK")
    main.post{cb(tujuan,null)}
   }catch(e:Exception){part?.delete()
    main.post{cb(null,pesanGagal(e))}}}}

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
  if(milik.isEmpty()||tandaTangan(arsip).intersect(milik).isEmpty())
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

@Composable fun SeksiUpdate(gelap:Boolean,jarak:Dp=10.dp){
 val ctx=LocalContext.current
 var status by remember{mutableStateOf(
  "Versi terpasang v${UpdateApp.versiTerpasang(ctx)}.")}
 var info by remember{mutableStateOf<InfoUpdate?>(null)}
 var apkSiap by remember{mutableStateOf<File?>(null)}
 var sibuk by remember{mutableStateOf(false)}
 fun instal(apk:File){
  if(!UpdateApp.instal(ctx,apk)){
   status="Izinkan BallerWorks memasang aplikasi, lalu ketuk Instal lagi."
   UpdateApp.bukaIzinInstal(ctx)}}
 fun unduhLaluInstal(){
  apkSiap?.let{instal(it);return}
  val i=info?:return
  sibuk=true;status="Mengunduh ${i.tag}… 0%"
  UpdateApp.unduh(ctx,i,{p->status="Mengunduh ${i.tag}… $p%"}){f,err->
   sibuk=false
   if(f!=null){apkSiap=f
    status="Unduhan terverifikasi. Ketuk Instal untuk memasang."
    instal(f)}
   else status="Gagal unduh: $err. Aplikasi lama tetap utuh."}}
 fun cek(paksa:Boolean){
  if(sibuk)return
  sibuk=true;if(paksa)status="Memeriksa update…"
  UpdateApp.cek(ctx,paksa){hasil->
   sibuk=false
   when(hasil){
    null->Unit
    is HasilCek.Terbaru->status="Sudah versi terbaru (v${hasil.versi})."
    is HasilCek.Tersedia->{info=hasil.info;apkSiap=null
     val mb=hasil.info.ukuran/1024.0/1024.0
     status="Update ${hasil.info.tag} tersedia ("+
      (if(mb<1)"${(hasil.info.ukuran/1024).coerceAtLeast(1)} KB"
       else "%.1f MB".format(mb))+")."+
      if(hasil.info.urlSha==null&&hasil.info.digest==null)
       " Verifikasi SHA tidak tersedia; tanda tangan tetap diperiksa."
      else ""}
    is HasilCek.Gagal->if(paksa)status="Gagal memeriksa: ${hasil.pesan}."}}}
 LaunchedEffect(Unit){cek(false)}
 Spacer(Modifier.height(jarak))
 KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
  padding=PaddingValues(13.dp)){
  Text("Pembaruan",color=SkyGlass.teks(gelap),fontSize=14.sp,
   lineHeight=20.sp,fontWeight=FontWeight.Bold)
  Spacer(Modifier.height(8.dp))
  Text(status,color=SkyGlass.redup(gelap),fontSize=13.sp,
   lineHeight=21.125.sp,
   modifier=Modifier.semantics{
    liveRegion=androidx.compose.ui.semantics.LiveRegionMode.Polite})
  if(sibuk){Spacer(Modifier.height(8.dp))
   LinearProgressIndicator(Modifier.fillMaxWidth(),
    color=SkyGlass.aksen(gelap))}
  Spacer(Modifier.height(8.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   @Composable fun TombolUpdate(label:String,utama:Boolean,
    aksi:()->Unit){
    val sumber=remember(label){MutableInteractionSource()}
    Box(Modifier.heightIn(min=44.dp)
     .alpha(if(sibuk)0.45f else 1f)
     .clip(RoundedCornerShape(8.dp))
     .background(if(utama)SkyGlass.aksen(gelap)
      else if(gelap)SkyGlass.PermukaanGelap
      else SkyGlass.PermukaanTerang)
     .border(1.dp,if(utama)Color.Transparent
      else SkyGlass.tepi(gelap),RoundedCornerShape(8.dp))
     .tekanSkala(sumber)
     .clickable(sumber,indication=null,enabled=!sibuk){aksi()}
     .padding(horizontal=16.dp)
     .semantics{contentDescription=label},
     contentAlignment=Alignment.Center){
     Text(label,fontSize=13.sp,lineHeight=19.5.sp,
      fontWeight=FontWeight.Bold,
      color=if(utama)SkyGlass.diAksen(gelap)
       else SkyGlass.teks(gelap))}}
   TombolUpdate("Cek Update",false){cek(true)}
   if(info!=null)TombolUpdate(
    if(apkSiap!=null)"Instal" else "Unduh & Instal",true){
    unduhLaluInstal()}}}}

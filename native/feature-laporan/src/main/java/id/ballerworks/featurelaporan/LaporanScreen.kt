package id.ballerworks.featurelaporan
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import id.ballerworks.coredata.DraftLaporan
import id.ballerworks.coredata.PenyimpananDraft
import id.ballerworks.coredomain.*
import id.ballerworks.coredesignsystem.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.*
import java.util.concurrent.atomic.AtomicLong

/** Urutan simpan draft dalam proses dan berlanjut antar layar. */
private val urutanDraft=AtomicLong(0L)

/** Shift sah hanya 1 sampai 3; nilai di luar dijepit ke terdekat. */
internal fun normalisasiShift(shift:Int):Int=shift.coerceIn(1,3)
/** Indeks indikator pil Shift dari nilai yang sudah dinormalisasi. */
internal fun indeksIndikatorShift(shift:Int):Int=
 normalisasiShift(shift)-1
/** Jeda sebelum pil Shift menutup sendiri sesudah pilihan diketuk. */
internal fun jedaTutupShiftMs(sama:Boolean,kurangiGerak:Boolean):Long=
 if(kurangiGerak)0L else if(sama)240L else 300L
/**
 * Timer tutup pil Shift hanya berlaku untuk sesi band saat pilihan
 * diketuk. Sesi berganti setiap band dibuka ditutup atau diganti
 * jenisnya. Tanpa token ini LaunchedEffect jadwal lama berjalan
 * lagi saat pil Shift masuk komposisi ulang pada sentuhan kedua
 * sesudah memilih sehingga pil yang baru terbuka menutup sendiri.
 */
internal fun bolehTutupShiftTerjadwal(tokenJadwal:Int,sesiKini:Int,
 band:String?):Boolean=tokenJadwal==sesiKini&&band=="shift"
/** Tinggi tambahan band terbuka: pil Shift 54 dan editor lain 48,
 * opsi sentuh di dalamnya minimal 48dp sesudah padding. */
internal fun tinggiBandTerbukaDp(jenis:String?):Float=
 8f+if(jenis=="shift")54f else 48f
/** Batas panjang ekspresi numpad, mis. empat suku lima digit. */
internal const val MAKS_PANJANG_EKSPRESI=23
/** Jeda anti-dobel Kirim WA hanya sesudah intent berhasil. */
internal fun bolehKirimWA(kini:Long,kirimTerakhir:Long):Boolean=
 kini-kirimTerakhir>=4000L
/**
 * Cadangan bawah guliran mengikuti tinggi dock atau numpad
 * aktual terukur (termasuk fontScale besar) ditambah celah,
 * tidak pernah di bawah cadangan bawaan.
 */
internal fun cadanganBawahDp(tinggiAktualDp:Float,
 cadanganBawaanDp:Float,celahDp:Float):Float=
 maxOf(cadanganBawaanDp,tinggiAktualDp+celahDp)
/**
 * Lantai lebar sel donor saat kolom aktif melar: target sentuh
 * tidak menyempit di bawah 48dp selama lebar satuan memang
 * mencapai 48dp, dan isi donor sendiri tetap muat.
 */
internal fun lantaiDonorDp(satuanDp:Float,isiDonor:String,
 skalaFont:Float):Float=minOf(satuanDp,maxOf(48f,
  minOf(satuanDp,isiDonor.length*14f*skalaFont+10f)))
/** Draft wajib flush saat aplikasi berhenti, bukan menunggu debounce. */
internal fun perluFlushDraft(peristiwa:String):Boolean=
 peristiwa=="ON_STOP"

/**
 * Baris berbobot yang membaca bobot animasi hanya di fase layout.
 * Sel tidak direkomposisi tiap frame melar dan lebar tiap sel
 * persis bobotnya dari lebar tersedia sesudah celah.
 */
@Composable private fun BarisBobot(bobot:List<State<Float>>,celah:Dp,
 rataTengahVertikal:Boolean=false,isi:@Composable ()->Unit){
 Layout(content=isi){measurables,constraints->
  val celahPx=celah.roundToPx()
  val nilaiBobot=bobot.map{it.value.coerceAtLeast(0.01f)}
  val satuan=((constraints.maxWidth-
   celahPx*(measurables.size-1)).coerceAtLeast(0).toFloat()/
   nilaiBobot.sum().coerceAtLeast(0.01f))
  val placeables=measurables.mapIndexed{i,measurable->
   val lebar=(satuan*nilaiBobot.getOrElse(i){1f}).toInt()
    .coerceAtLeast(0)
   measurable.measure(constraints.copy(
    minWidth=lebar,maxWidth=lebar,minHeight=0))}
  val tinggi=placeables.maxOfOrNull{it.height}?:0
  layout(constraints.maxWidth,tinggi){
   var x=0
   placeables.forEachIndexed{i,placeable->
    val y=if(rataTengahVertikal)(tinggi-placeable.height)/2 else 0
    placeable.placeRelative(x,y)
    x+=placeable.width+if(i<placeables.lastIndex)celahPx else 0}}}}

private data class Kolom(val kunci:String,val label:String,
 val jumlah:Boolean=true)

private val ZONA_JAKARTA:ZoneId=ZoneId.of("Asia/Jakarta")
/** Millis tengah malam UTC dari tanggal Jakarta hari ini. */
private fun hariIniJakartaMillis():Long=
 LocalDate.now(ZONA_JAKARTA).atStartOfDay(ZoneOffset.UTC)
  .toInstant().toEpochMilli()
private fun tanggalDariMillis(millis:Long):LocalDate=
 Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
private fun millisDariTanggal(t:LocalDate):Long=
 t.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/**
 * Layar Laporan native — proporsi & perilaku persis v5.12 terukur
 * (acuan-v512-ukuran.md): kartu entry & hasil sama flex-1 berbagi sisa
 * tinggi, jarak kartu clamp(8,2.6vw,18), sel 56 radius 8 angka 23,
 * uraian 30/800, split 24/800, dock 97, numpad 267 tombol 56.
 * Gerak v0.14 pegas teredam kritis sasaran 220 sampai 320ms.
 * Satu progres untuk pasangan band dan Akhir Pekan dan dock dan
 * numpad dan dialog. Transform hanya graphicsLayer kecuali
 * lipatan dan melar yang memang mengubah ruang layout.
 * Reduced-motion dihormati.
 */
@Composable fun LaporanScreen(gelap:Boolean,onBukaPanel:()->Unit={},
 tolBawah:Int=-10,tolAtas:Int=60,getar:Boolean=true,
 tanggalOtomatis:Boolean=true,panelTerbuka:Boolean=false,
 // Hasil autosave draft dilaporkan ke induk supaya kegagalan
 // diberitahukan pengguna, bukan diam (audit v0.20).
 onAutosaveDraft:(Boolean)->Unit={},onBukaGrid:(()->Unit)?=null){
 val ctx=LocalContext.current
 val kunciNilai=listOf("sisaCase","sisaBal","sisaPres","totalCase",
  "totalBal","totalPres","printing","flex","balAktual","presAktual")
 // Draft persisten v5.12 (P1-6): dimuat sekali, disimpan debounce +
 // flush saat layar ditinggal.
 val draftAwal=remember{PenyimpananDraft.muat(ctx)}
 val nilai=remember{mutableStateMapOf<String,String>().apply{
  val bagian=(draftAwal?.nilai?:"").split("|")
  kunciNilai.forEachIndexed{i,k->put(k,bagian.getOrElse(i){""})}
  // Draft lama Akhir Pekan bisa masih menyimpan Bal Pres di
  // Total Hasil. Pindahkan sekali saat dimuat supaya nilai dan
  // ekspresinya tampil di Bal Pres Aktual dan ikut draft baru.
  if(draftAwal?.akhirPekan==true){
   val pindah=HitungProduksi.pindahBalPresAkhirPekan(
    get("totalBal")?:"",get("totalPres")?:"",
    get("balAktual")?:"",get("presAktual")?:"",true)
   put("totalBal",pindah[0]);put("totalPres",pindah[1])
   put("balAktual",pindah[2]);put("presAktual",pindah[3])}}}
 var aktif by remember{mutableStateOf<String?>(null)}
 var aktifTerakhir by remember{mutableStateOf<String?>(null)}
 val kurangiGerak=durasiGerak(1)==0
 // Satu progres dock dan numpad, dinyatakan di awal karena
 // tinggi sel entry ikut memampat mengikuti progres yang
 // sama. Dock memakai kebalikannya sehingga tidak beda fase.
 val progresPad=remember{Animatable(if(aktif!=null)1f else 0f)}
 LaunchedEffect(aktif!=null,kurangiGerak){
  if(kurangiGerak)progresPad.snapTo(if(aktif!=null)1f else 0f)
  else progresPad.animateTo(if(aktif!=null)1f else 0f,
   pegasKritis(280))}
 val progresDock=remember{derivedStateOf{1f-progresPad.value}}
 val progresPadState=remember{derivedStateOf{progresPad.value}}
 var akhirPekan by rememberSaveable{mutableStateOf(draftAwal?.akhirPekan?:false)}
 // Satu Animatable Akhir Pekan dinyatakan di awal karena
 // tinggi sel entry ikut memampat mengikuti progres yang
 // sama dengan lipatan Aktual dan tinggi kartu.
 val progresPekan=remember{
  Animatable(if(akhirPekan)1f else 0f)}
 LaunchedEffect(akhirPekan,kurangiGerak){
  if(kurangiGerak)
   progresPekan.snapTo(if(akhirPekan)1f else 0f)
  else progresPekan.animateTo(if(akhirPekan)1f else 0f,
   pegasKritis(280))}
 val pecahanPekanStateAwal=remember{
  derivedStateOf{progresPekan.value}}
 // Snapshot transisi Akhir Pekan v0.19: isi sel terkunci,
 // angka Hasil, teks sisa, dan sel Aktual sebelum toggle,
 // supaya semuanya berubah mengikuti satu progres dan tidak
 // ada yang flip seketika. Dibersihkan sesudah progres menetap.
 // Kedua ujung transisi dibekukan sekali per toggle supaya
 // angka, isi sel terkunci, dan pesan Hasil kontinu dua arah
 // termasuk toggle cepat di tengah lipatan Aktual.
 var ujungPekan by remember{
  mutableStateOf<UjungTransisiPekan?>(null)}
 // Guliran wadah dan batas sel aktif dalam koordinat isi
 // guliran (px) untuk target gulir di atas numpad. Dinyatakan
 // di sini karena Sel menangkapnya sebelum wadah dibangun.
 val gulir=rememberScrollState()
 var atasViewportPx by remember{mutableIntStateOf(0)}
 var batasSelAktif by remember{
  mutableStateOf<Triple<String,Int,Int>?>(null)}
 var teksSisaBeku by remember{mutableStateOf<String?>(null)}
 var aktualBeku by remember{
  mutableStateOf<Pair<String,String>?>(null)}
 var aktualBekuBobot by remember{mutableFloatStateOf(1f)}
 var rincian by remember{mutableStateOf(false)}
 // Detail peringatan Case beda: teks ringkas di entry,
 // detail lengkap hanya dialog ini atau Rincian.
 var detailCaseBeda by remember{mutableStateOf(false)}
 var pilihTanggal by remember{mutableStateOf(false)}
 var band by remember{mutableStateOf<String?>(null)}
 var bandTerakhir by remember{mutableStateOf<String?>(null)}
 var tanggalManual by rememberSaveable{
  mutableStateOf(draftAwal?.tanggalManual?:false)}
 var tanggal by rememberSaveable{mutableLongStateOf(
  draftAwal?.tanggalMillis?.takeIf{it>0}?:hariIniJakartaMillis())}
 var mesin by rememberSaveable{mutableStateOf(
  draftAwal?.mesin?:PenyimpananDraft.mesinTerakhir(ctx))}
 var shift by rememberSaveable{mutableIntStateOf(
  normalisasiShift(draftAwal?.shift?:1))}
 // Kolom Catatan dikembalikan v0.13 dan ikut pola draft yang ada.
 var catatan by rememberSaveable{
  mutableStateOf(draftAwal?.catatan?:"")}
 var konfirmasiReset by remember{mutableStateOf(false)}
 var konfirmasiWA by remember{mutableStateOf(false)}
 var sesiDialog by remember{mutableIntStateOf(0)}
 var caseSigRef by rememberSaveable{mutableStateOf(draftAwal?.caseSig)}
 var kirimTerakhir by remember{mutableLongStateOf(0L)}
 var jadwalTutupShift by remember{mutableIntStateOf(0)}
 var tutupShiftSama by remember{mutableStateOf(false)}
 var sesiBand by remember{mutableIntStateOf(0)}
 var tokenJadwalShift by remember{mutableIntStateOf(-1)}
 // Satu pintu perubahan band: sesi naik pada tiap buka tutup dan
 // ganti jenis supaya timer tutup Shift sesi lama gugur. Jenis
 // terakhir dipertahankan selama exit agar isi tidak bermorfologi.
 fun ubahBand(jenisBaru:String?){
  if(band==jenisBaru)return
  band=jenisBaru;sesiBand++
  if(jenisBaru!=null)bandTerakhir=jenisBaru}
 // Simpan draft debounce di IO supaya ketikan tidak menunggu
 // commit SharedPreferences di utas utama. Flush onDispose di IO
 // tetap pengaman dan urutan simpan menolak tulisan lama yang
 // terlambat selesai sesudah flush.
 val draftKini=DraftLaporan(
  nilai=kunciNilai.joinToString("|"){nilai[it]?:""},
  akhirPekan=akhirPekan,tanggalMillis=tanggal,
  tanggalManual=tanggalManual,mesin=mesin,shift=shift,
  caseSig=caseSigRef,catatan=catatan)
 val draftTerbaru by rememberUpdatedState(draftKini)
 var draftPertama by remember{mutableStateOf(true)}
 LaunchedEffect(draftKini){
  if(draftPertama){draftPertama=false;return@LaunchedEffect}
  val urutan=urutanDraft.incrementAndGet()
  delay(400)
  PenyimpananDraft.simpanAsync(ctx.applicationContext,
   draftKini.copy(urutan=urutan),onAutosaveDraft)}
 // ON_STOP mengantre snapshot terbaru tanpa blocking UI.
 // Debounce lama ditolak oleh antrean dan gerbang nomor urutan.
 DisposableEffect(ctx){
  val pemilik=ctx as? androidx.lifecycle.LifecycleOwner
  val pengamat=androidx.lifecycle.LifecycleEventObserver{_,e->
   if(perluFlushDraft(e.name)){
    val urutan=urutanDraft.incrementAndGet()
    PenyimpananDraft.simpanAsync(ctx.applicationContext,
     draftTerbaru.copy(urutan=urutan),onAutosaveDraft)}}
  pemilik?.lifecycle?.addObserver(pengamat)
  onDispose{pemilik?.lifecycle?.removeObserver(pengamat)}}
 DisposableEffect(Unit){onDispose{
  val d=draftTerbaru
  val urutan=urutanDraft.incrementAndGet()
  PenyimpananDraft.simpanAsync(ctx.applicationContext,
   d.copy(urutan=urutan),onAutosaveDraft)}}
 val inputMentah=InputMentah(
  sisaCase=nilai["sisaCase"]?:"",sisaBal=nilai["sisaBal"]?:"",
  sisaPres=nilai["sisaPres"]?:"",totalCase=nilai["totalCase"]?:"",
  totalBal=nilai["totalBal"]?:"",totalPres=nilai["totalPres"]?:"",
  counterPrinting=nilai["printing"]?:"",counterFlexlink=nilai["flex"]?:"",
  akhirPekan=akhirPekan,balAktual=nilai["balAktual"]?:"",
  presAktual=nilai["presAktual"]?:"",tolBawah=tolBawah,tolAtas=tolAtas)
 val hasil=remember(inputMentah){HitungProduksi.hitungMentah(inputMentah)}
 // Tanda tambah di ujung kolom aktif tetap galat persis v5.12 untuk
 // status dan gerbang kirim. Selama itu satu-satunya galat dan
 // kolomnya masih diedit peringatan tidak ditampilkan dan angka
 // Hasil memakai keadaan sesaat sebelum tanda tambah itu lewat
 // fungsi rumus yang sama supaya tidak berkedip jadi tidak valid
 // di tengah ketikan sah. Pindah kolom membuat galat tampil lagi.
 val tambahUjungAktif=aktif?.let{k->
  (nilai[k]?:"").endsWith("+")&&
   hasil.galatKolom[k]=="Penjumlahan belum lengkap"}?:false
 val peringatanSenyap=tambahUjungAktif&&
  hasil.galatKolom.entries.none{it.value!=null&&it.key!=aktif}
 val hasilTampil=if(!peringatanSenyap)hasil else
  HitungProduksi.hitungMentah(when(aktif){
   "sisaCase"->inputMentah.copy(
    sisaCase=inputMentah.sisaCase.dropLast(1))
   "sisaBal"->inputMentah.copy(
    sisaBal=inputMentah.sisaBal.dropLast(1))
   "sisaPres"->inputMentah.copy(
    sisaPres=inputMentah.sisaPres.dropLast(1))
   "totalCase"->inputMentah.copy(
    totalCase=inputMentah.totalCase.dropLast(1))
   "totalBal"->inputMentah.copy(
    totalBal=inputMentah.totalBal.dropLast(1))
   "totalPres"->inputMentah.copy(
    totalPres=inputMentah.totalPres.dropLast(1))
   "printing"->inputMentah.copy(
    counterPrinting=inputMentah.counterPrinting.dropLast(1))
   "flex"->inputMentah.copy(
    counterFlexlink=inputMentah.counterFlexlink.dropLast(1))
   "balAktual"->inputMentah.copy(
    balAktual=inputMentah.balAktual.dropLast(1))
   "presAktual"->inputMentah.copy(
    presAktual=inputMentah.presAktual.dropLast(1))
   else->inputMentah})
 fun n(k:String)=HitungProduksi.nilaiKolomJumlah(nilai[k]?:"")?:0
 val teks=SkyGlass.teks(gelap)
 val fmtTgl=remember(tanggal){
  SimpleDateFormat("dd/MM/yyyy",Locale("id","ID")).apply{
   timeZone=TimeZone.getTimeZone("UTC")}.format(Date(tanggal))}
 // Case Total Hasil semi-otomatis persis terapkanCaseOtomatis v5.12.
 LaunchedEffect(hasil.caseSig,hasil.caseOtomatis,aktif){
  val sig=hasil.caseSig;val otomatis=hasil.caseOtomatis
  if(sig==null||otomatis==null){caseSigRef=null;return@LaunchedEffect}
  val kosong=(nilai["totalCase"]?:"").isBlank()
  if(caseSigRef==sig&&(!kosong||aktif=="totalCase"))
   return@LaunchedEffect
  caseSigRef=sig
  if(nilai["totalCase"]!=otomatis.toString())
   nilai["totalCase"]=otomatis.toString()}
 // Tanggal otomatis Asia/Jakarta + berganti tengah malam WIB.
 var autoSebelumnya by remember{mutableStateOf(tanggalOtomatis)}
 LaunchedEffect(tanggalOtomatis){
  if(tanggalOtomatis&&!autoSebelumnya)tanggalManual=false
  autoSebelumnya=tanggalOtomatis}
 LaunchedEffect(tanggalOtomatis,tanggalManual){
  if(tanggalOtomatis&&!tanggalManual){
   while(true){tanggal=hariIniJakartaMillis()
    val besok=LocalDate.now(ZONA_JAKARTA).plusDays(1)
     .atStartOfDay(ZONA_JAKARTA).toInstant().toEpochMilli()
    delay((besok-System.currentTimeMillis()).coerceAtLeast(1000)+500)}}}
 fun ketik(t:String){val k=aktif?:return
  getarHalus(ctx,getar)
  var v=nilai[k]?:""
  if(t=="+"&&(v.isEmpty()||v.endsWith("+")))return
  v=when(t){"⌫"->v.dropLast(1)
   else->if(v=="0"&&t!="+")t else v+t}
  // Batas 23 char supaya penjumlahan beberapa suku muat;
  // parser tetap aman overflow untuk galat "Terlalu besar" dan
  // bobot melar serta pengecilan font sel mengikuti panjangnya.
  if(v.length<=MAKS_PANJANG_EKSPRESI)nilai[k]=v}
 val ketikTerbaru by rememberUpdatedState<(String)->Unit>({ketik(it)})
 val urutanPad=buildList{
  addAll(listOf("sisaCase","sisaBal","sisaPres","totalCase"))
  if(!akhirPekan)addAll(listOf("totalBal","totalPres"))
  addAll(listOf("printing","flex"))
  if(akhirPekan)addAll(listOf("balAktual","presAktual"))}
 fun pindahPad(arah:Int){val i=urutanPad.indexOf(aktif);if(i<0)return
  getarHalus(ctx,getar)
  val tujuan=i+arah
  // v5.12: panah di ujung menutup numpad, tidak memutar.
  aktif=if(tujuan in urutanPad.indices)urutanPad[tujuan] else null
  if(aktif!=null)aktifTerakhir=aktif}
 fun bukaKolom(kunci:String){
  ubahBand(null)
  aktif=if(aktif==kunci)null else kunci
  if(aktif!=null)aktifTerakhir=aktif}
 // Aksi numpad terbaru untuk handler pointerdown yang tidak
 // dibuat ulang. Urutan kolom selalu mengikuti Akhir Pekan kini.
 val aksiPadTerbaru by rememberUpdatedState<(String)->Unit>({t->
  when(t){"kiri"->pindahPad(-1);"kanan"->pindahPad(1)
   else->ketik(t)}})
 // Tampilan sel: aktif=ekspresi mentah; galat=mentah + tepi warn;
 // kosong counter="Opsional", kosong jumlah="-" redup, nol="-" terang.
 data class TampilSel(val isi:String,val redup:Boolean,
  val galat:String?,val kecil:Boolean=false)
 fun tampilSel(kolom:Kolom):TampilSel{
  val v=nilai[kolom.kunci]?:""
  val galatMentah=hasil.galatKolom[kolom.kunci]
  // Galat tanda tambah ujung yang senyap tidak mewarnai sel aktif.
  val galat=if(peringatanSenyap&&aktif==kolom.kunci)null
   else galatMentah
  // Kolom aktif menampilkan ekspresi mentah persis tersimpan dan
  // kolom tidak aktif menampilkan totalnya lewat
  // bentukTotalEkspresi v5.12. Isi mentah tidak pernah diganti
  // total sehingga sentuhan berikutnya menampilkan 13+5 lagi.
  if(aktif==kolom.kunci)
   return TampilSel(if(v.isEmpty())"-" else if(!kolom.jumlah&&v.all{it.isDigit()})v.toIntOrNull()?.let{HitungProduksi.fmt(it)}?:v else v,v.isEmpty(),galat)
  if(galat!=null)return TampilSel(v,false,galat)
  val total=HitungProduksi.nilaiKolomJumlah(v)
  if(v.isEmpty())
   return if(kolom.jumlah)TampilSel("-",true,null)
    else TampilSel("Opsional",true,null,kecil=true)
  if(total==0)return TampilSel("-",false,null)
  return TampilSel(
   if(kolom.jumlah)HitungProduksi.bentukTotalEkspresi(v)
    else total?.let{HitungProduksi.fmt(it)}?:v,
   false,null)}
 // Bobot melar persis urutan v5.12 templateKolomTarget dihitung
 // dalam dp dari kebutuhan teks nyata pada 23sp. Lebar karakter
 // memakai cadangan 14dp per karakter dari lebarTeks23px v5.12
 // ditambah ruang dalam sel 10dp. Sel Palet kosong Sisa Awal
 // menyusut lebih dulu sebagai ruang geser. Palet Total Hasil
 // tidak pernah jadi donor. Donor lain berhenti pada lantai yang
 // menampung isi tampilnya sendiri sehingga Bal tidak terjepit
 // dan angkanya tidak terpotong. Label satuan tidak ikut bobot
 // ini dan tetap normal seperti grid kepala v5.12.
 fun bobotBaris(aktifDiBaris:Int,isiAktif:String,
  isiDonor:List<String>,sisaAwal:Boolean,satuanDp:Float,
  skalaFont:Float):List<Float>{
  val lebar=MutableList(4){satuanDp}
  if(aktifDiBaris !in 1..3||satuanDp<=0f)
   return List(4){1f}
  val perlu=(isiAktif.length*14f*skalaFont+10f-satuanDp)
   .coerceAtLeast(0f)
  if(perlu<=0f)return List(4){1f}
  fun lantai(i:Int):Float=when{
   i==0->if(sisaAwal)0.01f*satuanDp else satuanDp
   else->lantaiDonorDp(satuanDp,isiDonor.getOrElse(i){""},
    skalaFont)}
  fun ambilDari(daftar:List<Int>,jumlah:Float):Float{
   var sisa=jumlah
   for(d in daftar){
    if(sisa<=0f)break
    val bisa=(lebar[d]-lantai(d)).coerceAtLeast(0f)
    val ambil=minOf(sisa,bisa)
    lebar[d]-=ambil;sisa-=ambil}
   return jumlah-sisa}
  var sisaPerlu=perlu
  // Fase geser hanya baris Sisa Awal lewat sel Palet kosong.
  if(sisaAwal)sisaPerlu-=ambilDari(listOf(0),sisaPerlu)
  // Fase menyempit dengan urutan arah melar v5.12.
  when(aktifDiBaris){
   1->sisaPerlu-=ambilDari(listOf(3,2),sisaPerlu)
   3->sisaPerlu-=ambilDari(listOf(1,2),sisaPerlu)
   else->{
    // Bal membagi kebutuhan ke Case dan Pres seimbang lalu
    // sisa jatah sisi yang mentok dialihkan ke sisi lain.
    val jatahKiri=minOf(sisaPerlu/2f,
     (lebar[1]-lantai(1)).coerceAtLeast(0f))
    val diambilKanan=ambilDari(listOf(3),sisaPerlu-jatahKiri)
    val diambilKiri=ambilDari(listOf(1),
     sisaPerlu-diambilKanan)
    sisaPerlu-=diambilKanan+diambilKiri}}
  lebar[aktifDiBaris]=satuanDp+(perlu-sisaPerlu)
  return lebar.map{(it/satuanDp).coerceAtLeast(0.01f)}}
 // Tinggi sel entry memampat 56 ke 48 mengikuti progres
 // numpad atau Akhir Pekan yang sama (yang terbesar),
 // dibaca hanya di fase layout: layar diam, hanya elemen
 // setempat yang melar/memampat, dan ruang yang bebas
 // membuat kartu Hasil utuh di atas numpad (CI 157) dan
 // split tidak terpotong saat Akhir Pekan (CI 158).
 fun Modifier.tinggiSelNumpad():Modifier=this.layout{
  measurable,constraints->
  val tinggiPx=((56f-8f*maxOf(progresPadState.value,
   pecahanPekanStateAwal.value).coerceIn(0f,1f)).dp).roundToPx()
  val placeable=measurable.measure(constraints.copy(
   minHeight=tinggiPx,maxHeight=tinggiPx))
  layout(placeable.width,tinggiPx){
   placeable.placeRelative(0,0)}}
 @Composable fun Sel(kolom:Kolom,
  terkunci:Boolean=false,lebarTargetDp:Float=52f,
  terkunciAlpha:State<Float>?=null,
  silang:Pair<String,String>?=null,
  pecahanSilang:State<Float>?=null,
  isiPaksa:String?=null,nonaktif:Boolean=false){
  // Isi paksa adalah snapshot sel Aktual selama lipatan
  // menutup supaya angkanya tidak berubah jadi strip seketika
  // saat nilai berpindah kembali ke Total Hasil.
  val tampil=if(isiPaksa!=null)
   TampilSel(isiPaksa,isiPaksa=="-",null) else tampilSel(kolom)
  val terpilih=aktif==kolom.kunci
  val sumber=remember{MutableInteractionSource()}
  // Font hanya mengecil bila isi tidak muat pada lebar target
  // sesudah melar dan lantai donor menjaga isi donor tetap muat.
  // Perkiraan karakter sama dengan bobotBaris dan batas bawah
  // 10sp sama dengan pasUkuranEkspresi v5.12.
  val panjang=maxOf(tampil.isi.length,
   silang?.first?.length?:0,silang?.second?.length?:0)
   .coerceAtLeast(1)
  val basisUkuran=if(tampil.kecil)13f else 23f
  val lebarKarakter=if(tampil.kecil)8f else 14f
  val ruangTeks=(lebarTargetDp-10f).coerceAtLeast(12f)
  // Lantai mengikuti lebar nyata supaya ekspresi 23 karakter
  // dan font 200 persen tidak terpotong clip sel.
  val ukuranTarget=minOf(basisUkuran,
   basisUkuran*ruangTeks/
    (panjang*lebarKarakter*LocalDensity.current.fontScale))
   .coerceAtLeast(5f)
  // Ukuran font diukur sekali pada ukuran dasar. Pengecilan
  // selama melar memakai skala graphicsLayer yang dibaca di fase
  // gambar sehingga teks tidak diukur ulang tiap frame.
  val ukuranState=animateFloatAsState(ukuranTarget,
   pegasGerak(280),label="ukuranSel")
  Box(Modifier.fillMaxWidth().tinggiSelNumpad()
   .testTag("sel-${kolom.kunci}")
   // Batas sel aktif dalam koordinat isi guliran: posisi di
   // root dikurangi atas viewport ditambah gulir kini, jadi
   // nilainya tetap selama guliran bergerak dan hanya berubah
   // bila tata letak isi benar-benar bergeser.
   .onGloballyPositioned{koordinat->
    if(terpilih&&!nonaktif){
     val atas=koordinat.positionInRoot().y.toInt()-
      atasViewportPx+gulir.value
     val bawah=atas+koordinat.size.height
     val lama=batasSelAktif
     if(lama==null||lama.first!=kolom.kunci||
      lama.second<atas-1||lama.second>atas+1||
      lama.third<bawah-1||lama.third>bawah+1)
      batasSelAktif=Triple(kolom.kunci,atas,bawah)}}
   // Alpha kunci Bal dan Pres digerakkan progres Akhir Pekan
   // yang sama di fase gambar, bukan flip boolean seketika.
   .then(if(terkunciAlpha!=null)Modifier.graphicsLayer{
     alpha=terkunciAlpha.value.coerceIn(0f,1f)}
    else Modifier.alpha(if(terkunci)0.78f else 1f))
   .permukaanSelCekung(gelap,when{
     tampil.galat!=null->SkyGlass.warn(gelap)
     terpilih->if(gelap)SkyGlass.AuroraSoftMintGelap
      else SkyGlass.AuroraSoftMintTerang
     else->SkyGlass.tepiSel(gelap)},aktif=terpilih)
   .semantics{contentDescription="${kolom.label}: "+
     (if(tampil.isi=="-")"kosong" else tampil.isi)+
     (tampil.galat?.let{". Galat: $it"}?:"")+
     if(terkunci)". Terkunci saat Akhir Pekan" else ". Ketuk untuk mengubah"
    if(terpilih)selected=true}
   .then(if(terkunci||nonaktif)Modifier else Modifier
    .tekanSkala(sumber,0.97f)
    .clickable(sumber,indication=null){
     getarHalus(ctx,getar);bukaKolom(kolom.kunci)}),
   contentAlignment=Alignment.Center){
   @Composable fun TeksSel(isi:String,alphaSilang:State<Float>?){
    Text(isi,fontSize=basisUkuran.sp,
    lineHeight=(basisUkuran*1.5f).sp,maxLines=1,softWrap=false,
    overflow=TextOverflow.Visible,
    textAlign=TextAlign.Center,
    style=TextStyle(fontFeatureSettings="tnum",
     fontFamily=FontPlusJakartaSans),
    fontWeight=if(isi=="-"||tampil.redup)
     FontWeight.Medium else FontWeight.Bold,
    color=if(isi=="-"||tampil.redup)
     SkyGlass.redupPlaceholder(gelap)
     else SkyGlass.angkaEntry(gelap),
    modifier=Modifier.graphicsLayer{
     val skala=(ukuranState.value/basisUkuran).coerceIn(0.1f,1f)
     scaleX=skala;scaleY=skala
     if(alphaSilang!=null)
      alpha=alphaSilang.value.coerceIn(0f,1f)})}
   if(silang!=null&&pecahanSilang!=null){
    // Crossfade isi ujung normal ke isi ujung akhir pekan
    // oleh progres absolut yang sama, dibaca hanya di
    // graphicsLayer. Alpha 1-f dan f kontinu dua arah,
    // termasuk toggle cepat yang membalik f di tengah jalan,
    // dan jumlahnya selalu satu seperti label kapsul.
    val alphaDari=remember(pecahanSilang){
     derivedStateOf{
      alphaLabelPekan(pecahanSilang.value).first}}
    val alphaKe=remember(pecahanSilang){
     derivedStateOf{
      alphaLabelPekan(pecahanSilang.value).second}}
    Box(contentAlignment=Alignment.Center){
     TeksSel(silang.first,alphaDari)
     TeksSel(silang.second,alphaKe)}}
   else TeksSel(tampil.isi,null)}}
 @Composable fun SelPalet(lebarTargetDp:Float=52f){
  val kosong=hasilTampil.totalPalet==0
  val isiPalet=if(kosong)"-" else "${hasilTampil.totalPalet}"
  val ukuranPaletTarget=minOf(23f,23f*(lebarTargetDp-10f)
   .coerceAtLeast(12f)/
   (isiPalet.length.coerceAtLeast(1)*14f*
    LocalDensity.current.fontScale)).coerceAtLeast(5f)
  val ukuranPaletState=animateFloatAsState(ukuranPaletTarget,
   pegasGerak(280),label="ukuranPalet")
  Box(Modifier.fillMaxWidth().tinggiSelNumpad()
   .permukaanSelCekung(gelap,SkyGlass.tepiSel(gelap))
   .semantics{contentDescription=
    "Palet Total Hasil: ${hasilTampil.totalPalet}, otomatis dari rumus"},
   contentAlignment=Alignment.Center){
   Text(isiPalet,fontSize=23.sp,
    lineHeight=34.5.sp,maxLines=1,softWrap=false,
    overflow=TextOverflow.Visible,
    style=TextStyle(fontFeatureSettings="tnum",
     fontFamily=FontPlusJakartaSans),
    fontWeight=if(kosong)FontWeight.Medium else FontWeight.Bold,
    color=if(kosong)SkyGlass.redupPlaceholder(gelap)
     else SkyGlass.angkaEntry(gelap),
    modifier=Modifier.graphicsLayer{
     val skala=(ukuranPaletState.value/23f).coerceIn(0.1f,1f)
     scaleX=skala;scaleY=skala})}}
 @Composable fun RowScope.LabelSatuan(t:String){
  // Label satuan tetap normal dan tidak ikut melar sehingga
  // bobotnya statis dan tidak dianimasikan. Pada font besar
  // ukurannya mengecil secukupnya supaya kata utuh muat pada
  // lebar kolomnya dan tidak pecah di tengah kata.
  BoxWithConstraints(Modifier.weight(1f)){
   val ukuran=ukuranLabelPasSp(11f,maxWidth.value,t.length,
    LocalDensity.current.fontScale)
   Text(t,color=SkyGlass.redup(gelap),fontSize=ukuran.sp,
    lineHeight=(ukuran*1.5f).sp,
    fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center,
    maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
    modifier=Modifier.fillMaxWidth())}}
 @Composable fun LabelBaris(t:String){
  // Lebar kolom label tumbuh mengikuti skala font supaya
  // Total dan Hasil membungkus di spasi, bukan pecah di
  // tengah kata pada font besar.
  val lebar=lebarLabelBarisDp(LocalDensity.current.fontScale)
  // Satu baris selalu: ukuran mengecil secukupnya pada font
  // besar (audit CI 152 label pecah dua baris), normal tetap
  // 14,5sp persis acuan. Kelonggaran 14dp ruang sel kosong.
  val ukuran=minOf(14.5f,(lebar+14f)/
   (t.length*0.55f*LocalDensity.current.fontScale
    .coerceAtLeast(0.1f))).coerceAtLeast(7f)
  Box(Modifier.width(lebar.dp),
   contentAlignment=Alignment.CenterStart){
   Text(t,color=teks,fontSize=ukuran.sp,
    lineHeight=(ukuran*1.25f).sp,
    fontWeight=FontWeight.Bold,maxLines=1,softWrap=false,
    overflow=TextOverflow.Visible)}}
 // Bobot pasangan counter/aktual dari kebutuhan teks nyata dan
 // lantai pasangan menampung isi tampilnya sendiri.
 fun bobotPasangan(a:String,b:String,isiA:String,isiB:String,
  satuanDp:Float,skalaFont:Float):Float{
  if(aktif!=a&&aktif!=b||satuanDp<=0f)return 1f
  val isiAktif=if(aktif==a)nilai[a]?:"" else nilai[b]?:""
  val isiDonor=if(aktif==a)isiB else isiA
  val perlu=(isiAktif.length*14f*skalaFont+10f-satuanDp)
   .coerceAtLeast(0f)
  if(perlu<=0f)return 1f
  val lebarKarakterDonor=if(isiDonor=="Opsional")8f else 14f
  val lantaiDonor=minOf(satuanDp,maxOf(48f,0.45f*satuanDp,
   isiDonor.length*lebarKarakterDonor*skalaFont+10f))
  val ambil=minOf(perlu,(satuanDp-lantaiDonor)
   .coerceAtLeast(0f))
  val bobotAktif=(satuanDp+ambil)/satuanDp
  return (if(aktif==a)bobotAktif else 2f-bobotAktif).coerceIn(0.01f,1.99f)}
 // Galat per kolom tampil sebagai teks persis v5.12. Galat tanda
 // tambah di ujung kolom aktif tetap senyap selama diedit.
 fun galatTampil(kunci:String):String?=
  if(peringatanSenyap&&aktif==kunci)null
  else hasil.galatKolom[kunci]
 // Galat kolom ringkas v0.20 (perintah Mas 2026-12-11):
 // teks pendek satu baris ellipsis TANPA chip, tidak pernah
 // membungkus jadi blok yang menimpa entry. Pesan lengkap
 // tetap terbaca TalkBack lewat contentDescription dan
 // detail lengkapnya ada di Rincian.
 @Composable fun GalatKolom(pesan:String){
  Text(pesan,color=SkyGlass.warn(gelap),fontSize=11.5.sp,
   lineHeight=16.sp,fontWeight=FontWeight.Bold,
   maxLines=1,softWrap=false,overflow=TextOverflow.Ellipsis,
   modifier=Modifier.padding(top=6.dp)
    .semantics{contentDescription="Galat: $pesan"
     liveRegion=LiveRegionMode.Polite})}
 @Composable fun KolomCounter(kolom:Kolom,
  lebarTargetDp:Float=148f,isiPaksa:String?=null,
  nonaktif:Boolean=false){
  Column(Modifier.fillMaxWidth()){
   // Label Counter membungkus dua baris pada font besar dua
   // kali di spasi dan tidak lagi dipotong ellipsis. Ukuran
   // mengecil hanya bila kata terpanjangnya, misalnya
   // Printing, tidak muat utuh pada lebar kolom sempit.
   BoxWithConstraints(Modifier.fillMaxWidth()){
    // Label utuh satu baris: ukuran pas lebar kolom penuh,
    // bukan kata terpanjang yang membiarkan dua baris pada
    // font besar (audit CI 152).
    val ukuran=ukuranLabelPasSp(14.5f,maxWidth.value,
     kolom.label.length,LocalDensity.current.fontScale)
    Text(kolom.label,color=teks,fontSize=ukuran.sp,
     lineHeight=(ukuran*1.5f).sp,
     fontWeight=FontWeight.Bold,maxLines=1,softWrap=false,
     overflow=TextOverflow.Visible,
     modifier=Modifier.heightIn(min=22.dp))}
   Spacer(Modifier.height(4.dp))
   Sel(kolom,lebarTargetDp=lebarTargetDp,isiPaksa=isiPaksa,
    nonaktif=nonaktif)
   if(isiPaksa==null)
    galatTampil(kolom.kunci)?.let{GalatKolom(it)}}}
 // Tinggi tambahan kartu entry untuk galat per kolom dan
 // peringatan Case supaya teksnya tidak memampatkan Hasil.
 // Chip ringkas satu baris: galat kolom 30dp termasuk celah
 // atas, galat counter/aktual 34dp, teks Case beda 38dp.
 // Tidak ada lagi blok peringatan 66dp yang menimpa entry.
 val extraEntryTarget=(
  listOf("sisaCase","sisaBal","sisaPres","totalCase",
   "totalBal","totalPres").count{galatTampil(it)!=null}*30f+
  (if(listOf("printing","flex").any{galatTampil(it)!=null})34f
   else 0f)+
  (if(listOf("balAktual","presAktual")
    .any{galatTampil(it)!=null})34f else 0f)+
  (if(bedaCaseTampil(hasil.caseBedaOtomatis,
    hasil.caseSig,caseSigRef))38f else 0f))
 // Back berjenjang lapisan teratas; panel laci ditangani MainActivity.
 BackHandler(!panelTerbuka&&(pilihTanggal||konfirmasiReset||
  konfirmasiWA||rincian||detailCaseBeda||band!=null||
  aktif!=null)){
  when{detailCaseBeda->detailCaseBeda=false
   pilihTanggal->pilihTanggal=false
   konfirmasiReset||konfirmasiWA->{konfirmasiReset=false;konfirmasiWA=false}
   rincian->rincian=false
   band!=null->ubahBand(null)
   else->aktif=null}}
 val adaIsi=nilai.values.any{it.isNotBlank()}||catatan.isNotBlank()
 val bisaKirim=hasil.status=="valid"&&mesin.isNotBlank()
 fun mintaKirim(){
   if(!bisaKirim){aktif=null;sesiDialog++;konfirmasiWA=true;return}
  if(hasil.status=="valid"&&mesin.isNotBlank()){
   aktif=null;sesiDialog++;konfirmasiWA=true}}
 // Overlay dialog, konfirmasi, dan Rincian bersifat modal bagi
 // TalkBack: semantik latar dibersihkan selama overlay terbuka
 // dan tiap overlay membawa paneTitle-nya sendiri di bawah.
 val overlayTerbuka=pilihTanggal||konfirmasiReset||
  konfirmasiWA||rincian||detailCaseBeda
 // Kelengkapan aktual dari nilai kolom di pasangan mana pun
 // nilai Bal dan Pres sedang berada. Toggle hanya memindah
 // nilai antar pasangan, jadi kelengkapan ini tidak berubah
 // akibat toggle dan faktor teks sisa sebanding progres.
 fun kolomTerisi(kunci:String)=
  HitungProduksi.nilaiKolomJumlah(nilai[kunci]?:"")!=null
 val aktualLengkapNilai=
  (kolomTerisi("balAktual")&&kolomTerisi("presAktual"))||
  (kolomTerisi("totalBal")&&kolomTerisi("totalPres"))
 val aktualSebagianNilai=
  (kolomTerisi("balAktual")!=kolomTerisi("presAktual"))||
  (kolomTerisi("totalBal")!=kolomTerisi("totalPres"))
 val adaTeksSisaNilai=aktualLengkapNilai||aktualSebagianNilai
 val teksSisaKini=if(akhirPekan)teksBarisSisa(
  aktualLengkapNilai,aktualSebagianNilai,
  n("balAktual"),n("presAktual")) else null
 // Boolean terbaru untuk isi lipatan Aktual: lambda isi
 // dibekukan selama exit, jadi cabang snapshot wajib membaca
 // nilai kini lewat rememberUpdatedState, bukan tangkapan lama.
 val akhirPekanTerbaru by rememberUpdatedState(akhirPekan)
 SideEffect{
  if(teksSisaKini!=null)teksSisaBeku=teksSisaKini
  if(akhirPekan)aktualBeku=
   tampilSel(Kolom("balAktual","Bal Aktual",false)).isi to
   tampilSel(Kolom("presAktual","Pres Aktual",false)).isi}
 BoxWithConstraints(Modifier.fillMaxSize()
  .onGloballyPositioned{koordinat->
   val atas=koordinat.positionInRoot().y.toInt()
   if(atasViewportPx!=atas)atasViewportPx=atas}
  .then(if(overlayTerbuka)Modifier.clearAndSetSemantics{}
   else Modifier)){
  val tinggiLayar=maxHeight
  val lebarLayar=maxWidth
  // Satu progres band untuk lipatan header dan tinggi kartu entry
  // dan satu progres Akhir Pekan untuk kapsul dan lipatan blok
  // Aktual dan tinggi kartu entry. Tidak ada pasangan yang beda
  // fase dan tidak ada tinggi yang berubah seketika.
  val pecahanBandState=animateFloatAsState(
   if(band!=null)1f else 0f,pegasGerak(300),label="band")
  // Pil Shift setinggi 50 supaya opsi sentuhnya 44; editor
  // Tanggal dan Mesin tetap 44. Jatah tinggi kartu mengikuti
  // jenis band terakhir dan dianimasikan saat jenis berganti.
  val tinggiBandState=animateFloatAsState(
   tinggiBandTerbukaDp(bandTerakhir),pegasGerak(300),
   label="tinggiBand")
  // Satu Animatable Akhir Pekan v0.19 menggerakkan kapsul,
  // lipatan Aktual, tinggi entry dan Hasil, teks sisa, kunci
  // Bal dan Pres, serta crossfade angka dan label. Tidak ada
  // spring pasangan lain untuk transisi ini.
  val pecahanPekanState=pecahanPekanStateAwal
  // Pecahan kelengkapan teks sisa hanya bergerak saat aktual
  // diisi atau dikosongkan, bukan saat toggle.
  val pecahanAdaTeksState=animateFloatAsState(
   if(adaTeksSisaNilai)1f else 0f,pegasGerak(280),
   label="adaTeksSisa")
  val faktorTeksSisaState=remember{
   derivedStateOf{keadaanGerakPekan(progresPekan.value,
    pecahanAdaTeksState.value).faktorTeksSisa}}
  val alphaKunciState=remember{
   derivedStateOf{keadaanGerakPekan(progresPekan.value,0f)
    .alphaKunciBalPres}}
  // Snapshot kedua ujung dibersihkan hanya sesudah progres
  // menetap di target, supaya angka dan pesan tidak melompat
  // di akhir. Toggle cepat sebelum menetap memakai ujung yang
  // sama dan hanya membalik arah progres.
  LaunchedEffect(akhirPekan){
   snapshotFlow{progresPekan.value}.collect{f->
    if((akhirPekan&&f>=0.999f)||(!akhirPekan&&f<=0.001f))
     ujungPekan=null}}
  val jarakKartu=10.dp
  val skalaFont=LocalDensity.current.fontScale
  val padAtasKartu=maxOf(18.dp,
   WindowInsets.statusBars.asPaddingValues()
    .calculateTopPadding()+8.dp)
  val navBawah=WindowInsets.navigationBars.asPaddingValues()
   .calculateBottomPadding()
  // Dock 97 ditambah inset navigasi dan celah 31 ke kartu Hasil.
  // Inset wajib ikut supaya Hasil tidak masuk ke balik dock pada
  // navigasi tiga tombol.
  val padBawah=128.dp+navBawah
  val skalaBasis=skalaFont.coerceIn(1f,1.3f)
  // Pesan dan basis Hasil adalah fungsi kedua ujung transisi
  // yang dipilih progres lipatan, bukan boolean akhirPekan.
  // Di luar transisi kedua ujung sama dengan keadaan kini.
  val pesanKini=KeadaanPesanHasil(hasilTampil.status,
   hasilTampil.pesanTidakValid,hasilTampil.aktualKurang,
   hasilTampil.paletSiap,hasilTampil.lengkap)
  val pesanNormal=ujungPekan?.pesanNormal?:pesanKini
  val pesanPekan=ujungPekan?.pesanPekan?:pesanKini
  // derivedStateOf: komposisi hanya berjalan lagi saat pesan
  // benar-benar berganti di separuh lipatan, bukan tiap frame.
  val pesanTampilState=remember(pesanNormal,pesanPekan){
   derivedStateOf{pilihPesanHasil(progresPekan.value,
    pesanNormal,pesanPekan)}}
  val pesanTampil=pesanTampilState.value
  // Basis dan minimum Hasil tiap ujung hanya komponen status
  // ujung itu. Tambahan teks sisa ditambahkan di
  // tinggiKartuPekanDp dari faktor teks sisa satu progres.
  val basisNormalTarget=
   basisHasilStatusDp(pesanNormal.status)*skalaBasis
  val basisPekanTarget=
   basisHasilStatusDp(pesanPekan.status)*skalaBasis
  // Tinggi minimum isi Hasil tanpa ruang napas. Kartu boleh
  // menyusut sampai sini saat band terbuka tetapi tidak di bawah
  // isi nyatanya sehingga baris bawah tidak terpotong.
  val hasilMinNormalTarget=
   hasilMinStatusDp(pesanNormal.status)*skalaBasis
  val hasilMinPekanTarget=
   hasilMinStatusDp(pesanPekan.status)*skalaBasis
  // Extra entry asimetris: naik seketika supaya isi kartu
  // tidak pernah lebih tinggi dari kartunya selama animasi
  // (akar pil Flexlink dan peringatan terpotong/bertumpuk di
  // video Mas 2026-12-11), turun tetap pegas halus.
  val extraEntryAnim=remember{Animatable(extraEntryTarget)}
  LaunchedEffect(extraEntryTarget,kurangiGerak){
   if(kurangiGerak||extraEntryTarget>=extraEntryAnim.value)
    extraEntryAnim.snapTo(extraEntryTarget)
   else extraEntryAnim.animateTo(extraEntryTarget,
    pegasKritis(280))}
  val extraEntryState=remember{
   derivedStateOf{extraEntryAnim.value}}
  // Mode isi TIDAK membaca extra peringatan: peringatan yang
  // muncul tidak boleh memflip rezim layout dan membuat
  // label Total Hasil melompat (video Mas 2026-12-11).
  // Kekurangan ruang akibat peringatan ditampung alokasi
  // tinggi kartu dan guliran wadah.
  val kebutuhan=kebutuhanStabilDp(padAtasKartu.value,
   jarakKartu.value,0f,padBawah.value,
   skalaBasis).dp
  val modeIsi=modeIsiStabil(maxHeight.value,kebutuhan.value,
   skalaFont)
  // Wadah bisa digulir hanya saat isi meluber nyata atau
  // numpad terbuka (bisaGulirState di bawah). Saat band
  // terbuka atau tinggi kurang kartu Hasil tetap setinggi isi
  // minimumnya dan bisa digeser penuh keluar dari balik dock
  // atau numpad.
  val numpadTerbuka=aktif!=null
  // Tinggi dock dan numpad aktual terukur, termasuk membesar
  // pada fontScale 200 persen; cadangan guliran mengikutinya
  // supaya isi terbawah tidak tertutup dock atau numpad.
  var tinggiDockDp by remember{mutableFloatStateOf(0f)}
  var tinggiNumpadDp by remember{mutableFloatStateOf(0f)}
  val densitasCadangan=LocalDensity.current
  // Tanpa baris jangkar di kepala dock/numpad: Counter
  // Case dan Netto Pres tetap di dalam kartu Hasil dan
  // cadangan guliran cukup tinggi dock/numpad aktual
  // ditambah celah supaya isi terbawah bisa digulir
  // keluar dari baliknya pada layar pendek/font besar.
  val cadanganDockDp=cadanganBawahDp(tinggiDockDp,
   padBawah.value,31f)
  val cadanganNumpadDp=cadanganBawahDp(tinggiNumpadDp,
   283f+navBawah.value,16f)
  // Layar diam saat isi muat (video Mas 2026-12-18): cadangan
  // bawah di layout wadah membuat maxValue selalu positif
  // sehingga seluruh laporan bisa diseret naik turun walau
  // Hasil sudah di atas dock. Gulir manual hanya hidup bila
  // luberan isi nyata melebihi cadangan itu sendiri atau
  // numpad terbuka. Boolean derivedStateOf hanya berbalik
  // saat keadaan berubah sehingga animasi cadangan tidak
  // merekomposisi layar tiap frame. Gulir otomatis program
  // lewat ScrollState tidak bergantung enabled ini.
  val bisaGulirState=remember(cadanganDockDp,
   cadanganNumpadDp,densitasCadangan){derivedStateOf{
   val cadanganDp=cadanganDockDp+(cadanganNumpadDp-
    cadanganDockDp)*progresPadState.value
   gulir.maxValue!=Int.MAX_VALUE&&gulir.maxValue>
    with(densitasCadangan){cadanganDp.dp.toPx()}+2f}}
  val gulirManualHidup=bisaGulirState.value||numpadTerbuka
  // Isi yang kembali muat tidak boleh tertinggal tergeser
  // tanpa jalan pulang karena gulir manual sudah mati.
  LaunchedEffect(gulirManualHidup){
   if(!gulirManualHidup&&gulir.value>0)
    if(kurangiGerak)gulir.scrollTo(0) else gulir.animateScrollTo(0,pegasKritis(280))}
  // Gulir otomatis mengejar sel aktif, bukan dasar isi.
  // Cara lama menggulir ke maxValue setiap numpad terbuka
  // sehingga pada layar pendek sel aktif baris atas terdorong
  // keluar layar dan pilihan panah ke kolom lain tidak dikejar.
  // Target dihitung targetGulirSelAktifDp dari batas sel aktif
  // dan diikuti selama numpad terbuka karena padding cadangan
  // dan tinggi kartu berubah mengikuti progres numpad dan
  // lipatan Aktual. Gulir manual atau semantik mematikan
  // ikutan sampai sel aktif berganti atau numpad dibuka lagi,
  // jadi isi tidak ditarik kembali melawan pengguna.
  var pernahGulirOtomatis by remember{mutableStateOf(false)}
  var mengikutiSel by remember{mutableStateOf(true)}
  var animasiGulirOtomatis by remember{mutableStateOf(false)}
  val aktifTerbaru by rememberUpdatedState(aktif)
  LaunchedEffect(numpadTerbuka,aktif,tinggiLayar){
   if(numpadTerbuka){
    pernahGulirOtomatis=true
    mengikutiSel=true
    val kunciAktif=aktif
    snapshotFlow{Triple(gulir.maxValue,batasSelAktif,
     tinggiNumpadDp)}.collect{(maks,batas,tinggiPad)->
     if(mengikutiSel&&maks>0&&batas!=null&&
      batas.first==kunciAktif){
      val densitas=densitasCadangan.density
      val penghalangDp=cadanganBawahDp(tinggiPad,
       283f+navBawah.value,16f)
      val targetPx=(targetGulirSelAktifDp(
       batas.second/densitas,batas.third/densitas,
       gulir.value/densitas,tinggiLayar.value,
       penghalangDp,maks/densitas)*densitas).toInt()
      if(targetPx<gulir.value-2||targetPx>gulir.value+2){
       animasiGulirOtomatis=true
       try{if(kurangiGerak)gulir.scrollTo(targetPx) else gulir.animateScrollTo(targetPx,pegasKritis(280))}
       finally{
        animasiGulirOtomatis=false
        // Animasi yang terputus gulir luar untuk sel yang
        // sama mematikan ikutan. Pembatalan karena sel aktif
        // berganti tidak mematikan ikutan sel berikutnya.
        if(aktifTerbaru==kunciAktif&&
         (gulir.value<targetPx-2||gulir.value>targetPx+2))
         mengikutiSel=false}}}}}
   else if(pernahGulirOtomatis){
    pernahGulirOtomatis=false
    if(kurangiGerak)gulir.scrollTo(0) else gulir.animateScrollTo(0,pegasKritis(280))}}
  // Perubahan gulir di luar animasi otomatis saat numpad
  // terbuka adalah gulir manual atau semantik pengguna.
  LaunchedEffect(numpadTerbuka){
   if(numpadTerbuka){
    var nilaiSebelumnya=gulir.value
    snapshotFlow{gulir.value}.collect{nilai->
     if(!animasiGulirOtomatis&&gulir.maxValue>0&&
      (nilai<nilaiSebelumnya-2||nilai>nilaiSebelumnya+2))
      mengikutiSel=false
     nilaiSebelumnya=nilai}}}
  Box(Modifier.fillMaxSize()){
   // TANPA detektor ketuk penutup numpad di induk mana pun.
   // Artefak run 48721570022 membuktikan detektor pada wadah
   // gulir tetap mengonsumsi ketuk anak clickable: sentuhan
   // peringatan Case beda berakhir numpad=true detail=false
   // dan header sesudah numpad tidak membuka panel, padahal
   // bounds kedua node tampil penuh. Lapisan layar penuh
   // sebelumnya terbukti sama pada run 48720100159.
   // Numpad tetap bisa ditutup tanpa detektor itu: ketuk sel
   // aktif lagi (bukaKolom toggle), header (aktif=null lalu
   // panel), peringatan Case beda (aktif=null lalu detail),
   // dan Back berjenjang (aktif=null). Ketuk area kosong
   // tidak lagi menutup numpad; itu pengorbanan yang disengaja
   // supaya ketuk anak tidak pernah ditelan induk.
   Column(Modifier.fillMaxSize()
    .verticalScroll(gulir,enabled=gulirManualHidup)
    .widthIn(max=768.dp).align(Alignment.TopCenter)
    .padding(horizontal=16.dp)
    .padding(top=padAtasKartu)
    // v0.237: cadangan bawah numpad dibaca di fase layout,
    // bukan komposisi, supaya animasi numpad tidak
    // merekomposisi seluruh layar tiap frame.
    .layout{measurable,constraints->
     val bawahPx=((cadanganDockDp+(cadanganNumpadDp-
      cadanganDockDp)*progresPadState.value).dp).roundToPx()
     val placeable=measurable.measure(constraints)
     layout(placeable.width,placeable.height+bawahPx){
      placeable.placeRelative(0,0)}},
    verticalArrangement=Arrangement.spacedBy(jarakKartu)){
    // ---- Kartu header ----
    KartuSkyGlass(gelap,Modifier.fillMaxWidth(),
     padding=PaddingValues(start=10.dp,end=10.dp,top=6.dp,bottom=6.dp)){
     // Judul dan kapsul bertumpuk pada font besar supaya judul
     // tidak terpotong ellipsis saat skala font dua kali.
     @Composable fun JudulHeader(modifier:Modifier){
      val sumberJudul=remember{MutableInteractionSource()}
      Row(modifier.offset(x=(-8).dp,y=(-4).dp)
       .testTag("header-ballerworks")
       .clip(RoundedCornerShape(SkyGlass.RadiusKartu)).tekanSkala(sumberJudul)
       .clickable(sumberJudul,indication=null){
        // Panel dibuka dari keadaan apa pun: numpad dan band
        // ditutup dulu supaya panel tidak berebut lapisan
        // dan sentuhan sesudah numpad tetap membuka panel.
        getarHalus(ctx,getar);aktif=null;ubahBand(null)
        onBukaPanel()}
       .semantics(mergeDescendants=true){contentDescription=
        "BallerWorks — sentuh untuk membuka menu"}
       .heightIn(min=48.dp)
       .padding(start=8.dp,end=10.dp,top=4.dp,bottom=4.dp),
       verticalAlignment=Alignment.CenterVertically,
       horizontalArrangement=Arrangement.spacedBy(3.dp)){
       Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
        .background(SkyGlass.pilihanWorkspace(gelap)),contentAlignment=Alignment.Center){
        Canvas(Modifier.size(18.dp)){
         val c=SkyGlass.aksen(gelap);val w=size.width;val h=size.height
         for(i in 0..2){
          val y=h*(0.25f+0.25f*i)
          drawLine(c,Offset(w*.12f,y),Offset(w*(if(i==1)0.72f else 0.88f),y),
           2.dp.toPx(),StrokeCap.Round)
         }
        }
       }
       Column(Modifier.weight(1f,false)){
        Text("BALLERWORKS",color=SkyGlass.redup(gelap),fontSize=9.sp,
         lineHeight=12.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=1.sp,
         maxLines=1,overflow=TextOverflow.Ellipsis)
        Text("Laporan",color=teks,fontSize=21.sp,lineHeight=25.sp,
         fontWeight=FontWeight.ExtraBold,maxLines=1,
         overflow=TextOverflow.Ellipsis,modifier=Modifier.semantics{heading()})
       }}}
     @Composable fun KapsulPekan(){
      // Kapsul Akhir Pekan: kenop dan semua warna dari progres
      // yang sama dengan lipatan blok Aktual.
      // Warna kapsul dibaca hanya di fase gambar. Membaca
      // progres di komposisi membuat kapsul dan anaknya
      // direkomposisi tiap frame transisi Akhir Pekan.
      val sumberKapsul=remember{MutableInteractionSource()}
      Box(Modifier.heightIn(min=48.dp).padding(horizontal=2.dp)
       .clip(RoundedCornerShape(999.dp)).tekanSkala(sumberKapsul)
       .toggleable(akhirPekan,sumberKapsul,indication=null,
        role=Role.Switch){nyala->
        getarHalus(ctx,getar)
        // Kedua ujung transisi dibekukan sebelum toggle:
        // ujung sebelum dari tampilan kini dan ujung sesudah
        // dihitung rumus yang sama dari nilai yang akan
        // pindah. Angka, isi sel, dan pesan Hasil lalu adalah
        // fungsi progres absolut di antara kedua ujung itu,
        // jadi toggle mati dan toggle cepat di tengah lipatan
        // tidak melompat dan pesan tidak berubah mendahului
        // lipatan Aktual.
        val dariBal=tampilSel(
         Kolom("totalBal","Bal Total Hasil")).isi
        val dariPres=tampilSel(
         Kolom("totalPres","Pres Total Hasil")).isi
        // Nilai dan ekspresi Bal Pres pindah dua arah bersama
        // fokusnya dalam satu perubahan state sehingga draft
        // debounce selalu menyimpan pasangan yang konsisten.
        val pindah=HitungProduksi.pindahBalPresAkhirPekan(
         nilai["totalBal"]?:"",nilai["totalPres"]?:"",
         nilai["balAktual"]?:"",nilai["presAktual"]?:"",nyala)
        val hasilSesudah=HitungProduksi.hitungMentah(
         inputMentah.copy(totalBal=pindah[0],
          totalPres=pindah[1],balAktual=pindah[2],
          presAktual=pindah[3],akhirPekan=nyala))
        fun angkaUjung(h:HasilLaporan)=listOf(h.uraian.palet,
         h.uraian.case,h.uraian.bal,h.uraian.pres,
         h.counterCase,h.nettoPresTampil)
        fun pesanUjung(h:HasilLaporan)=KeadaanPesanHasil(
         h.status,h.pesanTidakValid,h.aktualKurang,
         h.paletSiap,h.lengkap)
        val hasilNormal=if(nyala)hasilTampil else hasilSesudah
        val hasilPekan=if(nyala)hasilSesudah else hasilTampil
        ujungPekan=UjungTransisiPekan(
         angkaNormal=angkaUjung(hasilNormal),
         angkaPekan=angkaUjung(hasilPekan),
         isiBalNormal=if(nyala)dariBal
          else isiSelSesudahPekan(pindah[0],false),
         isiBalPekan=if(nyala)
          isiSelSesudahPekan(pindah[0],true) else dariBal,
         isiPresNormal=if(nyala)dariPres
          else isiSelSesudahPekan(pindah[1],false),
         isiPresPekan=if(nyala)
          isiSelSesudahPekan(pindah[1],true) else dariPres,
         pesanNormal=pesanUjung(hasilNormal),
         pesanPekan=pesanUjung(hasilPekan))
        nilai["totalBal"]=pindah[0];nilai["totalPres"]=pindah[1]
        nilai["balAktual"]=pindah[2];nilai["presAktual"]=pindah[3]
        akhirPekan=nyala
        aktif=when{
         nyala&&aktif=="totalBal"->"balAktual"
         nyala&&aktif=="totalPres"->"presAktual"
         !nyala&&aktif=="balAktual"->"totalBal"
         !nyala&&aktif=="presAktual"->"totalPres"
         else->aktif}
        if(aktif!=null)aktifTerakhir=aktif}
       .semantics{contentDescription="Akhir Pekan"
        stateDescription=if(akhirPekan)"nyala" else "mati"},
       contentAlignment=Alignment.Center){
       Row(Modifier.heightIn(min=36.dp)
        .drawBehind{
         val f=pecahanPekanState.value.coerceIn(0f,1f)
         val radius=CornerRadius(size.height/2f,size.height/2f)
         drawRoundRect(lerp(
          if(gelap)SkyGlass.PermukaanGelap
           else SkyGlass.PermukaanTerang,
          SkyGlass.kapsulPekanNyala(gelap),f),
          cornerRadius=radius)
         drawRoundRect(lerp(SkyGlass.tepi(gelap),
          SkyGlass.aksen(gelap),f),cornerRadius=radius,
          style=Stroke(1.dp.toPx()))}
        .padding(horizontal=12.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(contentAlignment=Alignment.Center){
         Text("Akhir Pekan",color=teks,fontSize=13.5.sp,
          lineHeight=20.25.sp,fontWeight=FontWeight.Bold,maxLines=2,
          softWrap=true,overflow=TextOverflow.Visible,
          modifier=Modifier.graphicsLayer{
           alpha=alphaLabelPekan(pecahanPekanState.value).first})
         Text("Akhir Pekan",color=SkyGlass.aksen(gelap),
          fontSize=13.5.sp,lineHeight=20.25.sp,
          fontWeight=FontWeight.Bold,maxLines=2,softWrap=true,
          overflow=TextOverflow.Visible,
          modifier=Modifier.graphicsLayer{
           alpha=alphaLabelPekan(pecahanPekanState.value).second})}
        Box(Modifier.width(27.dp).height(15.dp)
         .drawBehind{
          val f=pecahanPekanState.value.coerceIn(0f,1f)
          drawRoundRect(lerp(
            SkyGlass.geserNonaktif(gelap),
            SkyGlass.TrekPekanNyala,f),
           cornerRadius=CornerRadius(size.height/2f,size.height/2f))}){
         val densitas=LocalDensity.current
         Box(Modifier.graphicsLayer{
           val f=pecahanPekanState.value.coerceIn(0f,1f)
           translationX=with(densitas){(2.dp+12.dp*f).toPx()}
           translationY=with(densitas){2.dp.toPx()}
           // Bayangan kenop dikurangi di tengah gerak.
           shadowElevation=with(densitas){0.dp.toPx()}*
            (1f-0.7f*4f*f*(1f-f))
           shape=RoundedCornerShape(999.dp);clip=false}
          .size(11.dp)
          .permukaanRata(999.dp,Color.White))}}}}
     // Layar 320dp juga bertumpuk: judul tidak pecah
     // "BallerW/orks" di samping kapsul (render CI 158).
     if(skalaFont>1.3f||lebarLayar<350.dp||
      (skalaFont>1.15f&&lebarLayar<380.dp))
      Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
       JudulHeader(Modifier.fillMaxWidth())
       KapsulPekan()}
     else Row(Modifier.fillMaxWidth(),
      horizontalArrangement=Arrangement.SpaceBetween,
      verticalAlignment=Alignment.Top){
      JudulHeader(Modifier.weight(1f,false))
      KapsulPekan()}
     Row(Modifier.fillMaxWidth().padding(top=4.dp),
      horizontalArrangement=Arrangement.spacedBy(5.dp),
      verticalAlignment=Alignment.CenterVertically){
      listOf(fmtTgl to "tanggal",
       mesin.ifBlank{"Mesin"} to "mesin","Shift $shift" to "shift")
       .forEachIndexed{i,(label,jenis)->
        val sumberKonteks=remember(jenis){MutableInteractionSource()}
        Box((if(jenis=="mesin")
          Modifier.heightIn(min=48.dp).widthIn(min=48.dp)
           .weight(1f,false)
          else Modifier.heightIn(min=48.dp).widthIn(min=48.dp))
          .clip(RoundedCornerShape(10.dp))
          .background(if(band==jenis)SkyGlass.pilihanWorkspace(gelap) else SkyGlass.permukaanDalam(gelap))
          .tekanSkala(sumberKonteks)
          .clickable(sumberKonteks,indication=null){
           getarHalus(ctx,getar);aktif=null
           ubahBand(if(band==jenis)null else jenis)}
          .padding(horizontal=4.dp)
          .semantics(mergeDescendants=true){
           contentDescription="$label — ketuk untuk mengubah"
           if(band==jenis)selected=true},
         contentAlignment=Alignment.Center){
         Text(label,
          color=if(band==jenis)SkyGlass.aksen(gelap) else teks,
          fontSize=14.sp,lineHeight=20.sp,
          fontWeight=if(band==jenis)FontWeight.Bold
           else FontWeight.SemiBold,
          maxLines=2,softWrap=true,
          overflow=TextOverflow.Visible,textAlign=TextAlign.Center)}}}
     // Band melar satu progres untuk tinggi dan alpha dan tinggi
     // kartu entry. Isi dibekukan selama exit sehingga tidak
     // menyusut mendadak dan tidak bermorfologi jadi Mesin.
     LipatanGeser(band!=null,pecahanBandState){
      Box{
       Column{
        Spacer(Modifier.height(8.dp))
        // Spec dibuat di konteks Composable karena membaca
        // reduced-motion. Lambda transitionSpec bukan Composable.
        val specBandFade=pegasKritisSpec<Float>(240)
        AnimatedContent(bandTerakhir,
         transitionSpec={
          fadeIn(specBandFade)
           .togetherWith(fadeOut(specBandFade))},
         label="bandJenis"){jenis->
         // Isi jenis lama masih terpasang selama fade 240ms.
         // Sentuh dan semantics-nya ditelan supaya ketukan di
         // celah isi baru tidak mengenai tombol lama di bawahnya
         // misalnya Selesai editor atau opsi Shift sebelumnya.
         Box(Modifier.then(
          if(jenis!=bandTerakhir)Modifier.clearAndSetSemantics{}
          else Modifier)){
         when(jenis){
          "shift"->BoxWithConstraints(Modifier.fillMaxWidth()
           .heightIn(min=54.dp)
           .permukaanRata(999.dp,
            if(gelap)SkyGlass.PermukaanGelap
             else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
           .padding(3.dp)){
           // maxWidth di sini sudah sesudah padding 3dp. Lebar sel
           // persis sepertiga dan indikator memakai ukuran induk
           // yang ditentukan baris sel sehingga sejajar penuh
           // pada Shift 1 sampai 3 dan pada font besar.
           val lebarSel=maxWidth/3
           val densitas=LocalDensity.current
           val geserIndState=animateFloatAsState(
            with(densitas){(lebarSel*indeksIndikatorShift(shift)).toPx()},
            pegasGerak(260),label="indikatorShift")
           Box(Modifier.matchParentSize()){
            Box(Modifier.graphicsLayer{
              translationX=geserIndState.value}
             .width(lebarSel).fillMaxHeight()
             .permukaanRata(999.dp,SkyGlass.pilAktif(gelap)))}
           Row(Modifier.fillMaxWidth().heightIn(min=48.dp)){
            (1..3).forEach{sh->
            val sumberShift=remember(sh){MutableInteractionSource()}
            val warnaShift by animateColorAsState(
             if(shift==sh)SkyGlass.diAksen(gelap)
             else SkyGlass.redup(gelap),
             pegasKritisSpec(260),label="warnaShift")
            Box(Modifier.weight(1f).heightIn(min=48.dp)
             .clip(RoundedCornerShape(999.dp))
             .tekanSkala(sumberShift)
             .selectable(shift==sh,sumberShift,indication=null,
              role=Role.RadioButton){
              getarHalus(ctx,getar)
              tutupShiftSama=shift==sh
              tokenJadwalShift=sesiBand
              shift=sh;jadwalTutupShift++}
             .semantics(mergeDescendants=true){
              contentDescription="Shift $sh"},
             contentAlignment=Alignment.Center){
             Text("Shift $sh",fontSize=13.5.sp,lineHeight=20.25.sp,
              fontWeight=FontWeight.SemiBold,color=warnaShift,
              maxLines=2,softWrap=true,
              overflow=TextOverflow.Visible,
              textAlign=TextAlign.Center)}}}
           LaunchedEffect(jadwalTutupShift){
            if(jadwalTutupShift>0&&
             bolehTutupShiftTerjadwal(tokenJadwalShift,sesiBand,band)){
             delay(jedaTutupShiftMs(tutupShiftSama,kurangiGerak))
             if(bolehTutupShiftTerjadwal(
              tokenJadwalShift,sesiBand,band))ubahBand(null)}}}
          else->Row(Modifier.fillMaxWidth(),
           horizontalArrangement=Arrangement.spacedBy(8.dp),
           verticalAlignment=Alignment.CenterVertically){
           Row(Modifier.weight(1f).heightIn(min=48.dp)
            .permukaanRata(999.dp,
             if(gelap)SkyGlass.PermukaanGelap
              else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
            .padding(start=13.dp,end=5.dp,top=3.dp,bottom=3.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Text(if(jenis=="tanggal")"Tanggal" else "Mesin",
             color=SkyGlass.redup(gelap),fontSize=12.sp,
             lineHeight=18.sp,fontWeight=FontWeight.SemiBold,
             maxLines=2,softWrap=true,
             overflow=TextOverflow.Visible)
            if(jenis=="tanggal"){
             val sumberTgl=remember{MutableInteractionSource()}
             Box(Modifier.weight(1f).heightIn(min=48.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(sumberTgl,indication=null){pilihTanggal=true}
              .padding(horizontal=4.dp)
              .semantics{contentDescription="Pilih tanggal"},
              contentAlignment=Alignment.CenterStart){
              Text(fmtTgl,color=teks,fontSize=15.sp,lineHeight=22.5.sp,
               fontWeight=FontWeight.SemiBold,maxLines=2,
               softWrap=true,overflow=TextOverflow.Visible)}}
            else{
             val fokusMesin=remember{FocusRequester()}
             LaunchedEffect(jenis){
              if(jenis=="mesin"&&band=="mesin")
               try{fokusMesin.requestFocus()}catch(e:Exception){}}
             Box(Modifier.weight(1f).heightIn(min=48.dp)
              .padding(horizontal=4.dp),
              contentAlignment=Alignment.CenterStart){
              if(mesin.isEmpty())Text("Nama mesin",
               color=SkyGlass.redupPlaceholder(gelap),
               fontSize=15.sp,lineHeight=22.5.sp,
               fontWeight=FontWeight.Medium)
              BasicTextField(mesin,{mesin=it.take(16)},
               textStyle=TextStyle(color=teks,fontSize=15.sp,
                lineHeight=22.5.sp,fontWeight=FontWeight.SemiBold,
                fontFamily=FontPlusJakartaSans,
                platformStyle=androidx.compose.ui.text
                 .PlatformTextStyle(includeFontPadding=false)),
               singleLine=true,
               cursorBrush=SolidColor(SkyGlass.aksen(gelap)),
               modifier=Modifier.fillMaxWidth()
                .focusRequester(fokusMesin)
                .semantics{contentDescription="Nama mesin"})}}}
           if(jenis=="tanggal"&&tanggalManual){
            val sumberHari=remember{MutableInteractionSource()}
            Box(Modifier.heightIn(min=48.dp).widthIn(min=48.dp)
             .permukaanRata(999.dp,
              if(gelap)SkyGlass.PermukaanGelap
               else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
             .tekanSkala(sumberHari)
             .clickable(sumberHari,indication=null){
              getarHalus(ctx,getar)
              tanggal=hariIniJakartaMillis();tanggalManual=false}
             .padding(horizontal=12.dp),
             contentAlignment=Alignment.Center){
             Text("Hari ini",color=SkyGlass.redup(gelap),
              fontSize=13.5.sp,lineHeight=20.25.sp,
              fontWeight=FontWeight.SemiBold,maxLines=2,
              softWrap=true,overflow=TextOverflow.Visible,
              textAlign=TextAlign.Center)}}
           val sumberSelesai=remember{MutableInteractionSource()}
           Box(Modifier.heightIn(min=48.dp).widthIn(min=48.dp)
            .permukaanRata(999.dp,SkyGlass.pilAktif(gelap))
            .tekanSkala(sumberSelesai)
            .clickable(sumberSelesai,indication=null){
             getarHalus(ctx,getar);ubahBand(null)}
            .semantics{contentDescription="Selesai"}
            .padding(horizontal=14.dp),
            contentAlignment=Alignment.Center){
            Text("Selesai",
             color=SkyGlass.diAksen(gelap),
             fontSize=13.5.sp,lineHeight=20.25.sp,
             fontWeight=FontWeight.Bold,maxLines=2,softWrap=true,
             overflow=TextOverflow.Visible,
             textAlign=TextAlign.Center)}}}}
         if(jenis!=bandTerakhir)
          Box(Modifier.fillMaxSize().telanGestur())}
       }}}}
    // ---- Panel entry: flex-1 basis-intrinsik v5.12 ----
    // v0.11: weight(1f) sama rata memampatkan entry di bawah
    // kebutuhan intrinsiknya (counter terpotong di render run #2
    // 03). CSS flex:1 basis auto: sisa bebas dibagi dua di atas
    // basis entry +-321 / hasil +-180 (acuan 354,1/219,6 di 844).
    // Basis dan minimum Hasil tiap ujung dianimasikan pegas
    // supaya perubahan status di luar toggle tidak membuat
    // tinggi kartu melompat. Saat toggle, ujung yang baru
    // berubah hanya memengaruhi alokasi ujung itu yang bobotnya
    // mengikuti progres lipatan, jadi tinggi tidak berubah
    // mendahului lipatan Aktual. Progres dibaca hanya di fase
    // layout sehingga isi kartu tidak direkomposisi tiap frame.
    // Asimetris sama seperti extra entry: naik seketika supaya
    // kartu tidak lebih pendek dari isi nyatanya, turun halus.
    @Composable fun basisAnimState(target:Float):State<Float>{
     val anim=remember{Animatable(target)}
     LaunchedEffect(target,kurangiGerak){
      if(kurangiGerak||target>=anim.value)anim.snapTo(target)
      else anim.animateTo(target,pegasKritis(280))}
     return remember{derivedStateOf{anim.value}}}
    val basisNormalState=basisAnimState(basisNormalTarget)
    val basisPekanState=basisAnimState(basisPekanTarget)
    val hasilMinNormalState=basisAnimState(hasilMinNormalTarget)
    val hasilMinPekanState=basisAnimState(hasilMinPekanTarget)
    val densitasLayar=LocalDensity.current
    fun tinggiKartuPx():Pair<Float,Float>{
     val fBand=pecahanBandState.value.coerceIn(0f,1f)
     // Numpad terbuka: ruang kartu menyusut penuh sebesar
     // selisih cadangan numpad dan dock mengikuti progres
     // numpad yang sama, dan lantai alokasi ikut turun di
     // tinggiKartuPekanDp, supaya dasar kartu Hasil berhenti
     // di atas numpad dan kartunya tidak terpotong di tengah
     // (render CI 157 susut maks 100dp masih memotong kartu).
     // Header BallerWorks tetap terlihat dan bisa disentuh.
     val susutNumpadDp=(cadanganNumpadDp-cadanganDockDp)
      .coerceAtLeast(0f)*progresPad.value.coerceIn(0f,1f)
     val ruangKartuDp=(tinggiLayar-padAtasKartu-padBawah-
      jarakKartu*2).value-(96f+tinggiBandState.value*fBand)-
      susutNumpadDp
     // Alokasi ujung normal dan akhir pekan diinterpolasi
     // progres yang sama di tinggiKartuPekanDp. Basis dan
     // minimum yang masuk komponen status saja; tambahan teks
     // sisa ujung akhir pekan dihitung di dalam fungsi dari
     // pecahan kelengkapan teks, supaya Hasil tidak menyusut
     // lalu tumbuh lagi di akhir transisi.
     // Hasil boleh menyusut di bawah basis napasnya saat band
     // terbuka atau akhir pekan tetapi tidak di bawah tinggi
     // isi minimumnya. Kelebihan ditampung guliran wadah.
     val pasanganDp=tinggiKartuPekanDp(progresPekan.value,
      ruangKartuDp,basisNormalState.value,
      basisPekanState.value,hasilMinNormalState.value,
      hasilMinPekanState.value,
      extraEntryState.value,skalaBasis,
      pecahanAdaTeksState.value,
      pecahanNumpad=progresPad.value)
     return with(densitasLayar){
      pasanganDp.first.dp.toPx() to pasanganDp.second.dp.toPx()}}
    fun Modifier.tinggiAnimasi(hasil:Boolean):Modifier=
     this.layout{measurable,constraints->
      val pasangan=tinggiKartuPx()
      val tinggiPx=(if(hasil)pasangan.second else pasangan.first)
       .toInt().coerceAtLeast(0)
      val placeable=measurable.measure(
       constraints.copy(minHeight=tinggiPx,maxHeight=tinggiPx))
      layout(placeable.width,tinggiPx){
       placeable.placeRelative(0,0)}}
    KartuSkyGlass(gelap,
     if(modeIsi)Modifier.fillMaxWidth().tinggiAnimasi(false)
      else Modifier.fillMaxWidth(),
     penuh=modeIsi){
     // Sisa tinggi dibagi antar blok (SpaceBetween) agar tidak kosong di bawah Flexlink; celah eksplisit 12, blok Aktual membawa
     // celahnya di dalam lipatan, supaya jumlah celah tidak
     // berubah saat lipatan terpasang atau dilepas.
     Column((if(modeIsi)Modifier.fillMaxSize() else Modifier),verticalArrangement=Arrangement.SpaceBetween){
      val kunciSisa=listOf("sisaCase","sisaBal","sisaPres")
      val kunciTotal=listOf("totalCase","totalBal","totalPres")
      val idxSisa=kunciSisa.indexOf(aktif).let{if(it<0)-1 else it+1}
      val idxTotal=kunciTotal.indexOf(aktif).let{if(it<0)-1 else it+1}
      // Satuan grid nyata dari lebar layar dibatasi 768 dikurangi
      // padding layar dan kartu dan label baris dan celah kolom.
      // Padding layar 16+16 dan kartu 14+14.
      val lebarIsiDp=(if(lebarLayar<768.dp)lebarLayar else 768.dp)
       .value-66f
      // Kolom label baris tumbuh pada font besar, jadi satuan
      // grid dihitung dari lebar label yang sama supaya grid
      // tidak meluber atau label pecah di tengah kata.
      val lebarLabelDp=lebarLabelBarisDp(skalaFont)
      val satuanGridDp=((lebarIsiDp-lebarLabelDp-6f-18f)/4f)
       .coerceAtLeast(24f)
      val satuanCounterDp=((lebarIsiDp-12f)/2f)
       .coerceAtLeast(48f)
      val isiSisa=listOf("",
       tampilSel(Kolom("sisaCase","Case Sisa Awal")).isi,
       tampilSel(Kolom("sisaBal","Bal Sisa Awal")).isi,
       tampilSel(Kolom("sisaPres","Pres Sisa Awal")).isi)
      val isiTotal=listOf(
       if(hasilTampil.totalPalet==0)"-"
        else "${hasilTampil.totalPalet}",
       tampilSel(Kolom("totalCase","Case Total Hasil")).isi,
       tampilSel(Kolom("totalBal","Bal Total Hasil")).isi,
       tampilSel(Kolom("totalPres","Pres Total Hasil")).isi)
      val bobotSisa=bobotBaris(idxSisa,nilai[aktif]?:"",
       isiSisa,true,satuanGridDp,skalaFont)
      val bobotTotal=bobotBaris(idxTotal,nilai[aktif]?:"",
       isiTotal,false,satuanGridDp,skalaFont)
      // Bobot animasi dibaca BarisBobot di fase layout saja.
      val bobotSisaState=bobotSisa.map{
       animateFloatAsState(it,pegasGerak(280),label="melarSisa")}
      val bobotTotalState=bobotTotal.map{
       animateFloatAsState(it,pegasGerak(280),label="melarTotal")}
      Column{
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(Modifier.width(lebarLabelDp.dp),contentAlignment=Alignment.CenterStart){
         Text("INPUT",color=SkyGlass.aksen(gelap),fontSize=10.sp,
          lineHeight=15.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=0.7.sp,
          maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Row(Modifier.weight(1f),
         horizontalArrangement=Arrangement.spacedBy(6.dp)){
         // Label satuan tetap template normal v5.12 dan tidak
         // menyempit mengikuti kolom melar di bawahnya.
         listOf("Palet","Case","Bal","Pres").forEach{l->
          LabelSatuan(l)}}}
       Spacer(Modifier.height(4.dp))
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp),
        verticalAlignment=Alignment.CenterVertically){
        LabelBaris("Sisa Awal")
        Box(Modifier.weight(1f)){
         BarisBobot(bobotSisaState,6.dp,true){
          Spacer(Modifier.fillMaxWidth().tinggiSelNumpad().semantics{contentDescription="Palet Sisa Awal: 0"})
          Sel(Kolom("sisaCase","Case Sisa Awal"),
           lebarTargetDp=bobotSisa[1]*satuanGridDp)
          Sel(Kolom("sisaBal","Bal Sisa Awal"),
           lebarTargetDp=bobotSisa[2]*satuanGridDp)
          Sel(Kolom("sisaPres","Pres Sisa Awal"),
           lebarTargetDp=bobotSisa[3]*satuanGridDp)}}}
       listOf("Case" to "sisaCase","Bal" to "sisaBal",
        "Pres" to "sisaPres").forEach{(label,kunci)->
        galatTampil(kunci)?.let{GalatKolom("$label: $it")}}
      }
      Spacer(Modifier.height(4.dp))
      if(modeIsi)Spacer(Modifier.height(4.dp))
      Column{
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp),
        verticalAlignment=Alignment.CenterVertically){
        LabelBaris("Total Hasil")
        Box(Modifier.weight(1f)){
         BarisBobot(bobotTotalState,6.dp,true){
          SelPalet(lebarTargetDp=bobotTotal[0]*satuanGridDp)
          Sel(Kolom("totalCase","Case Total Hasil"),
           lebarTargetDp=bobotTotal[1]*satuanGridDp)
          Sel(Kolom("totalBal","Bal Total Hasil"),
           terkunci=akhirPekan,
           lebarTargetDp=bobotTotal[2]*satuanGridDp,
           terkunciAlpha=alphaKunciState,
           silang=ujungPekan?.let{
            it.isiBalNormal to it.isiBalPekan},
           pecahanSilang=pecahanPekanState)
          Sel(Kolom("totalPres","Pres Total Hasil"),
           terkunci=akhirPekan,
           lebarTargetDp=bobotTotal[3]*satuanGridDp,
           terkunciAlpha=alphaKunciState,
           silang=ujungPekan?.let{
            it.isiPresNormal to it.isiPresPekan},
           pecahanSilang=pecahanPekanState)}}}
       listOf("Case" to "totalCase","Bal" to "totalBal",
        "Pres" to "totalPres").forEach{(label,kunci)->
        galatTampil(kunci)?.let{GalatKolom("$label: $it")}}
       if(bedaCaseTampil(hasil.caseBedaOtomatis,
        hasil.caseSig,caseSigRef)){
        // Teks ringkas satu baris TANPA chip (perintah Mas):
        // tidak menimpa entry, detail lengkap disentuh di
        // sini atau dibaca di Rincian.
        val sumberChipCase=remember{MutableInteractionSource()}
        Row(Modifier.padding(top=6.dp)
         .testTag("peringatan-case-beda")
         .heightIn(min=48.dp)
         .clip(RoundedCornerShape(8.dp))
         .tekanSkala(sumberChipCase,0.98f)
         .clickable(sumberChipCase,indication=null){
          // Detail lembar bawah tidak berebut lapisan dengan
          // numpad: tutup numpad dulu seperti header panel.
          getarHalus(ctx,getar);aktif=null
          detailCaseBeda=true}
         .padding(vertical=6.dp)
         .semantics(mergeDescendants=true){contentDescription=
          "Peringatan: Case beda dari Counter Printing. "+
          "Ketuk untuk detail."
          liveRegion=LiveRegionMode.Polite},
         verticalAlignment=Alignment.CenterVertically,
         horizontalArrangement=Arrangement.spacedBy(4.dp)){
         Text("Case beda dari Counter Printing",
          color=SkyGlass.warn(gelap),fontSize=11.5.sp,
          lineHeight=16.sp,fontWeight=FontWeight.Bold,
          maxLines=1,softWrap=false,
          overflow=TextOverflow.Ellipsis,
          modifier=Modifier.weight(1f,false))
         IkonChevron(SkyGlass.warn(gelap),14.dp)}}
      }
      Spacer(Modifier.height(4.dp))
      if(modeIsi)Spacer(Modifier.height(6.dp))
      Column{
       SekatKilat(gelap,Modifier.fillMaxWidth())
       Spacer(Modifier.height(4.dp))
       val bobotPrinting=bobotPasangan("printing","flex",
        tampilSel(Kolom("printing","Counter Printing",false)).isi,
        tampilSel(Kolom("flex","Counter Flexlink",false)).isi,
        satuanCounterDp,skalaFont)
       val bobotCounterState=listOf(bobotPrinting,2f-bobotPrinting)
        .map{animateFloatAsState(it,pegasGerak(280),
         label="counterMelar")}
       BarisBobot(bobotCounterState,12.dp){
        KolomCounter(Kolom("printing","Counter Printing",false),
         bobotPrinting*satuanCounterDp)
        KolomCounter(Kolom("flex","Counter Flexlink",false),
         (2f-bobotPrinting)*satuanCounterDp)}
       Spacer(Modifier.height(8.dp))
       Row(verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Flexlink",color=SkyGlass.redup(gelap),fontSize=11.sp,
         lineHeight=16.5.sp,fontWeight=FontWeight.SemiBold)
        val selisih=hasilTampil.selisihFlexlink
        val teksSelisih=selisih?.let{
         if(it>0)"+${HitungProduksi.fmt(it)}"
         else HitungProduksi.fmt(it)}?:""
        val warnaFlex by animateColorAsState(when{
          selisih==null->SkyGlass.redup(gelap)
          hasilTampil.statusFlexlink=="Cocok"->
           if(gelap)SkyGlass.OkGelap else SkyGlass.OkTerang
          else->if(gelap)SkyGlass.PeriksaGelap else Color.White},
         pegasKritisSpec(240),label="flex")
        when{
         selisih==null->Text("Belum diperiksa",fontSize=12.sp,
          lineHeight=16.sp,fontWeight=FontWeight.SemiBold,
          color=warnaFlex,maxLines=1,softWrap=false,
          overflow=TextOverflow.Ellipsis,
          modifier=Modifier.weight(1f).testTag("status-flexlink")
           .padding(vertical=6.dp))
         hasilTampil.statusFlexlink=="Cocok"->Text(
          "Cocok $teksSelisih Pres",fontSize=12.sp,lineHeight=16.sp,
          fontWeight=FontWeight.Bold,color=warnaFlex,
          style=TextStyle(fontFeatureSettings="tnum",
           fontFamily=FontPlusJakartaSans),
          maxLines=1,softWrap=false,
          overflow=TextOverflow.Ellipsis,
          modifier=Modifier.weight(1f).testTag("status-flexlink")
           .padding(vertical=6.dp)
           .semantics{liveRegion=LiveRegionMode.Polite})
         // Teks ringkas satu baris tanpa pil: detail Total
         // Hasil dan toleransi ada di Rincian.
         else->Text("Periksa $teksSelisih Pres",
          fontSize=12.sp,lineHeight=16.sp,
          fontWeight=FontWeight.Bold,
          color=if(gelap)SkyGlass.PeriksaGelap
           else SkyGlass.warn(gelap),
          style=TextStyle(fontFeatureSettings="tnum",
           fontFamily=FontPlusJakartaSans),
          maxLines=1,softWrap=false,
          overflow=TextOverflow.Ellipsis,
          modifier=Modifier.weight(1f).testTag("status-flexlink")
           .padding(vertical=6.dp)
           .semantics{contentDescription=
            "Flexlink perlu diperiksa: Total Hasil "+
            "$teksSelisih Pres dari Counter Flexlink"
            liveRegion=LiveRegionMode.Polite})}}}
      // Blok Aktual Akhir Pekan satu progres dengan kapsul dan
      // tinggi kartu entry. Fokus kolom tetap mengikuti toggle.
      LipatanGeser(akhirPekan,pecahanPekanState){
       Box{
        Column{
         Spacer(Modifier.height(12.dp))
         SekatKilat(gelap,Modifier.fillMaxWidth())
         Spacer(Modifier.height(12.dp))
         if(akhirPekanTerbaru){
          val bobotBal=bobotPasangan("balAktual","presAktual",
           tampilSel(Kolom("balAktual","Bal Aktual",false)).isi,
           tampilSel(Kolom("presAktual","Pres Aktual",false)).isi,
           satuanCounterDp,skalaFont)
          SideEffect{aktualBekuBobot=bobotBal}
          val bobotAktualState=listOf(bobotBal,2f-bobotBal)
           .map{animateFloatAsState(it,pegasGerak(280),
            label="aktualMelar")}
          BarisBobot(bobotAktualState,12.dp){
           KolomCounter(Kolom("balAktual","Bal Aktual",false),
            bobotBal*satuanCounterDp)
           KolomCounter(Kolom("presAktual","Pres Aktual",false),
            (2f-bobotBal)*satuanCounterDp)}}
         else{
          // Selama lipatan menutup tampilkan snapshot angka
          // Aktual terakhir. Nilai aslinya sudah kembali ke
          // Total Hasil, jadi sel hidup akan menampilkan
          // strip dan label terasa dobel atau menimpa Hasil.
          val beku=aktualBeku
          val bobotBeku=aktualBekuBobot
          BarisBobot(listOf(
           object:State<Float>{override val value=bobotBeku},
           object:State<Float>{
            override val value=2f-bobotBeku}),12.dp){
           KolomCounter(Kolom("balAktual","Bal Aktual",false),
            bobotBeku*satuanCounterDp,
            isiPaksa=beku?.first?:"-",nonaktif=true)
           KolomCounter(Kolom("presAktual","Pres Aktual",false),
            (2f-bobotBeku)*satuanCounterDp,
            isiPaksa=beku?.second?:"-",nonaktif=true)}}
        }}}}
     }
    // ---- Kartu Hasil Produksi: flex-1, dua mt-auto ----
    KartuSkyGlass(gelap,
     if(modeIsi)Modifier.fillMaxWidth().tinggiAnimasi(true)
      else Modifier.fillMaxWidth(),
     hasil=true,penuh=modeIsi,
     padding=PaddingValues(start=9.dp,end=9.dp,top=12.dp,bottom=12.dp)){
     Row(Modifier.fillMaxWidth(),
      horizontalArrangement=Arrangement.SpaceBetween,
      verticalAlignment=Alignment.CenterVertically){
      Text("Hasil Produksi",color=teks,fontSize=(15.5f*skalaBasis/skalaFont).sp,lineHeight=(21.5f*skalaBasis/skalaFont).sp,
       fontWeight=FontWeight.Bold,maxLines=1,softWrap=false,
       overflow=TextOverflow.Visible,
       modifier=Modifier.weight(1f).semantics{heading()})
      if(pesanTampil.status!="valid")
       Text(if(pesanTampil.status=="belum")"Belum lengkap" else "Tidak valid",
        fontSize=(11f*skalaBasis/skalaFont).sp,lineHeight=(16.5f*skalaBasis/skalaFont).sp,fontWeight=FontWeight.Bold,
        maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
        textAlign=TextAlign.End,
        color=if(pesanTampil.status=="belum")SkyGlass.redup(gelap)
         else SkyGlass.warn(gelap),
        modifier=Modifier.permukaanRata(8.dp,
         if(pesanTampil.status=="belum")
          SkyGlass.permukaanDalam(gelap)
          else SkyGlass.warnSoft(gelap),SkyGlass.tepi(gelap))
         .padding(horizontal=8.dp,vertical=4.dp)
         .semantics{liveRegion=LiveRegionMode.Polite})
      else Text("Siap dikirim",color=if(gelap)SkyGlass.OkGelap else SkyGlass.OkTerang,
       fontSize=(11f*skalaBasis/skalaFont).sp,lineHeight=(16.5f*skalaBasis/skalaFont).sp,
       fontWeight=FontWeight.Bold,
       modifier=Modifier.padding(horizontal=6.dp,vertical=4.dp)
        .semantics{liveRegion=LiveRegionMode.Polite})}
     // Pesan Hasil tetap tampil saat numpad terbuka (render
     // CI 157 pesan hilang terasa putus); teksnya ringkas
     // satu baris dan celah mt-auto menyusut mengikuti
     // progres numpad yang sama supaya uraian dan split
     // utuh di dalam kartu di atas numpad.
     if(pesanTampil.status=="tidak"){
      // Keadaan tidak valid jelas premium: teks ringkas satu
      // baris tanpa chip, disentuh membuka Rincian berisi
      // pesan lengkap. TalkBack membaca pesan lengkap.
      val sumberPesanTidak=remember{MutableInteractionSource()}
      Row(Modifier.padding(top=8.dp).fillMaxWidth()
       .heightIn(min=48.dp)
       .clip(RoundedCornerShape(8.dp))
       .tekanSkala(sumberPesanTidak,0.98f)
       .clickable(sumberPesanTidak,indication=null){
        getarHalus(ctx,getar);aktif=null;rincian=true}
       .padding(vertical=6.dp)
       .semantics(mergeDescendants=true){contentDescription=
        "Tidak valid: ${pesanTampil.pesanTidakValid} "+
        "Ketuk untuk rincian."
        liveRegion=LiveRegionMode.Polite},
       verticalAlignment=Alignment.CenterVertically,
       horizontalArrangement=Arrangement.spacedBy(4.dp)){
       Text(ringkasPesanTidakValid(pesanTampil.pesanTidakValid),
        color=SkyGlass.warn(gelap),fontSize=13.sp,
        lineHeight=18.sp,fontWeight=FontWeight.Bold,
        maxLines=1,softWrap=false,
        overflow=TextOverflow.Ellipsis,
        modifier=Modifier.weight(1f,false))
       IkonChevron(SkyGlass.warn(gelap),14.dp)}}
     else if(pesanTampil.status=="belum")
      Text(when{
        pesanTampil.aktualKurang->"Isi Bal & Pres Aktual dulu (boleh 0)."
        !pesanTampil.paletSiap&&pesanTampil.lengkap->
         "Palet otomatis menunggu Counter Flexlink atau Printing."
        else->"Isi Sisa Awal dan Total Hasil dulu. Angka 0 boleh."},
       color=SkyGlass.redup(gelap),fontSize=12.sp,lineHeight=18.sp,
       // Satu baris pada font normal supaya kartu Hasil muat
       // di atas numpad; font besar tetap membungkus penuh
       // dan wadah menggulir, bukan terpotong ellipsis.
       maxLines=if(skalaFont<=1.0f)1 else 3,
       softWrap=skalaFont>1.0f,overflow=TextOverflow.Ellipsis,
       modifier=Modifier.padding(top=6.dp))
     fun Modifier.celahHasil():Modifier=this.layout{
      measurable,constraints->
      // Celah mt-auto menyusut mengikuti tekanan ruang terbesar:
      // numpad terbuka ATAU teks sisa akhir pekan tampil. Tanpa
      // faktor pekan isi Hasil +-216dp melebihi alokasi +-202dp
      // dan split terpotong dasar kartu (render CI160 88/100).
      val f=maxOf(progresPadState.value,
       faktorTeksSisaState.value).coerceIn(0f,1f)
      val tinggiPx=((2f+18f*(1f-f)).dp).roundToPx()
      val placeable=measurable.measure(constraints.copy(
       minHeight=0,maxHeight=tinggiPx))
      layout(placeable.width,tinggiPx){
       placeable.placeRelative(0,0)}}
     // mt-auto pertama v5.12: kelebihan tinggi kartu Hasil
     // dibagi sebelum grid uraian dan sebelum split, bukan
     // menumpuk kosong di bawah split (render CI 151).
     // Celah 20dp saat dock dan 2dp saat numpad terbuka;
     // mode gulir tanpa weight.
     if(modeIsi)Spacer(Modifier.celahHasil())
     else Spacer(Modifier.height(6.dp))
     // Angka v0.24: satu brush Violet Cyan
     // dan satu glow tipis yang sama untuk semua angka kartu
     // Hasil Produksi, Netto Pres tidak lebih terang.
     val gradasiHasil=remember(gelap){
      SkyGlass.brushAngkaHasil(gelap)}
     val gradasiSplit=remember(gelap){
      SkyGlass.brushRincianNettoPres(gelap)}
     if(pesanTampil.status=="tidak")
      Text("Belum dihitung",color=SkyGlass.redup(gelap),
       fontSize=15.sp,lineHeight=22.5.sp,
       fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center,
       modifier=Modifier.fillMaxWidth().padding(vertical=4.dp))
     else Row(Modifier.fillMaxWidth(),
      horizontalArrangement=Arrangement.spacedBy(6.dp)){
      listOf(hasilTampil.uraian.palet to "Palet",
       hasilTampil.uraian.case to "Case",hasilTampil.uraian.bal to "Bal",
       hasilTampil.uraian.pres to "Pres")
       .forEachIndexed{indeks,(angka,label)->
       // Angka dan satuan satu node TalkBack terikat, bukan
       // angka lepas lalu label satuan sebagai node berikutnya.
       Column(Modifier.weight(1f)
        .semantics(mergeDescendants=true){
         contentDescription=labelAngkaHasil(label,angka)},
        horizontalAlignment=Alignment.CenterHorizontally){
        AngkaHero(angka,26.sp,gelap,gradasiHasil,
         dariNormal=ujungPekan?.angkaNormal?.getOrNull(indeks),
         kePekan=ujungPekan?.angkaPekan?.getOrNull(indeks),
         pecahanPekan=pecahanPekanState)
        Spacer(Modifier.height(4.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()){
         val ukuranLabel=ukuranLabelPasSp(11f,maxWidth.value,
          label.length,skalaFont)
         Text(label,color=SkyGlass.redup(gelap),
          fontSize=ukuranLabel.sp,
          lineHeight=(ukuranLabel*1.5f).sp,
          fontWeight=FontWeight.SemiBold,maxLines=1,
          softWrap=false,overflow=TextOverflow.Visible,
          textAlign=TextAlign.Center,
          modifier=Modifier.fillMaxWidth())}}}}
     // Satu baris teks sisa sebagai lipatan faktor teks sisa
     // dari progres yang sama. Isi snapshot dipertahankan
     // selama menutup dan lengkap atau sebagian tidak pernah
     // tampil bersamaan.
     LipatanGeser(akhirPekan&&adaTeksSisaNilai,
      faktorTeksSisaState){
      Text(teksSisaBeku?:"",
       color=if(aktualLengkapNilai)teks
        else SkyGlass.redup(gelap),
       fontSize=13.sp,lineHeight=19.5.sp,
       fontWeight=if(aktualLengkapNilai)FontWeight.Bold
        else FontWeight.SemiBold,
       textAlign=TextAlign.Center,
       style=TextStyle(fontFeatureSettings="tnum",
        fontFamily=FontPlusJakartaSans),
       modifier=Modifier.fillMaxWidth().padding(top=12.dp))}
     // mt-auto kedua v5.12 sebelum split Counter Case /
     // Netto Pres, sama besar dengan mt-auto pertama.
     if(modeIsi)Spacer(Modifier.celahHasil())
     else Spacer(Modifier.height(6.dp))
     SekatKilat(gelap,
      Modifier.fillMaxWidth().padding(bottom=8.dp))
     Row(Modifier.fillMaxWidth(),
      verticalAlignment=Alignment.CenterVertically){
      Column(Modifier.weight(1f).padding(end=12.dp)
       .semantics(mergeDescendants=true){
        contentDescription=if(pesanTampil.status=="tidak")
         "Counter Case: belum dihitung"
         else labelAngkaHasil("Counter Case",
          hasilTampil.counterCase)},
       horizontalAlignment=Alignment.CenterHorizontally){
       Text("Counter Case",color=SkyGlass.redup(gelap),fontSize=(11f*skalaBasis/skalaFont).sp,
        lineHeight=(16.5f*skalaBasis/skalaFont).sp,fontWeight=FontWeight.SemiBold,
        maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
        textAlign=TextAlign.Center)
       Spacer(Modifier.height(2.dp))
       if(pesanTampil.status=="tidak")Text("–",style=TextStyle(
        brush=gradasiSplit,shadow=SkyGlass.glowAngkaHasil(gelap),
        fontSize=24.sp,lineHeight=24.sp,
        fontWeight=FontWeight.ExtraBold,
        fontFamily=FontPlusJakartaSans))
       else AngkaHero(hasilTampil.counterCase,24.sp,gelap,
        gradasiSplit,
        dariNormal=ujungPekan?.angkaNormal?.getOrNull(4),
        kePekan=ujungPekan?.angkaPekan?.getOrNull(4),
        pecahanPekan=pecahanPekanState)}
      SekatKilat(gelap,Modifier.height(54.dp),vertikal=true)
      Column(Modifier.weight(1.25f).padding(start=12.dp)
       .semantics(mergeDescendants=true){
        contentDescription=if(pesanTampil.status=="tidak")
         "Netto Pres: belum dihitung"
         else labelAngkaHasil("Netto Pres",
          hasilTampil.nettoPresTampil,format=true)},
       horizontalAlignment=Alignment.CenterHorizontally){
       Text("Netto Pres",color=SkyGlass.redup(gelap),fontSize=(11f*skalaBasis/skalaFont).sp,
        lineHeight=(16.5f*skalaBasis/skalaFont).sp,fontWeight=FontWeight.SemiBold,
        maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
        textAlign=TextAlign.Center)
       Spacer(Modifier.height(2.dp))
       if(pesanTampil.status=="tidak")Text("–",style=TextStyle(
        brush=gradasiSplit,shadow=SkyGlass.glowAngkaHasil(gelap),
        fontSize=24.sp,lineHeight=24.sp,
        fontWeight=FontWeight.ExtraBold,
        fontFamily=FontPlusJakartaSans))
       else AngkaHero(hasilTampil.nettoPresTampil,29.sp,gelap,
        gradasiSplit,format=true,
        dariNormal=ujungPekan?.angkaNormal?.getOrNull(5),
        kePekan=ujungPekan?.angkaPekan?.getOrNull(5),
        pecahanPekan=pecahanPekanState)}}}
   }
   // Dock dan numpad satu progres pegas kritis 280ms. Dock
   // memakai kebalikan progres numpad sehingga tidak beda fase.
   // Transform hanya alpha dan translationY graphicsLayer.
   LapisanGeserProgres(aktif==null,progresDock,
    modifier=Modifier.align(Alignment.BottomCenter),
    geserY=12.dp){
    Column(Modifier.fillMaxWidth()
     .onSizeChanged{tinggiDockDp=
      with(densitasCadangan){it.height.toDp().value}}
     .background(SkyGlass.permukaanDock(gelap))
     .navigationBarsPadding()){
     // Divider dock padam di paruh pertama transisi supaya
     // tidak dobel dengan divider numpad (audit v0.20).
     HorizontalDivider(color=SkyGlass.tepiKartu(gelap),
      modifier=Modifier.graphicsLayer{
       alpha=alphaDividerDock(progresPadState.value)})
     Column(Modifier.widthIn(max=768.dp)
      .align(Alignment.CenterHorizontally).fillMaxWidth()
      .padding(horizontal=16.dp).padding(top=8.dp,bottom=0.dp),verticalArrangement=Arrangement.spacedBy(0.dp)){
      @Composable fun TombolDock(label:String,tinggi:Dp,
       ukuranFont:TextUnit,tebal:FontWeight,aktifTombol:Boolean,
       modifier:Modifier,aksi:()->Unit){
       val sumber=remember(label){MutableInteractionSource()}
       Box(modifier.heightIn(min=48.dp)
        // Layout 107: WA belum bisa memakai brush sekunder pucat/slate, bukan biru utama,
        // alpha kaca 0,88 tetap clickable untuk membuka dialog alasan.
        .alpha(if(aktifTombol)1f else if(label=="Kirim ke WA")0.85f else 0.88f)
        .tekanSkala(sumber,0.93f)
        .semantics{contentDescription=
         if(label=="Kirim ke WA"&&!aktifTombol)
          "Kirim ke WA, belum bisa: lengkapi laporan "+
          "dan nama mesin dulu"
         else label
         if(!aktifTombol&&label!="Kirim ke WA")disabled()}
        .clickable(sumber,indication=null,enabled=aktifTombol||label=="Kirim ke WA"){
         getarHalus(ctx,getar);aksi()},
        contentAlignment=Alignment.Center){
        Box(Modifier.fillMaxWidth().heightIn(min=tinggi)
         // Shadow lembut tombol v0.56 diturunkan
         // mengikuti instruksi ChatGPT overshoot
         // v0.55 utama 0.90 dan sekunder 0.65
         // jangkauan 11dp digambar di luar
         // graphicsLayer; permukaan tombol v0.53
         // tidak diubah.
         .bayanganLembutSkyGlass(gelap,
          if(label=="Kirim ke WA"&&aktifTombol)0.90f else 0.65f,11f)
         .graphicsLayer{
           // Shadow kedalaman v0.51 searah kartu dan sel.
           shadowElevation=(if(label=="Kirim ke WA"&&aktifTombol)0.dp else 0.dp).toPx()
           shape=RoundedCornerShape(SkyGlass.RadiusTombol)
           clip=false
           ambientShadowColor=if(label=="Kirim ke WA"&&aktifTombol)
            SkyGlass.GlowTombolUtama
            else SkyGlass.bayanganKartu(gelap)
           spotShadowColor=if(label=="Kirim ke WA"&&aktifTombol)
            SkyGlass.GlowTombolUtama
            else SkyGlass.bayanganKartu(gelap)}
         .permukaanTombolDock(gelap,
          label=="Kirim ke WA",when{
          // Kirim WA selalu gradasi utama v5.12 walau belum
          // bisa kirim: permukaan sekunder pucat + teks putih
          // tidak terbaca di Terang (render CI 150).
          label=="Kirim ke WA"->
           SkyGlass.brushTombolUtama(gelap)
          else->SkyGlass.brushTombolSekunder(gelap,
           label=="Lihat Rincian")}),
         contentAlignment=Alignment.Center){
         Text(label,fontSize=ukuranFont,
          lineHeight=ukuranFont*1.4f,fontWeight=tebal,maxLines=2,
          softWrap=true,overflow=TextOverflow.Visible,
          textAlign=TextAlign.Center,
          modifier=Modifier.padding(horizontal=4.dp,vertical=4.dp),
          color=when{
           // v0.25 tombol WA Gelap diperhidup; teks putih
           // kedua tema supaya kontras tetap >=4,5:1.
           label=="Kirim ke WA"->Color.White
           label=="Reset"->SkyGlass.bahaya(gelap)
           else->teks})}}}
      TombolDock("Kirim ke WA",48.dp,14.sp,FontWeight.ExtraBold,
       bisaKirim,Modifier.fillMaxWidth()){mintaKirim()}
      Spacer(Modifier.height(4.dp))
      Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
       TombolDock("Lihat Rincian",42.dp,12.5.sp,FontWeight.Bold,true,
        Modifier.weight(1f)){rincian=true}
       if(onBukaGrid!=null)TombolDock("Grid Foto",42.dp,12.5.sp,FontWeight.Bold,true,
        Modifier.weight(1f)){aktif=null;ubahBand(null);onBukaGrid()}
       TombolDock("Reset",42.dp,12.5.sp,FontWeight.Bold,
        adaIsi||akhirPekan||tanggalManual,
        Modifier.weight(1f)){sesiDialog++;konfirmasiReset=true}}}}}
   // ---- Numpad 267 overlay; isi dibekukan saat exit (+ tidak hilang)
   val lingkupPad=rememberCoroutineScope()
   var hapusDitekan by remember{mutableStateOf(false)}
   val latarPad=remember(gelap){SolidColor(SkyGlass.numpadLatar(gelap).first())}
   LapisanGeserProgres(aktif!=null,progresPadState,
    modifier=Modifier.align(Alignment.BottomCenter),
    geserY=28.dp){
    Column(Modifier.fillMaxWidth().testTag("numpad-laporan")
     .onSizeChanged{tinggiNumpadDp=
      with(densitasCadangan){it.height.toDp().value}}
     .background(latarPad)
     .navigationBarsPadding()){
     // Divider numpad baru menyala di paruh kedua transisi
     // supaya tidak dobel dengan divider dock (audit v0.20).
     HorizontalDivider(color=SkyGlass.tepiKartu(gelap),
      modifier=Modifier.graphicsLayer{
       alpha=alphaDividerNumpad(progresPadState.value)})
     Column(Modifier.widthIn(max=768.dp)
      .align(Alignment.CenterHorizontally).fillMaxWidth()
      .padding(horizontal=8.dp).padding(top=8.dp,bottom=8.dp),
      verticalArrangement=Arrangement.spacedBy(6.dp)){
      // + tersedia semua kolom (parser sama, P2-19).
      val tombol=listOf("1","2","3","hapus","4","5","6","+",
       "7","8","9","kiri","","0","","kanan")
      tombol.chunked(4).forEach{baris->
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        baris.forEach{t->
         if(t.isEmpty())Spacer(Modifier.weight(1f))
         else{
          val sumber=remember(t){MutableInteractionSource()}
          val ditekanSumber by sumber.collectIsPressedAsState()
          val ditekan=ditekanSumber||(t=="hapus"&&hapusDitekan)
          val warnaIkon=when(t){
           "hapus"->if(gelap)SkyGlass.HapusGelap else SkyGlass.HapusTerang
           "+"->if(gelap)SkyGlass.TambahGelap else SkyGlass.TambahTerang
           else->teks}
          val latarTombol by animateColorAsState(
           when{
            ditekan&&gelap->SkyGlass.TombolNumpadTekanGelap
            ditekan->Color.White
            gelap->SkyGlass.TombolNumpadGelap
            else->Color.White},
           pegasKritisSpec(220),label="numpad")
          Box(Modifier.weight(1f).heightIn(min=56.dp)
           .tekanSkala(sumber,0.92f)
           .permukaanRata(SkyGlass.RadiusSel,SolidColor(latarTombol),
            if(ditekan)SkyGlass.aksen(gelap)
             else SkyGlass.tepiSel(gelap),
            if(ditekan)2.dp else 1.dp)
           // Semua tombol bereaksi pada pointerdown. Aksi jalan
           // sekali saat jari menyentuh dan tidak menunggu lepas.
           // Hapus tetap berulang selama ditahan.
           .pointerInput(t){
            detectTapGestures(onPress={titik->
             val tekan=PressInteraction.Press(titik)
             lingkupPad.launch{sumber.emit(tekan)}
             if(t=="hapus")hapusDitekan=true
             aksiPadTerbaru(if(t=="hapus")"⌫" else t)
             val ulangi=if(t=="hapus")lingkupPad.launch{
              delay(400)
              while(true){ketikTerbaru("⌫");delay(70)}}
              else null
             try{
              val lepas=tryAwaitRelease()
              lingkupPad.launch{sumber.emit(
               if(lepas)PressInteraction.Release(tekan)
               else PressInteraction.Cancel(tekan))}}
             finally{ulangi?.cancel()
              if(t=="hapus")hapusDitekan=false}})}
           .semantics(mergeDescendants=true){
            contentDescription=when(t){
             "hapus"->"Hapus angka terakhir";"+"->"Tanda tambah"
             "kiri"->"Pindah ke kolom sebelumnya"
             "kanan"->"Pindah ke kolom berikutnya"
             else->"Angka $t"}
            role=Role.Button
            onClick{aksiPadTerbaru(
             if(t=="hapus")"⌫" else t);true}},
           contentAlignment=Alignment.Center){
           when(t){
            "hapus"->IkonHapusNumpad(warnaIkon)
            "+"->Canvas(Modifier.size(34.dp)){
             val s=size.width/24f;val p=Path()
             p.moveTo(12f*s,5f*s);p.lineTo(12f*s,19f*s)
             p.moveTo(5f*s,12f*s);p.lineTo(19f*s,12f*s)
             drawPath(p,warnaIkon,style=Stroke(1.5f*s,
              cap=StrokeCap.Round))}
            "kiri"->IkonChevron(warnaIkon,30.dp,kiri=true,tebal=2.2f)
            "kanan"->IkonChevron(warnaIkon,30.dp,tebal=2.2f)
            else->Text(t,color=warnaIkon,fontSize=24.sp,
             lineHeight=36.sp,fontWeight=FontWeight.SemiBold,
             style=TextStyle(fontFeatureSettings="tnum",
              fontFamily=FontPlusJakartaSans))}}}}}}}}
  }
  }
 }
 // Dialog tanggal satu progres pegas. Isi dibekukan dan sentuh
 // ditelan selama exit sehingga tidak menembus ke layar bawah.
 Box(Modifier.fillMaxSize()){
  LapisanGeser(pilihTanggal,geserY=12.dp,
   durasiMasuk=280,durasiKeluar=280,penuh=true){
   DialogTanggal(gelap,tanggalDariMillis(tanggal),
    onPilih={t->tanggal=millisDariTanggal(t);tanggalManual=true
     pilihTanggal=false},
    // Tombol Hari ini sama dengan chip band: tanggal kembali
    // otomatis, bukan pilihan manual.
    onHariIni={tanggal=hariIniJakartaMillis()
     tanggalManual=false;pilihTanggal=false},
    onBatal={pilihTanggal=false})}}
 // Lembar konfirmasi Reset dan Kirim WA satu progres pegas.
 // Isi dibekukan pada jenis dialog terakhir saat terlihat
 // sehingga dialog Kirim WA tidak berubah jadi Reset selama
 // exit. Sentuh dan seretan ditelan selama exit.
 Box(Modifier.fillMaxSize()){
  LapisanGeser(konfirmasiReset||konfirmasiWA,geserY=24.dp,
   durasiMasuk=280,durasiKeluar=280,penuh=true){
  val untukWA=konfirmasiWA
  var terkirim by remember(sesiDialog){mutableStateOf(false)}
  var galatKirim by remember(sesiDialog){
   mutableStateOf<String?>(null)}
  var pesanSalin by remember(sesiDialog){mutableStateOf<String?>(null)}
  val sumberScrim=remember{MutableInteractionSource()}
  val faktorBayangan=LocalFaktorBayangan.current
  val densitasDialog=LocalDensity.current
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=0.6f))
   .telanSeret()
   .clickable(sumberScrim,indication=null){
    konfirmasiReset=false;konfirmasiWA=false}
   // paneTitle wajib di node scrim clickable sendiri:
   // di anak Column ia digabung ke node clickable dan
   // PaneTitle tidak bisa digabung (run 48737377405).
   .semantics{contentDescription="Batal"
    paneTitle=if(untukWA&&!bisaKirim)"Belum bisa dikirim" else if(untukWA)"Konfirmasi kirim WhatsApp"
     else "Konfirmasi reset"},
   contentAlignment=Alignment.BottomCenter){
   Column(Modifier.fillMaxWidth().widthIn(max=768.dp)
    .graphicsLayer{
     val f=faktorBayangan.value.coerceIn(0f,1f)
     // Bayangan lembar dikurangi selama bergerak.
     shadowElevation=with(densitasDialog){0.dp.toPx()}*f*f
     shape=RoundedCornerShape(topStart=SkyGlass.radius(gelap),topEnd=SkyGlass.radius(gelap))
     clip=false}
    .permukaanRata(
     RoundedCornerShape(topStart=SkyGlass.radius(gelap),topEnd=SkyGlass.radius(gelap)),
     SkyGlass.permukaanLembar(gelap),
     SkyGlass.tepiKartu(gelap))
    .telanGestur()
    .navigationBarsPadding().imePadding()
    .verticalScroll(rememberScrollState())
    .padding(horizontal=16.dp).padding(top=20.dp,bottom=32.dp)
    .semantics{isTraversalGroup=true}){
    Text(if(untukWA&&!bisaKirim)"Belum bisa dikirim" else if(untukWA)"Kirim ke WhatsApp?" else "Reset form?",
     color=teks,fontSize=18.sp,lineHeight=28.sp,
     fontWeight=FontWeight.ExtraBold,
     modifier=Modifier.semantics{heading()})
    Spacer(Modifier.height(4.dp))
    Text(if(untukWA)
      if(!bisaKirim)when{mesin.isBlank()&&hasil.status!="valid"->"Lengkapi laporan dan nama mesin dulu sebelum mengirim ke WhatsApp.";mesin.isBlank()->"Nama mesin belum diisi. Isi nama mesin dulu sebelum mengirim ke WhatsApp.";hasil.status=="tidak"->"Laporan belum bisa dikirim: "+hasil.pesanTidakValid;else->"Laporan belum lengkap. Isi Sisa Awal dan Total Hasil dulu sebelum mengirim ke WhatsApp."}else "Periksa dulu isi pesan di bawah sebelum dikirim."
     else "Angka, catatan, mode Akhir Pekan, dan tanggal manual akan direset. Mesin dan Shift tetap.",
     color=SkyGlass.redup(gelap),fontSize=14.sp,lineHeight=20.sp)
    if(untukWA&&bisaKirim){
     // Status Flexlink selalu dinyatakan di dialog sebelum kirim.
     val selisihWA=hasil.selisihFlexlink
     val teksSelisihWA=selisihWA?.let{
      if(it>0)"+${HitungProduksi.fmt(it)}"
      else HitungProduksi.fmt(it)}?:""
     Spacer(Modifier.height(12.dp))
     when{
      hasil.statusFlexlink=="Periksa"->Text(
       "Flexlink masih Periksa — selisih $teksSelisihWA Pres "+
       "dari Counter Flexlink. Pastikan Total Hasil sudah "+
       "benar sebelum mengirim.",
       color=if(gelap)SkyGlass.PeriksaGelap
        else SkyGlass.PeriksaTerang,
       fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.Bold,
       modifier=Modifier.fillMaxWidth().padding(horizontal=4.dp)
        .semantics{liveRegion=LiveRegionMode.Polite})
      hasil.statusFlexlink=="Cocok"->Text(
       "Flexlink Cocok $teksSelisihWA Pres.",
       color=if(gelap)SkyGlass.OkGelap else SkyGlass.OkTerang,
       fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.Bold,
       modifier=Modifier.fillMaxWidth().padding(horizontal=4.dp)
        .semantics{liveRegion=LiveRegionMode.Polite})
      else->Text(
       "Counter Flexlink belum diisi, jadi status Flexlink "+
       "belum diperiksa.",
       color=SkyGlass.redup(gelap),fontSize=14.sp,
       lineHeight=20.sp,fontWeight=FontWeight.SemiBold,
       modifier=Modifier.fillMaxWidth()
        .permukaanRata(SkyGlass.RadiusKartu,
         if(gelap)SkyGlass.PermukaanGelap
          else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
        .padding(horizontal=12.dp,vertical=8.dp))}
     Spacer(Modifier.height(12.dp))
     Column(Modifier.fillMaxWidth()
      .permukaanRata(SkyGlass.RadiusKartu,
       if(gelap)SkyGlass.PermukaanGelap
        else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
      .padding(horizontal=12.dp,vertical=12.dp)){
      Text("Isi pesan",color=SkyGlass.redup(gelap),fontSize=11.sp,
       lineHeight=16.5.sp,fontWeight=FontWeight.Bold)
      Spacer(Modifier.height(4.dp))
      Text(HitungProduksi.teksSalin(mesin,hasil,catatan,
        if(akhirPekan)n("balAktual") to n("presAktual") else null),
       color=teks,fontSize=14.sp,lineHeight=22.75.sp,
       fontWeight=FontWeight.SemiBold,
       style=TextStyle(fontFeatureSettings="tnum",
        fontFamily=FontPlusJakartaSans))}
     Spacer(Modifier.height(12.dp))
     // Kolom Catatan dikembalikan di lembar kirim WA dan baris
     // Catatan ikut isi pesan hanya bila terisi.
     BidangTeksBallerWorks(catatan,{catatan=it.take(120)},gelap,
      Modifier.fillMaxWidth(),placeholder="Catatan (opsional)",
      tinggi=48.dp,deskripsi="Catatan")
     Spacer(Modifier.height(8.dp))
     OutlinedButton(onClick={
      try{
       val isi=HitungProduksi.teksSalin(mesin,hasil,catatan,
        if(akhirPekan)n("balAktual") to n("presAktual") else null)
       val clip=android.content.ClipData.newPlainText("Laporan BallerWorks",isi)
       clip.description.extras=android.os.PersistableBundle().apply{
        putBoolean("android.content.extra.IS_SENSITIVE",true)}
       val clipboard=ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as? android.content.ClipboardManager
        ?:throw IllegalStateException("Clipboard tidak tersedia")
       clipboard.setPrimaryClip(clip)
       pesanSalin="Laporan disalin.";galatKirim=null
      }catch(e:Exception){galatKirim="Gagal menyalin laporan. Coba lagi."}
     },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
      shape=RoundedCornerShape(SkyGlass.RadiusKartu),
      colors=ButtonDefaults.outlinedButtonColors(contentColor=SkyGlass.aksen(gelap))){
      Text("Salin laporan",fontWeight=FontWeight.Bold)
     }
     pesanSalin?.let{Text(it,color=SkyGlass.aksen(gelap),
      fontSize=13.sp,lineHeight=18.sp,
      modifier=Modifier.padding(top=6.dp).semantics{liveRegion=LiveRegionMode.Polite})}
    }
    if(galatKirim!=null){
     Spacer(Modifier.height(12.dp))
     Text(galatKirim?:"",color=SkyGlass.warn(gelap),
      fontSize=14.sp,lineHeight=20.sp,
      fontWeight=FontWeight.Bold,
      modifier=Modifier.fillMaxWidth()
       .semantics{liveRegion=LiveRegionMode.Polite})}
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     val sumberBatal=remember{MutableInteractionSource()}
     Box(Modifier.weight(1f).heightIn(min=48.dp)
      .permukaanRata(SkyGlass.RadiusKartu,
       if(gelap)SkyGlass.PermukaanGelap
        else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
      .tekanSkala(sumberBatal)
      .clickable(sumberBatal,indication=null){
       getarHalus(ctx,getar)
       konfirmasiReset=false;konfirmasiWA=false}
      .semantics{contentDescription="Batal"},
      contentAlignment=Alignment.Center){
      Text("Batal",color=teks,fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.SemiBold,maxLines=2,softWrap=true,
       overflow=TextOverflow.Visible,textAlign=TextAlign.Center,
       modifier=Modifier.padding(horizontal=4.dp,vertical=4.dp))}
     val sumberAksi=remember{MutableInteractionSource()}
     Box(Modifier.weight(1f).heightIn(min=48.dp)
      .permukaanRata(SkyGlass.RadiusKartu,if(untukWA)SkyGlass.aksen(gelap)
       else SkyGlass.warn(gelap))
      .tekanSkala(sumberAksi)
      .clickable(sumberAksi,indication=null,enabled=!terkirim){
       if(untukWA&&!bisaKirim){getarHalus(ctx,getar);konfirmasiWA=false;return@clickable};if(terkirim)return@clickable
       terkirim=true;getarHalus(ctx,getar)
       if(untukWA){
        // Gerbang ulang saat kirim persis lakukanKirimWA v5.12 +
        // jeda anti-dobel 4 detik sesudah intent berhasil.
        if(hasil.status!="valid"||mesin.isBlank()){
         terkirim=false
         galatKirim="Laporan belum bisa dikirim. "+
          "Periksa angka dan nama mesin."
         return@clickable}
        if(!bolehKirimWA(System.currentTimeMillis(),
          kirimTerakhir)){
         terkirim=false
         galatKirim="Baru saja terkirim. Tunggu sebentar "+
          "sebelum mengirim lagi."
         return@clickable}
        galatKirim=null
        val isi=HitungProduksi.teksSalin(mesin,hasil,catatan,
         if(akhirPekan)n("balAktual") to n("presAktual") else null)
        val kirim=Intent(Intent.ACTION_SEND).apply{
         type="text/plain";putExtra(Intent.EXTRA_TEXT,isi)
         setPackage("com.whatsapp")}
        val berhasil=try{ctx.startActivity(kirim);true}
         catch(e:Exception){try{ctx.startActivity(Intent(kirim).setPackage("com.whatsapp.w4b"));true}catch(e3:Exception){
          try{ctx.startActivity(Intent.createChooser(
           Intent(Intent.ACTION_SEND).apply{type="text/plain"
            putExtra(Intent.EXTRA_TEXT,isi)},"Kirim hasil"));true}
          catch(e2:Exception){false}}}
        if(berhasil){
         // Jeda anti-dobel hanya mengunci kiriman yang intent-nya
         // benar-benar berhasil dibuka.
         kirimTerakhir=System.currentTimeMillis()
         konfirmasiWA=false}
        else{
         // Kegagalan total tidak dicatat sebagai kiriman dan
         // dialog tetap terbuka dengan pesan singkat supaya
         // bisa dicoba lagi tanpa menunggu jeda.
         terkirim=false
         galatKirim="WhatsApp tidak bisa dibuka. "+
          "Coba lagi sebentar lagi."}}
       else{
        konfirmasiReset=false
        nilai.keys.toList().forEach{nilai[it]=""}
        catatan="";akhirPekan=false;aktif=null;ubahBand(null)
        aktualBeku=null;teksSisaBeku=null
        ujungPekan=null
        tanggal=hariIniJakartaMillis();tanggalManual=false
        caseSigRef=null}}
      .semantics{contentDescription=
       if(untukWA&&!bisaKirim)"Mengerti" else if(untukWA)"Kirim WA" else "Reset"},
      contentAlignment=Alignment.Center){
      Text(if(untukWA)
        if(!bisaKirim)"Mengerti" else (if(hasil.statusFlexlink=="Periksa")"Tetap Kirim"
         else "Kirim WA")
       else "Reset",
       color=if(untukWA)SkyGlass.diAksen(gelap)
        else if(gelap)SkyGlass.WarnTeksDiWarnGelap else Color.White,
       fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.Bold,maxLines=2,softWrap=true,
       overflow=TextOverflow.Visible,textAlign=TextAlign.Center,
       modifier=Modifier.padding(horizontal=4.dp,vertical=4.dp))}}}}}}
 // Detail peringatan Case beda: hanya tampil bila teks peringatan
 // ringkas disentuh. Scrim dan lembar satu progres, isi
 // dibekukan selama exit oleh LapisanGeser.
 Box(Modifier.fillMaxSize()){
  LapisanGeser(detailCaseBeda,geserY=24.dp,
   durasiMasuk=280,durasiKeluar=280,penuh=true){
   val sumberScrimCase=remember{MutableInteractionSource()}
   Box(Modifier.fillMaxSize()
    .background(Color.Black.copy(alpha=0.6f))
    .telanSeret()
    .clickable(sumberScrimCase,indication=null){
     detailCaseBeda=false}
    .semantics{contentDescription="Tutup detail peringatan"
     paneTitle="Detail peringatan Case"},
    contentAlignment=Alignment.BottomCenter){
    Column(Modifier.fillMaxWidth().widthIn(max=768.dp)
     .permukaanRata(
      RoundedCornerShape(topStart=SkyGlass.radius(gelap),topEnd=SkyGlass.radius(gelap)),
      SkyGlass.permukaanLembar(gelap),
      SkyGlass.tepiKartu(gelap))
     .telanGestur()
     .navigationBarsPadding()
     .verticalScroll(rememberScrollState())
     .padding(horizontal=16.dp).padding(top=20.dp,bottom=32.dp)
     .semantics{isTraversalGroup=true}){
     Text("Case beda dari Counter Printing",color=teks,
      fontSize=18.sp,lineHeight=28.sp,
      fontWeight=FontWeight.ExtraBold,
      modifier=Modifier.semantics{heading()})
     Spacer(Modifier.height(8.dp))
     Text("Case terisi "+
      "${HitungProduksi.fmt(n("totalCase"))} — dari Counter "+
      "Printing seharusnya "+
      "${HitungProduksi.fmt(hasil.caseOtomatis?:0)}. Biarkan "+
      "hanya bila hitungan fisik memang beda.",
      color=SkyGlass.redup(gelap),fontSize=14.sp,
      lineHeight=20.sp)
     Spacer(Modifier.height(16.dp))
     val sumberTutupCase=remember{MutableInteractionSource()}
     Box(Modifier.fillMaxWidth().heightIn(min=48.dp)
      .permukaanRata(SkyGlass.RadiusKartu,SkyGlass.pilAktif(gelap))
      .tekanSkala(sumberTutupCase,0.98f)
      .clickable(sumberTutupCase,indication=null){
       getarHalus(ctx,getar);detailCaseBeda=false}
      .semantics{contentDescription="Tutup detail peringatan"},
      contentAlignment=Alignment.Center){
      Text("Tutup",color=if(gelap)SkyGlass.DiAksenGelap
       else Color.White,fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.Bold)}}}}}
 // ---- Rincian layar penuh ----
 // v0.11 run #7 P0: LapisanGeser alpha+translationY graphicsLayer
 // saja, tanpa animasi ukuran. AnimatedVisibility fade+slide
 // mengompresi Column Rincian bertumpuk di atas (run #6 render
 // 12/13/14). Selama exit isi ditelan sentuh + semantics dibersihkan
 // oleh LapisanGeser; Back berjenjang tetap di BackHandler atas.
 Box(Modifier.fillMaxSize()){
  LapisanGeser(rincian,geserY=14.dp,durasiMasuk=280,
   durasiKeluar=280,penuh=true){
  val fmtPanjang=remember(tanggal){
   SimpleDateFormat("EEEE, d MMM yyyy",Locale("id","ID")).apply{
    timeZone=TimeZone.getTimeZone("UTC")}.format(Date(tanggal))}
  fun fr(n:Int)=if(n==0)"-" else HitungProduksi.fmt(n)
  fun frb(n:Int)=if(n==0)"-" else
   (if(n>0)"+" else "")+HitungProduksi.fmt(n)
  val totalBalR=if(akhirPekan)n("balAktual") else n("totalBal")
  val totalPresR=if(akhirPekan)n("presAktual") else n("totalPres")
  // Netto Pack Rincian dari Netto Pres tampil (termasuk aktual
  // akhir pekan), bukan nettoPack domain tanpa aktual.
  val nettoPackR=hasil.nettoPresTampil*10
  // Output Palet Form Stamp adalah Palet Total Hasil dan bukan
  // Palet uraian yang bisa beda sesudah pinjam atau naik Case.
  val dPalet=hasil.totalPalet
  val dDus=n("totalCase")-n("sisaCase")
  val dBal=totalBalR-n("sisaBal");val dPres=totalPresR-n("sisaPres")
  Box(Modifier.fillMaxSize()
   .background(SkyGlass.permukaanLembar(gelap))
   .telanGestur()){
   BoxWithConstraints(Modifier.fillMaxSize()){
   // Catatan panjang atau pesan tidak valid mematikan mode
   // fleksibel supaya baris tabel tidak menyusut terpotong.
   val fleksibel=maxHeight>=780.dp&&
    LocalDensity.current.fontScale<=1.15f&&
    catatan.isBlank()&&hasil.status!="tidak"
   Column(Modifier.align(Alignment.TopCenter)
    .widthIn(max=768.dp).fillMaxSize()
    .then(if(fleksibel)Modifier
     else Modifier.verticalScroll(rememberScrollState()))
    .padding(horizontal=16.dp)
    .padding(top=12.dp+
     WindowInsets.statusBars.asPaddingValues()
      .calculateTopPadding(),
     bottom=24.dp+
      WindowInsets.navigationBars.asPaddingValues()
       .calculateBottomPadding())
    .semantics{paneTitle="Rincian Laporan"
     isTraversalGroup=true}){
    Row(Modifier.fillMaxWidth(),
     horizontalArrangement=Arrangement.SpaceBetween,
     verticalAlignment=Alignment.Top){
     Column(Modifier.weight(1f)){
      Text("Rincian Laporan",color=teks,fontSize=20.sp,
       lineHeight=28.sp,fontWeight=FontWeight.ExtraBold,
       modifier=Modifier.semantics{heading()})
      Text("$fmtPanjang · Shift $shift · Mesin "+
       mesin.trim().ifEmpty{"—"},
       color=SkyGlass.redup(gelap),fontSize=14.sp,lineHeight=20.sp,
       modifier=Modifier.padding(top=2.dp))}
     val sumberTutup=remember{MutableInteractionSource()}
     Box(Modifier.heightIn(min=48.dp).widthIn(min=48.dp)
      .permukaanRata(SkyGlass.RadiusKartu,
       SkyGlass.permukaanDalam(gelap),SkyGlass.tepi(gelap))
      .tekanSkala(sumberTutup)
      .clickable(sumberTutup,indication=null){
       getarHalus(ctx,getar);rincian=false}
      .padding(horizontal=16.dp)
      .semantics{contentDescription="Tutup Rincian"},
      contentAlignment=Alignment.Center){
      Text("Tutup",color=teks,fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.Bold,maxLines=2,softWrap=true,
       overflow=TextOverflow.Visible,textAlign=TextAlign.Center)}}
    if(catatan.isNotBlank())Text("Catatan: ${catatan.trim()}",
     color=SkyGlass.redup(gelap),fontSize=14.sp,lineHeight=20.sp,
     modifier=Modifier.padding(top=8.dp))
    if(hasil.status=="tidak")
     Text(hasil.pesanTidakValid,color=SkyGlass.warn(gelap),
      fontSize=14.sp,lineHeight=20.sp,
      fontWeight=FontWeight.SemiBold,
      modifier=Modifier.padding(top=8.dp).fillMaxWidth()
       .permukaanRata(SkyGlass.RadiusKartu,SkyGlass.warnSoft(gelap),
        SkyGlass.tepi(gelap))
       .padding(horizontal=12.dp,vertical=8.dp)
       .semantics{liveRegion=LiveRegionMode.Polite})
    // Detail lengkap peringatan ringkas layar utama ada di
    // Rincian: Case beda dan galat per kolom.
    if(bedaCaseTampil(hasil.caseBedaOtomatis,
       hasil.caseSig,caseSigRef))
     Text("Case terisi "+
      "${HitungProduksi.fmt(n("totalCase"))} — dari Counter "+
      "Printing seharusnya "+
      "${HitungProduksi.fmt(hasil.caseOtomatis?:0)}. Biarkan "+
      "hanya bila hitungan fisik memang beda.",
      color=SkyGlass.warn(gelap),fontSize=14.sp,
      lineHeight=20.sp,fontWeight=FontWeight.SemiBold,
      modifier=Modifier.padding(top=8.dp))
    listOf("sisaCase" to "Case Sisa Awal",
     "sisaBal" to "Bal Sisa Awal",
     "sisaPres" to "Pres Sisa Awal",
     "totalCase" to "Case Total Hasil",
     "totalBal" to "Bal Total Hasil",
     "totalPres" to "Pres Total Hasil",
     "printing" to "Counter Printing",
     "flex" to "Counter Flexlink",
     "balAktual" to "Bal Aktual",
     "presAktual" to "Pres Aktual").forEach{(kunci,label)->
     hasil.galatKolom[kunci]?.let{galat->
      Text("$label: $galat",color=SkyGlass.warn(gelap),
       fontSize=14.sp,lineHeight=20.sp,
       fontWeight=FontWeight.SemiBold,
       modifier=Modifier.padding(top=8.dp))}}
    Spacer(Modifier.height(8.dp))
    // Strip kepala: border-y + garis pemisah antar kolom.
    Column{
     HorizontalDivider(color=SkyGlass.tepi(gelap))
     Row(Modifier.fillMaxWidth().padding(vertical=12.dp),
      horizontalArrangement=Arrangement.spacedBy(8.dp)){
      @Composable fun SelStrip(label:String,bobot:Float,
       garisKiri:Boolean,deskripsi:String?=null,
       isi:@Composable ()->Unit){
       Row(Modifier.weight(bobot.coerceAtLeast(0.01f))){
        if(garisKiri)Box(Modifier.width(1.dp).height(50.dp)
         .background(SkyGlass.tepi(gelap)))
        Column(Modifier.weight(1f).padding(horizontal=4.dp)
         .then(if(deskripsi==null)Modifier
          else Modifier.semantics(mergeDescendants=true){
           contentDescription=deskripsi}),
         horizontalAlignment=Alignment.CenterHorizontally){
         Text(label,color=SkyGlass.redup(gelap),fontSize=11.sp,
          lineHeight=16.5.sp,fontWeight=FontWeight.SemiBold,
          maxLines=2,softWrap=true,overflow=TextOverflow.Visible,
          textAlign=TextAlign.Center)
         isi()}}}
      SelStrip("Counter Case",1f,false){
       // v0.22 Counter Case sama Netto Pres: satu brush
       // Violet Cyan dan halo yang sama persis.
       Text(if(hasil.status=="tidak")"–" else fr(hasil.counterCase),
        style=TextStyle(brush=SkyGlass.brushRincianNettoPres(gelap),
         shadow=SkyGlass.haloRincianNettoPres(gelap),
         fontSize=21.sp,lineHeight=26.sp,
         fontWeight=FontWeight.ExtraBold,
         fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        modifier=Modifier.padding(top=4.dp))}
      SelStrip("Netto Pres",1f,true){
       // Violet Cyan sama Counter Case, halo sangat tipis.
       Text(if(hasil.status=="tidak")"–"
        else fr(hasil.nettoPresTampil),
        style=TextStyle(brush=SkyGlass.brushRincianNettoPres(gelap),
         shadow=SkyGlass.haloRincianNettoPres(gelap),
         fontSize=23.sp,lineHeight=28.sp,
         fontWeight=FontWeight.ExtraBold,
         fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
        modifier=Modifier.padding(top=4.dp))}
      // Flexlink keterangan visual dihilangkan, tinggal
      // angka selisih mencolok: dalam toleransi mint tenang
      // glow sangat tipis, luar toleransi oranye lebih besar
      // dan tebal glow tipis, belum diperiksa tanda pisah
      // redup. TalkBack tetap menyebut Flexlink dan status
      // lengkapnya lewat deskripsi sel yang digabungkan.
      val selisihR=hasil.selisihFlexlink
      val dalamR=hasil.statusFlexlink=="Cocok"
      val teksSelisihR=if(selisihR==0)"0" else frb(selisihR?:0)
      SelStrip("Flexlink",1.18f,true,deskripsi=when{
       selisihR==null->"Flexlink belum diperiksa. "+
        "Counter Flexlink belum diisi, jadi status "+
        "Flexlink belum diketahui."
       dalamR->"Flexlink dalam toleransi. Cocok "+
        "$teksSelisihR Pres dari Counter Flexlink."
       else->"Flexlink di luar toleransi. Periksa "+
        "$teksSelisihR Pres dari Counter Flexlink. "+
        "Pastikan Total Hasil sudah benar."}){
       if(selisihR==null)Text("–",
        color=SkyGlass.redup(gelap),fontSize=23.sp,
        lineHeight=28.sp,fontWeight=FontWeight.ExtraBold,
        style=TextStyle(fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        modifier=Modifier.padding(top=4.dp)
         .testTag("rincian-flexlink"))
       else Text(teksSelisihR,
        color=SkyGlass.rincianFlexlink(gelap,dalamR),
        fontSize=if(dalamR)23.sp else 25.sp,
        lineHeight=28.sp,fontWeight=FontWeight.ExtraBold,
        style=TextStyle(fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans,
         shadow=SkyGlass.glowRincianFlexlink(gelap,dalamR)),
        maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
        modifier=Modifier.padding(top=4.dp)
         .testTag("rincian-flexlink"))}}
     HorizontalDivider(color=SkyGlass.tepi(gelap))}
    Spacer(Modifier.height(16.dp))
    Text("FORM BALLER",color=SkyGlass.hasil(gelap),fontSize=13.sp,
     lineHeight=19.5.sp,fontWeight=FontWeight.ExtraBold,
     style=TextStyle(letterSpacing=1.82.sp,
      fontFamily=FontPlusJakartaSans))
    // Tabel Form Baller tetap tampil saat tidak valid. Hanya
    // baris Hasil Produksi yang menjadi Belum dihitung.
    run{
     val bobotB=listOf(1.7f,1f,1f,1.1f,1.2f)
     Row(Modifier.fillMaxWidth().heightIn(min=44.dp),
      verticalAlignment=Alignment.CenterVertically){
      Text("Keterangan",color=SkyGlass.redup(gelap),fontSize=11.sp,
       lineHeight=13.75.sp,fontWeight=FontWeight.Bold,maxLines=3,
       softWrap=true,overflow=TextOverflow.Visible,
       modifier=Modifier.weight(bobotB[0].coerceAtLeast(0.01f)).padding(horizontal=4.dp))
      listOf("Palet","Case","Bal","Pres").forEachIndexed{i,l->
       Text(l,color=SkyGlass.redup(gelap),fontSize=11.sp,
        lineHeight=13.75.sp,fontWeight=FontWeight.Bold,
        textAlign=TextAlign.Center,maxLines=2,softWrap=true,
        overflow=TextOverflow.Visible,
        modifier=Modifier.weight(bobotB[i+1].coerceAtLeast(0.01f))
         .padding(horizontal=4.dp))}}
     HorizontalDivider(color=SkyGlass.tepi(gelap))
     val barisB=listOf(
      Triple("Sisa Awal",listOf<Int?>(null,n("sisaCase"),
       n("sisaBal"),n("sisaPres")),"sisa"),
      Triple("Hasil Produksi",listOf<Int?>(hasil.uraian.palet,
       hasil.uraian.case,hasil.uraian.bal,hasil.uraian.pres),"hasil"),
      Triple("Total Hasil",listOf<Int?>(hasil.totalPalet,
       n("totalCase"),totalBalR,totalPresR),"total"))
     barisB.forEach{(label,nilaiBaris,gaya)->
      // Garis bawah Hasil Produksi satu garis tepi yang
      // sama persis dengan garis bagian lain, tanpa garis
      // kartu khusus yang dulu membuatnya dobel dan beda.
      Row(Modifier.fillMaxWidth().heightIn(min=50.dp),
       verticalAlignment=Alignment.CenterVertically){
       Text(label,color=teks,fontSize=13.sp,lineHeight=16.25.sp,
        fontWeight=if(gaya=="sisa")FontWeight.SemiBold
         else FontWeight.Bold,maxLines=3,softWrap=true,
        overflow=TextOverflow.Visible,
        modifier=Modifier.weight(bobotB[0].coerceAtLeast(0.01f)).padding(horizontal=4.dp))
       if(gaya=="hasil"&&hasil.status=="tidak")
        Text("Belum dihitung",color=SkyGlass.redup(gelap),
         fontSize=13.sp,lineHeight=16.25.sp,
         fontWeight=FontWeight.SemiBold,
         modifier=Modifier.weight(
          bobotB.drop(1).sum().coerceAtLeast(0.01f))
          .padding(horizontal=4.dp))
       else nilaiBaris.forEachIndexed{i,v->
        // Angka dominan variatif: Sisa Awal putih 16sp
        // SemiBold, Hasil Produksi gradasi Violet Cyan
        // harmonis 17sp ExtraBold glow sangat tipis, Total
        // Hasil putih 17sp ExtraBold. Semua tnum rapi.
        if(gaya=="hasil")Text(if(v==null)"" else fr(v),
         style=TextStyle(brush=SkyGlass.brushAngkaHasil(gelap),
          shadow=SkyGlass.glowAngkaHasil(gelap),
          fontSize=17.sp,lineHeight=21.sp,
          fontWeight=FontWeight.ExtraBold,
          fontFeatureSettings="tnum",
          fontFamily=FontPlusJakartaSans),
         textAlign=TextAlign.Center,maxLines=2,
         softWrap=true,overflow=TextOverflow.Visible,
         modifier=Modifier.weight(bobotB[i+1].coerceAtLeast(0.01f))
          .padding(horizontal=4.dp))
        else Text(if(v==null)"–" else fr(v),
         color=if(v==null)SkyGlass.redup(gelap) else SkyGlass.rincianPutih(gelap),
         fontSize=if(gaya=="sisa")16.sp else 17.sp,
         lineHeight=21.sp,textAlign=TextAlign.Center,maxLines=2,
         softWrap=true,overflow=TextOverflow.Visible,
         style=TextStyle(fontFeatureSettings="tnum",
          fontFamily=FontPlusJakartaSans),
         fontWeight=if(gaya=="sisa")FontWeight.SemiBold
          else FontWeight.ExtraBold,
         modifier=Modifier.weight(bobotB[i+1].coerceAtLeast(0.01f))
          .padding(horizontal=4.dp))}}
      if(gaya!="total")
       HorizontalDivider(color=SkyGlass.tepi(gelap))}}
    Spacer(Modifier.height(24.dp))
    Text("FORM STAMP",color=SkyGlass.hasil(gelap),fontSize=13.sp,
     lineHeight=19.5.sp,fontWeight=FontWeight.ExtraBold,
     style=TextStyle(letterSpacing=1.82.sp,
      fontFamily=FontPlusJakartaSans),
     modifier=Modifier.padding(bottom=6.dp))
    Column{
     HorizontalDivider(color=SkyGlass.tepi(gelap))
     Row(Modifier.fillMaxWidth().padding(vertical=14.dp)){
      // Angka dominan: Counter Case 20sp, Output Palet
      // 22sp, Konversi ke Pack 20sp, semua Violet Cyan sama. Tinggi label disamakan dua
      // baris supaya ketiga angka sejajar rapi walau label
      // Konversi dua baris dan yang lain satu baris.
      // v0.22 Output Palet dan Konversi ke Pack warna
      // sama Counter Case: ketiganya brushAngkaHasil.
      listOf(Triple("Counter Case",hasil.counterCase,20.sp),
       Triple("Output Palet",dPalet,22.sp),
       Triple("Konversi Palet",dPalet*24000,
        20.sp))
       .forEachIndexed{i,(l,v,ukuran)->
        Row(Modifier.weight(1f)){
         if(i>0)Box(Modifier.width(1.dp).height(50.dp)
          .background(SkyGlass.tepi(gelap)))
         Column(Modifier.weight(1f).padding(horizontal=8.dp),
          horizontalAlignment=Alignment.CenterHorizontally){
          Text(l,color=SkyGlass.redup(gelap),fontSize=11.sp,
           lineHeight=13.75.sp,fontWeight=FontWeight.SemiBold,
           textAlign=TextAlign.Center,maxLines=3,softWrap=true,
           overflow=TextOverflow.Visible,
           modifier=Modifier.heightIn(min=27.5.dp))
          Text(if(hasil.status=="tidak")"–" else fr(v),
           fontSize=ukuran,lineHeight=26.sp,
           maxLines=1,softWrap=false,overflow=TextOverflow.Visible,
           textAlign=TextAlign.Center,
           fontWeight=FontWeight.ExtraBold,
           style=TextStyle(brush=SkyGlass.brushAngkaHasil(gelap),
            shadow=SkyGlass.haloRincianNettoPres(gelap),
            fontFeatureSettings="tnum",
            fontFamily=FontPlusJakartaSans),
           modifier=Modifier.padding(top=4.dp))}}}}
     HorizontalDivider(color=SkyGlass.tepi(gelap))}
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().heightIn(min=44.dp),
     verticalAlignment=Alignment.CenterVertically){
     Text("Satuan",color=SkyGlass.redup(gelap),fontSize=11.sp,
      lineHeight=13.75.sp,fontWeight=FontWeight.Bold,maxLines=2,
      softWrap=true,overflow=TextOverflow.Visible,
      modifier=Modifier.width(64.dp).padding(horizontal=4.dp))
     listOf("Sisa Awal","Sisa Akhir","Sisa").forEach{l->
      Text(l,color=SkyGlass.redup(gelap),fontSize=11.sp,
       lineHeight=13.75.sp,fontWeight=FontWeight.Bold,
       textAlign=TextAlign.Center,maxLines=2,softWrap=true,
       overflow=TextOverflow.Visible,
       modifier=Modifier.weight(1f).padding(horizontal=4.dp))}
     Text("Pack",color=SkyGlass.redup(gelap),fontSize=11.sp,
      lineHeight=13.75.sp,fontWeight=FontWeight.Bold,
      textAlign=TextAlign.End,maxLines=2,softWrap=true,
      overflow=TextOverflow.Visible,
      modifier=Modifier.width(76.dp).padding(horizontal=4.dp))}
    HorizontalDivider(color=SkyGlass.tepi(gelap))
    listOf(Triple("Dus",n("sisaCase") to n("totalCase"),
      dDus to dDus*800),
     Triple("Bal",n("sisaBal") to totalBalR,dBal to dBal*200),
     Triple("Pres",n("sisaPres") to totalPresR,dPres to dPres*10))
     .forEach{(label,awalAkhir,selPack)->
      Row(Modifier.fillMaxWidth()
       .then(if(fleksibel)Modifier.weight(1f)
        else Modifier.heightIn(min=50.dp)),
       verticalAlignment=Alignment.CenterVertically){
       Text(label,color=teks,fontSize=13.sp,lineHeight=16.25.sp,
        fontWeight=FontWeight.SemiBold,maxLines=2,softWrap=true,
        overflow=TextOverflow.Visible,
        modifier=Modifier.width(64.dp).padding(horizontal=4.dp))
       // Sisa Awal dan Sisa Akhir putih 16sp SemiBold,
       // Sisa mint tenang 16sp ExtraBold, Pack brush
       // Violet Cyan 16sp ExtraBold yang sama
       // persis dengan angka Netto Hasil Produksi.
       Text(fr(awalAkhir.first),
        color=SkyGlass.rincianPutih(gelap),fontSize=16.sp,
        lineHeight=21.sp,fontWeight=FontWeight.SemiBold,
        textAlign=TextAlign.Center,
        style=TextStyle(fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        modifier=Modifier.weight(1f).padding(horizontal=4.dp))
       Text(fr(awalAkhir.second),
        color=SkyGlass.rincianPutih(gelap),fontSize=16.sp,
        lineHeight=21.sp,fontWeight=FontWeight.SemiBold,
        textAlign=TextAlign.Center,
        style=TextStyle(fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        modifier=Modifier.weight(1f).padding(horizontal=4.dp))
       Text(if(hasil.status=="tidak")"–" else frb(selPack.first),
        color=SkyGlass.rincianSisa(gelap),
        fontSize=16.sp,lineHeight=21.sp,
        fontWeight=FontWeight.ExtraBold,
        textAlign=TextAlign.Center,
        style=TextStyle(fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        modifier=Modifier.weight(1f).padding(horizontal=4.dp))
       Text(if(hasil.status=="tidak")"–" else fr(selPack.second),
        style=TextStyle(brush=SkyGlass.brushRincianPack(gelap),
         fontSize=16.sp,lineHeight=21.sp,
         fontWeight=FontWeight.ExtraBold,
         fontFeatureSettings="tnum",
         fontFamily=FontPlusJakartaSans),
        textAlign=TextAlign.End,maxLines=1,softWrap=false,
        overflow=TextOverflow.Visible,
        modifier=Modifier.width(76.dp).padding(horizontal=4.dp))}
      HorizontalDivider(color=SkyGlass.tepi(gelap))}
    if(akhirPekan&&!hasil.aktualKurang&&hasil.status!="tidak"){
     Spacer(Modifier.height(12.dp))
     Text("Sisa ${HitungProduksi.fmt(n("balAktual"))} Ball · "+
      "${HitungProduksi.fmt(n("presAktual"))} Press",
      color=teks,fontSize=13.sp,lineHeight=19.5.sp,
      fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,
      modifier=Modifier.fillMaxWidth())}
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth()
     .permukaanRata(SkyGlass.RadiusKartu,SkyGlass.kartuNetto(gelap),SkyGlass.tepiKartu(gelap))
     .padding(horizontal=16.dp,vertical=14.dp),
     horizontalArrangement=Arrangement.SpaceBetween,
     verticalAlignment=Alignment.CenterVertically){
     Text("Netto Hasil Produksi",color=teks,fontSize=16.sp,
      lineHeight=24.sp,fontWeight=FontWeight.Bold,maxLines=3,
      softWrap=true,overflow=TextOverflow.Visible,
      modifier=Modifier.weight(1f))
     Row(verticalAlignment=Alignment.CenterVertically){
      if(hasil.status=="tidak")
       Text("–",color=SkyGlass.redup(gelap),fontSize=14.sp,
        lineHeight=20.sp,fontWeight=FontWeight.SemiBold)
      // Angka Netto Hasil Produksi dan satuan Pack memakai
      // brushRincianPack yang sama persis dengan kolom
      // Pack Form Stamp, Gelap dan Terang.
      else Text(fr(nettoPackR),style=TextStyle(
       brush=SkyGlass.brushRincianPack(gelap),
       fontSize=25.sp,lineHeight=25.sp,
       fontWeight=FontWeight.ExtraBold,
       fontFeatureSettings="tnum",fontFamily=FontPlusJakartaSans,
       platformStyle=androidx.compose.ui.text.PlatformTextStyle(
        includeFontPadding=false)))
      if(hasil.status!="tidak"){
       Spacer(Modifier.width(6.dp))
       Text("Pack",style=TextStyle(
        brush=SkyGlass.brushRincianPack(gelap),
        fontSize=14.sp,lineHeight=20.sp,
        fontWeight=FontWeight.Bold,
        fontFamily=FontPlusJakartaSans))}}}
   }}}}}}

/** Angka hero hitung naik/turun 300ms easeOutCubic v5.12, tnum. */
@Composable private fun AngkaHero(nilai:Int,ukuran:TextUnit,gelap:Boolean,
 gradasi:Brush?,warna:Color?=null,format:Boolean=false,
 dariNormal:Int?=null,kePekan:Int?=null,
 pecahanPekan:State<Float>?=null){
 val tampilState=animateIntAsState(nilai,pegasKritisSpec(280),
  label="hero")
 // Selama transisi Akhir Pekan angka diinterpolasi progres
 // absolut di antara ujung normal dan ujung akhir pekan yang
 // sama dengan lipatan dan tinggi kartu, bukan spring
 // terpisah dan bukan ke angka kini. Toggle mati karena itu
 // mulai dari angka akhir pekan dan toggle cepat membalik
 // interpolasi yang sama tanpa lompatan. Di luar transisi
 // hitung naik turun biasa.
 val tampilPekanState=remember(dariNormal,kePekan,nilai,
  pecahanPekan){
  derivedStateOf{
   if(dariNormal!=null&&kePekan!=null&&pecahanPekan!=null)
    angkaLerpPekan(dariNormal,kePekan,pecahanPekan.value)
   else tampilState.value}}
 val tampilPekan=tampilPekanState.value
 val teksAngka=when{
  tampilPekan==0->"-"
  format->HitungProduksi.fmt(tampilPekan)
  else->"$tampilPekan"}
 // Ukuran mengecil mengikuti lebar kolom dan skala font supaya
 // angka hero tidak terpotong pada font besar atau angka panjang.
 BoxWithConstraints(Modifier.fillMaxWidth(),
  contentAlignment=Alignment.Center){
  val skalaFont=LocalDensity.current.fontScale
  val lebarKarakter=0.62f*skalaFont*
   teksAngka.length.coerceAtLeast(1)
  val ukuranPas=minOf(ukuran.value,
   maxWidth.value/lebarKarakter).coerceAtLeast(10f).sp
  if(gradasi!=null)
   // Glow Violet Cyan sangat tipis angka hasil, sama untuk semua
   // angka Hasil termasuk Netto Pres.
   Text(teksAngka,style=TextStyle(brush=gradasi,
    shadow=SkyGlass.glowAngkaHasil(gelap),
    fontSize=ukuranPas,lineHeight=ukuranPas,
    fontWeight=FontWeight.ExtraBold,fontFeatureSettings="tnum",
    fontFamily=FontPlusJakartaSans,
    platformStyle=androidx.compose.ui.text.PlatformTextStyle(
     includeFontPadding=false)),maxLines=1,softWrap=false,
    overflow=TextOverflow.Visible)
  else Text(teksAngka,color=warna?:SkyGlass.hasil(gelap),
   fontSize=ukuranPas,lineHeight=ukuranPas,
   fontWeight=FontWeight.ExtraBold,
   style=TextStyle(fontFeatureSettings="tnum",
    fontFamily=FontPlusJakartaSans,
    platformStyle=androidx.compose.ui.text.PlatformTextStyle(
     includeFontPadding=false)),maxLines=1,softWrap=false,
   overflow=TextOverflow.Visible)}
}

@Composable private fun IkonHapusNumpad(warna:Color){
 val jalur=remember{PathParser().parsePathString(
  "M10.6 4.6H19.9a1.6 1.6 0 0 1 1.6 1.6v11.6a1.6 1.6 0 0 1-1.6 1.6h-9.3a2 2 0 0 1-1.62-.84L4.1 13.05a1.5 1.5 0 0 1 0-2.1l4.88-5.51a2 2 0 0 1 1.62-.84Z").toPath()}
 Canvas(Modifier.size(32.dp)){
  val s=size.width/24f
  with(drawContext.canvas){save();scale(s,s)
   drawPath(jalur,warna,style=Stroke(1.7f,cap=StrokeCap.Round,
    join=StrokeJoin.Round));restore()}
  val x=Path();x.moveTo(12f*s,9.2f*s);x.lineTo(17.6f*s,14.8f*s)
  x.moveTo(17.6f*s,9.2f*s);x.lineTo(12f*s,14.8f*s)
  drawPath(x,warna,style=Stroke(1.7f*s,cap=StrokeCap.Round))}}

/** Pemilih tanggal bergaya aplikasi, Bahasa Indonesia. */
@Composable private fun DialogTanggal(gelap:Boolean,awal:LocalDate,
 onPilih:(LocalDate)->Unit,onHariIni:()->Unit,
 onBatal:()->Unit){
 var tampil by remember(awal){mutableStateOf(awal.withDayOfMonth(1))}
 val teks=SkyGlass.teks(gelap)
 val namaBulan=listOf("Januari","Februari","Maret","April","Mei",
  "Juni","Juli","Agustus","September","Oktober","November","Desember")
 val sumberScrim=remember{MutableInteractionSource()}
 val faktorBayangan=LocalFaktorBayangan.current
 val densitasTanggal=LocalDensity.current
 Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=0.6f))
  .telanSeret()
  .clickable(sumberScrim,indication=null){onBatal()}
  .semantics{contentDescription="Batal memilih tanggal"
   paneTitle="Pilih tanggal"},
  contentAlignment=Alignment.Center){
  // Padding luar dan kartu diperkecil supaya sel kalender
  // mendekati target sentuh 48dp lebar pada layar sempit.
  Column(Modifier.fillMaxWidth().widthIn(max=360.dp)
   .heightIn(max=560.dp).verticalScroll(rememberScrollState())
   .padding(horizontal=8.dp)
   .graphicsLayer{
    val f=faktorBayangan.value.coerceIn(0f,1f)
    // Bayangan kartu tanggal dikurangi selama bergerak.
    shadowElevation=with(densitasTanggal){0.dp.toPx()}*f*f
    shape=RoundedCornerShape(SkyGlass.radius(gelap));clip=false}
   .permukaanRata(SkyGlass.radius(gelap),SkyGlass.permukaanLembar(gelap),
    SkyGlass.tepiKartu(gelap))
   .telanGestur()
   .padding(horizontal=6.dp,vertical=16.dp)
   .semantics{isTraversalGroup=true}){
   Row(verticalAlignment=Alignment.CenterVertically){
    val sumberKiri=remember{MutableInteractionSource()}
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(999.dp))
     .tekanSkala(sumberKiri)
     .clickable(sumberKiri,indication=null){
      tampil=tampil.minusMonths(1)}
     .semantics{contentDescription="Bulan sebelumnya"},
     contentAlignment=Alignment.Center){
     IkonChevron(teks,20.dp,kiri=true)}
    Text("${namaBulan[tampil.monthValue-1]} ${tampil.year}",
     color=teks,fontSize=16.sp,lineHeight=24.sp,
     fontWeight=FontWeight.ExtraBold,textAlign=TextAlign.Center,
     modifier=Modifier.weight(1f).semantics{heading()})
    val sumberKanan=remember{MutableInteractionSource()}
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(999.dp))
     .tekanSkala(sumberKanan)
     .clickable(sumberKanan,indication=null){
      tampil=tampil.plusMonths(1)}
     .semantics{contentDescription="Bulan berikutnya"},
     contentAlignment=Alignment.Center){
     IkonChevron(teks,20.dp)}}
   Spacer(Modifier.height(8.dp))
   Row{
    listOf("Sen","Sel","Rab","Kam","Jum","Sab","Min").forEach{h->
     Text(h,color=SkyGlass.redup(gelap),fontSize=11.sp,
      lineHeight=16.5.sp,fontWeight=FontWeight.Bold,
      textAlign=TextAlign.Center,modifier=Modifier.weight(1f))}}
   val geserAwal=tampil.dayOfWeek.value-1
   val jumlahHari=tampil.lengthOfMonth()
   val sel=(geserAwal+jumlahHari+6)/7*7
   Column{
    (0 until sel/7).forEach{baris->
     Row{
      (0 until 7).forEach{kolom->
       val hari=baris*7+kolom-geserAwal+1
       Box(Modifier.weight(1f).heightIn(min=48.dp),
        contentAlignment=Alignment.Center){
        if(hari in 1..jumlahHari){
         val tgl=tampil.withDayOfMonth(hari)
         val terpilih=tgl==awal
         val hariIni=tgl==LocalDate.now(ZONA_JAKARTA)
         val sumberHari=remember(tgl){MutableInteractionSource()}
         // Target sentuh sel penuh setinggi 48dp. Lingkaran
         // visual tetap 40dp di tengahnya.
         Box(Modifier.fillMaxWidth().heightIn(min=48.dp)
          .clip(RoundedCornerShape(999.dp))
          .tekanSkala(sumberHari,0.92f)
          .clickable(sumberHari,indication=null){onPilih(tgl)}
          .semantics{contentDescription=
           "$hari ${namaBulan[tgl.monthValue-1]} ${tgl.year}"
           if(terpilih)selected=true},
          contentAlignment=Alignment.Center){
          Box(Modifier.size(40.dp)
           // Hari biasa tanpa lingkaran penuh supaya hanya
           // terpilih dan hari ini yang menonjol (poles
           // premium: kalender tidak berat blok warna).
           .permukaanRata(999.dp,if(terpilih)SkyGlass.aksen(gelap)
            else Color.Transparent,
            if(hariIni&&!terpilih)SkyGlass.aksen(gelap)
             else if(terpilih)SkyGlass.aksen(gelap)
             else Color.Transparent),
           contentAlignment=Alignment.Center){
          Text("$hari",fontSize=14.sp,lineHeight=20.sp,
           fontWeight=if(terpilih||hariIni)FontWeight.Bold
            else FontWeight.Medium,
           style=TextStyle(fontFeatureSettings="tnum",
            fontFamily=FontPlusJakartaSans),
           color=if(terpilih)SkyGlass.diAksen(gelap) else teks)}}}}}}}}
   Spacer(Modifier.height(8.dp))
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    val sumberBatal=remember{MutableInteractionSource()}
    Box(Modifier.weight(1f).heightIn(min=48.dp)
     .permukaanRata(SkyGlass.radius(gelap),
      if(gelap)SkyGlass.PermukaanGelap
       else SkyGlass.PermukaanTerang,SkyGlass.tepi(gelap))
     .tekanSkala(sumberBatal)
     .clickable(sumberBatal,indication=null){onBatal()}
     .semantics{contentDescription="Batal"},
     contentAlignment=Alignment.Center){
     Text("Batal",color=teks,fontSize=14.sp,lineHeight=20.sp,
      fontWeight=FontWeight.SemiBold,maxLines=2,softWrap=true,
      overflow=TextOverflow.Visible,textAlign=TextAlign.Center,
      modifier=Modifier.padding(horizontal=4.dp,vertical=4.dp))}
    val sumberHariIni=remember{MutableInteractionSource()}
    Box(Modifier.weight(1f).heightIn(min=48.dp)
     .permukaanRata(SkyGlass.radius(gelap),SkyGlass.aksen(gelap))
     .tekanSkala(sumberHariIni)
     .clickable(sumberHariIni,indication=null){onHariIni()}
     .semantics{contentDescription="Hari ini"},
     contentAlignment=Alignment.Center){
     Text("Hari ini",color=SkyGlass.diAksen(gelap),fontSize=14.sp,
      lineHeight=20.sp,fontWeight=FontWeight.Bold,maxLines=2,
      softWrap=true,overflow=TextOverflow.Visible,
      textAlign=TextAlign.Center,
      modifier=Modifier.padding(horizontal=4.dp,vertical=4.dp))}}}}}

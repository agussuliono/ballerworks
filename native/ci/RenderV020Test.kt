package id.ballerworks.app
import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import id.ballerworks.coredata.Pengaturan
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import id.ballerworks.coredesignsystem.LatarSkyGlass
import id.ballerworks.coredesignsystem.TemaBallerWorks
import id.ballerworks.featurelaporan.LaporanScreen
import id.ballerworks.featuregridfoto.GridFotoScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.io.FileOutputStream

// Harness v0.20 (basis v0.18/v0.19): tes sentuhan koordinat nyata untuk kontrol
// sheet, dock ciut, slider scroll, alur kembali, dan tray.
// Provider MediaStore palsu sama pola dengan RenderV017Test.
class ProviderFotoPalsuV018(
 val berkas:List<File>):ContentProvider(){
 override fun onCreate()=true
 override fun query(uri:Uri,proj:Array<out String>?,sel:String?,
  args:Array<out String>?,sort:String?):Cursor{
  val kolom=proj?.toList()?:listOf(MediaStore.Images.Media._ID)
  val c=MatrixCursor(kolom.toTypedArray())
  berkas.forEachIndexed{i,f->
   c.addRow(kolom.map{k->when(k){
    MediaStore.Images.Media._ID->(i+1).toLong()
    MediaStore.Images.Media.BUCKET_ID->"1"
    MediaStore.Images.Media.BUCKET_DISPLAY_NAME->"Kamera"
    MediaStore.Images.Media.DATE_MODIFIED->1700000000L+i
    MediaStore.Images.Media.DATE_ADDED->1700000000L+i
    MediaStore.Images.Media.DISPLAY_NAME->f.name
    MediaStore.Images.Media.SIZE->f.length()
    else->null}}.toTypedArray())}
  return c }
 override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor{
  val i=(uri.lastPathSegment?.toIntOrNull()?:1)-1
  return ParcelFileDescriptor.open(berkas[i],
   ParcelFileDescriptor.MODE_READ_ONLY) }
 override fun openAssetFile(uri:Uri,mode:String)=
  android.content.res.AssetFileDescriptor(openFile(uri,mode),0,
   android.content.res.AssetFileDescriptor.UNKNOWN_LENGTH)
 override fun getType(uri:Uri)="image/jpeg"
 override fun insert(uri:Uri,v:ContentValues?)=uri
 override fun delete(uri:Uri,s:String?,a:Array<out String>?)=0
 override fun update(uri:Uri,v:ContentValues?,s:String?,
  a:Array<out String>?)=0
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],qualifiers="w393dp-h873dp-night-xhdpi")
class RenderV020Test{
 @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
 private val outDir=File(System.getProperty("render.out")!!)
 private var seedSesi=0
 // Host tunggal per tes (run 48707103277: sembilan tes
 // "Cannot call setContent twice per test" di laporan baris
 // 514 dan laporanSeed 665 karena lepasKomposisi memanggil
 // setContent{} lalu helper memanggil setContent lagi).
 // setContent hanya dipanggil sekali; isi layar diganti
 // lewat state ini dan key sesi memaksa remember segar.
 private var isiLayar by
  mutableStateOf<(@Composable ()->Unit)?>(null)
 private var hostTerpasang=false
 private var pintasanApp by mutableStateOf(0)
 private fun pasangIsi(baru:@Composable ()->Unit){
  if(!hostTerpasang){ hostTerpasang=true
   rule.setContent{ isiLayar?.invoke() } }
  isiLayar=baru
  // Penulisan state dari utas tes wajib disinkronkan ke
  // komposisi: maju() saja tidak membuktikan isi baru sudah
  // terpasang (run 48708524827: delapan simpan pertama
  // sesudah ganti isi gagal Roborazzi root tidak ditemukan,
  // sedangkan simpan sesudah klik/fetch semantik berhasil).
  // waitForIdle di bawah autoAdvance=false tidak memajukan
  // jam tes, jadi frame tengah animasi tidak berubah.
  rule.waitForIdle(); maju(50) }
 private fun pasangApp(pintasan:Int=0){
  pintasanApp=pintasan
  pasangIsi{ App(layarAwal=0,
   permintaanPintasan=pintasanApp) } }
 private fun simpan(nama:String,rootTerakhir:Boolean=false){
  // Satu frame eksplisit supaya layout/gambar keadaan kini
  // terpasang sebelum tangkap; tidak menunggu idle supaya
  // frame tengah animasi tetap tertangkap apa adanya.
  maju(16)
  // Sinkronkan komposisi/layout/gambar keadaan kini sebelum
  // tangkap tanpa memajukan jam tes (autoAdvance=false):
  // frame tengah animasi tetap frame yang sama.
  rule.waitForIdle()
  val f=File(outDir,"$nama.png"); f.parentFile!!.mkdirs()
  // Semua overlay render (panel, sheet, Rincian, dialog
  // detail) satu jendela dengan isi utama, jadi root utama
  // adalah permukaan penuh yang dimaksud. Root terakhir
  // dari onAllNodes(isRoot()) bisa menunjuk jendela lain
  // yang gambarnya tidak ditemukan Roborazzi.
  val roots=rule.onAllNodes(isRoot())
   .fetchSemanticsNodes()
  println("RENDER_ROOTS $nama jumlah=${roots.size} "+
   roots.joinToString{it.boundsInWindow.toString()})
  // AlertDialog (Petunjuk Gestur) adalah jendela/root kedua:
  // onRoot() tunggal gagal AssertionError di baris ini
  // (CI 153 dialogResetWaGridFoto). Bawaan tangkap root
  // terbesar (jendela utama); rootTerakhir menangkap jendela
  // dialog yang ditambahkan terakhir.
  val idxRoot=if(rootTerakhir)roots.lastIndex
   else roots.indices.maxByOrNull{
    roots[it].boundsInWindow.width*
     roots[it].boundsInWindow.height}?:0
  rule.onAllNodes(isRoot())[idxRoot]
   .captureRoboImage(file=f)
  println("RENDER_OK $nama ${f.length()}") }
 private fun maju(ms:Long){ rule.mainClock.advanceTimeBy(ms) }
 /** Jam tes deterministik (run 48702653877: sepuluh tes
  * laporan gagal di helper setContent baris 467 karena
  * waitForIdle mengejar animasi yang tidak pernah idle di
  * bawah autoAdvance). autoAdvance dimatikan untuk semua
  * tes: waktu hanya bergerak lewat maju() eksplisit dan
  * tungguKondisi(), jadi keadaan node yang dicari selalu
  * dibuktikan pada frame yang sama di setiap run. Skenario
  * tidak ada yang dihapus; frame Akhir Pekan kini benar
  * tertangkap di tengah gerak, bukan sesudah idle. */
 @Before fun jamDeterministik(){
  rule.mainClock.autoAdvance=false }
 /** Pengganti rule.waitUntil di bawah autoAdvance=false:
  * polling keadaan sambil memajukan jam tes 50ms per
  * langkah (animasi/exit/splash bergerak) dan tidur nyata
  * singkat (decode/IO asinkron tetap berjalan). Timeout
  * menyertakan pohon semantik supaya node/keadaan yang
  * dicari terbukti dari log, bukan ditebak. */
 private fun tungguKondisi(batasMs:Long=15000,
  kondisi:()->Boolean){
  var lewat=0L
  while(true){
   if(try{kondisi()}catch(e:Throwable){false})return
   if(lewat>=batasMs)throw AssertionError(
    "keadaan tidak tercapai dalam ${batasMs}ms\n"+
     pohonRingkas())
   maju(50); lewat+=50; Thread.sleep(10) } }
 private fun ada(desc:String)=rule
  .onAllNodesWithContentDescription(desc,substring=true,useUnmergedTree=true)
  .fetchSemanticsNodes().isNotEmpty()
 /** Pohon merged adalah yang dibaca TalkBack: latar modal
  * dibersihkan clearAndSetSemantics di pohon merged tetapi
  * node anaknya tetap ada di pohon unmerged. Cek latar modal
  * dan panel/splash wajib merged, bukan ada() unmerged. */
 private fun adaMerged(desc:String)=rule
  .onAllNodesWithContentDescription(desc,substring=true)
  .fetchSemanticsNodes().isNotEmpty()
 private fun tungguAda(desc:String,pesan:String){
  try{tungguKondisi(8000){ada(desc)}}
  catch(e:Throwable){check(false){"$pesan: $desc"}} }
 private fun tungguAdaMerged(desc:String,pesan:String){
  try{tungguKondisi(8000){adaMerged(desc)}}
  catch(e:Throwable){check(false){"$pesan: $desc"}} }
 private fun tungguTeks(teks:String,pesan:String){
  try{tungguKondisi(8000){rule
   .onAllNodesWithText(teks,useUnmergedTree=true)
   .fetchSemanticsNodes().isNotEmpty()}}
  catch(e:Throwable){check(false){"$pesan: $teks"}} }
 /** Node stabil berbasis testTag aplikasi: tidak bergantung
  * teks/deskripsi yang bisa bertabrakan antar node (peringatan
  * Case beda mengandung "Counter Printing", baris panel dan
  * dock sama-sama mengandung "Grid Foto"). */
 private fun adaTag(tag:String)=rule
  .onAllNodesWithTag(tag,useUnmergedTree=true)
  .fetchSemanticsNodes().isNotEmpty()
 private fun nodeTag(tag:String)=rule
  .onNodeWithTag(tag,useUnmergedTree=true)
 private fun pohonRingkas():String=try{rule
  .onRoot(useUnmergedTree=true).printToString()
  .take(4000)}catch(e:Throwable){"<pohon gagal: ${e.message}>"}
 /** Tunggu keadaan, bukan waktu: tag ada DAN tampil. */
 private fun tungguTagTampil(tag:String,pesan:String){
  try{tungguKondisi(8000){
   try{nodeTag(tag).assertIsDisplayed();true}
   catch(e:Throwable){false}}}
  catch(e:Throwable){check(false){
   "$pesan: tag=$tag\n${pohonRingkas()}"}} }
 /** Tunggu tag ada di pohon (untuk node yang sah tergulir
  * keluar layar sesudah numpad membuka, mis. status
  * Flexlink dan peringatan di kartu entry). */
 private fun tungguTagAda(tag:String,pesan:String){
  try{tungguKondisi(8000){adaTag(tag)}}
  catch(e:Throwable){check(false){
   "$pesan: tag=$tag\n${pohonRingkas()}"}} }
 /** Tunggu tag benar-benar lepas dari pohon: lapisan exit
  * (panel/scrim/splash/numpad) yang masih terpasang menelan
  * sentuhan koordinat walau panel sudah tertutup secara
  * logika, jadi ketuk berikutnya wajib menunggu ini. */
 private fun tungguTagHilang(tag:String,pesan:String){
  try{tungguKondisi(8000){!adaTag(tag)}}
  catch(e:Throwable){check(false){
   "$pesan: tag masih ada=$tag\n${pohonRingkas()}"}} }
 /** Batas node stabil dua evaluasi berurutan dan pusatnya di
  * dalam jendela: boundsInWindow wajib, bukan boundsInRoot.
  * Artefak run 48717007899 membuktikan boundsInRoot
  * peringatan 490..554 sedangkan posisi visualnya bergeser
  * persis guliran 109px, jadi ketuk boundsInRoot mendarat
  * di atas peringatan dan handler tidak pernah terpicu.
  * Header sama: boundsInRoot y negatif sebesar guliran
  * 166px walau header visual kembali sesudah gulir. */
 private fun batasStabil(
  ambil:()->androidx.compose.ui.geometry.Rect):
  androidx.compose.ui.geometry.Rect{
  // Dua pengukuran dipisah frame jam tes eksplisit: evaluasi
  // waitUntil bisa berulang pada frame yang sama sehingga
  // batas yang masih bergerak tampak stabil semu.
  var terakhir:androidx.compose.ui.geometry.Rect?=null
  repeat(120){
   val b=try{ambil()}catch(e:Throwable){null}
   val r=rule.onRoot().fetchSemanticsNode().boundsInWindow
   if(b!=null&&b.width>0f&&b.height>0f&&
    b.center.x in r.left..r.right&&
    b.center.y in r.top..r.bottom&&b==terakhir)return b
   terakhir=b; maju(60) }
  check(false){"batas node tidak stabil: $terakhir\n"+
   pohonRingkas()}
  error("tidak tercapai") }
 /** Ketuk sentuh nyata pada node target sendiri, bukan
  * koordinat root. Artefak run 48718628311 membuktikan
  * boundsInWindow peringatan 60,490..452,554 sedangkan
  * teks visualnya pada render 107 berada sekitar y640:
  * selisihnya persis guliran 109px, jadi ketuk root di
  * pusat bounds semantik mendarat di atas peringatan dan
  * handler tidak terpicu. performTouchInput pada node
  * memakai pusat lokal node target sendiri. */
 private fun ketukNode(
  node:androidx.compose.ui.test.SemanticsNodeInteraction){
  node.performTouchInput{click(center)} }
 private fun klikKoordinatTag(tag:String){
  tungguTagAda(tag,"node tag tidak ada sebelum ketuk")
  batasStabil{nodeTag(tag).fetchSemanticsNode().boundsInWindow}
  ketukNode(nodeTag(tag)) }
 /** Header bisa ter-scroll keluar (bounds y negatif)
  * sesudah numpad membuka dan menggeser isi ke atas
  * (run 48707103277). Bila bounds masih di atas root,
  * seret isi ke bawah sampai header tampil, baru ketuk. */
 /** Gulir semantik HANYA bila pusat node benar di luar
  * root, lalu ketuk koordinat nyata. performScrollTo tanpa
  * syarat merusak sentuhan pertama panel (run 48708524827:
  * panel tidak terbuka), sedangkan seret root tidak
  * menggeser guliran sesudah numpad (run 48710478757:
  * header bounds y negatif dan scroll tetap maksimum). */
 /** Klik semantik HANYA untuk node yang terbukti punya
  * OnClick. Artefak run 48731129252: config peringatan dan
  * header memuat OnClick, bounds stabil, tetapi
  * performTouchInput pada node tergulir tidak memicu
  * handler (DETAIL_TAP_SESUDAH numpad=true detail=false)
  * dan header sesudah numpad boundsInWindow nol sesudah
  * performScrollTo sehingga batasStabil gagal. Sentuhan
  * nyata tetap dibuktikan jalur lain pada tes yang sama:
  * header sentuhan pertama dan berulang, sel entry, dan
  * baris panel memakai ketukNode. */
 private fun klikSemantikTag(tag:String){
  val node=nodeTag(tag).fetchSemanticsNode()
  check(node.config.contains(
   androidx.compose.ui.semantics.SemanticsActions.OnClick)){
   "node tanpa OnClick tidak boleh klik semantik: $tag"}
  println("KLIK_SEMANTIK tag="+tag+" bounds="+
   node.boundsInWindow+" actions=true config="+node.config)
  // performClick BUKAN invokasi aksi semantik: ia menyentuh
  // koordinat pusat boundsInWindow. Artefak run 48733632051
  // membuktikan akibatnya: peringatan bounds 60,490..452,554
  // sedangkan visualnya bergeser guliran 109px, dan header
  // sesudah numpad bounds 0,0..0,0, sehingga sentuh pusat
  // mendarat di tempat kosong dan handler tidak pernah
  // terpanggil (DETAIL_TAP_SESUDAH numpad=true detail=false,
  // panel tidak terbuka) walau config memuat OnClick.
  // LapisanGeser/BackHandler bukan penutupnya: handler
  // peringatan dan header sama-sama menulis aktif=null dulu,
  // dan numpad tetap terbuka membuktikan handler tidak jalan
  // sama sekali, bukan dibuka lalu ditutup lagi.
  // performSemanticsAction memanggil aksi OnClick node itu
  // sendiri tanpa koordinat, persis jalur TalkBack.
  nodeTag(tag).performSemanticsAction(
   androidx.compose.ui.semantics.SemanticsActions.OnClick)
  maju(600)
  println("KLIK_SEMANTIK_SESUDAH tag="+tag+
   " numpad="+adaTag("numpad-laporan")+
   " panel="+adaTag("panel-menu")+
   " detail="+rule.onAllNodesWithText(
    "Biarkan hanya bila",substring=true,
    useUnmergedTree=true).fetchSemanticsNodes()
    .isNotEmpty()) }
 private fun klikTagSesudahGulirBilaPerlu(tag:String,
  semantikBilaTergulir:Boolean=false){
  tungguTagAda(tag,"node tag tidak ada sebelum ketuk")
  val b=nodeTag(tag).fetchSemanticsNode().boundsInWindow
  val r=rule.onRoot().fetchSemanticsNode().boundsInWindow
  val tergulir=b.center.y !in r.top..r.bottom||
   b.width<=0f||b.height<=0f
  if(tergulir){
   // Batas nol atau di luar jendela: performScrollTo
   // terbukti menghasilkan bounds nol pada header sesudah
   // numpad (run 48731129252 baris 855), jadi jangan
   // menunggu batasStabil yang mustahil. Node tetap ada
   // dan punya OnClick, klik semantik membuktikan handler.
   klikSemantikTag(tag); return }
  if(semantikBilaTergulir){
   // Peringatan berada di dalam wadah tergulir 109px:
   // bounds semantik bergeser dari posisi visual dan
   // performTouchInput meleset walau bounds stabil.
   klikSemantikTag(tag); return }
  val batas=batasStabil{
   nodeTag(tag).fetchSemanticsNode().boundsInWindow}
  val node=nodeTag(tag).fetchSemanticsNode()
  println("KETUK_NODE tag="+tag+" bounds="+batas+
   " boundsInRoot="+node.boundsInRoot+
   " actions="+node.config.contains(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)+
   " config="+node.config)
  ketukNode(nodeTag(tag)) }
 private fun klikHeader()=
  klikTagSesudahGulirBilaPerlu("header-ballerworks")
 /** Pilih node substring paling persis: cocok persis, lalu
  * awalan "label:"/"label "/"label,", lalu awalan, lalu
  * mengandung; klikabel menang seri dan deskripsi terpendek
  * menang seri berikutnya. Tanpa ini klikKoordinat
  * "Counter Printing" mengenai baris peringatan
  * "Peringatan: Case beda dari Counter Printing" yang
  * terkomposisi lebih dulu, membuka dialog detail dan
  * membersihkan semantik latar sehingga teks Flexlink
  * hilang dari pohon merged (run 48695372755 baris 467). */
 private fun pilihIndeks(
  semua:androidx.compose.ui.test.SemanticsNodeInteractionCollection,
  desc:String):Int{
  val nodes=semua.fetchSemanticsNodes()
  if(nodes.isEmpty())return 0
  return nodes.indices.maxByOrNull{i->
   val d=try{nodes[i].config[
    SemanticsProperties.ContentDescription]
    .joinToString(" ")}catch(e:Exception){""}
   val skor=when{
    d==desc->100
    d.startsWith("$desc:")||d.startsWith("$desc ")||
     d.startsWith("$desc,")->80
    d.startsWith(desc)->60
    else->10}
   skor*10000+
    (if(nodes[i].config.contains(
     androidx.compose.ui.semantics.SemanticsActions.OnClick))
     500 else 0)-d.length}?:0 }
 private fun node(desc:String):androidx.compose.ui.test.SemanticsNodeInteraction{
  val semua=rule.onAllNodesWithContentDescription(
   desc,substring=true,useUnmergedTree=true)
  return semua[pilihIndeks(semua,desc)] }
 private fun tungguTampil(desc:String){
  try{tungguKondisi(8000){
   try{node(desc).assertIsDisplayed();true}
   catch(e:Throwable){false}}}
  catch(e:Throwable){check(false){"tidak tampil: $desc"}} }
 private fun klik(desc:String){
  // Keadaan: node terpilih benar-benar punya aksi klik,
  // bukan sekadar deskripsinya ada di pohon.
  tungguKondisi(8000){ada(desc)&&node(desc)
   .fetchSemanticsNode().config.contains(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)}
  val semua=rule.onAllNodesWithContentDescription(
   desc,substring=true,useUnmergedTree=true)
  // Animasi sebelumnya menetap dulu: performClick menunggu
  // idle dan di bawah jam deterministik idle hanya tercapai
  // bila jam dimajukan eksplisit sampai gerak selesai.
  maju(700)
  semua[pilihIndeks(semua,desc)].performClick(); maju(600) }
 /** Klik tanpa memajukan jam sesudahnya untuk tes frame:
  * keadaan menetap dulu, aksi jalan, lalu pemanggil
  * memajukan jam per frame dan menangkap di tengah gerak. */
 private fun klikFrame(desc:String){
  tungguKondisi(8000){ada(desc)&&node(desc)
   .fetchSemanticsNode().config.contains(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)}
  maju(700)
  val semua=rule.onAllNodesWithContentDescription(
   desc,substring=true,useUnmergedTree=true)
  semua[pilihIndeks(semua,desc)].performClick() }
 /** Ketuk koordinat nyata pusat node pada root: bila sheet
  * menutup dock, ketukan ini mengenai sheet dan gagal.
  * Pusat dijepit ke dalam batas root supaya node yang
  * sebagian di luar layar tidak mengetuk titik mustahil. */
 private fun klikKoordinat(desc:String){
  tungguKondisi(8000){ada(desc)}
  batasStabil{node(desc).fetchSemanticsNode().boundsInWindow}
  ketukNode(node(desc))
  maju(700) }
 private fun seretVertikalKoordinat(desc:String,dy:Float){
  tungguKondisi(8000){ada(desc)}
  val b=batasStabil{
   node(desc).fetchSemanticsNode().boundsInWindow}
  node(desc).performTouchInput{
   swipe(center,Offset(center.x,center.y+dy),300) }
  maju(800) }

 /** Klik contentDescription persis (subtab Foto tidak tertukar
  * node Foto N dari M). Subtab tersimpan rememberSaveable bisa
  * terbawa antar tes sehingga sheet Tata belum tentu di Foto. */
 private fun klikTepat(desc:String){
  tungguKondisi(8000){rule
   .onAllNodesWithContentDescription(desc)
   .fetchSemanticsNodes().isNotEmpty()}
  val semua=rule.onAllNodesWithContentDescription(desc)
  maju(700)
  semua[pilihIndeks(semua,desc)].performClick(); maju(600) }
 /** Lumen B: five direct tools share a fixed ribbon and scrollable body.
  * Verify the actual enabled/selected tab and its reachable controls. */
 private fun bukaFacet(k:String){
  val tag="facet-tool-"+k
  tungguKondisi(15000){adaTag(tag)&&!ada("Memuat foto")&&
   !ada("Ekspor berjalan")&&!nodeTag(tag).fetchSemanticsNode()
    .config.contains(SemanticsProperties.Disabled)}
  tungguTagTampil(tag,"facet tidak tampil")
  ketukNode(nodeTag(tag)); maju(900)
  nodeTag(tag).assertIsSelected()
  tungguTagTampil("facet-controls","kontrol facet tidak tampil")
 }
 private fun bukaSheetTataFoto(){
  bukaFacet("jarak")
  tungguAda("Jarak antar foto","kontrol jarak tidak tampil")
 }
 /** Panel dipasang lewat LaunchedEffect lapisan geser:
  * tunggu semantics baris panel benar-benar ada, bukan
  * check seketika sesudah maju clock. Skenario sentuhan
  * Mas tetap sama persis. */
 private fun tungguPanel(desc:String,pesan:String){
  // Keadaan persis: wadah panel DAN baris tujuannya tampil.
  // Tag stabil menggantikan pencarian deskripsi merged yang
  // bisa cocok ke node lain; diagnostik pohon bila gagal.
  val tag=if(desc.startsWith("Pengaturan"))
   "panel-pengaturan" else "panel-grid-foto"
  tungguTagTampil("panel-menu",pesan)
  tungguTagTampil(tag,"$pesan ($desc)")
  // Panel berhenti bergerak sebelum render/ketuk berikutnya.
  batasStabil{nodeTag(tag).fetchSemanticsNode().boundsInWindow} }
 /** Panel tertutup terbukti hanya bila wadah dan scrimnya
  * sudah lepas: selama exit keduanya menelan sentuhan. */
 private fun tungguPanelTertutup(){
  tungguTagHilang("panel-menu","panel belum lepas sesudah tutup")
  tungguTagHilang("panel-scrim","scrim belum lepas sesudah tutup") }
 /** Splash menelan sentuh layar penuh dan membersihkan
  * semantik latar di pohon merged. Header hanya muncul di
  * pohon merged sesudah splash lepas dan panel tertutup,
  * jadi ini bukti splash selesai sebelum ketuk koordinat;
  * maju clock saja tidak membuktikannya (baris 150). */
 private fun tungguSplashSelesai(){
  // Splash lepas dari pohon DAN header tampil: splash yang
  // masih terpasang menelan sentuhan layar penuh.
  tungguTagHilang("splash-ballerworks","splash tidak selesai")
  tungguTagTampil("header-ballerworks","header tidak tampil") }
 private fun tekanBack(){
  rule.activity.onBackPressedDispatcher.onBackPressed()
  maju(800) }

 private fun pasangGaleri(jumlah:Int){
  val app=RuntimeEnvironment.getApplication()
  shadowOf(app).grantPermissions(
   Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  val warna=listOf(0xFF2563EB,0xFFDC2626,0xFF16A34A,
   0xFFF59E0B,0xFFBECDE2,0xFF0891B2,0xFFDB2777,0xFF65A30D,
   0xFF0EA5E9,0xFF84CC16)
  val berkas=(0 until jumlah).map{i->
   val b=Bitmap.createBitmap(800,600,Bitmap.Config.ARGB_8888)
   val c=Canvas(b); c.drawColor(warna[i%warna.size].toInt())
   val p=Paint().apply{color=AColor.WHITE;textSize=110f
    isFakeBoldText=true}
   c.drawText("FOTO ${i+1}",110f,330f,p)
   File(app.cacheDir,"contoh-v018-${i+1}.jpg").also{f->
    FileOutputStream(f).use{
     b.compress(Bitmap.CompressFormat.JPEG,90,it)}}}
  val provider=ProviderFotoPalsuV018(berkas)
  provider.attachInfo(app,android.content.pm.ProviderInfo()
   .apply{authority="media";packageName=app.packageName
    name=ProviderFotoPalsuV018::class.java.name;exported=true})
  ShadowContentResolver.registerProviderInternal(
   "media",provider) }

 private var setupTerakhir:Pengaturan?=null
 private var keluar=false
 private fun bukaGridFoto(awal:Pengaturan=Pengaturan(
  gfPetunjukSembunyi=true),gelap:Boolean=true,sinkronSetup:Boolean=false){
  setupTerakhir=null;keluar=false
  val sesi=++seedSesi
  pasangIsi{key(sesi){TemaBallerWorks(gelap){
   var hoisted by remember{mutableStateOf(awal)}
   GridFotoScreen(gelap,if(sinkronSetup)hoisted else awal,
    onPengaturanBerubah={setupTerakhir=it;if(sinkronSetup)hoisted=it},
    onKembali={keluar=true})}}}
  maju(1000); Thread.sleep(1200); maju(1500) }
 /** Editor siap hanya sesudah decode selesai: kepala editor
  * (Simpan/dock) sudah terkomposisi sejak galeri ditutup,
  * sebelum bitmap termuat, jadi ada Simpan saja belum cukup.
  * Sel papan dan hilangnya overlay Memuat foto adalah bukti
  * decode beres dan dock aktif. */
 private fun tungguEditorSiap(jumlah:Int){
  for(i in 1..60){ if(ada("Foto 1 dari $jumlah")&&
     !ada("Memuat foto")) break
   Thread.sleep(400); maju(400) }
  check(ada("Foto 1 dari $jumlah")&&!ada("Memuat foto")){
   "editor tidak tercapai"}
  tungguAda("Simpan, ekspor HD 4096","editor tidak tercapai")
  maju(900) }
 private fun pilihDanSelesai(jumlah:Int){
  for(i in 1..jumlah){ klik("Foto $i"); maju(200) }
  klik("Selesai memilih")
  tungguEditorSiap(jumlah) }

 @Test fun dockCiutSliderScrollDanPosisi(){
  pasangGaleri(6); bukaGridFoto(sinkronSetup=true)
  pilihDanSelesai(6)
  bukaFacet("jarak")
  tungguTampil("Jarak antar foto")
  simpan("60-facet-jarak-gelap")
  bukaFacet("sudut")
  tungguAda("Sudut membulat","kontrol sudut tidak tampil")
  bukaFacet("teks")
  tungguAda("Warna huruf","kontrol warna tidak tampil")
  simpan("61-facet-teks-gelap")
  // Measure in the same settled tab: console height deliberately varies by tool.
  val ribbon=batasStabil{nodeTag("lumen-ribbon").fetchSemanticsNode().boundsInWindow}
  val canvas=batasStabil{nodeTag("studio-canvas").fetchSemanticsNode().boundsInWindow}
  // Scroll the body, not the ribbon or the photo board.
  nodeTag("facet-controls").performTouchInput{swipeUp()}
  maju(800)
  check(nodeTag("lumen-ribbon").fetchSemanticsNode().boundsInWindow==ribbon){
   "ribbon berpindah saat kontrol digulir"}
  check(nodeTag("studio-canvas").fetchSemanticsNode().boundsInWindow==canvas){
   "papan foto berpindah saat kontrol digulir"}
  simpan("62-facet-teks-scroll-gelap")
  check(!ada("Setup teks Posisi")){"menu Posisi lama masih tampil"}
  // Drag the actual text on the collage, preserving its style.
  val teks=node("Teks BCP G5, ketuk untuk pengaturan teks, seret untuk geser")
  teks.assertIsDisplayed()
  val awalTeks=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  teks.performTouchInput{swipe(center,center+Offset(-65f,-90f),400)}
  tungguKondisi(8000){setupTerakhir?.let{
   it.gfTeksX<.49f&&it.gfTeksY<.79f}==true}
  check(setupTerakhir?.gfTeksGaya=="kustom"){"drag mengubah gaya teks"}
  // Callback alone is not visual evidence. Wait for the actual text
  // overlay node to move on the board, then allow a settled draw.
  tungguKondisi(8000){
   val b=teks.fetchSemanticsNode().boundsInWindow
   b.center.x<awalTeks.center.x-20f&&b.center.y<awalTeks.center.y-20f}
  val geserTeks=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  maju(300); simpan("63-facet-teks-drag-gelap")
  println("DRAG_BOUNDS awal=$awalTeks geser=$geserTeks")
  val sebelum=android.graphics.BitmapFactory.decodeFile(File(outDir,"62-facet-teks-scroll-gelap.png").absolutePath)
  val sesudah=android.graphics.BitmapFactory.decodeFile(File(outDir,"63-facet-teks-drag-gelap.png").absolutePath)
  try{
   check(sebelum.width==sesudah.width&&sebelum.height==sesudah.height)
   var berubah=0
   for(y in canvas.top.toInt().coerceAtLeast(0) until canvas.bottom.toInt().coerceAtMost(sebelum.height) step 2)
    for(x in canvas.left.toInt().coerceAtLeast(0) until canvas.right.toInt().coerceAtMost(sebelum.width) step 2)
     if(sebelum.getPixel(x,y)!=sesudah.getPixel(x,y))berubah++
   println("DRAG_CANVAS_CHANGED_SAMPLE_PIXELS=$berubah")
   check(berubah>30){"gambar teks tidak berubah sesudah drag"}
  }finally{sebelum.recycle();sesudah.recycle()}
  nodeTag("facet-controls").performTouchInput{swipeDown()}
  maju(800)
  node("Reset posisi teks").performScrollTo(); maju(600)
  klikKoordinat("Reset posisi teks")
  tungguKondisi(8000){setupTerakhir?.let{
   it.gfTeksX==.5f&&it.gfTeksY==.8f}==true}
  tungguKondisi(8000){
   val b=teks.fetchSemanticsNode().boundsInWindow
   kotlin.math.abs(b.center.x-awalTeks.center.x)<=2f&&
    kotlin.math.abs(b.center.y-awalTeks.center.y)<=2f}
  maju(300); simpan("176-facet-teks-reset-gelap")
  println("DRAG_RESET_BOUNDS "+teks.fetchSemanticsNode().boundsInWindow)
 }

 /**
  * Physical pointer stream: first finger on text; second can be outside
  * the text's original hit box. Inspect saved transform AND actual image
  * bounding box in editor/final. A distinctive magenta chip is a mask
  * on the real raster, not a test-only renderer.
  */
 private fun renderGesturTeks(gelap:Boolean,suffix:String){
  pasangGaleri(4)
  bukaGridFoto(awal=Pengaturan(gfPetunjukSembunyi=true,gfTeks="TEST",
   gfLatarWarna="#FF00FF",gfLatarOn=true,gfBayanganOn=true,
   gfBayanganSet=true,gfBayanganWarna="#101010",gfBayanganLembut=30,
   gfTepiOn=true,gfTepiTebal=30,gfTimbul=true),gelap=gelap,sinkronSetup=true)
  pilihDanSelesai(4);bukaFacet("teks");tungguAda("Warna huruf","kontrol teks")
  val canvas=nodeTag("studio-canvas")
  val teks=node("Teks TEST, ketuk untuk pengaturan teks, seret untuk geser")
  val papanAwal=batasStabil{canvas.fetchSemanticsNode().boundsInWindow}
  val t0=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  simpan("teks-gestur-awal-"+suffix)
  // Rotate ~45°, zoom ~1.8 around centroid; down #0 stays on text.
  // Begin on the verified text semantics center exactly like the
  // already-passing one-finger regression. Multiple relative events
  // exceed density slop and snap without depending on one jump or
  // subtracting window coordinates to infer an injection origin.
  val v=Offset(80f,0f)
  var c=Offset.Zero
  teks.performTouchInput{
   down(0,center)
   repeat(6){updatePointerBy(0,Offset(-12f,-6f));move()}
  }
  // Pointer still DOWN. Await moved semantics, then allow the
  // settled Compose draw before capturing the live artwork frame.
  // Old drag regression intentionally used this same bound→draw order.
  tungguKondisi(8000){teks.fetchSemanticsNode().boundsInWindow.center.x<t0.center.x-12f}
  val tSatu=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  println("TEXT_FIRST_DRAG $suffix original=$t0 moved=$tSatu")
  check(tSatu.center.x<t0.center.x-12f){"drag satu jari awal tidak bergerak: $t0 -> $tSatu"}
  maju(300);simpan("teks-gestur-satu-awal-"+suffix)
  canvas.performTouchInput{
   // Input state is still down from the first scope. Ask Compose for
   // its true current position on the stationary board before #1.
   val satu=requireNotNull(currentPosition(0))
   c=satu+v/2f
   down(1,satu+v)
   repeat(5){i->
    val langkah=(i+1)/5f
    val sudut=kotlin.math.PI/4*langkah
    val r=40f+(56.57f-40f)*langkah
    val d=Offset((kotlin.math.cos(sudut)*r).toFloat(),(kotlin.math.sin(sudut)*r).toFloat())
    updatePointerTo(0,c-d);updatePointerTo(1,c+d);move()
   }
  }
  // Capture while both pointers are down only after the actual
  // rotated/zoomed bounds become visible and draw has followed.
  tungguKondisi(8000){teks.fetchSemanticsNode().boundsInWindow.height>tSatu.height+10f}
  val tFrame=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  maju(300);simpan("teks-gestur-frame-"+suffix)
  canvas.performTouchInput{
   updatePointerTo(0,c-Offset(51f,51f));updatePointerTo(1,c+Offset(51f,51f));move()
  }
  maju(100)
  val tDua=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  canvas.performTouchInput{
   // Release one pointer, then continue one-finger motion well past snap.
   up(1)
   repeat(3){updatePointerBy(0,Offset(12f,7f));move()}
   up(0)
  }
  tungguKondisi(8000){setupTerakhir?.let{it.gfTeksUkuran>17f&&it.gfTeksRotasi in 35f..55f}==true}
  maju(600)
  val papanGestur=batasStabil{canvas.fetchSemanticsNode().boundsInWindow}
  check(papanGestur==papanAwal){"papan bergeser ketika teks diedit"}
  val t1=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  check(t1.width>t0.width&&t1.height>t0.height){"bbox teks tidak tumbuh/putar: $t0 -> $t1"}
  check(t1.center.x>tDua.center.x+20f){"jari terakhir tidak meneruskan drag: $tDua -> $t1"}
  check(setupTerakhir?.let{it.gfLatarOn&&it.gfBayanganOn&&it.gfBayanganSet&&it.gfTepiOn&&it.gfTimbul}==true){
   "transform mengubah gaya latar/bayangan/tepi teks"}
  simpan("teks-gestur-akhir-"+suffix)
  // Undo/redo is one action for the entire drag + pinch + rotate.
  // Actual previous and next transform must reach the same saved setup.
  val transformAkhir=requireNotNull(setupTerakhir)
  val urungkan=node("Urungkan transformasi teks")
  urungkan.performScrollTo();maju(300);klik("Urungkan transformasi teks")
  tungguKondisi(8000){setupTerakhir?.let{it.gfTeksUkuran==11f&&it.gfTeksRotasi==0f}==true}
  simpan("precision-undo-"+suffix)
  val ulangi=node("Ulangi transformasi teks")
  ulangi.performScrollTo();maju(300);klik("Ulangi transformasi teks")
  tungguKondisi(8000){setupTerakhir==transformAkhir}
  maju(300);simpan("precision-redo-"+suffix)
  fun maskBitmap(bmp:Bitmap,b:androidx.compose.ui.geometry.Rect,nama:String):List<Float>{
    var kiri=bmp.width;var atas=bmp.height;var kanan=-1;var bawah=-1;var jumlah=0
    var sx=0.0;var sy=0.0;var sxy=0.0
    for(y in b.top.toInt().coerceAtLeast(0) until b.bottom.toInt().coerceAtMost(bmp.height)){
     for(x in b.left.toInt().coerceAtLeast(0) until b.right.toInt().coerceAtMost(bmp.width)){
      val px=bmp.getPixel(x,y)
      if(AColor.red(px)>200&&AColor.green(px)<70&&AColor.blue(px)>200){
       kiri=minOf(kiri,x);atas=minOf(atas,y);kanan=maxOf(kanan,x);bawah=maxOf(bawah,y);jumlah++
       val nx=(x-b.left)/b.width;val ny=(y-b.top)/b.height
       sx+=nx;sy+=ny;sxy+=nx*ny
      }
     }
    }
    check(jumlah>40){"mask teks magenta tidak ditemukan: $nama"}
    return listOf((kiri-b.left)/b.width,(atas-b.top)/b.height,
     (kanan-b.left)/b.width,(bawah-b.top)/b.height,
     (sxy/jumlah-(sx/jumlah)*(sy/jumlah)).toFloat())
  }
  fun mask(nama:String,b:androidx.compose.ui.geometry.Rect):List<Float>{
   val bmp=android.graphics.BitmapFactory.decodeFile(File(outDir,nama+".png").absolutePath)
   return try{maskBitmap(bmp,b,nama)}finally{bmp.recycle()}
  }
  val app=RuntimeEnvironment.getApplication()
  val eksporDir=File(app.cacheDir,"ekspor")
  // Robolectric creates a different dataDir for each test but the
  // AndroidX static PathStrategy cache is keyed only by authority.
  // Attach/register the REAL manifest provider for this sandbox, just
  // like Android does in a fresh app process (attachInfo resets cache).
  // Do not replace file_paths, invent an authority or mock URI bytes.
  val authority="${app.packageName}.fileprovider"
  val infoProvider=requireNotNull(app.packageManager.resolveContentProvider(
   authority,android.content.pm.PackageManager.GET_META_DATA))
  check(infoProvider.authority==authority&&!infoProvider.exported&&infoProvider.grantUriPermissions&&
   (infoProvider.metaData?.getInt("android.support.FILE_PROVIDER_PATHS",0)?:0)!=0){
   "FileProvider manifest tidak sesuai konfigurasi produksi: $authority"}
  val providerEkspor=androidx.core.content.FileProvider()
  providerEkspor.attachInfo(app,infoProvider)
  ShadowContentResolver.registerProviderInternal(authority,providerEkspor)
  fun daftarJpeg()=eksporDir.listFiles{file->file.name.endsWith(".jpg")}
   ?.toList().orEmpty()
  fun jpegBaru(sebelum:Set<String>):File{
   val baru=daftarJpeg().filter{it.name !in sebelum}
   check(baru.size==1){"bukan satu JPEG baru: ${baru.map{it.name}}"}
   return baru.single()
  }
  fun uriDanMask(file:File):Triple<Uri,String,List<Float>>{
   val uri=androidx.core.content.FileProvider.getUriForFile(app,authority,file)
   check(uri.scheme=="content"&&uri.authority==authority&&
    uri.pathSegments.firstOrNull()=="ekspor"){"URI ekspor manifest tidak sesuai: $uri"}
   val bytes=requireNotNull(app.contentResolver.openInputStream(uri)).use{it.readBytes()}
   check(bytes.contentEquals(file.readBytes())){"URI tidak menunjuk JPEG sebenarnya"}
   val hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString(""){"%02x".format(it)}
   val info=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
   android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,info)
   check(info.outWidth==4096&&info.outHeight==4096){"JPEG bukan 4096×4096"}
   val opt=android.graphics.BitmapFactory.Options().apply{inSampleSize=4}
   val bmp=requireNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt))
   return try{Triple(uri,hash,maskBitmap(bmp,androidx.compose.ui.geometry.Rect(
    0f,0f,bmp.width.toFloat(),bmp.height.toFloat()),file.name))}finally{bmp.recycle()}
  }
  fun dekatMask(m1:List<Float>,m2:List<Float>,ambang:Float=.025f)=
   m1.take(4).zip(m2.take(4)).all{kotlin.math.abs(it.first-it.second)<ambang}
  val m0=mask("teks-gestur-awal-"+suffix,papanAwal)
  val mSatu=mask("teks-gestur-satu-awal-"+suffix,papanAwal)
  fun pusatMask(m:List<Float>)=Offset((m[0]+m[2])/2f,(m[1]+m[3])/2f)
  // Assert pixel motion follows the measured live node displacement,
  // not an assumed raw finger delta (snapping/slop may modify path).
  val dPiksel=pusatMask(mSatu)-pusatMask(m0)
  val dNode=Offset((tSatu.center.x-t0.center.x)/papanAwal.width,
   (tSatu.center.y-t0.center.y)/papanAwal.height)
  println("TEXT_LIVE_DRAG $suffix raster=(${dPiksel.x},${dPiksel.y}) semantik=(${dNode.x},${dNode.y})")
  check(dPiksel.x<-12f/papanAwal.width&&
   (dPiksel-dNode).getDistance()<.012f&&
   kotlin.math.abs((m0[2]-m0[0])-(mSatu[2]-mSatu[0]))<.01f&&
   kotlin.math.abs((m0[3]-m0[1])-(mSatu[3]-mSatu[1]))<.01f){
   "piksel harus mengikuti gerak satu jari, ukuran tetap: $m0 -> $mSatu; node $dNode"}
  val m1=mask("teks-gestur-akhir-"+suffix,papanGestur)
  check(m1[3]-m1[1]>m0[3]-m0[1]+.04f&&m1[4]>.0005f){
   "piksel teks belum membesar dan berputar: $m0 -> $m1"}
  val mFrame=mask("teks-gestur-frame-"+suffix,papanAwal)
  val pusatFrame=Offset((tFrame.center.x-papanAwal.left)/papanAwal.width,
   (tFrame.center.y-papanAwal.top)/papanAwal.height)
  check(mFrame[3]-mFrame[1]>m0[3]-m0[1]+.015f&&
   (pusatMask(mFrame)-pusatFrame).getDistance()<.025f){
   "teks belum mengikuti jari pada frame tengah: $m0 -> $mFrame; node $pusatFrame"}
  // Scan all four photo regions, including the cell directly under
  // text. Exclude ONLY the two artwork bounds + outline allowance.
  // Comparing just top rows could miss an unintended center/bottom
  // photo crop, the exact gesture-ownership regression at issue.
  val a=android.graphics.BitmapFactory.decodeFile(File(outDir,"teks-gestur-awal-"+suffix+".png").absolutePath)
  val b=android.graphics.BitmapFactory.decodeFile(File(outDir,"teks-gestur-akhir-"+suffix+".png").absolutePath)
  try{
   val beda=IntArray(4);val sampel=IntArray(4)
   val eksklusi=listOf(t0,t1).map{androidx.compose.ui.geometry.Rect(
    it.left-12f,it.top-12f,it.right+12f,it.bottom+12f)}
   for(y in (papanAwal.top+10).toInt() until (papanAwal.bottom-10).toInt() step 3)
    for(x in (papanAwal.left+10).toInt() until (papanAwal.right-10).toInt() step 3){
     if(eksklusi.any{Offset(x.toFloat(),y.toFloat()) in it})continue
     val i=(if(y<papanAwal.center.y)0 else 2)+(if(x<papanAwal.center.x)0 else 1)
     if(a.getPixel(x,y)!=b.getPixel(x,y))beda[i]++
     sampel[i]++}
   for(i in 0..3)check(sampel[i]>100&&beda[i]<=sampel[i]/200){
    "foto sel $i ikut berubah: ${beda[i]} / ${sampel[i]}"}
   println("TEXT_GESTURE_PHOTO_ISOLATION $suffix beda=${beda.toList()} sampel=${sampel.toList()}")
  }finally{a.recycle();b.recycle()}
  val namaAwal=daftarJpeg().map{it.name}.toSet()
  klik("Simpan, ekspor HD 4096")
  for(i in 1..120){if(ada("Edit lagi"))break;Thread.sleep(500);maju(500)}
  tungguAda("Edit lagi","hasil akhir belum tampil")
  maju(1000)
  val final=batasStabil{nodeTag("editorial-preview-image").fetchSemanticsNode().boundsInWindow}
  simpan("teks-gestur-ekspor-"+suffix)
  val m2=mask("teks-gestur-ekspor-"+suffix,final)
  val pertama=uriDanMask(jpegBaru(namaAwal))
  println("TEXT_GESTURE_MASK $suffix awal=$m0 editor=$m1 ekspor=$m2 jpeg=${pertama.third}")
  check(dekatMask(m1,m2,.022f)&&dekatMask(m1,pertama.third)&&
   m2[4]>.0005f&&pertama.third[4]>.0005f&&kotlin.math.abs(m1[4]-m2[4])<.001f){
   "posisi/ukuran/rotasi hasil ekspor berbeda: $m1 vs $m2 vs ${pertama.third}"}
  klik("Edit lagi");tungguEditorSiap(4);bukaFacet("teks")
  // Drag rotated styled text to near upper-left. Guard includes
  // glyph, background, shadow, stroke, and board's rounded clip.
  val papanTepi=batasStabil{canvas.fetchSemanticsNode().boundsInWindow}
  val pusatTepi=batasStabil{teks.fetchSemanticsNode().boundsInWindow}.center
  val sebelumnya=requireNotNull(setupTerakhir)
  canvas.performTouchInput{
   swipe(Offset(pusatTepi.x-papanTepi.left,pusatTepi.y-papanTepi.top),Offset(2f,2f),600)
  }
  tungguKondisi(8000){setupTerakhir?.let{
   it.gfTeksX<.3f&&it.gfTeksY<.3f}==true}
  val dekatTepi=requireNotNull(setupTerakhir)
  check(dekatTepi.gfTeksUkuran==sebelumnya.gfTeksUkuran&&
   dekatTepi.gfTeksRotasi==sebelumnya.gfTeksRotasi&&dekatTepi.gfLatarOn&&
   dekatTepi.gfBayanganOn&&dekatTepi.gfTepiOn&&dekatTepi.gfTimbul)
  // Autosave callback is not visual evidence: native screenshot can
  // still show the previous text position (run 53150474067). Require
  // exactly the new node position first and let its actual draw settle.
  val pusatHarapanTepi=Offset(papanTepi.left+dekatTepi.gfTeksX*papanTepi.width,
   papanTepi.top+dekatTepi.gfTeksY*papanTepi.height)
  tungguKondisi(8000){
   (teks.fetchSemanticsNode().boundsInWindow.center-pusatHarapanTepi).getDistance()<3f}
  val tTepi=batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  println("TEXT_EDGE_RENDER $suffix expected=$pusatHarapanTepi node=${tTepi.center}")
  maju(300);simpan("teks-gestur-tepi-"+suffix)
  val mTepi=mask("teks-gestur-tepi-"+suffix,papanTepi)
  val pusatTepiNormal=Offset(dekatTepi.gfTeksX,dekatTepi.gfTeksY)
  check(mTepi[0]>.015f&&mTepi[1]>.015f&&mTepi[0]<.18f&&mTepi[1]<.18f&&
   (pusatMask(mTepi)-pusatTepiNormal).getDistance()<.02f&&
   kotlin.math.abs((mTepi[2]-mTepi[0])-(m1[2]-m1[0]))<.02f&&
   kotlin.math.abs((mTepi[3]-mTepi[1])-(m1[3]-m1[1]))<.02f&&
   kotlin.math.abs(mTepi[4]-m1[4])<.001f){
   "teks bergaya terpotong/tersangkut saat dekat tepi: $mTepi vs $m1; pusat $pusatTepiNormal"}
  // Re-export actual new JPEG after transform; prove URI/hash and
  // decoded raster changed, not just preview metadata.
  val namaSebelumKedua=daftarJpeg().map{it.name}.toSet()
  klik("Simpan, ekspor HD 4096")
  for(i in 1..120){if(ada("Edit lagi"))break;Thread.sleep(500);maju(500)}
  tungguAda("Edit lagi","hasil akhir kedua belum tampil")
  maju(1000)
  val finalKedua=batasStabil{nodeTag("editorial-preview-image").fetchSemanticsNode().boundsInWindow}
  simpan("teks-gestur-ekspor-tepi-"+suffix)
  val mEksporTepi=mask("teks-gestur-ekspor-tepi-"+suffix,finalKedua)
  val kedua=uriDanMask(jpegBaru(namaSebelumKedua))
  check(pertama.first!=kedua.first&&pertama.second!=kedua.second){
   "URI atau isi JPEG tidak berubah"}
  check(pertama.third[0]-kedua.third[0]>.15f&&pertama.third[1]-kedua.third[1]>.25f&&
   dekatMask(mTepi,kedua.third)&&dekatMask(mTepi,mEksporTepi)){
   "raster kedua basi/terpotong: ${pertama.third} -> ${kedua.third}; editor $mTepi"}
  println("TEXT_GESTURE_REEXPORT $suffix sha1=${pertama.second} sha2=${kedua.second} tepi=$mTepi jpeg=${kedua.third}")
  klik("Edit lagi");tungguEditorSiap(4);bukaFacet("teks")
  val reset=node("Reset posisi teks")
  reset.performScrollTo();maju(300);klikKoordinat("Reset posisi teks")
  tungguKondisi(8000){setupTerakhir?.let{it.gfTeksX==.5f&&it.gfTeksY==.8f&&
   it.gfTeksUkuran==11f&&it.gfTeksRotasi==0f}==true}
  val papanReset=batasStabil{canvas.fetchSemanticsNode().boundsInWindow}
  val pusatReset=Offset(papanReset.left+papanReset.width*.5f,
   papanReset.top+papanReset.height*.8f)
  tungguKondisi(8000){
   (teks.fetchSemanticsNode().boundsInWindow.center-pusatReset).getDistance()<3f}
  batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  maju(300);simpan("teks-gestur-reset-"+suffix)
  val mReset=mask("teks-gestur-reset-"+suffix,papanReset)
  check(dekatMask(m0,mReset,.015f)&&kotlin.math.abs(mReset[4])<.0002f){
   "reset belum mengembalikan piksel posisi/ukuran/rotasi: $m0 -> $mReset"}
  // Double tap text requests focus on the existing text field, not
  // photo Pas/Penuh.
  fun tungguFokusEdit(label:String){
   val input=rule.onNode(hasSetTextAction(),useUnmergedTree=true)
   try{
    tungguKondisi(8000){
     val config=input.fetchSemanticsNode().config
     config.contains(SemanticsProperties.Focused)&&config[SemanticsProperties.Focused]
    }
    input.assertIsFocused()
   }catch(e:Throwable){
    println("TEXT_EDIT_TRACE $suffix $label "+
     org.robolectric.shadows.ShadowLog.getLogsForTag("BWTextEdit").joinToString{it.msg})
    throw e
   }
   println("TEXT_EDIT_TRACE $suffix $label "+
    org.robolectric.shadows.ShadowLog.getLogsForTag("BWTextEdit").joinToString{it.msg})
   simpan("teks-gestur-edit-"+label+"-"+suffix)
  }
  teks.performTouchInput{doubleClick()}
  tungguFokusEdit("dari-teks")
  // User may double-tap from another tool. Do not reflow the board
  // on the first tap or the second physical tap misses the original text.
  bukaFacet("foto")
  tungguKondisi(8000){!ada("Isi teks")}
  batasStabil{teks.fetchSemanticsNode().boundsInWindow}
  teks.performTouchInput{doubleClick()}
  tungguFokusEdit("dari-foto")
  val input=rule.onNode(hasSetTextAction(),useUnmergedTree=true)
  input.performTextReplacement("EDIT")
  tungguKondisi(8000){setupTerakhir?.gfTeks=="EDIT"}
  node("Teks EDIT, ketuk untuk pengaturan teks, seret untuk geser").assertExists()
  simpan("teks-gestur-edit-isi-"+suffix)
 }
 @Test fun teksCubitPutarEksporGelap(){renderGesturTeks(true,"dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun teksCubitPutarEksporTerang(){renderGesturTeks(false,"light")}

 @Test fun alurKembaliDanTrayTerakhir(){
  pasangGaleri(6); bukaGridFoto()
  for(i in 1..6){ klik("Foto $i"); maju(200) }
  // Tray menggulir foto terakhir terlihat, Selesai tidak tertutup.
  tungguTampil("Foto pilihan urutan 6")
  tungguTampil("Selesai memilih 6")
  simpan("64-tray-terakhir-gelap")
  // Ketuk tray terakhir melepas, tray geser ke terakhir baru.
  klikKoordinat("Foto pilihan urutan 6")
  try{tungguKondisi(8000){!ada("Foto pilihan urutan 6")}}
  catch(e:Throwable){check(false){
   "tray tidak melepas\n"+pohonRingkas()}}
  tungguTampil("Foto pilihan urutan 5")
  klik("Foto 6"); maju(400)
  tungguTampil("Foto pilihan urutan 6")
  klik("Selesai memilih")
  tungguEditorSiap(6)
  // Back editor ke galeri dulu, pilihan lama ditandai.
  tekanBack()
  tungguAda("Selesai memilih 6",
   "galeri dari editor tidak menandai pilihan lama")
  tungguTampil("Foto pilihan urutan 6")
  simpan("65-galeri-dari-editor-gelap")
  // Skenario Mas v0.19: galeri dari editor lalu keluar langsung
  // ke Laporan, tidak loop balik editor.
  tekanBack()
  try{tungguKondisi(8000){keluar}}
  catch(e:Throwable){check(false){
   "galeri dari editor loop balik editor\n"+pohonRingkas()}} }

 @Test fun xKeluarLangsungDanKonfirmasi(){
  pasangGaleri(4); bukaGridFoto(); pilihDanSelesai(4)
  // Chevron editor digabung X: tanpa edit kotor langsung
  // ke galeri, chevron galeri langsung keluar Grid Foto.
  klikKoordinat("Kembali ke Pilih Foto")
  maju(400)
  if(ada("Buang"))klik("Buang")
  tungguAda("Keluar Grid Foto ke Laporan",
   "chevron editor tidak ke galeri")
  klikKoordinat("Keluar Grid Foto ke Laporan")
  try{tungguKondisi(8000){keluar}}
  catch(e:Throwable){check(false){
   "chevron galeri tidak keluar\n"+pohonRingkas()}} }

 @Test fun galeriAwalBackKeluar(){
  pasangGaleri(4); bukaGridFoto()
  tungguAda("Keluar Grid Foto ke Laporan","galeri awal tidak tampil")
  tekanBack()
  try{tungguKondisi(8000){keluar}}
  catch(e:Throwable){check(false){
   "back galeri awal tidak keluar Grid Foto\n"+pohonRingkas()}} }

 @Test fun sheetFotoResetPolaSudut(){
  pasangGaleri(8)
  bukaGridFoto(Pengaturan(gfPetunjukSembunyi=true,gfGap=16))
  pilihDanSelesai(8)
  bukaSheetTataFoto()
  bukaFacet("foto")
  simpan("175-sheet-foto-seg-gelap")
  tungguAda("Reset transformasi foto terpilih",
   "reset transformasi tidak ada di subtab Foto")
  klik("Putar Kanan")
  klik("Reset transformasi foto terpilih")
  // Thumbnail Acuan ada di subtab Pola, bukan Foto:
  // berpindah seg dulu sebelum menunggunya (CI 163
  // tungguAda timeout karena Acuan tidak terkomposisi
  // selama subtab Foto aktif).
  bukaFacet("pola")
  tungguAda("Acuan 8 Foto","thumbnail Acuan 8 tidak ada")
  klik("Acuan 8 Foto"); maju(600)
  check(setupTerakhir==null||setupTerakhir?.gfGap==16){
   "Acuan 8 mereset gap diam-diam: ${setupTerakhir?.gfGap}"}
  bukaFacet("pola")
  simpan("66-subtab-pola-gelap")
  bukaFacet("sudut")
  tungguAda("Warna latar papan","subtab Sudut tidak terbuka")
  simpan("67-subtab-sudut-bulat-gelap") }

 /** Lepas komposisi lama dan beri waktu simpan draft
  * onDispose (IO asinkron) selesai SEBELUM seed prefs
  * ditulis: tanpa ini tulisan IO lama bisa menimpa seed
  * sesudah commit dan komposisi baru membaca draft lama,
  * membuat tes video/panel gagal berulang tidak tentu. */
 private fun lepasKomposisi(){
  // Kosongkan isi host tunggal, bukan setContent kedua.
  if(hostTerpasang){ isiLayar=null; rule.waitForIdle()
   maju(300) }
  Thread.sleep(300); maju(100) }
 private fun laporan(gelap:Boolean){
  lepasKomposisi()
  val e=RuntimeEnvironment.getApplication()
   .getSharedPreferences("ballerworks",0).edit()
  listOf("draftNilai","draftAkhirPekan","draftTanggal",
   "draftTanggalManual","draftMesin","draftShift",
   "draftCaseSig","mesinTerakhir").forEach{e.remove(it)}
  e.commit()
  // Kunci sesi baru: isi host diganti dengan key baru,
  // identitas sama mempertahankan remember draft lama
  // tidak pernah dimuat (harness, bukan aplikasi).
  val sesi=++seedSesi
  pasangIsi{key(sesi){TemaBallerWorks(gelap){
   LatarSkyGlass(gelap,Modifier.fillMaxSize()){
    LaporanScreen(gelap)}}}}; maju(1500) }

 /** Rincian modal TalkBack: judulnya paneTitle + heading Text,
  * bukan contentDescription, jadi ada("Rincian Laporan") yang
  * hanya mencari contentDescription tidak akan pernah cocok.
  * Buktikan paneTitle persis, heading tampil, tombol Tutup ada,
  * dan semantik latar (Lihat Rincian) dibersihkan selama modal. */
 private fun cekRincianTerbuka(){
  // Latar dibersihkan clearAndSetSemantics hanya di pohon
  // merged; ada() unmerged tetap menemukan "Lihat Rincian"
  // walau TalkBack tidak bisa menjangkaunya (baris 325).
  try{tungguKondisi(8000){rule.onAllNodes(
   SemanticsMatcher.expectValue(
    SemanticsProperties.PaneTitle,"Rincian Laporan"))
   .fetchSemanticsNodes().isNotEmpty()}}
  catch(e:Throwable){check(false){
   "paneTitle Rincian Laporan tidak ada"}}
  rule.onNodeWithText("Rincian Laporan").assertIsDisplayed()
  tungguAdaMerged("Tutup Rincian","Tutup Rincian tidak ada")
  try{tungguKondisi(8000){!adaMerged("Lihat Rincian")}}
  catch(e:Throwable){check(false){
   "semantik latar tidak dibersihkan saat Rincian modal"}} }

 @Test fun laporanKartuGelapRincian(){
  laporan(true); simpan("70-laporan-kartu-gelap")
  klik("Lihat Rincian"); maju(900)
  cekRincianTerbuka()
  simpan("71-rincian-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun laporanKartuTerangRincian(){
  laporan(false); simpan("72-laporan-kartu-terang")
  klik("Lihat Rincian"); maju(900)
  cekRincianTerbuka()
  simpan("73-rincian-terang") }

 /** Current approved report shows the status with its numeric delta.
  * Golden seed still requires +115, the out-of-tolerance status and
  * complete accessibility description in both themes. */
 private fun cekRincianFlexlinkLuar(){
  klik("Lihat Rincian"); maju(900)
  cekRincianTerbuka()
  tungguTagTampil("rincian-flexlink",
   "angka Flexlink Rincian tidak tampil")
  nodeTag("rincian-flexlink").assertTextEquals("Periksa +115").assertIsDisplayed()
  tungguAdaMerged("Flexlink di luar toleransi. "+
   "Periksa +115 Pres dari Counter Flexlink",
   "deskripsi TalkBack Flexlink luar toleransi tidak ada")
  check(rule.onAllNodesWithText("Cocok",
   substring=true).fetchSemanticsNodes().isEmpty()){
   "status Cocok salah tampil di luar toleransi"}
  check(rule.onAllNodesWithText("Belum diperiksa",
   substring=true).fetchSemanticsNodes().isEmpty()){
   "status belum diperiksa salah tampil"}
 }

 @Test fun laporanRincianFlexlinkLuarGelap(){
  laporanSeed(true,"8|7|14|29|9|9||28000||",null)
  cekRincianFlexlinkLuar()
  simpan("71b-rincian-flexlink-luar-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun laporanRincianFlexlinkLuarTerang(){
  laporanSeed(false,"8|7|14|29|9|9||28000||",null)
  cekRincianFlexlinkLuar()
  simpan("73b-rincian-flexlink-luar-terang") }

 @Test fun laporanAkhirPekanFrameGerak(){
  // Render preview v0.28 keadaan terisi angka sama
  // preview Opsi C dan screenshot HP Mas supaya
  // penilaian kedekatan adil: Sisa 33/2/33 Total
  // 22/53/23 Counter Printing 379 Flexlink 28.900.
  laporanSeed(true,"33|2|33|22|53|23|379|28900||",null)
  simpan("85-laporan-aurora-gelap")
  klikFrame("Akhir Pekan"); maju(90); simpan("86-akhir-pekan-frame-awal")
  maju(120); simpan("87-akhir-pekan-frame-tengah")
  maju(500); simpan("88-akhir-pekan-nyala-gelap")
  tungguAda("Bal Aktual","blok Aktual tidak tampil")
  // Rincian Akhir Pekan: sisa akhir Bal/Pres dari Aktual dan
  // Netto Pack dari Netto Pres tampil termasuk aktual.
  klik("Lihat Rincian"); maju(900); cekRincianTerbuka()
  check(rule.onAllNodesWithText("289.300")
   .fetchSemanticsNodes().isNotEmpty()){
   "Netto Pack Rincian Akhir Pekan bukan 289.300"}
  simpan("174-rincian-akhir-pekan-gelap")
  klik("Tutup Rincian"); maju(900)
  klikFrame("Akhir Pekan"); maju(120); simpan("89-akhir-pekan-mati-frame")
  maju(600); simpan("90-akhir-pekan-mati-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun gridEditorSheetTrayTerang(){
  pasangGaleri(6); bukaGridFoto(gelap=false)
  for(i in 1..6){ klik("Foto $i"); maju(200) }
  tungguTampil("Foto pilihan urutan 6")
  tungguTampil("Selesai memilih 6")
  simpan("74-tray-terakhir-terang")
  klik("Selesai memilih")
  tungguEditorSiap(6)
  simpan("75-grid-editor-terang")
  bukaSheetTataFoto()
  bukaFacet("foto")
  simpan("76-sheet-tata-terang")
  bukaFacet("pola")
  simpan("77-subtab-pola-terang")
  bukaFacet("jarak")
  simpan("78-subtab-jarak-terang")
  bukaFacet("sudut")
  simpan("79-subtab-sudut-terang")
  bukaFacet("teks")
  tungguAda("Warna huruf","panel Teks terang gagal")
  simpan("80-sheet-teks-terang") }

 @Test fun gridEditorSimpanGelap(){
  pasangGaleri(6); bukaGridFoto(); pilihDanSelesai(6)
  simpan("81-grid-editor-gelap")
  klik("Simpan, ekspor HD 4096")
  for(i in 1..120){ if(ada("Edit lagi")) break
   Thread.sleep(500); maju(500) }
  tungguAda("Edit lagi","preview sesudah SIMPAN gagal")
  maju(1000); simpan("82-sesudah-simpan-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-night-xhdpi",
  fontScale=2.0f)
 fun fontBesarGelap(){
  pasangGaleri(4); bukaGridFoto()
  simpan("83-pilih-foto-font-besar-gelap")
  pilihDanSelesai(4)
  bukaSheetTataFoto()
  simpan("84-sheet-font-besar-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-night-xhdpi",
  fontScale=2.0f)
 fun laporanFontBesarGelap(){
  laporan(true); simpan("91-laporan-font-besar-gelap")
  klik("Akhir Pekan"); maju(700)
  simpan("92-laporan-font-besar-akhir-pekan") }

 @Test @Config(qualifiers="w360dp-h640dp-night-xhdpi")
 fun laporanLayarPendekGelap(){
  laporan(true); simpan("93-laporan-layar-pendek-gelap")
  klik("Akhir Pekan"); maju(700)
  simpan("94-laporan-pendek-akhir-pekan") }

 @Test @Config(qualifiers="w360dp-h640dp-notnight-xhdpi")
 fun laporanLayarPendekTerang(){
  laporan(false); simpan("95-laporan-layar-pendek-terang") }

 @Test fun dialogResetWaGridFoto(){
  // Bukti render dialog (audit CI 152 belum ada):
  // Reset dan Kirim WA Laporan, Petunjuk Gestur Grid Foto.
  laporanSeed(true,"33|2|33|22|53|23|379|28900||",null)
  klik("Reset"); maju(700)
  simpan("162-dialog-reset-gelap")
  klik("Batal"); maju(700)
  klik("Kirim ke WA"); maju(700)
  simpan("163-dialog-wa-gelap")
  klik("Batal"); maju(700)
  pasangGaleri(4)
  bukaGridFoto(Pengaturan(gfPetunjukSembunyi=false))
  pilihDanSelesai(4); maju(700)
  tungguTeks("Petunjuk Gestur","dialog Petunjuk tidak terbuka")
  simpan("164-dialog-petunjuk-gridfoto",true) }


 /** Klik teks persis (tombol AlertDialog Material tidak
  * punya contentDescription, hanya teks). Aksi semantik
  * pada node merged (tombolnya), bukan performClick
  * koordinat: dialog adalah jendela/root kedua sehingga
  * sentuh koordinat bisa mendarat di jendela utama di
  * bawahnya dan tombol dialog tidak pernah terpicu
  * (CI 156 dialogTanggalHapusBuangGelap gagal tungguTeks
  * baris 191). Node terakhir = jendela dialog. */
 private fun klikTeksPersis(teks:String){
  tungguTeks(teks,"teks tidak tampil")
  maju(700)
  val semua=rule.onAllNodesWithText(teks)
  semua[semua.fetchSemanticsNodes().lastIndex]
   .performSemanticsAction(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)
  maju(600) }
 /** Klik semantik node contentDescription yang sah berada
  * di luar viewport sheet (Hapus Semua dan Putar Kanan di
  * bawah lipatan scroll Sheet Tata): performClick
  * koordinat pusatnya di luar jendela/sheet sehingga
  * handler tidak terpicu dan dialog tidak terbuka. */
 private fun klikSemantik(desc:String){
  tungguKondisi(8000){ada(desc)&&node(desc)
   .fetchSemanticsNode().config.contains(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)}
  maju(700)
  node(desc).performSemanticsAction(
   androidx.compose.ui.semantics.SemanticsActions.OnClick)
  maju(600) }
 /** Klik node contentDescription substring ke-idx (band
  * tanggal/mesin/shift sama-sama "ketuk untuk mengubah",
  * tanggal selalu pertama). */
 private fun klikDescIndeks(desc:String,idx:Int){
  tungguKondisi(8000){rule
   .onAllNodesWithContentDescription(desc,substring=true,
    useUnmergedTree=true).fetchSemanticsNodes().size>idx}
  maju(700)
  rule.onAllNodesWithContentDescription(desc,substring=true,
   useUnmergedTree=true)[idx].performClick(); maju(600) }

 @Test fun dialogTanggalHapusBuangGelap(){
  // Bukti render sisa audit: dialog tanggal Laporan,
  // Hapus Semua dan Buang Edit Grid Foto.
  laporan(true)
  klikDescIndeks("ketuk untuk mengubah",0)
  tungguAda("Pilih tanggal","band tanggal tidak terbuka")
  klik("Pilih tanggal"); maju(700)
  tungguAda("Bulan berikutnya","dialog tanggal tidak terbuka")
  simpan("165-dialog-tanggal-gelap")
  klik("Batal"); maju(700)
  pasangGaleri(4); bukaGridFoto(); pilihDanSelesai(4)
  bukaSheetTataFoto()
  // Hapus Semua dan Putar Kanan hanya terkomposisi di
  // subtab Foto (bawaan sheet Pola): berpindah seg dulu
  // (CI 163 klikSemantik timeout menunggu node yang
  // tidak ada di subtab Pola).
  bukaFacet("foto")
  klikSemantik("Hapus semua foto")
  tungguTeks("Hapus semua foto?","dialog Hapus Semua tidak terbuka")
  simpan("166-dialog-hapus-semua-gelap",true)
  klikTeksPersis("Batal")
  tungguKondisi(8000){rule.onAllNodesWithText(
   "Hapus semua foto?",useUnmergedTree=true)
   .fetchSemanticsNodes().isEmpty()}
  // Edit kotor lalu chevron: konfirmasi Buang Edit.
  // Fixed ribbon has no close-sheet action; header remains directly reachable.
  klikSemantik("Putar Kanan")
  tungguAda("Kembali ke Pilih Foto","chevron editor tidak tampil")
  klikKoordinat("Kembali ke Pilih Foto"); maju(700)
  tungguTeks("Buang edit?","dialog Buang Edit tidak terbuka")
  simpan("167-dialog-buang-edit-gelap",true)
  klikTeksPersis("Tetap Edit") }

 @Test @Config(qualifiers="w320dp-h640dp-night-xhdpi")
 fun lebar320Gelap(){
  // Bukti lebar sempit 320dp: Beranda dan Grid Foto.
  laporan(true); simpan("168-beranda-320-gelap")
  pasangGaleri(6); bukaGridFoto(); pilihDanSelesai(6)
  simpan("169-gridfoto-320-gelap")
  bukaSheetTataFoto()
  simpan("170-sheet-tata-320-gelap") }

 @Test @Config(qualifiers="w320dp-h640dp-notnight-xhdpi")
 fun lebar320Terang(){
  laporan(false); simpan("171-beranda-320-terang")
  pasangGaleri(6); bukaGridFoto(gelap=false)
  pilihDanSelesai(6)
  simpan("172-gridfoto-320-terang") }

 @Test @Config(qualifiers="w320dp-h550dp-night-xhdpi")
 fun polishCompactTextDark(){polishCompactText(true,"dark")}
 @Test @Config(qualifiers="w320dp-h550dp-notnight-xhdpi")
 fun polishCompactTextLight(){polishCompactText(false,"light")}
 private fun polishCompactText(gelap:Boolean,suffix:String){
  pasangGaleri(4);bukaGridFoto(gelap=gelap);pilihDanSelesai(4)
  bukaFacet("teks");maju(900)
  val board=batasStabil{nodeTag("studio-canvas").fetchSemanticsNode().boundsInWindow}
  val deck=batasStabil{nodeTag("studio-panel").fetchSemanticsNode().boundsInWindow}
  // 2x density: at least 100dp of real square editing surface even
  // with the largest preferred text deck on this short viewport.
  check(board.width>=200f&&board.height>=200f){"Canvas too small: $board"}
  check(board.bottom<=deck.top+1f){"Canvas overlapped by controls: $board $deck"}
  node("Isi teks").assertIsDisplayed()
  simpan("polish-compact-text-"+suffix)
  nodeTag("facet-controls").performTouchInput{swipeUp()};maju(750)
  check(nodeTag("studio-canvas").fetchSemanticsNode().boundsInWindow==board)
  simpan("polish-compact-text-scroll-"+suffix)
 }
 @Test fun laporanNumpadTerbuka(){
  laporan(true)
  klik("Case Sisa Awal"); maju(700)
  tungguAda("Angka 1","numpad tidak terbuka")
  // Kartu Hasil tetap dapat dijangkau tanpa menutup numpad.
  nodeTag("viewport-laporan").performSemanticsAction(
   androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,10000f)}
  maju(900)
  // Kartu Hasil tidak terpotong kepala numpad: split
  // Counter Case dan Netto Pres di dalam kartu berakhir
  // di atas tepi atas numpad, dan pesan penjelas tetap
  // tampil (render CI 157 kartu terpotong di tengah).
  val atasNumpad=rule.onNodeWithTag("numpad-laporan")
   .fetchSemanticsNode().boundsInWindow.top
  listOf("Counter Case: kosong","Netto Pres: kosong")
   .forEach{label->
    val bawahSplit=rule.onNodeWithContentDescription(label)
     .fetchSemanticsNode().boundsInWindow.bottom
    check(bawahSplit<=atasNumpad){
     "$label terpotong numpad: bawah=$bawahSplit "+
      "atasNumpad=$atasNumpad"}}
  rule.onNodeWithText(
   "Isi Sisa Awal dan Total Hasil dulu. Angka 0 boleh.")
   .assertIsDisplayed()
  simpan("96-laporan-numpad-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun laporanNumpadTerang(){
  laporan(false)
  klik("Case Sisa Awal"); maju(700)
  tungguAda("Angka 1","numpad terang tidak terbuka")
  simpan("173-laporan-numpad-terang") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun laporanAkhirPekanFrameTerang(){
  laporanSeed(false,"33|2|33|22|53|23|379|28900||",null)
  simpan("97-laporan-aurora-soft-terang")
  klikFrame("Akhir Pekan"); maju(90)
  simpan("98-akhir-pekan-terang-frame-awal")
  maju(120); simpan("99-akhir-pekan-terang-frame-tengah")
  maju(600); simpan("100-akhir-pekan-terang-nyala") }

 private fun bukaAppPanelPengaturan(awalan:String){
  pasangApp()
  maju(3200); tungguSplashSelesai()
  simpan("$awalan-app-splash-selesai")
  klikHeader()
  tungguPanel("Pengaturan — buka Pengaturan",
   "panel tidak terbuka")
  simpan("$awalan-panel")
  maju(700); ketukNode(nodeTag("panel-pengaturan")); maju(900)
  tungguAda("Tema Gelap","Pengaturan tidak terbuka")
  simpan("$awalan-pengaturan") }

 @Test @Config(qualifiers="w393dp-h640dp-night-xhdpi",
  fontScale=2.0f)
 fun appPanelPengaturanFontBesarPendekGelap(){
  bukaAppPanelPengaturan("101") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun appPanelPengaturanTerang(){
  bukaAppPanelPengaturan("104") }

 /** Seed draft persis keadaan video Mas lalu buka Laporan. */
 private fun laporanSeed(gelap:Boolean,nilai:String,
  caseSig:String?){
  lepasKomposisi()
  val e=RuntimeEnvironment.getApplication()
   .getSharedPreferences("ballerworks",0).edit()
  e.clear()
  e.putString("draftNilai",nilai)
  e.putString("draftMesin","LPM3")
  if(caseSig!=null)e.putString("draftCaseSig",caseSig)
  e.commit()
  // Kunci sesi baru: isi host diganti dengan key baru,
  // identitas sama mempertahankan remember draft lama
  // tidak pernah dimuat (harness, bukan aplikasi).
  val sesi=++seedSesi
  pasangIsi{key(sesi){TemaBallerWorks(gelap){
   LatarSkyGlass(gelap,Modifier.fillMaxSize()){
    LaporanScreen(gelap)}}}}; maju(1500) }

 @Test fun keadaanVideoCaseBedaDanGalatCounter(){
  // Keadaan A video: Counter Printing sah sangat besar dan
  // Case diubah manual sesudah tanda tangan diterapkan.
  // Peringatan ringkas satu baris tanpa chip dan pil
  // Flexlink satu baris, angka Hasil di atas numpad.
  laporanSeed(true,"0|0|0|29|0|0|999999|0||","999999|0")
  // Urutan sentuh terbukti per keadaan: sel stabil -> ketuk
  // koordinat -> numpad tampil (ketukan mendarat) -> status
  // Flexlink tag tampil dengan teks persis rumus.
  klikKoordinatTag("sel-printing")
  tungguTagTampil("numpad-laporan",
   "numpad tidak terbuka sesudah ketuk Counter Printing")
  tungguTagAda("peringatan-case-beda",
   "peringatan Case beda ringkas tidak tampil")
  // Teks persis dari rumus terkunci: Flexlink terisi 0
  // sehingga Palet dari Flexlink, bukan Counter Printing:
  // max(0,round((0+0-29x80)/2400))=0 dan netto tampil
  // 29x80=2.320 dan selisih +2.320. Ekspektasi lama
  // +80.001.520 salah hitung karena memakai palet dari
  // Counter Printing walau Flexlink terisi (bukti log
  // run 48708524827 terbaca +2.320). Node dibuktikan lewat
  // testTag stabil, bukan pencarian teks yang bisa hilang
  // dari pohon saat semantik latar dibersihkan.
  tungguTagAda("status-flexlink",
   "Flexlink ringkas satu baris tidak tampil")
  try{tungguKondisi(8000){
   try{nodeTag("status-flexlink")
    .assertTextEquals("Periksa +2.320 Pres");true}
   catch(e:Throwable){false}}}
  catch(e:Throwable){check(false){
   "teks Flexlink bukan Periksa +2.320 Pres: "+
   (try{nodeTag("status-flexlink").fetchSemanticsNode()
     .config[SemanticsProperties.Text]
     .joinToString{it.text}}catch(e:Throwable){"<tanpa teks>"})+
    "\n"+pohonRingkas()}}
  tungguAda("Flexlink perlu diperiksa",
   "deskripsi Flexlink tidak tampil")
  simpan("107-video-case-beda-gelap")
  // Sentuh peringatan: detail lengkap hanya di dialog.
  // Sentuhan koordinat nyata seperti Mas, bukan aksi
  // semantik: run 48710478757 performClick tidak membuka
  // detail. Gulir hanya bila peringatan di luar root.
  maju(700)
  println("DETAIL_TAP_SEBELUM bounds="+
   nodeTag("peringatan-case-beda").fetchSemanticsNode()
    .boundsInWindow+" numpad="+adaTag("numpad-laporan"))
  klikTagSesudahGulirBilaPerlu(
   "peringatan-case-beda",semantikBilaTergulir=true)
  maju(700)
  println("DETAIL_TAP_SESUDAH numpad="+
   adaTag("numpad-laporan")+" detail="+
   rule.onAllNodesWithText("Biarkan hanya bila",
    substring=true,useUnmergedTree=true)
    .fetchSemanticsNodes().isNotEmpty())
  try{tungguKondisi(8000){rule.onAllNodesWithText(
   "Biarkan hanya bila",substring=true,useUnmergedTree=true)
   .fetchSemanticsNodes().isNotEmpty()}}
  catch(e:Throwable){check(false){
   "detail Case beda tidak tampil sesudah disentuh\n"+
    pohonRingkas()}}
  simpan("108-video-case-beda-detail")
  klik("Tutup detail peringatan"); maju(700)
  // Keadaan B: satu digit lagi membuat Counter Printing
  // terlalu besar. Galat ringkas satu baris dan pesan
  // Tidak valid ringkas, detail lengkap di Rincian.
  laporanSeed(true,"0|0|0|29|0|0|9999999|0||",null)
  klikKoordinatTag("sel-printing")
  tungguTagTampil("numpad-laporan",
   "numpad tidak terbuka pada galat Counter")
  tungguAda("Galat: Terlalu besar",
   "galat Counter Printing ringkas tidak tampil")
  tungguAda("Tidak valid: Counter Printing tidak valid",
   "pesan Tidak valid ringkas tidak tampil")
  simpan("109-video-galat-counter-gelap") }

 @Test fun panelSentuhKoordinatBerulangNumpadGridFoto(){
  pasangGaleri(4)
  pasangApp()
  maju(3200); tungguSplashSelesai()
  // Sentuhan pertama koordinat nyata pada tulisan BallerWorks.
  klikHeader()
  tungguPanel("Pengaturan — buka Pengaturan",
   "panel tidak terbuka pada sentuhan pertama")
  simpan("110-panel-sentuh-pertama")
  // Frame gerak panel v0.21: buka penuh di atas, tengah
  // menutup blur/gelap ikut berkurang, tutup normal.
  tekanBack(); maju(140)
  simpan("114-panel-tengah-menutup")
  maju(700); simpan("115-panel-sudah-tutup")
  tungguPanelTertutup()
  klikHeader()
  tungguPanel("Grid Foto — buka Grid Foto",
   "panel tidak terbuka pada sentuhan berulang")
  tekanBack(); tungguPanelTertutup()
  // Sesudah numpad: buka kolom, ketik, lalu sentuh header.
  klikKoordinatTag("sel-sisaCase")
  tungguTagTampil("numpad-laporan","numpad tidak terbuka")
  klik("Angka 1"); maju(400)
  klikHeader()
  tungguPanel("Pengaturan — buka Pengaturan",
   "panel tidak terbuka sesudah numpad")
  simpan("111-panel-sesudah-numpad")
  // Ke Grid Foto lalu kembali, header tetap membuka panel.
  maju(700); ketukNode(nodeTag("panel-grid-foto"))
  tungguTagHilang("panel-menu","panel tidak tertutup ke Grid Foto")
  tungguAda("Keluar Grid Foto ke Laporan","galeri Grid Foto tidak tampil")
  tekanBack()
  tungguTagTampil("header-ballerworks",
   "header tidak kembali sesudah Grid Foto")
  klikHeader()
  tungguPanel("Pengaturan — buka Pengaturan",
   "panel tidak terbuka sesudah Grid Foto")
  simpan("112-panel-sesudah-gridfoto")
  // Pintasan kedua (onNewIntent): permintaanPintasan naik dan
  // state panel/layar dibuat baru. Callback lama tanpa kunci
  // menulis state yatim dan panel tidak pernah terbuka;
  // regresi akar bug Mas 2026-12-11.
  // Pintasan kedua pada komposisi yang sama: hanya state
  // permintaanPintasan berubah, seperti onNewIntent.
  pasangApp(2)
  maju(3200); tungguSplashSelesai()
  klikHeader()
  tungguPanel("Pengaturan — buka Pengaturan",
   "panel tidak terbuka sesudah pintasan kedua")
  simpan("113-panel-pintasan-kedua") }

 // Bukti celah render v0.239 S01: slider Jarak maksimum
 // tema Terang belum ada rendernya. gfGap=16 adalah ujung
 // maksimum rentang 0..16 slider Jarak subtab Pola.
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun sliderMaksimumTerang(){
  pasangGaleri(8)
  bukaGridFoto(Pengaturan(gfPetunjukSembunyi=true,gfGap=16),
   gelap=false)
  pilihDanSelesai(8)
  bukaSheetTataFoto()
  tungguTampil("Jarak antar foto")
  check(setupTerakhir==null||setupTerakhir?.gfGap==16){
   "gap maksimum berubah sebelum render: ${setupTerakhir?.gfGap}"}
  simpan("116-slider-maksimum-terang") }

 // Bukti celah render v0.239 S11: panel folder dibuka
 // belum ada rendernya. Panel dibuka dari pemilih folder
 // galeri dan daftar album serta bidang cari wajib tampil.
 @Test fun panelFolderDibuka(){
  pasangGaleri(6); bukaGridFoto()
  tungguAda("Pilih folder","pemilih folder tidak tampil")
  klikKoordinat("Pilih folder")
  tungguTeks("Folder","judul panel folder tidak tampil")
  tungguAda("Cari folder","bidang cari folder tidak tampil")
  tungguAda("Folder Kamera","daftar folder Kamera tidak tampil")
  maju(700)
  simpan("117-panel-folder-dibuka-gelap") }

 /** Numpad owns only its keys. Original result card lives in the
  * very same scroll viewport, not a second summary. */
 private fun cekAdaptiveNumpad(suffix:String,angkaCase:String){
  tungguTagTampil("kartu-tombol-numpad","numpad tidak tampil")
  tungguTagAda("kartu-hasil-produksi","kartu asli hilang saat numpad")
  check(!adaTag("kartu-ringkasan-numpad")&&!adaTag("ringkasan-numpad")){
   "Ringkasan duplikat masih terpasang"}
  val viewport=nodeTag("viewport-laporan").fetchSemanticsNode().boundsInWindow
  val keypad=nodeTag("kartu-tombol-numpad").fetchSemanticsNode().boundsInWindow
  val fokus=nodeTag("sel-sisaCase").fetchSemanticsNode().boundsInWindow
  check(fokus.height>0f&&fokus.top>=viewport.top&&fokus.bottom<=viewport.bottom){
   "Sel aktif di luar viewport: $fokus vs $viewport"}
  check(keypad.top-viewport.bottom>=24f){"viewport dan numpad menempel"}
  val header=nodeTag("header-ballerworks").fetchSemanticsNode().boundsInWindow
  simpan("glass-numpad-"+suffix)
  nodeTag("viewport-laporan").performSemanticsAction(
   androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,10000f)}
  maju(900)
  tungguTagTampil("kartu-hasil-produksi","hasil asli tidak terjangkau lewat gulir")
  val kartu=nodeTag("kartu-hasil-produksi").fetchSemanticsNode().boundsInWindow
  val case=nodeTag("hero-counter-case").fetchSemanticsNode().boundsInWindow
  val netto=nodeTag("hero-netto-pres").fetchSemanticsNode().boundsInWindow
  check(kartu.height>0&&kartu.top>=viewport.top&&kartu.bottom<=viewport.bottom){
   "Kartu tidak utuh setelah gulir: $kartu vs $viewport"}
  check(case.height>0&&netto.height>0&&case.bottom<=kartu.bottom&&netto.bottom<=kartu.bottom)
  rule.onNodeWithContentDescription("Counter Case: "+angkaCase).assertIsDisplayed()
  rule.onNodeWithContentDescription("Netto Pres: 28.930").assertIsDisplayed()
  check(nodeTag("header-ballerworks").fetchSemanticsNode().boundsInWindow==header){
   "Header ikut bergulir saat numpad"}
  check(nodeTag("kartu-tombol-numpad").fetchSemanticsNode().boundsInWindow==keypad){
   "Numpad ikut bergulir"}
  simpan("glass-numpad-scroll-"+suffix)
  // Panah ke field berikutnya harus mengembalikan fokus tanpa
  // menarik layar saat pengguna sekadar menggulir hasil.
  klik("Pindah ke kolom berikutnya"); maju(900)
  val fokusBerikut=nodeTag("sel-sisaBal").fetchSemanticsNode().boundsInWindow
  check(fokusBerikut.height>0f&&fokusBerikut.top>=viewport.top&&fokusBerikut.bottom<=viewport.bottom){
   "Fokus berikutnya tertutup: $fokusBerikut"}
  simpan("glass-numpad-focus-next-"+suffix)
 }
 private fun renderGlassReport(gelap:Boolean,suffix:String){
  laporanSeed(gelap,"33|2|33|22|53|23|379|28900||",null)
  simpan("glass-home-"+suffix)
  klik("Lihat Rincian"); maju(900); cekRincianTerbuka()
  simpan("glass-rincian-"+suffix)
  klik("Tutup Rincian"); maju(900)
  klik("Case Sisa Awal"); maju(900)
  cekAdaptiveNumpad(suffix,"349")
  // Dispatch Back on the UI thread and wait for the actual exit
  // invariant, not a fixed delay from a test-thread state write.
  rule.runOnIdle{rule.activity.onBackPressedDispatcher.onBackPressed()}
  maju(800)
  tungguTagHilang("kartu-tombol-numpad","numpad gagal menutup")
  tungguAda("Kirim ke WA","dock tidak kembali sesudah Back")
  simpan("glass-numpad-closed-"+suffix)
  klik("Akhir Pekan"); maju(900)
  simpan("glass-weekend-"+suffix)
  klik("Case Sisa Awal"); maju(900)
  cekAdaptiveNumpad("weekend-"+suffix,"348")
 }
 @Test fun glassReportDark(){renderGlassReport(true,"dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun glassReportLight(){renderGlassReport(false,"light")}
 private fun renderGlassEditor(gelap:Boolean,suffix:String){
  pasangGaleri(6); bukaGridFoto(gelap=gelap)
  tungguAda("Foto 1","galeri tidak tampil"); simpan("glass-gallery-"+suffix)
  for(i in 1..6){klik("Foto $i"); maju(200)}
  simpan("glass-gallery-selected-"+suffix)
  klik("Selesai memilih"); tungguEditorSiap(6)
  for(tab in listOf("foto","pola","jarak","sudut","teks")){
   val n=nodeTag("facet-tool-"+tab)
   n.assertIsDisplayed()
   ketukNode(n); maju(900)
   simpan("glass-editor-"+tab+"-"+suffix)
  }
  klik("Simpan, ekspor HD 4096")
  for(i in 1..120){if(ada("Edit lagi"))break;Thread.sleep(500);maju(500)}
  tungguAda("Edit lagi","hasil akhir tidak tampil")
  simpan("glass-final-"+suffix)
 }
 @Test fun glassEditorDark(){renderGlassEditor(true,"dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun glassEditorLight(){renderGlassEditor(false,"light")}
 @Test @Config(qualifiers="w320dp-h640dp-night-xhdpi")
 fun glassCompactDark(){renderGlassReport(true,"compact-dark")}
 @Test @Config(qualifiers="w320dp-h640dp-notnight-xhdpi")
 fun glassCompactLight(){renderGlassReport(false,"compact-light")}
 @Test @Config(qualifiers="w360dp-h780dp-night-xhdpi")
 fun glassAdaptive360Dark(){renderGlassReport(true,"360-dark")}
 @Test @Config(qualifiers="w360dp-h780dp-notnight-xhdpi")
 fun glassAdaptive360Light(){renderGlassReport(false,"360-light")}
 @Test @Config(qualifiers="w320dp-h640dp-night-xhdpi",fontScale=2.0f)
 fun glassAdaptiveFontBesar(){renderAdaptiveFontBesar(true,"dark")}
 @Test @Config(qualifiers="w320dp-h640dp-notnight-xhdpi",fontScale=2.0f)
 fun glassAdaptiveFontBesarLight(){renderAdaptiveFontBesar(false,"light")}
 private fun renderAdaptiveFontBesar(gelap:Boolean,suffix:String){
  laporanSeed(gelap,"33|2|33|22|53|23|379|28900||",null)
  val mesin=nodeTag("konteks-mesin").fetchSemanticsNode().boundsInWindow
  check(mesin.width>=140f){"Ruang nama mesin terlalu sempit: $mesin"}
  rule.onNodeWithText("LPM3",useUnmergedTree=true).assertIsDisplayed()
  simpan("glass-adaptive-font2-home-"+suffix)
  klikTagSesudahGulirBilaPerlu("sel-sisaCase",true)
  tungguTagTampil("kartu-tombol-numpad","numpad font besar")
  tungguTagTampil("sel-sisaCase","sel aktif tertutup")
  // First displayed can occur mid-enter; establish settled geometry.
  maju(1200); rule.waitForIdle()
  val viewport=nodeTag("viewport-laporan").fetchSemanticsNode().boundsInWindow
  val keypad=nodeTag("kartu-tombol-numpad").fetchSemanticsNode().boundsInWindow
  simpan("glass-adaptive-font2-focus-"+suffix)
  check(keypad.top-viewport.bottom>=24f){
   "Font 200%: keypad $keypad vs viewport $viewport"}
  val fokus=nodeTag("sel-sisaCase").fetchSemanticsNode().boundsInWindow
  check(fokus.height>0f&&fokus.top>=viewport.top&&fokus.bottom<=viewport.bottom){
   "Font 200%: sel aktif $fokus vs viewport $viewport"}
  nodeTag("viewport-laporan").performSemanticsAction(
   androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,10000f)}
  maju(900)
  check(adaTag("hero-counter-case")&&adaTag("hero-netto-pres"))
  simpan("glass-adaptive-font2-scroll-"+suffix)
  // The status itself can be brought fully into the safe viewport.
  nodeTag("status-flexlink").performScrollTo()
  maju(900)
  rule.onNodeWithText("Cocok +30 Pres",useUnmergedTree=true).assertIsDisplayed()
  simpan("glass-adaptive-font2-status-"+suffix)
 }
 @Test fun glassQuartzPressDark(){renderQuartzPress(true,"dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun glassQuartzPressLight(){renderQuartzPress(false,"light")}
 private fun renderQuartzPress(gelap:Boolean,suffix:String){
  laporanSeed(gelap,"33|2|33|22|53|23|379|28900||",null)
  klik("Case Sisa Awal"); maju(900)
  val awal=nodeTag("sel-sisaCase").fetchSemanticsNode().config
   .get(SemanticsProperties.ContentDescription).joinToString()
  check(awal.contains("33"))
  val tombol=nodeTag("numpad-key-5")
  val bounds=tombol.fetchSemanticsNode().boundsInWindow
  check(bounds.width>=96f&&bounds.height>=96f){"Target tombol <48dp: $bounds"}
  simpan("glass-quartz-"+suffix+"-idle")
  tombol.performTouchInput{down(center)}
  maju(130)
  simpan("glass-quartz-"+suffix+"-pressed")
  tombol.performTouchInput{up()}
  maju(900)
  val akhir=nodeTag("sel-sisaCase").fetchSemanticsNode().config
   .get(SemanticsProperties.ContentDescription).joinToString()
  check(akhir.contains("335")&&!akhir.contains("3355")){"Digit tidak tepat satu kali: $akhir"}
  simpan("glass-quartz-"+suffix+"-released")
  klik("Hapus angka terakhir"); maju(900)
  val kembali=nodeTag("sel-sisaCase").fetchSemanticsNode().config
   .get(SemanticsProperties.ContentDescription).joinToString()
  check(kembali==awal){"Hapus tidak mengembalikan input: $kembali / $awal"}
  nodeTag("numpad-key-7").performTouchInput{repeat(3){click(center)}}
  maju(700)
  val cepat=nodeTag("sel-sisaCase").fetchSemanticsNode().config
   .get(SemanticsProperties.ContentDescription).joinToString()
  check(cepat.contains("33777")&&!cepat.contains("337777")){"Ketukan cepat hilang/ganda: $cepat"}
 }
 private fun renderBandPendek(gelap:Boolean,suffix:String){
  laporanSeed(gelap,"33|2|33|22|53|23|379|28900||",null)
  klik("Akhir Pekan");maju(900)
  val viewport=nodeTag("viewport-laporan")
  for(jenis in listOf("shift","mesin","tanggal")){
   viewport.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,-10000f)}
   maju(700);klikSemantikTag("konteks-"+jenis);maju(900)
   simpan("precision-band-"+jenis+"-"+suffix)
   // Scroll intentionally, not a duplicated summary nor a panel hidden by dock.
   viewport.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,10000f)}
   maju(900)
   val v=viewport.fetchSemanticsNode().boundsInWindow
   val kartu=nodeTag("kartu-hasil-produksi").fetchSemanticsNode().boundsInWindow
   val case=nodeTag("hero-counter-case").fetchSemanticsNode().boundsInWindow
   val netto=nodeTag("hero-netto-pres").fetchSemanticsNode().boundsInWindow
   check(kartu.height>0f&&kartu.top>=v.top&&kartu.bottom<=v.bottom){"Hasil tidak terjangkau saat band $jenis: $kartu vs $v"}
   check(case.height>0f&&netto.height>0f&&case.bottom<=kartu.bottom&&netto.bottom<=kartu.bottom)
   check(!adaTag("kartu-ringkasan-numpad"))
   simpan("precision-band-hasil-"+jenis+"-"+suffix)
   viewport.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,-10000f)}
   maju(700);klikSemantikTag("konteks-"+jenis);maju(700)
  }
 }
 @Test @Config(qualifiers="w360dp-h780dp-night-xhdpi")
 fun precisionBandWeekendDark(){renderBandPendek(true,"dark")}
 @Test @Config(qualifiers="w360dp-h780dp-notnight-xhdpi")
 fun precisionBandWeekendLight(){renderBandPendek(false,"light")}
 @Test fun glassAdaptiveZero(){
  laporanSeed(true,"0|0|0|0|0|0|0|0||",null)
  val sebelum=nodeTag("hero-counter-case").fetchSemanticsNode().config
   .get(SemanticsProperties.ContentDescription)
  klik("Case Sisa Awal"); maju(900)
  nodeTag("viewport-laporan").performSemanticsAction(
   androidx.compose.ui.semantics.SemanticsActions.ScrollBy){it(0f,10000f)}
  maju(900)
  val sesudah=nodeTag("hero-counter-case").fetchSemanticsNode().config
   .get(SemanticsProperties.ContentDescription)
  check(sebelum==sesudah){"Semantik nol berubah: $sebelum / $sesudah"}
  check(!adaTag("ringkasan-numpad"))
  simpan("glass-adaptive-zero")
 }
 /** Actual transition frames, with physical selection and close via Back.
  * Both visual layers must not coexist; images are reviewed as well as semantics. */
 private fun renderNumpadTransition(gelap:Boolean,suffix:String){
  laporanSeed(gelap,"0|0|0|29|0|0|999999|0||","999999|0")
  simpan("swap-"+suffix+"-closed")
  klikKoordinatTag("sel-printing")
  simpan("swap-"+suffix+"-open-first")
  for(i in 0..9){
   maju(16)
   simpan("swap-"+suffix+"-open-"+i)
   check(!(adaMerged("Kirim ke WA")&&adaMerged("Angka 1"))){
    "dua kontrol aktif ketika numpad dibuka, frame "+i}
  }
  maju(700)
  tungguTagTampil("kartu-tombol-numpad","numpad tidak tampil")
  simpan("swap-"+suffix+"-open-settled")
  rule.runOnIdle{rule.activity.onBackPressedDispatcher.onBackPressed()}
  simpan("swap-"+suffix+"-close-first")
  for(i in 0..9){
   maju(16)
   simpan("swap-"+suffix+"-close-"+i)
   check(!(adaMerged("Kirim ke WA")&&adaMerged("Angka 1"))){
    "dua kontrol aktif ketika numpad ditutup, frame "+i}
  }
  maju(900)
  tungguTagHilang("kartu-tombol-numpad","numpad tidak menutup")
  tungguAda("Kirim ke WA","dock tidak kembali")
  simpan("swap-"+suffix+"-closed-settled")
 }
 @Test fun numpadTransitionDark(){renderNumpadTransition(true,"dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun numpadTransitionLight(){renderNumpadTransition(false,"light")}
 @Test fun glassSettingsDark(){bukaAppPanelPengaturan("glass-dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun glassSettingsLight(){bukaAppPanelPengaturan("glass-light")}

 // A real press frame from the gallery toolbar. The hit area stays at least
 // 48dp while only local content reacts; no selection is changed by the panel.
 private fun galleryDetailPress(gelap:Boolean,suffix:String){
  pasangGaleri(6);bukaGridFoto(gelap=gelap)
  tungguAda("Foto 1","galeri gagal tampil")
  nodeTag("g2-gallery-selesai").assertIsNotEnabled()
  val toolbar=node("Pilih folder")
  val awal=toolbar.fetchSemanticsNode().boundsInWindow
  check(awal.height>=96f){"Target folder <48dp: $awal"}
  simpan("refine-gallery-"+suffix+"-idle")
  toolbar.performTouchInput{down(center)}
  maju(140);simpan("refine-gallery-"+suffix+"-pressed")
  toolbar.performTouchInput{up()}
  maju(900);tungguAda("Tutup folder","panel folder gagal terbuka")
  simpan("refine-gallery-"+suffix+"-folder")
  klik("Tutup folder");maju(900)
  nodeTag("g2-gallery-selesai").assertIsNotEnabled()
  klik("Foto 1");maju(300)
  nodeTag("g2-gallery-selesai").assertIsEnabled()
  val done=nodeTag("g2-gallery-selesai")
  check(done.fetchSemanticsNode().boundsInWindow.height>=96f)
  simpan("refine-gallery-"+suffix+"-selected")
 }
 @Test fun refinedGalleryPressDark(){galleryDetailPress(true,"dark")}
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun refinedGalleryPressLight(){galleryDetailPress(false,"light")}
}

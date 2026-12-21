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
import androidx.compose.ui.Modifier
import id.ballerworks.coredesignsystem.LatarSkyGlass
import id.ballerworks.coredesignsystem.TemaBallerWorks
import id.ballerworks.featurelaporan.LaporanScreen
import id.ballerworks.featuregridfoto.GridFotoScreen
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

// Harness v0.18: tes sentuhan koordinat nyata untuk kontrol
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
class RenderV019Test{
 @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
 private val outDir=File(System.getProperty("render.out")!!)
 private fun simpan(nama:String){
  val f=File(outDir,"$nama.png"); f.parentFile!!.mkdirs()
  val roots=rule.onAllNodes(isRoot())
  roots[roots.fetchSemanticsNodes().size-1]
   .captureRoboImage(file=f)
  println("RENDER_OK $nama ${f.length()}") }
 private fun maju(ms:Long){ rule.mainClock.advanceTimeBy(ms) }
 private fun ada(desc:String)=rule
  .onAllNodesWithContentDescription(desc,substring=true)
  .fetchSemanticsNodes().isNotEmpty()
 private fun node(desc:String)=rule
  .onAllNodesWithContentDescription(desc,substring=true)[0]
 private fun klik(desc:String){
  rule.waitUntil(8000){ada(desc)}
  val semua=rule.onAllNodesWithContentDescription(
   desc,substring=true)
  val idx=semua.fetchSemanticsNodes().indexOfFirst{
   it.config.contains(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)}
  semua[if(idx>=0)idx else 0].performClick(); maju(600) }
 /** Ketuk koordinat nyata pusat node pada root: bila sheet
  * menutup dock, ketukan ini mengenai sheet dan gagal. */
 private fun klikKoordinat(desc:String){
  rule.waitUntil(8000){ada(desc)}
  val b=node(desc).fetchSemanticsNode().boundsInRoot
  rule.onRoot().performTouchInput{
   click(Offset(b.center.x,b.center.y)) }
  maju(700) }
 private fun seretVertikalKoordinat(desc:String,dy:Float){
  rule.waitUntil(8000){ada(desc)}
  val b=node(desc).fetchSemanticsNode().boundsInRoot
  val mulai=Offset(b.center.x,b.center.y)
  rule.onRoot().performTouchInput{
   swipe(mulai,Offset(mulai.x,mulai.y+dy),300) }
  maju(800) }

 /** Klik contentDescription persis (subtab Foto tidak tertukar
  * node Foto N dari M). Subtab tersimpan rememberSaveable bisa
  * terbawa antar tes sehingga sheet Tata belum tentu di Foto. */
 private fun klikTepat(desc:String){
  rule.waitUntil(8000){rule
   .onAllNodesWithContentDescription(desc)
   .fetchSemanticsNodes().isNotEmpty()}
  val semua=rule.onAllNodesWithContentDescription(desc)
  val idx=semua.fetchSemanticsNodes().indexOfFirst{
   it.config.contains(
    androidx.compose.ui.semantics.SemanticsActions.OnClick)}
  semua[if(idx>=0)idx else 0].performClick(); maju(600) }
 /** Dock nonaktif selama decode/ekspor (selectable
  * enabled=!sibuk + semantics disabled): klik koordinat pada
  * saat itu ditelan dan sheet tidak pernah terbuka, jadi
  * tunggu dock benar-benar aktif dulu sebelum mengetuk. */
 private fun tungguDockAktif(){
  rule.waitUntil(15000){ada("Tata letak")&&
   !ada("Memuat foto")&&!ada("Ekspor berjalan")&&
   !node("Tata letak").fetchSemanticsNode().config
    .contains(SemanticsProperties.Disabled)} }
 private fun bukaSheetTataFoto(){
  tungguDockAktif()
  klikKoordinat("Tata letak")
  klikTepat("Foto")
  check(ada("Ganti foto")){"sheet Tata subtab Foto gagal"} }
 private fun tekanBack(){
  rule.activity.onBackPressedDispatcher.onBackPressed()
  maju(800) }

 private fun pasangGaleri(jumlah:Int){
  val app=RuntimeEnvironment.getApplication()
  shadowOf(app).grantPermissions(
   Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  val warna=listOf(0xFF2563EB,0xFFDC2626,0xFF16A34A,
   0xFFF59E0B,0xFF8B5CF6,0xFF0891B2,0xFFDB2777,0xFF65A30D,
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
  gfPetunjukSembunyi=true),gelap:Boolean=true){
  setupTerakhir=null;keluar=false
  rule.setContent{TemaBallerWorks(gelap){
   GridFotoScreen(gelap,awal,
    onPengaturanBerubah={setupTerakhir=it},
    onKembali={keluar=true})}}
  maju(1000); Thread.sleep(1200); maju(1500) }
 /** Editor siap hanya sesudah decode selesai: kepala editor
  * (Simpan/dock) sudah terkomposisi sejak galeri ditutup,
  * sebelum bitmap termuat, jadi ada Simpan saja belum cukup.
  * Sel papan dan hilangnya overlay Memuat foto adalah bukti
  * decode beres dan dock aktif. */
 private fun tungguEditorSiap(jumlah:Int){
  repeat(60){ if(ada("Foto 1 dari $jumlah")&&
     !ada("Memuat foto")) return@repeat
   Thread.sleep(400); maju(400) }
  check(ada("Foto 1 dari $jumlah")&&!ada("Memuat foto")){
   "editor tidak tercapai"}
  check(ada("Simpan, ekspor HD 4096")){"editor tidak tercapai"}
  maju(900) }
 private fun pilihDanSelesai(jumlah:Int){
  for(i in 1..jumlah){ klik("Foto $i"); maju(200) }
  klik("Selesai memilih")
  tungguEditorSiap(jumlah) }

 @Test fun dockCiutSliderScrollDanPosisi(){
  pasangGaleri(6); bukaGridFoto(); pilihDanSelesai(6)
  bukaSheetTataFoto()
  simpan("60-sheet-tata-ciut-gelap")
  // Seret vertikal mulai dari slider di area scroll: badan
  // sheet meluas dan seg subtab tetap terlihat.
  klik("Jarak")
  seretVertikalKoordinat("Jarak antar foto",-260f)
  node("Foto").assertIsDisplayed()
  node("Sudut").assertIsDisplayed()
  // Dock tidak tertutup sheet ciut: ketuk koordinat dock Teks.
  klikKoordinat("Teks")
  check(ada("Warna")){"sheet Teks tidak terbuka dari dock"}
  simpan("61-sheet-teks-ciut-gelap")
  node("Posisi").assertIsDisplayed()
  simpan("62-sheet-teks-scroll-gelap")
  klik("Posisi")
  klik("Bebas")
  check(rule.onAllNodesWithText("Mode Bebas aktif",
   substring=true).fetchSemanticsNodes().isNotEmpty()){
   "Bebas tidak memberi umpan balik"}
  maju(600)
  check(setupTerakhir?.gfTeksGaya!="posisi"){
   "pil Posisi menghapus gaya: ${setupTerakhir?.gfTeksGaya}"}
  klik("Atas"); maju(600)
  check(setupTerakhir?.gfTeksY==0.20f){
   "posisi Atas tidak persisten: ${setupTerakhir?.gfTeksY}"}
  simpan("63-sheet-teks-posisi-gelap") }

 @Test fun alurKembaliDanTrayTerakhir(){
  pasangGaleri(6); bukaGridFoto()
  for(i in 1..6){ klik("Foto $i"); maju(200) }
  // Tray menggulir foto terakhir terlihat, Selesai tidak tertutup.
  node("Foto pilihan urutan 6").assertIsDisplayed()
  node("Selesai memilih 6").assertIsDisplayed()
  simpan("64-tray-terakhir-gelap")
  // Ketuk tray terakhir melepas, tray geser ke terakhir baru.
  klikKoordinat("Foto pilihan urutan 6")
  check(!ada("Foto pilihan urutan 6")){"tray tidak melepas"}
  node("Foto pilihan urutan 5").assertIsDisplayed()
  klik("Foto 6"); maju(400)
  node("Foto pilihan urutan 6").assertIsDisplayed()
  klik("Selesai memilih")
  tungguEditorSiap(6)
  // Back editor ke galeri dulu, pilihan lama ditandai.
  tekanBack()
  check(ada("Selesai memilih 6")){
   "galeri dari editor tidak menandai pilihan lama"}
  node("Foto pilihan urutan 6").assertIsDisplayed()
  simpan("65-galeri-dari-editor-gelap")
  // Skenario Mas v0.19: galeri dari editor lalu keluar langsung
  // ke Laporan, tidak loop balik editor.
  tekanBack()
  check(keluar){"galeri dari editor loop balik editor"} }

 @Test fun xKeluarLangsungDanKonfirmasi(){
  pasangGaleri(4); bukaGridFoto(); pilihDanSelesai(4)
  // Tanpa edit X langsung keluar.
  klikKoordinat("Keluar Grid Foto ke Laporan")
  check(keluar){"X tanpa edit tidak keluar"} }

 @Test fun galeriAwalBackKeluar(){
  pasangGaleri(4); bukaGridFoto()
  check(ada("Keluar Grid Foto ke Laporan")){"galeri awal tidak tampil"}
  tekanBack()
  check(keluar){"back galeri awal tidak keluar Grid Foto"} }

 @Test fun sheetFotoResetPolaSudut(){
  pasangGaleri(8)
  bukaGridFoto(Pengaturan(gfPetunjukSembunyi=true,gfGap=20))
  pilihDanSelesai(8)
  bukaSheetTataFoto()
  check(ada("Reset transformasi foto terpilih")){
   "reset transformasi tidak ada di subtab Foto"}
  klik("Putar Kanan")
  klik("Reset transformasi foto terpilih")
  klik("Pola")
  check(ada("Acuan 8 Foto")){"thumbnail Acuan 8 tidak ada"}
  klik("Acuan 8 Foto"); maju(600)
  check(setupTerakhir==null||setupTerakhir?.gfGap==20){
   "Acuan 8 mereset gap diam-diam: ${setupTerakhir?.gfGap}"}
  simpan("66-subtab-pola-gelap")
  klik("Sudut")
  klik("Bulat"); maju(600)
  val slider=node("Sudut membulat (Bulat)")
  val keadaan=try{slider.fetchSemanticsNode().config[
   SemanticsProperties.StateDescription]}catch(e:Exception){""}
  check(keadaan=="24"){
   "slider Sudut Bulat tidak 24: $keadaan"}
  simpan("67-subtab-sudut-bulat-gelap") }

 private fun laporan(gelap:Boolean){
  val e=RuntimeEnvironment.getApplication()
   .getSharedPreferences("ballerworks",0).edit()
  listOf("draftNilai","draftAkhirPekan","draftTanggal",
   "draftTanggalManual","draftMesin","draftShift",
   "draftCaseSig","mesinTerakhir").forEach{e.remove(it)}
  e.commit()
  rule.setContent{TemaBallerWorks(gelap){
   LatarSkyGlass(gelap,Modifier.fillMaxSize()){
    LaporanScreen(gelap)}}}; maju(1500) }

 /** Rincian modal TalkBack: judulnya paneTitle + heading Text,
  * bukan contentDescription, jadi ada("Rincian Laporan") yang
  * hanya mencari contentDescription tidak akan pernah cocok.
  * Buktikan paneTitle persis, heading tampil, tombol Tutup ada,
  * dan semantik latar (Lihat Rincian) dibersihkan selama modal. */
 private fun cekRincianTerbuka(){
  check(rule.onAllNodes(SemanticsMatcher.expectValue(
   SemanticsProperties.PaneTitle,"Rincian Laporan"))
   .fetchSemanticsNodes().isNotEmpty()){
   "paneTitle Rincian Laporan tidak ada"}
  rule.onNodeWithText("Rincian Laporan").assertIsDisplayed()
  check(ada("Tutup Rincian")){"Tutup Rincian tidak ada"}
  check(!ada("Lihat Rincian")){
   "semantik latar tidak dibersihkan saat Rincian modal"} }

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

 @Test fun laporanAkhirPekanFrameGerak(){
  laporan(true); simpan("85-laporan-aurora-gelap")
  klik("Akhir Pekan"); maju(90); simpan("86-akhir-pekan-frame-awal")
  maju(120); simpan("87-akhir-pekan-frame-tengah")
  maju(500); simpan("88-akhir-pekan-nyala-gelap")
  check(ada("Bal Aktual")){"blok Aktual tidak tampil"}
  klik("Akhir Pekan"); maju(120); simpan("89-akhir-pekan-mati-frame")
  maju(600); simpan("90-akhir-pekan-mati-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun gridEditorSheetTrayTerang(){
  pasangGaleri(6); bukaGridFoto(gelap=false)
  for(i in 1..6){ klik("Foto $i"); maju(200) }
  node("Foto pilihan urutan 6").assertIsDisplayed()
  node("Selesai memilih 6").assertIsDisplayed()
  simpan("74-tray-terakhir-terang")
  klik("Selesai memilih")
  tungguEditorSiap(6)
  simpan("75-grid-editor-terang")
  bukaSheetTataFoto()
  simpan("76-sheet-tata-terang")
  klik("Pola"); simpan("77-subtab-pola-terang")
  klik("Jarak"); simpan("78-subtab-jarak-terang")
  klik("Sudut"); simpan("79-subtab-sudut-terang")
  klikKoordinat("Teks")
  check(ada("Warna")){"sheet Teks terang gagal"}
  simpan("80-sheet-teks-terang") }

 @Test fun gridEditorSimpanGelap(){
  pasangGaleri(6); bukaGridFoto(); pilihDanSelesai(6)
  simpan("81-grid-editor-gelap")
  klik("Simpan, ekspor HD 4096")
  repeat(120){ if(ada("Edit lagi")) return@repeat
   Thread.sleep(500); maju(500) }
  check(ada("Edit lagi")){"preview sesudah SIMPAN gagal"}
  maju(1000); simpan("82-sesudah-simpan-gelap") }

 @Test @Config(qualifiers="w393dp-h873dp-night-xhdpi",
  fontScale=2.0f)
 fun fontBesarGelap(){
  pasangGaleri(4); bukaGridFoto()
  simpan("83-pilih-foto-font-besar-gelap")
  pilihDanSelesai(4)
  bukaSheetTataFoto()
  simpan("84-sheet-font-besar-gelap") }
}

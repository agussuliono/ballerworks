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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredesignsystem.LatarSkyGlass
import id.ballerworks.coredesignsystem.TemaBallerWorks
import id.ballerworks.featuregridfoto.GridFotoScreen
import id.ballerworks.featurelaporan.LaporanScreen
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

// Provider MediaStore palsu (harness saja) agar galeri/editor asli bisa
// dirender: query mengembalikan baris foto contoh, openFile berkas JPEG.
class ProviderFotoPalsu(val berkas:List<File>):ContentProvider(){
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
class RenderV017Test{
 @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
 private val outDir=File(System.getProperty("render.out")!!)
 private fun simpan(nama:String){
  val f=File(outDir,"$nama.png"); f.parentFile!!.mkdirs()
  val roots=rule.onAllNodes(isRoot())
  roots[roots.fetchSemanticsNodes().size-1].captureRoboImage(file=f)
  println("RENDER_OK $nama ${f.length()}") }
 private fun klik(desc:String){
  val cocok=rule.onAllNodesWithContentDescription(desc,substring=true)
   .fetchSemanticsNodes()
  println("DEBUG_KLIK $desc jumlah=${cocok.size}")
  check(cocok.isNotEmpty()){"node tidak ada: $desc"}
  rule.onAllNodesWithContentDescription(desc,substring=true)[0]
   .performClick() }
 private fun klikAksi(desc:String){ println("DEBUG_AKSI $desc")
  // v0.13: assert tiap langkah sheet/preview (label = semantik UI).
  rule.waitUntil(8000){
   rule.onAllNodesWithContentDescription(desc,substring=true)
    .fetchSemanticsNodes().isNotEmpty() }
  val semua=rule.onAllNodesWithContentDescription(desc,substring=true)
  val idx=semua.fetchSemanticsNodes().indexOfFirst{
   androidx.compose.ui.semantics.SemanticsActions.OnClick in it.config }
  println("DEBUG_KLIK $desc idx=$idx jumlah="+
   semua.fetchSemanticsNodes().size)
  semua[if(idx>=0)idx else 0].performClick() }
 private fun ada(desc:String)=rule
  .onAllNodesWithContentDescription(desc,substring=true)
  .fetchSemanticsNodes().isNotEmpty()
 private fun maju(ms:Long){ rule.mainClock.advanceTimeBy(ms) }
 private fun tutupPetunjuk(){
  check(rule.onAllNodesWithText("Mengerti")
   .fetchSemanticsNodes().isNotEmpty()){
   "petunjuk gestur pertama tidak tampil"}
  simpan("29a-petunjuk-gestur-gelap")
  rule.onNodeWithText("Mengerti").performClick(); maju(500)}
 private fun laporan(gelap:Boolean){
  // Run #9: cegah draft persisten bocor antar tes.
  val e=RuntimeEnvironment.getApplication()
   .getSharedPreferences("ballerworks",0).edit()
  listOf("draftNilai","draftAkhirPekan","draftTanggal",
   "draftTanggalManual","draftMesin","draftShift","draftCaseSig",
   "mesinTerakhir").forEach{e.remove(it)}; e.commit()
  rule.setContent{TemaBallerWorks(gelap){LatarSkyGlass(gelap,Modifier.fillMaxSize()){
   LaporanScreen(gelap)}}}; maju(1500) }

 @Test fun bandTanggal(){
  laporan(true)
  rule.onAllNodesWithContentDescription("— ketuk untuk mengubah",
   substring=true)[0].performClick(); maju(900)
  simpan("08-band-tanggal-gelap") }
 @Test fun dialogTanggal(){
  laporan(true)
  rule.onAllNodesWithContentDescription("— ketuk untuk mengubah",
   substring=true)[0].performClick(); maju(900)
  klik("Pilih tanggal"); maju(1200)
  simpan("11-dialog-tanggal-gelap") }

 private fun pasangGaleri(jumlah:Int){
  val app=RuntimeEnvironment.getApplication()
  shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  val warna=listOf(0xFF2563EB,0xFFDC2626,0xFF16A34A,0xFFF59E0B,
   0xFFFBECDE2,0xFF0891B2,0xFFDB2777,0xFF65A30D)
  val berkas=(0 until jumlah).map{i->
   val b=Bitmap.createBitmap(800,600,Bitmap.Config.ARGB_8888)
   val c=Canvas(b); c.drawColor(warna[i%warna.size].toInt())
   val p=Paint().apply{color=AColor.WHITE;textSize=110f;isFakeBoldText=true}
   c.drawText("FOTO ${i+1}",110f,330f,p)
   File(app.cacheDir,"contoh-${i+1}.jpg").also{f->
    FileOutputStream(f).use{b.compress(Bitmap.CompressFormat.JPEG,90,it)}}}
  val provider=ProviderFotoPalsu(berkas)
  provider.attachInfo(app,android.content.pm.ProviderInfo().apply{
   authority="media";packageName=app.packageName
   name=ProviderFotoPalsu::class.java.name;exported=true})
  ShadowContentResolver.registerProviderInternal("media",provider)
  if(berkas.isNotEmpty())try{
   val u=Uri.withAppendedPath(
    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"1")
   val n=app.contentResolver.openInputStream(u)?.use{it.readBytes().size}
   println("DEBUG_STREAM bytes=$n")
  }catch(e:Exception){println("DEBUG_STREAM GAGAL $e")}
 }
 private fun bukaGaleri(){
  // v0.15 Grid Foto kosong langsung galeri. Tombol Tambah Foto
  // tidak tampil di layar kosong.
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000)
  Thread.sleep(1500); maju(1500)
  println("DEBUG_GALERI selesaiAda="+
   ada("Selesai memilih")) }

 @Test fun galeriKosong(){
  pasangGaleri(0); bukaGaleri(); simpan("26-galeri-kosong-gelap") }
 @Test fun galeriIzinDitolak(){
  shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(
   Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000)
  Thread.sleep(1000); maju(2000)
  simpan("25-galeri-izin-gelap") }
 @Test fun gridFotoEditorSheetPreview(){
  pasangGaleri(6); bukaGaleri()
  simpan("27-galeri-terisi-gelap")
  for(i in 1..6){ klikAksi("Foto $i"); maju(300) }
  simpan("28-galeri-dipilih-gelap")
  klikAksi("Selesai memilih")
  repeat(30){ if(rule.onAllNodesWithContentDescription(
     "Simpan, ekspor HD 4096").fetchSemanticsNodes().isNotEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  check(rule.onAllNodesWithContentDescription("Simpan, ekspor HD 4096")
   .fetchSemanticsNodes().isNotEmpty()){"editor tidak tercapai"}
  repeat(30){ if(rule.onAllNodesWithContentDescription(
     "Tambah Foto").fetchSemanticsNodes().isEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  maju(1200); tutupPetunjuk()
  simpan("29-gridfoto-editor-gelap")
  check(ada("Petunjuk gestur")){"tombol petunjuk header tidak ada"}
  check(!ada("Galeri, ganti foto")){"tombol Galeri lama masih ada"}
  check(!ada("Hasil Akhir")){"dock Hasil Akhir lama masih ada"}
  rule.onNodeWithContentDescription("Foto 2 dari 6",substring=true)
   .performClick(); maju(500)
  simpan("29b-gridfoto-terpilih-gelap")
  klikAksi("Tata letak"); maju(900)
  check(ada("Ganti foto")){"subtab Foto tidak tampil"}
  check(ada("Putar Kanan")){"transformasi subtab Foto tidak tampil"}
  simpan("29c-subtab-foto-gelap")
  klikAksi("Pola"); maju(700); simpan("29d-subtab-pola-gelap")
  klikAksi("Jarak"); maju(700); simpan("29e-subtab-jarak-gelap")
  klikAksi("Sudut"); maju(700); simpan("29f-subtab-sudut-gelap")
  klik("Selesai, tutup sheet"); maju(700)
  // gerak sheet Tata Letak
  rule.mainClock.autoAdvance=false
  klikAksi("Tata letak")
  listOf(0L,90L,90L,90L,180L).forEachIndexed{i,ms->
   if(ms>0)rule.mainClock.advanceTimeBy(ms)
   simpan("gerak/sheet-tata-t${i*25}") }
  rule.mainClock.autoAdvance=true; maju(900)
  simpan("30-gridfoto-sheet-tata-gelap")
  rule.onRoot().performTouchInput{swipeUp()}; maju(700)
  simpan("30b-gridfoto-sheet-tata-bawah-gelap")
  klik("Selesai, tutup sheet"); maju(900)
  klikAksi("Teks"); maju(900); check(ada("Selesai, tutup sheet")){"sheet Teks tidak terbuka"}
  simpan("31-gridfoto-sheet-teks-gelap")
  rule.onRoot().performTouchInput{swipeUp()}; maju(700)
  simpan("31b-gridfoto-sheet-teks-bawah-gelap")
  klik("Selesai, tutup sheet"); maju(700)
  check(ada("Simpan, ekspor HD 4096")){"tombol SIMPAN tidak ada"}
  klik("Simpan, ekspor HD 4096")
  repeat(120){ if(rule.onAllNodesWithContentDescription(
     "Edit lagi").fetchSemanticsNodes().isNotEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  check(rule.onAllNodesWithContentDescription("Edit lagi")
   .fetchSemanticsNodes().isNotEmpty()){"preview tidak tercapai"}
  maju(1000); simpan("32-gridfoto-preview-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun gridFotoEditorTerang(){
  pasangGaleri(6)
  rule.setContent{TemaBallerWorks(false){GridFotoScreen(false,Pengaturan())}}
  maju(1000)
  Thread.sleep(1500); maju(1500)
  for(i in 1..6){ klikAksi("Foto $i"); maju(250) }
  klikAksi("Selesai memilih")
  repeat(30){ if(rule.onAllNodesWithContentDescription(
     "Simpan, ekspor HD 4096").fetchSemanticsNodes().isNotEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  check(rule.onAllNodesWithContentDescription("Simpan, ekspor HD 4096")
   .fetchSemanticsNodes().isNotEmpty()){"editor tidak tercapai"}
  maju(1200)
  if(rule.onAllNodesWithText("Mengerti").fetchSemanticsNodes().isNotEmpty()){rule.onNodeWithText("Mengerti").performClick();maju(500)}
  simpan("33-gridfoto-editor-terang")
  klikAksi("Tata letak"); maju(900)
  simpan("34-gridfoto-sheet-tata-terang")
  klik("Selesai, tutup sheet"); maju(700)
  klikAksi("Teks"); maju(900)
  simpan("35-gridfoto-sheet-teks-terang") }

 @Test fun ekspresiNormalisasiDanCatatan(){
  laporan(true)
  klik("Case Sisa Awal"); maju(600)
  klik("Angka 1"); maju(120); klik("Angka 3"); maju(120)
  klik("Tanda tambah"); maju(300)
  check(!ada("Tidak valid")){"tanda tambah ujung ditandai tidak valid saat mengetik"}
  simpan("40-ekspresi-mengetik-gelap")
  klik("Angka 5"); maju(300)
  klik("Bal Sisa Awal"); maju(900)
  check(ada("Case Sisa Awal: 18")){"ekspresi 13+5 tidak jadi 18 saat pindah kolom"}
  simpan("41-ekspresi-normal-gelap")
  klik("Case Sisa Awal"); maju(900)
  check(ada("Case Sisa Awal: 13+5")){"sentuh lagi tidak menampilkan ekspresi 13+5"}
  simpan("42-ekspresi-lagi-gelap") }
 @Test fun gridHeaderPetunjuk(){
  pasangGaleri(4); bukaGaleri()
  for(i in 1..4){ klikAksi("Foto $i"); maju(250) }
  klikAksi("Selesai memilih")
  repeat(30){ if(ada("Petunjuk gestur")) return@repeat; Thread.sleep(500); maju(500) }
  check(ada("Petunjuk gestur")){"petunjuk header tidak tampil"}
  check(!ada("Galeri, ganti foto")){"Galeri lama masih tampil"}
  maju(1200); tutupPetunjuk()
  klikAksi("Petunjuk gestur"); maju(700)
  simpan("43-petunjuk-header-gelap") }

 @Test fun shiftBukaPilihBukaLagiTetapTerbuka(){
  laporan(true)
  klik("Shift 1 — ketuk untuk mengubah"); maju(900)
  simpan("50-shift-terbuka-gelap")
  klikAksi("Shift 2"); maju(1200)
  klik("Shift 2 — ketuk untuk mengubah"); maju(400)
  simpan("51-shift-buka-lagi-awal-gelap")
  maju(1200)
  check(rule.onAllNodesWithContentDescription("Shift 3")
   .fetchSemanticsNodes().isNotEmpty()){
   "pil Shift menutup sendiri sesudah sentuhan kedua"}
  simpan("52-shift-buka-lagi-tetap-terbuka-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun shiftTerang(){
  laporan(false)
  klik("Shift 1 — ketuk untuk mengubah"); maju(900)
  simpan("53-shift-terbuka-terang") }
 @Test @Config(qualifiers="w393dp-h873dp-night-xhdpi",fontScale=2.0f)
 fun gridFotoFontBesar(){
  pasangGaleri(4); bukaGaleri()
  simpan("54-pilih-foto-font-besar-gelap")
  for(i in 1..4){ klikAksi("Foto $i"); maju(250) }
  klikAksi("Selesai memilih")
  repeat(30){ if(ada("Petunjuk gestur")) return@repeat
   Thread.sleep(500); maju(500) }
  maju(1200); tutupPetunjuk()
  klikAksi("Tata letak"); maju(900)
  simpan("55-gridfoto-sheet-font-besar-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun pilihFotoTerang(){
  pasangGaleri(6)
  rule.setContent{TemaBallerWorks(false){
   GridFotoScreen(false,Pengaturan())}}
  maju(1000); Thread.sleep(1500); maju(1500)
  for(i in 1..3){ klikAksi("Foto $i"); maju(250) }
  simpan("56-pilih-foto-terang") }
}

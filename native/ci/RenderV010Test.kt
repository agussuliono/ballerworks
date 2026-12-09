package id.ballerworks.app
import android.Manifest
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import java.io.File
import java.io.FileOutputStream

// Harness render v0.10 (salinan uji saja): mengemudikan UI asli lewat
// ketukan semantik, tanpa mengubah kode UI.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],qualifiers="w393dp-h873dp-night-xhdpi")
class RenderV010Test{
 @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
 private val outDir=File(System.getProperty("render.out"))

 private fun simpan(nama:String){
  val f=File(outDir,"$nama.png"); f.parentFile.mkdirs()
  rule.onRoot().captureRoboImage(file=f)
  println("RENDER_OK $nama ${f.length()}")
 }
 private fun klik(desc:String){
  rule.onNodeWithContentDescription(desc,substring=true).performClick()
 }
 private fun maju(ms:Long){ rule.mainClock.advanceTimeBy(ms) }
 private fun laporan(gelap:Boolean){
  rule.setContent{TemaBallerWorks(gelap){LatarSkyGlass(gelap,Modifier.fillMaxSize()){
   LaporanScreen(gelap)}}}
  maju(1500)
 }
 private fun isiKolom(label:String,angka:String){
  val sel=rule.onNodeWithContentDescription(label,substring=true)
  try{sel.performScrollTo()}catch(e:Throwable){}
  sel.performClick(); maju(600)
  angka.forEach{c->
   if(c=='+')klik("Tanda tambah") else klik("Angka $c")
   maju(120)}
  rule.onNodeWithContentDescription(label,substring=true).performClick()
  maju(600)
 }
 private fun isiLaporan(){
  isiKolom("Case Sisa Awal","2"); isiKolom("Bal Sisa Awal","1")
  isiKolom("Pres Sisa Awal","10"); isiKolom("Counter Printing","34")
  isiKolom("Case Total Hasil","35")
  isiKolom("Bal Total Hasil","2"); isiKolom("Pres Total Hasil","15")
  isiKolom("Counter Flexlink","2660")
 }
 private fun isiMesin(){
  klik("Mesin — ketuk untuk mengubah"); maju(900)
  rule.onNodeWithContentDescription("Nama mesin")
   .performTextInput("BCP G5"); maju(400)
  klik("Selesai"); maju(700) }
 private fun aturTema(tema:String){
  RuntimeEnvironment.getApplication()
   .getSharedPreferences("ballerworks",0).edit()
   .putString("tema",tema).commit()
 }
 private fun app(tema:String){
  aturTema(tema)
  rule.setContent{TemaBallerWorks(true){App()}}
  maju(2600)
 }

 @Test fun laporanKosongGelap(){ laporan(true); simpan("01-laporan-kosong-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun laporanKosongTerang(){ laporan(false); simpan("02-laporan-kosong-terang") }
 @Test fun laporanTerisiGelap(){ laporan(true); isiLaporan(); simpan("03-laporan-terisi-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun laporanTerisiTerang(){ laporan(false); isiLaporan(); simpan("04-laporan-terisi-terang") }
 @Test fun laporanAkhirPekanGelap(){
  laporan(true); isiLaporan(); klik("Akhir Pekan"); maju(900)
  isiKolom("Bal:","3"); isiKolom("Pres:","7")
  simpan("05-laporan-akhir-pekan-gelap") }
 @Test fun numpadGelap(){
  laporan(true)
  klik("Case Total Hasil"); maju(700)
  listOf("1","2").forEach{klik("Angka $it");maju(150)}
  klik("Tanda tambah"); maju(150); klik("Angka 3"); maju(500)
  simpan("06-numpad-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun numpadTerang(){
  laporan(false); klik("Case Total Hasil"); maju(700)
  klik("Angka 8"); maju(400); simpan("07-numpad-terang") }
 @Test fun bandTanggal(){ laporan(true)
  rule.onAllNodesWithContentDescription("— ketuk untuk mengubah",
   substring=true)[0].performClick(); maju(900)
  simpan("08-band-tanggal-gelap") }
 @Test fun bandMesin(){
  laporan(true); klik("Mesin — ketuk untuk mengubah"); maju(900)
  rule.onNodeWithContentDescription("Nama mesin").performTextInput("BCP G5")
  maju(500); simpan("09-band-mesin-gelap") }
 @Test fun bandShift(){
  laporan(true); klik("Shift 1 — ketuk untuk mengubah"); maju(900)
  simpan("10-band-shift-gelap") }
 @Test fun dialogTanggal(){
  laporan(true)
  rule.onAllNodesWithContentDescription("— ketuk untuk mengubah",
   substring=true)[0].performClick(); maju(900)
  klik("Pilih tanggal"); maju(900); simpan("11-dialog-tanggal-gelap") }
 @Test fun rincianGelap(){
  laporan(true); isiLaporan(); klik("Lihat Rincian"); maju(900)
  simpan("12-rincian-gelap")
  rule.onRoot().performTouchInput{swipeUp()}; maju(700)
  simpan("13-rincian-bawah-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun rincianTerang(){
  laporan(false); isiLaporan(); klik("Lihat Rincian"); maju(900)
  simpan("14-rincian-terang") }
 @Test fun dialogReset(){
  laporan(true); isiLaporan(); klik("Reset"); maju(700)
  simpan("15-dialog-reset-gelap") }
 @Test fun dialogKirimWa(){
  laporan(true); isiLaporan(); isiMesin(); klik("Kirim ke WA"); maju(700)
  simpan("16-dialog-kirim-wa-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun dialogKirimWaTerang(){
  laporan(false); isiLaporan(); isiMesin(); klik("Kirim ke WA"); maju(700)
  simpan("17-dialog-kirim-wa-terang") }
 @Test fun panelLaciGelap(){
  app("gelap"); klik("BallerWorks — sentuh"); maju(900)
  simpan("18-panel-laci-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun panelLaciTerang(){
  app("terang"); klik("BallerWorks — sentuh"); maju(900)
  simpan("19-panel-laci-terang") }
 @Test fun pengaturanGelap(){
  app("gelap"); klik("BallerWorks — sentuh"); maju(900)
  klik("Pengaturan — buka"); maju(900); simpan("20-pengaturan-gelap")
  rule.onRoot().performTouchInput{swipeUp()}; maju(700)
  simpan("21-pengaturan-bawah-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun pengaturanTerang(){
  app("terang"); klik("BallerWorks — sentuh"); maju(900)
  klik("Pengaturan — buka"); maju(900); simpan("22-pengaturan-terang") }
 @Test fun gridFotoPilihGelap(){
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1200); simpan("23-gridfoto-pilih-kosong-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun gridFotoPilihTerang(){
  rule.setContent{TemaBallerWorks(false){GridFotoScreen(false,Pengaturan())}}
  maju(1200); simpan("24-gridfoto-pilih-kosong-terang") }
 @Test fun galeriIzin(){
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000); klik("Pilih foto dari galeri HP"); maju(1500)
  simpan("25-galeri-izin-gelap") }
 @Test fun galeriKosong(){
  shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(
   Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000); klik("Pilih foto dari galeri HP")
  Thread.sleep(1500); maju(1500)
  simpan("26-galeri-kosong-gelap") }

 // ---- Grid Foto editor: tanam foto contoh ke MediaStore ----
 private fun tanamFoto(jumlah:Int){
  val app=RuntimeEnvironment.getApplication()
  shadowOf(app).grantPermissions(
   Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  val warna=listOf(0xFF2563EB,0xFFDC2626,0xFF16A34A,0xFFF59E0B,
   0xFF7C3AED,0xFF0891B2,0xFFDB2777,0xFF65A30D)
  for(i in 0 until jumlah){
   val b=Bitmap.createBitmap(800,600,Bitmap.Config.ARGB_8888)
   val c=Canvas(b); c.drawColor(warna[i%warna.size].toInt())
   val p=Paint().apply{color=AColor.WHITE;textSize=120f;isFakeBoldText=true}
   c.drawText("FOTO ${i+1}",120f,330f,p)
   val f=File(app.cacheDir,"contoh-${i+1}.jpg")
   FileOutputStream(f).use{b.compress(Bitmap.CompressFormat.JPEG,90,it)}
   val v=ContentValues().apply{
    put(MediaStore.Images.Media.DISPLAY_NAME,"contoh-${i+1}.jpg")
    put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg")
    put(MediaStore.Images.Media.DATA,f.absolutePath)
    put(MediaStore.Images.Media.BUCKET_ID,"1")
    put(MediaStore.Images.Media.BUCKET_DISPLAY_NAME,"Kamera")
    put(MediaStore.Images.Media.DATE_MODIFIED,1700000000L+i)
    put(MediaStore.Images.Media.DATE_ADDED,1700000000L+i)
    put(MediaStore.Images.Media.SIZE,f.length())}
   val uri=app.contentResolver.insert(
    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v)
   println("TANAM ${i+1} uri=$uri")
  }
 }
 @Test fun gridFotoEditorDanSheet(){
  tanamFoto(6)
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000); klik("Pilih foto dari galeri HP")
  Thread.sleep(2000); maju(1500)
  simpan("27-galeri-terisi-gelap")
  for(i in 1..6){ klik("Foto $i"); maju(250) }
  simpan("28-galeri-dipilih-gelap")
  klik("Selesai memilih foto")
  rule.waitUntil(15000){
   rule.onAllNodesWithContentDescription("Simpan, ekspor HD 4096")
    .fetchSemanticsNodes().isNotEmpty() }
  maju(1200); simpan("29-gridfoto-editor-gelap")
  klik("Tata letak"); maju(900); simpan("30-gridfoto-sheet-tata-gelap")
  klik("Teks"); maju(900); simpan("31-gridfoto-sheet-teks-gelap")
  klik("Selesai, tutup sheet"); maju(700)
  klik("Simpan, ekspor HD 4096")
  rule.waitUntil(60000){
   rule.onAllNodesWithContentDescription("Kembali Mengedit")
    .fetchSemanticsNodes().isNotEmpty() }
  maju(1000); simpan("32-gridfoto-preview-gelap")
 }

 // ---- Bukti gerak: frame berurutan jam animasi manual ----
 private fun frameGerak(nama:String,aksi:()->Unit){
  rule.mainClock.autoAdvance=false
  aksi()
  val langkah=listOf(0L,90L,90L,90L,180L) // kumulatif 0/90/180/270/450ms
  langkah.forEachIndexed{i,ms->
   if(ms>0)rule.mainClock.advanceTimeBy(ms)
   simpan("gerak/$nama-t${i*25}") }
  rule.mainClock.autoAdvance=true; maju(1200)
 }
 @Test fun gerakBand(){ laporan(true)
  frameGerak("band-shift"){klik("Shift 1 — ketuk untuk mengubah")} }
 @Test fun gerakPanel(){ app("gelap")
  frameGerak("panel-laci"){klik("BallerWorks — sentuh")} }
 @Test fun gerakRincian(){ laporan(true)
  frameGerak("rincian"){klik("Lihat Rincian")} }
 @Test fun gerakNumpad(){ laporan(true)
  frameGerak("numpad"){klik("Case Total Hasil")} }
 @Test fun gerakAkhirPekan(){ laporan(true)
  frameGerak("akhir-pekan"){klik("Akhir Pekan")} }
}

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
class RenderV010bTest{
 @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
 private val outDir=File(System.getProperty("render.out")!!)
 private fun simpan(nama:String){
  val f=File(outDir,"$nama.png"); f.parentFile!!.mkdirs()
  val roots=rule.onAllNodes(isRoot())
  roots[roots.fetchSemanticsNodes().size-1].captureRoboImage(file=f)
  println("RENDER_OK $nama ${f.length()}") }
 private fun klik(desc:String){
  rule.onNodeWithContentDescription(desc,substring=true).performClick() }
 private fun klikAksi(desc:String){
  val semua=rule.onAllNodesWithContentDescription(desc)
  val idx=semua.fetchSemanticsNodes().indexOfFirst{
   androidx.compose.ui.semantics.SemanticsActions.OnClick in it.config }
  println("DEBUG_KLIK $desc idx=$idx jumlah="+
   semua.fetchSemanticsNodes().size)
  semua[if(idx>=0)idx else 0].performClick() }
 private fun maju(ms:Long){ rule.mainClock.advanceTimeBy(ms) }
 private fun laporan(gelap:Boolean){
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
   0xFF7C3AED,0xFF0891B2,0xFFDB2777,0xFF65A30D)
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
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000); klik("Pilih foto dari galeri HP")
  Thread.sleep(1500); maju(1500) }

 @Test fun galeriKosong(){
  pasangGaleri(0); bukaGaleri(); simpan("26-galeri-kosong-gelap") }
 @Test fun galeriIzinDitolak(){
  shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(
   Manifest.permission.READ_MEDIA_IMAGES,
   Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  rule.setContent{TemaBallerWorks(true){GridFotoScreen(true,Pengaturan())}}
  maju(1000); klik("Pilih foto dari galeri HP")
  Thread.sleep(1000); maju(2000)
  simpan("25-galeri-izin-gelap") }
 @Test fun gridFotoEditorSheetPreview(){
  pasangGaleri(6); bukaGaleri()
  simpan("27-galeri-terisi-gelap")
  for(i in 1..6){ klikAksi("Foto $i"); maju(300) }
  simpan("28-galeri-dipilih-gelap")
  klik("Selesai memilih foto")
  repeat(30){ if(rule.onAllNodesWithContentDescription(
     "Simpan, ekspor HD 4096").fetchSemanticsNodes().isNotEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  check(rule.onAllNodesWithContentDescription("Simpan, ekspor HD 4096")
   .fetchSemanticsNodes().isNotEmpty()){"editor tidak tercapai"}
  maju(1200); simpan("29-gridfoto-editor-gelap")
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
  klikAksi("Teks"); maju(900); simpan("31-gridfoto-sheet-teks-gelap")
  rule.onRoot().performTouchInput{swipeUp()}; maju(700)
  simpan("31b-gridfoto-sheet-teks-bawah-gelap")
  klik("Selesai, tutup sheet"); maju(700)
  klik("Simpan, ekspor HD 4096")
  repeat(120){ if(rule.onAllNodesWithContentDescription(
     "Kembali Mengedit").fetchSemanticsNodes().isNotEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  check(rule.onAllNodesWithContentDescription("Kembali Mengedit")
   .fetchSemanticsNodes().isNotEmpty()){"preview tidak tercapai"}
  maju(1000); simpan("32-gridfoto-preview-gelap") }
 @Test @Config(qualifiers="w393dp-h873dp-notnight-xhdpi")
 fun gridFotoEditorTerang(){
  pasangGaleri(6)
  rule.setContent{TemaBallerWorks(false){GridFotoScreen(false,Pengaturan())}}
  maju(1000); klik("Pilih foto dari galeri HP")
  Thread.sleep(1500); maju(1500)
  for(i in 1..6){ klikAksi("Foto $i"); maju(250) }
  klik("Selesai memilih foto")
  repeat(30){ if(rule.onAllNodesWithContentDescription(
     "Simpan, ekspor HD 4096").fetchSemanticsNodes().isNotEmpty())
     return@repeat; Thread.sleep(500); maju(500) }
  check(rule.onAllNodesWithContentDescription("Simpan, ekspor HD 4096")
   .fetchSemanticsNodes().isNotEmpty()){"editor tidak tercapai"}
  maju(1200); simpan("33-gridfoto-editor-terang")
  klikAksi("Tata letak"); maju(900)
  simpan("34-gridfoto-sheet-tata-terang") }
}

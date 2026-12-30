package id.ballerworks.featuregridfoto
import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class GridFotoV021Test{
 @Test fun lepasDuplikatHanyaSatuKemunculan(){
  // Melepas satu foto duplikat tidak melepas semua salinannya;
  // kemunculan terakhir yang pergi, urutan lain utuh.
  assertEquals(listOf("a","b","a"),
   togglePilihan(listOf("a","b","a","a"),"a"))
  assertEquals(listOf("a"),
   pilihGaleri(listOf("a","a"),"a"))
  assertEquals(emptyList<String>(),
   togglePilihan(listOf("a"),"a"))
  // Ketuk foto terpilih melepas satu kemunculan; menambah foto
  // baru tetap boleh sampai batas.
  assertEquals(listOf("a","b"),togglePilihan(listOf("a"),"b"))
  assertEquals(listOf("a","a"),
   togglePilihan(listOf("a","a"),"b",maks=2))}

 @Test fun statusIzinTerbatasAndroid14(){
  assertEquals(StatusIzinGaleri.TERBATAS,
   statusIzinGaleri(34,izinGambar=false,
    izinPilihanTerbatas=true,izinPenyimpanan=false))
  assertEquals(StatusIzinGaleri.PENUH,
   statusIzinGaleri(34,izinGambar=true,
    izinPilihanTerbatas=true,izinPenyimpanan=false))
  assertEquals(StatusIzinGaleri.PENUH,
   statusIzinGaleri(35,izinGambar=true,
    izinPilihanTerbatas=false,izinPenyimpanan=false))
  assertEquals(StatusIzinGaleri.TIDAK,
   statusIzinGaleri(34,izinGambar=false,
    izinPilihanTerbatas=false,izinPenyimpanan=false))
  // Android 13 tidak punya izin terbatas.
  assertEquals(StatusIzinGaleri.TIDAK,
   statusIzinGaleri(33,izinGambar=false,
    izinPilihanTerbatas=true,izinPenyimpanan=false))
  assertEquals(StatusIzinGaleri.PENUH,
   statusIzinGaleri(32,izinGambar=false,
    izinPilihanTerbatas=false,izinPenyimpanan=true))}

 @Test fun gesturCelahPapanTidakPunyaTarget(){
  // Dua sel dengan celah gap di tengah dan pad di tepi.
  val daftar=listOf(
   SelPola(0.05f,0.05f,0.42f,0.9f),
   SelPola(0.53f,0.05f,0.42f,0.9f))
  assertEquals(0,targetGesturPapan(
   daftar,Offset(0.25f,0.5f),jumlahFoto=2))
  assertEquals(1,targetGesturPapan(
   daftar,Offset(0.75f,0.5f),jumlahFoto=2))
  // Celah gap dan pad: tidak jatuh ke foto terpilih mana pun.
  assertNull(targetGesturPapan(
   daftar,Offset(0.5f,0.5f),jumlahFoto=2))
  assertNull(targetGesturPapan(
   daftar,Offset(0.01f,0.5f),jumlahFoto=2))
  assertNull(targetGesturPapan(
   daftar,Offset(0.5f,0.99f),jumlahFoto=2))
  // Slot kosong sesudah foto terakhir bukan target.
  assertNull(targetGesturPapan(
   daftar,Offset(0.75f,0.5f),jumlahFoto=1))
  assertNull(targetGesturPapan(
   daftar,Offset(Float.NaN,0.5f),jumlahFoto=2))}

 @Test fun ambangGesturMengikutiDensitas(){
  // Ambang balik 34dp: pada densitas 3 ambangnya 102px, jadi
  // usap 95px yang dulu lolos piksel mentah kini belum balik,
  // dan usap 120px tetap balik.
  assertNull(klasifikasiBalikDuaJari(
   Offset(95f,0f),1f,0f,false,ambangPx=102f))
  assertEquals(BalikDuaJari.HORIZONTAL,
   klasifikasiBalikDuaJari(
    Offset(120f,0f),1f,0f,false,ambangPx=102f))
  // Densitas rendah: ambang 34px, usap 40px sudah balik.
  assertEquals(BalikDuaJari.VERTIKAL,
   klasifikasiBalikDuaJari(
    Offset(0f,40f),1f,0f,false,ambangPx=34f))
  // Ambang gerak ketuk 10dp pada densitas 3 = 30px.
  assertTrue(ketukDuaJariLayakReset(
   180,29f,1f,0f,ambangGerakPx=30f))
  assertFalse(ketukDuaJariLayakReset(
   180,31f,1f,0f,ambangGerakPx=30f))
  // Ambang rusak jatuh ke bawaan lama, bukan nol.
  assertNull(klasifikasiBalikDuaJari(
   Offset(60f,0f),1f,0f,false,ambangPx=Float.NaN))}

 @Test fun kepalaEditorDuaBarisFontBesar(){
  assertFalse(kepalaEditorDuaBaris(1f,editor=true))
  assertFalse(kepalaEditorDuaBaris(1.05f,editor=true))
  assertTrue(kepalaEditorDuaBaris(1.15f,editor=true))
  assertTrue(kepalaEditorDuaBaris(2f,editor=true))
  // Hasil Akhir tanpa SIMPAN tetap satu baris.
  assertFalse(kepalaEditorDuaBaris(2f,editor=false))
  assertFalse(kepalaEditorDuaBaris(Float.NaN,editor=true))}

 @Test fun decodeEksporJpeg565FormatAlphaTetapArgb(){
  assertTrue(pakaiRgb565Ekspor("image/jpeg"))
  assertTrue(pakaiRgb565Ekspor("IMAGE/JPEG"))
  assertFalse(pakaiRgb565Ekspor("image/png"))
  assertFalse(pakaiRgb565Ekspor("image/webp"))
  assertFalse(pakaiRgb565Ekspor(null))}

 @Test fun penuhTampilMenutupSelTanpaBidangKosong(){
  // Bukti HP Mas 2026-12-11: sel hero atas pola hero4t
  // mode Penuh menyisakan bidang ungu 9 persen papan di
  // atas foto karena transform beku di bawah cover.
  // Render di luar animasi alih wajib menutup sel.
  val sel=selPola(polaDariKunci("hero4t"),2,2,12,0)[0]
  val beku=Sel(scale=0.82f,off=Offset(0f,0.089f),
   penuh=true)
  val tampil=transformTampil(beku,1600,1180,sel.w,sel.h,
   animasiAlih=false)
  assertTrue(tampil.scale>=1f,"skala tampil ${tampil.scale}")
  // Tepi atas/bawah foto tampil menutup tepi sel persis:
  // pusat foto +- setengah tinggi tampil melewati sel.
  val dasar=skalaDasarV512(true,1600,1180,sel.w,sel.h,0f)
  val tinggiTampil=1180f*dasar*tampil.scale
  val pusatY=sel.h/2f+tampil.off.y
  assertTrue(pusatY-tinggiTampil/2f<=0.0001f,
   "atas foto ${pusatY-tinggiTampil/2f}")
  assertTrue(pusatY+tinggiTampil/2f>=sel.h-0.0001f,
   "bawah foto ${pusatY+tinggiTampil/2f}")
  val lebarTampil=1600f*dasar*tampil.scale
  val pusatX=sel.w/2f+tampil.off.x
  assertTrue(pusatX-lebarTampil/2f<=0.0001f)
  assertTrue(pusatX+lebarTampil/2f>=sel.w-0.0001f)
  // Selama animasi alih pun Penuh wajib menutup sel.
  assertTrue(transformTampil(beku,1600,1180,
   sel.w,sel.h,animasiAlih=true).scale>=1f)
  // Mode Pas tidak diubah jaminan Penuh.
  val pas=Sel(scale=0.82f,off=Offset(0f,0.089f),
   penuh=false)
  assertEquals(0.82f,transformTampil(pas,1600,1180,
   sel.w,sel.h,animasiAlih=false).scale)}

 @Test fun papanHero4tPenuhRapiGapPadRapat(){
  // Gap/pad maksimum baru 16px kanvas 2400: sel memenuhi
  // papan dari pad ke 1-pad dan celah antar sel tipis,
  // bukan bidang kosong mencolok.
  val daftar=selPola(polaDariKunci("hero4t"),2,2,16,16)
  assertEquals(4,daftar.size)
  assertEquals(16f/2400f,daftar.minOf{it.x},0.0001f)
  assertEquals(16f/2400f,daftar.minOf{it.y},0.0001f)
  assertEquals(1f-16f/2400f,
   daftar.maxOf{it.x+it.w},0.0001f)
  assertEquals(1f-16f/2400f,
   daftar.maxOf{it.y+it.h},0.0001f)
  val celahY=daftar[1].y-(daftar[0].y+daftar[0].h)
  assertEquals(16f/2400f,celahY,0.0001f)}}

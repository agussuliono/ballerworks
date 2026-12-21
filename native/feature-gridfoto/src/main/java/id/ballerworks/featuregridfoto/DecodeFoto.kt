package id.ballerworks.featuregridfoto
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Sampel pangkat dua terkecil yang menjamin sisi terpanjang hasil decode <= maks. */
fun hitungSampelDecode(lebar:Int,tinggi:Int,maks:Int=1600):Int{
 require(maks>0)
 val terpanjang=max(lebar,tinggi)
 if(terpanjang<=maks)return 1
 var sampel=1
 while(ceil(terpanjang.toDouble()/(sampel*2))>maks)sampel*=2
 // Naikkan satu tingkat bila pembulatan decoder masih bisa melewati batas.
 if(ceil(terpanjang.toDouble()/sampel)>maks)sampel*=2
 return sampel
}

/** Koreksi orientasi EXIF sebagai data murni agar bisa diuji unit. */
data class KoreksiOrientasi(val rotasi:Float,val flipHorizontal:Boolean=false,val flipVertikal:Boolean=false)

fun koreksiOrientasiExif(orientasi:Int):KoreksiOrientasi? = when(orientasi){
 ExifInterface.ORIENTATION_FLIP_HORIZONTAL->KoreksiOrientasi(0f,flipHorizontal=true)
 ExifInterface.ORIENTATION_ROTATE_180->KoreksiOrientasi(180f)
 ExifInterface.ORIENTATION_FLIP_VERTICAL->KoreksiOrientasi(0f,flipVertikal=true)
 ExifInterface.ORIENTATION_TRANSPOSE->KoreksiOrientasi(90f,flipHorizontal=true)
 ExifInterface.ORIENTATION_ROTATE_90->KoreksiOrientasi(90f)
 ExifInterface.ORIENTATION_TRANSVERSE->KoreksiOrientasi(270f,flipHorizontal=true)
 ExifInterface.ORIENTATION_ROTATE_270->KoreksiOrientasi(270f)
 else->null
}

/** Matriks koreksi orientasi EXIF (termasuk flip transpose/transverse), null bila normal. */
fun matriksOrientasiExif(orientasi:Int):Matrix?{
 val k=koreksiOrientasiExif(orientasi)?:return null
 val m=Matrix()
 if(k.rotasi!=0f)m.setRotate(k.rotasi)
 if(k.flipHorizontal||k.flipVertikal)
  m.postScale(if(k.flipHorizontal)-1f else 1f,if(k.flipVertikal)-1f else 1f)
 return m
}

private fun kecilkanBilaPerlu(b:Bitmap,maks:Int):Bitmap{
 val terpanjang=max(b.width,b.height)
 if(terpanjang<=maks)return b
 val skala=maks.toDouble()/terpanjang
 val hasil=Bitmap.createScaledBitmap(
  b,max(1,(b.width*skala).roundToInt()),max(1,(b.height*skala).roundToInt()),true)
 if(hasil!==b)b.recycle()
 return hasil
}

// Bitmap tampil editor dibatasi lebih kecil daripada bitmap ekspor:
// editor hanya butuh ukuran papan layar, ekspor men-decode ulang dari
// Uri per sel secara berurutan pada resolusi lebih tinggi.
const val MAKS_BITMAP_TAMPIL=1280
const val MAKS_BITMAP_EKSPOR=3200

// Batas memori bitmap ekspor per sel: piksel total, bukan hanya sisi
// terpanjang. Batas sisi lama (MAKS_BITMAP_EKSPOR) membuat panorama
// 12000x1000 di sel persegi ter-decode 3000x250 lalu di-upscale buram,
// padahal sumbu tinggi yang menentukan ketajaman mode Penuh.
const val MAKS_PIKSEL_BITMAP_EKSPOR=12_000_000L
// Pengaman sisi sangat longgar: kanvas ekspor perangkat lunak tidak
// terikat batas tekstur GPU, dan batas piksel di atas yang menjaga
// memori, jadi panorama lebar tidak dipotong sumbu pendeknya.
const val MAKS_SISI_BITMAP_EKSPOR=32768

/**
 * Anggaran piksel satu bitmap ekspor. Koreksi EXIF membuat salinan
 * sementara selagi bitmap decode asal masih hidup, jadi anggaran
 * per bitmap dibagi dua. Puncak pasangan asal+salinan tetap setara
 * satu bitmap tanpa koreksi, bukan dua kali batas 12 MP.
 */
fun anggaranPikselDecodeEkspor(maksPiksel:Long,
 perluSalinanOrientasi:Boolean):Long{
 val aman=maksPiksel.coerceAtLeast(1L)
 return if(perluSalinanOrientasi)(aman/2L).coerceAtLeast(1L) else aman}

/**
 * Kebutuhan decode ekspor satu sel. lebar/tinggiDibutuhkan adalah
 * ukuran tampil ideal sesudah batas memori; sampel pangkat dua untuk
 * BitmapFactory; lebar/tinggiHasil perkiraan hasil decode sampel itu
 * (pembulatan ke atas). pikselHasil tidak pernah melewati maksPiksel
 * dan sisi hasil tidak melewati maksSisi, kecuali sumber 1 piksel.
 */
data class KebutuhanDecodeEkspor(
 val lebarDibutuhkan:Int,val tinggiDibutuhkan:Int,val sampel:Int,
 val lebarHasil:Int,val tinggiHasil:Int,val pikselHasil:Long)

/**
 * Fungsi murni kebutuhan decode ekspor dari rasio aspek sumber dan
 * kebutuhan dua sumbu tampil sel ekspor.
 *
 * lebar/tinggiSumber adalah ukuran sumber sesudah koreksi EXIF (yang
 * tampil di editor). lebar/tinggiSelPx ukuran sel pada kanvas ekspor.
 * penuh=true mode Penuh (cover, skala dasar sumbu terbesar),
 * penuh=false mode Pas (contain, skala dasar sumbu terkecil).
 * rotasi derajat putar pengguna: kebutuhan sel diputar balik ke sumbu
 * gambar, jadi rotasi 90 menukar sumbu dan sudut miring memperbesar
 * kotak kebutuhan secara konservatif. skala adalah zoom pengguna di
 * atas skala dasar Pas/Penuh. Kebutuhan tidak pernah meminta decode
 * melebihi ukuran sumber; bila kebutuhan ideal melewati batas
 * memori, kedua sumbu menyusut proporsional (rasio aspek utuh) dan
 * batas memori menang atas ketajaman.
 */
fun kebutuhanDecodeEkspor(lebarSumber:Int,tinggiSumber:Int,
 lebarSelPx:Int,tinggiSelPx:Int,penuh:Boolean,rotasi:Float=0f,
 skala:Float=1f,maksPiksel:Long=MAKS_PIKSEL_BITMAP_EKSPOR,
 maksSisi:Int=MAKS_SISI_BITMAP_EKSPOR):KebutuhanDecodeEkspor{
 val w=lebarSumber.coerceAtLeast(1);val h=tinggiSumber.coerceAtLeast(1)
 val selW=lebarSelPx.coerceAtLeast(1).toDouble()
 val selH=tinggiSelPx.coerceAtLeast(1).toDouble()
 val batasPiksel=maksPiksel.coerceAtLeast(1L)
 val batasSisi=maksSisi.coerceAtLeast(1)
 val skalaAman=if(skala.isFinite())skala.coerceIn(0.01f,16f) else 1f
 val rad=(if(rotasi.isFinite())rotasi else 0f)*Math.PI/180.0
 val cosAbs=abs(cos(rad));val sinAbs=abs(sin(rad))
 // Kotak sel dalam sumbu gambar sesudah rotasi dibalik.
 val lebarEfektif=cosAbs*selW+sinAbs*selH
 val tinggiEfektif=sinAbs*selW+cosAbs*selH
 val dasar=if(penuh)max(lebarEfektif/w,tinggiEfektif/h)
  else min(lebarEfektif/w,tinggiEfektif/h)
 // Gambar ekspor Penuh memakai skala dasar Crop tanpa rotasi
 // kali skala ternormalisasi (minimum cover rotasi): kebutuhan
 // persis max(dasarCrop*skala, coverRotasi). Skala lama di
 // bawah minimum tidak lagi kekurangan decode, dan zoom besar
 // terotasi tidak decode berlebih.
 val skalaIdeal=if(penuh)
  max(max(selW/w,selH/h)*skalaAman,dasar)
  else dasar*skalaAman
 var perluW=min(w.toDouble(),ceil(w*skalaIdeal)).coerceAtLeast(1.0)
 var perluH=min(h.toDouble(),ceil(h*skalaIdeal)).coerceAtLeast(1.0)
 // Batas memori: susutkan kedua sumbu proporsional.
 var faktor=1.0
 val pikselPerlu=perluW*perluH
 if(pikselPerlu>batasPiksel)
  faktor=min(faktor,sqrt(batasPiksel.toDouble()/pikselPerlu))
 val sisiPerlu=max(perluW,perluH)
 if(sisiPerlu>batasSisi)faktor=min(faktor,batasSisi/sisiPerlu)
 if(faktor<1.0){
  perluW=floor(perluW*faktor).coerceAtLeast(1.0)
  perluH=floor(perluH*faktor).coerceAtLeast(1.0)}
 val perluWi=perluW.toInt();val perluHi=perluH.toInt()
 fun hasil(sampel:Int):Pair<Int,Int> =
  (w+sampel-1)/sampel to (h+sampel-1)/sampel
 // Sampel terbesar yang hasil decode-nya masih menutup kebutuhan.
 var sampel=1
 while(sampel<max(w,h)){
  val (hw,hh)=hasil(sampel*2)
  if(hw>=perluWi&&hh>=perluHi)sampel*=2 else break}
 // Granularitas pangkat dua bisa membuat hasil jauh di atas batas
 // memori walau kebutuhannya di bawah batas; batas memori menang.
 while(sampel<(1 shl 30)){
  val (hw,hh)=hasil(sampel)
  if(hw.toLong()*hh>batasPiksel||max(hw,hh)>batasSisi)sampel*=2
  else break}
 val (hasilW,hasilH)=hasil(sampel)
 return KebutuhanDecodeEkspor(perluWi,perluHi,sampel,
  hasilW,hasilH,hasilW.toLong()*hasilH)
}

private fun bacaOrientasiExif(ctx:Context,uri:Uri):Int=try{
 ctx.contentResolver.openInputStream(uri)?.use{
  ExifInterface(it).getAttributeInt(
   ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)}
  ?:ExifInterface.ORIENTATION_NORMAL
}catch(e:Exception){ExifInterface.ORIENTATION_NORMAL}

/** Kecilkan proporsional hanya bila piksel/sisi melewati batas. */
private fun kecilkanKeBatasMemori(b:Bitmap,maksPiksel:Long,
 maksSisi:Int):Bitmap{
 val piksel=b.width.toLong()*b.height
 val sisi=max(b.width,b.height)
 if(piksel<=maksPiksel&&sisi<=maksSisi)return b
 var faktor=1.0
 if(piksel>maksPiksel)
  faktor=min(faktor,sqrt(maksPiksel.toDouble()/piksel))
 if(sisi>maksSisi)faktor=min(faktor,maksSisi.toDouble()/sisi)
 val hasil=Bitmap.createScaledBitmap(b,
  max(1,floor(b.width*faktor).toInt()),
  max(1,floor(b.height*faktor).toInt()),true)
 if(hasil!==b)b.recycle()
 return hasil
}

/**
 * JPEG selalu opak, jadi bitmap ekspornya cukup RGB_565
 * (2 byte/piksel, separuh ARGB_8888): puncak decode 12 MP turun
 * dari 48MB ke 24MB. Format ber-alpha (PNG/WebP) tetap ARGB
 * supaya transparansi Pas tidak hilang. Penyaringan bilinear
 * saat menggambar ke kanvas ARGB menghaluskan kuantisasi 565.
 */
fun pakaiRgb565Ekspor(mime:String?):Boolean=
 mime.equals("image/jpeg",ignoreCase=true)

/**
 * Decode ekspor satu sel dari Uri memakai kebutuhanDecodeEkspor:
 * panorama/portrait ekstrem tidak buram karena sumbu pendeknya tidak
 * ikut terpotong batas sisi terpanjang, dan memori dibatasi piksel
 * total. Orientasi EXIF dikoreksi sama seperti decodeSampel.
 */
fun decodeEkspor(ctx:Context,uri:Uri,lebarSelPx:Int,tinggiSelPx:Int,
 penuh:Boolean,rotasi:Float=0f,skala:Float=1f,
 maksPiksel:Long=MAKS_PIKSEL_BITMAP_EKSPOR,
 maksSisi:Int=MAKS_SISI_BITMAP_EKSPOR):Bitmap?{
 val batas=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 ctx.contentResolver.openInputStream(uri)?.use{
  BitmapFactory.decodeStream(it,null,batas)}
 if(batas.outWidth<=0||batas.outHeight<=0)return null
 val orientasi=bacaOrientasiExif(ctx,uri)
 val koreksi=koreksiOrientasiExif(orientasi)
 val tukarSumbu=koreksi?.rotasi.let{it==90f||it==270f}
 val anggaran=anggaranPikselDecodeEkspor(maksPiksel,koreksi!=null)
 val kebutuhan=kebutuhanDecodeEkspor(
  if(tukarSumbu)batas.outHeight else batas.outWidth,
  if(tukarSumbu)batas.outWidth else batas.outHeight,
  lebarSelPx,tinggiSelPx,penuh,rotasi,skala,anggaran,maksSisi)
 val opsi=BitmapFactory.Options().apply{
  inSampleSize=kebutuhan.sampel
  inPreferredConfig=if(pakaiRgb565Ekspor(batas.outMimeType))
   Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888}
 var bitmap=ctx.contentResolver.openInputStream(uri)?.use{
  BitmapFactory.decodeStream(it,null,opsi)}?:return null
 try{
  val matriks=matriksOrientasiExif(orientasi)
  if(matriks!=null){
   val tegak=try{
    Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,
     matriks,true)
   }catch(e:Exception){null}
   if(tegak!=null&&tegak!==bitmap){bitmap.recycle();bitmap=tegak}}
  // Pengaman terakhir decoder OEM yang membulatkan sampel.
  return kecilkanKeBatasMemori(bitmap,
   anggaran,maksSisi.coerceAtLeast(1))
 }catch(e:OutOfMemoryError){
  // createBitmap/createScaledBitmap OOM: bitmap lokal
  // dibebaskan dulu, lalu OOM diteruskan ke pemanggil.
  if(!bitmap.isRecycled)bitmap.recycle()
  throw e
 }catch(e:Exception){
  if(!bitmap.isRecycled)bitmap.recycle()
  return null
 }
}

fun decodeSampel(ctx:Context,uri:Uri,maks:Int=MAKS_BITMAP_TAMPIL):Bitmap?{
 val batas=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,batas)}
 if(batas.outWidth<=0||batas.outHeight<=0)return null
 val opsi=BitmapFactory.Options().apply{
  inSampleSize=hitungSampelDecode(batas.outWidth,batas.outHeight,maks)
  inPreferredConfig=Bitmap.Config.ARGB_8888}
 var bitmap=ctx.contentResolver.openInputStream(uri)?.use{
  BitmapFactory.decodeStream(it,null,opsi)}?:return null
 try{
 // Pengaman terakhir: decoder OEM yang membulatkan sampel tidak boleh melewati batas.
 bitmap=kecilkanBilaPerlu(bitmap,maks)
 val orientasi=bacaOrientasiExif(ctx,uri)
 val matriks=matriksOrientasiExif(orientasi)?:return bitmap
 val tegak=try{
  Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matriks,true)
 }catch(e:Exception){return bitmap}
 if(tegak!==bitmap){bitmap.recycle();bitmap=tegak}
 return kecilkanBilaPerlu(bitmap,maks)
 }catch(e:OutOfMemoryError){
  if(!bitmap.isRecycled)bitmap.recycle()
  throw e
 }catch(e:Exception){
  // Gagal di tengah pemrosesan: bitmap sumber tidak boleh bocor.
  if(!bitmap.isRecycled)bitmap.recycle()
  return null
 }
}

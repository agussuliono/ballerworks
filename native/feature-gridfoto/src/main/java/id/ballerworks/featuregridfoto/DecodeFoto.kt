package id.ballerworks.featuregridfoto
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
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

/** Pembulatan dimensi tanpa overflow Int pada metadata foto rusak. */
private fun bagiAtas(ukuran:Int,sampel:Int):Int=
 ((ukuran.coerceAtLeast(1).toLong()+sampel-1L)/sampel).toInt()
private const val SAMPEL_MAKS=1 shl 30

/** Sampel pangkat dua terkecil yang menjamin sisi terpanjang hasil decode <= maks.
 * Untuk dimensi ekstrem Int, sampel terbesar yang dapat direpresentasikan
 * dipakai dan batas akhir tetap ditegakkan oleh resize. */
fun hitungSampelDecode(lebar:Int,tinggi:Int,maks:Int=1600):Int{
 require(maks>0)
 val terpanjang=max(lebar,tinggi).coerceAtLeast(1)
 var sampel=1
 while(sampel<SAMPEL_MAKS&&bagiAtas(terpanjang,sampel)>maks)sampel*=2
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
 * Anggaran piksel satu bitmap ekspor. Koreksi EXIF tidak lagi
 * membuat salinan bitmap: orientasi dilipat ke matriks gambar
 * ekspor (HasilDecodeEkspor.koreksi), jadi anggaran penuh dipakai
 * satu bitmap. Pembagian dua lama membuat foto portrait EXIF
 * 3000x4000 di sel 4096 ter-decode 1500x2000 lalu di-upscale
 * 2,7x buram. Parameter salinan dipertahankan untuk pemanggil
 * lama dan tidak lagi mengurangi anggaran.
 */
fun anggaranPikselDecodeEkspor(maksPiksel:Long,
 perluSalinanOrientasi:Boolean):Long=maksPiksel.coerceAtLeast(1L)

/**
 * Kebutuhan decode ekspor satu sel. lebar/tinggiDibutuhkan adalah
 * ukuran tampil ideal sesudah batas memori; sampel pangkat dua untuk
 * BitmapFactory; lebar/tinggiHasil perkiraan hasil decode sampel itu
 * (pembulatan ke atas). pikselHasil tidak pernah melewati maksPiksel
 * dan sisi hasil tidak melewati maksSisi, kecuali sumber 1 piksel.
 */
data class KebutuhanDecodeEkspor(
 val lebarDibutuhkan:Int,val tinggiDibutuhkan:Int,val sampel:Int,
 val lebarHasil:Int,val tinggiHasil:Int,val pikselHasil:Long,
 // True bila hasil sampel pangkat dua yang menutup kebutuhan
 // melewati anggaran memori: decode presisi per strip ke ukuran
 // dibutuhkan persis, bukan menaikkan sampel sampai hasil jauh
 // di bawah kebutuhan (upscale buram di kanvas ekspor).
 val presisi:Boolean=false)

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
  bagiAtas(w,sampel) to bagiAtas(h,sampel)
 // Sampel terbesar yang hasil decode-nya masih menutup kebutuhan.
 var sampel=1
 while(sampel<SAMPEL_MAKS&&sampel<max(w,h)){
  val (hw,hh)=hasil(sampel*2)
  if(hw>=perluWi&&hh>=perluHi)sampel*=2 else break}
 val (sampelW,sampelH)=hasil(sampel)
 // Granularitas pangkat dua bisa membuat hasil sampel jauh di
 // atas anggaran walau kebutuhannya di bawah anggaran (sumber
 // 6000x4000 sel 4096: sampel 1 hasil 24 MP, sampel 2 hasil
 // 3000x2000 di-upscale 2x). Jalur presisi men-decode per strip
 // ke ukuran dibutuhkan persis dalam anggaran yang sama.
 val presisi=sampelW.toLong()*sampelH>batasPiksel||
  max(sampelW,sampelH)>batasSisi
 val hasilW=if(presisi)perluWi else sampelW
 val hasilH=if(presisi)perluHi else sampelH
 return KebutuhanDecodeEkspor(perluWi,perluHi,sampel,
  hasilW,hasilH,hasilW.toLong()*hasilH,presisi)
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
 * Hasil decode ekspor: bitmap mentah apa adanya dari berkas dan
 * koreksi orientasi EXIF yang dilipat pemanggil ke matriks
 * gambar. Tanpa salinan bitmap terotasi, anggaran piksel penuh
 * untuk satu bitmap dan foto portrait EXIF tidak lagi
 * ter-decode separuh lalu di-upscale buram.
 */
data class HasilDecodeEkspor(val bitmap:Bitmap,
 val koreksi:KoreksiOrientasi?){
 val lebarEfektif:Int get()=
  if(koreksi?.rotasi==90f||koreksi?.rotasi==270f)
   bitmap.height else bitmap.width
 val tinggiEfektif:Int get()=
  if(koreksi?.rotasi==90f||koreksi?.rotasi==270f)
   bitmap.width else bitmap.height}

/** Ukuran target decode presisi dalam sumbu berkas mentah:
 * kebutuhan dihitung dalam sumbu sesudah koreksi EXIF, jadi
 * rotasi 90/270 menukar sumbunya kembali. */
fun targetDecodePresisi(lebarDibutuhkan:Int,
 tinggiDibutuhkan:Int,tukarSumbu:Boolean):Pair<Int,Int> =
 if(tukarSumbu)tinggiDibutuhkan.coerceAtLeast(1) to
  lebarDibutuhkan.coerceAtLeast(1)
 else lebarDibutuhkan.coerceAtLeast(1) to
  tinggiDibutuhkan.coerceAtLeast(1)

/** Ukuran pita target adaptif: satu strip tidak meminta lebih dari
 * anggaran piksel sementara, termasuk overlap dan pembulatan sampel. */
internal fun tinggiStripTargetAman(lebarSumber:Int,tinggiSumber:Int,
 targetH:Int,sampel:Int,maksPiksel:Long=2_000_000L):Int{
 if(lebarSumber<=0||tinggiSumber<=0||targetH<=0||sampel<=0)return 0
 val lebarDecode=bagiAtas(lebarSumber,sampel)
 val barisDecode=maksPiksel/lebarDecode
 // Empat baris overlap + pembulatan sisi strip.
 if(barisDecode<=6L)return 0
 val tinggiSumberAman=(barisDecode-6L).coerceAtMost(tinggiSumber.toLong())*
  min(sampel.toLong(),tinggiSumber.toLong())
 val target=(tinggiSumberAman.toDouble()*targetH/tinggiSumber)
 return floor(target).coerceIn(0.0,384.0).toInt()
}

/**
 * Decode presisi per strip mendatar dengan BitmapRegionDecoder:
 * tiap strip sumber di-decode pada sampel cover lalu digambar
 * berskala ke bitmap target ukuran dibutuhkan persis. Puncak
 * memori hanya bitmap target dalam anggaran plus satu strip,
 * bukan bitmap sumber utuh. Overlap dua baris sampel di tiap
 * sambungan strip menjaga penyaringan bilinear tidak berjahit.
 * Null bila format tidak didukung region decoder atau gagal;
 * pemanggil jatuh ke decode sampel biasa.
 */
private fun decodePresisiStrip(ctx:Context,uri:Uri,
 lebarSumber:Int,tinggiSumber:Int,targetW:Int,targetH:Int,
 sampel:Int,config:Bitmap.Config):Bitmap?{
 var target:Bitmap?=null
 try{
  val decoder=ctx.contentResolver.openInputStream(uri)?.use{
   BitmapRegionDecoder.newInstance(it,false)}?:return null
  try{
   if(decoder.width!=lebarSumber||decoder.height!=tinggiSumber)return null
   val hasil=Bitmap.createBitmap(targetW,targetH,config)
   target=hasil
   val kanvas=Canvas(hasil)
   val cat=Paint(Paint.FILTER_BITMAP_FLAG)
   val bandTarget=tinggiStripTargetAman(lebarSumber,tinggiSumber,targetH,sampel)
   if(bandTarget<=0){hasil.recycle();return null}
   var dstY=0
   while(dstY<targetH){
    val dstY1=min(targetH,dstY+bandTarget)
    val srcY0=floor(dstY.toDouble()*tinggiSumber/targetH)
     .toInt().coerceIn(0,tinggiSumber-1)
    val srcY1=ceil(dstY1.toDouble()*tinggiSumber/targetH)
     .toInt().coerceIn(srcY0+1,tinggiSumber)
    val overlap=(sampel.toLong()*2L).coerceAtMost(tinggiSumber.toLong()).toInt().coerceAtLeast(1)
    val stripY0=max(0,srcY0-overlap)
    val stripY1=min(tinggiSumber.toLong(),srcY1.toLong()+overlap).toInt()
    val opsi=BitmapFactory.Options().apply{
     inSampleSize=sampel;inPreferredConfig=config}
    val strip=decoder.decodeRegion(
     Rect(0,stripY0,lebarSumber,stripY1),opsi)?:run{
      hasil.recycle();return null}
    try{
     // Kotak sumber di dalam strip untuk pita target ini:
     // posisi strip ter-decode diskala sampel dari berkas.
     val skalaStripY=strip.height.toDouble()/
      (stripY1-stripY0).coerceAtLeast(1)
     val srcAtas=floor((srcY0-stripY0)*skalaStripY).toInt()
      .coerceIn(0,strip.height-1)
     val srcBawah=ceil((srcY1-stripY0)*skalaStripY).toInt()
      .coerceIn(srcAtas+1,strip.height)
     kanvas.drawBitmap(strip,
      Rect(0,srcAtas,strip.width,srcBawah),
      RectF(0f,dstY.toFloat(),targetW.toFloat(),
       dstY1.toFloat()),cat)
    }finally{if(!strip.isRecycled)strip.recycle()}
    dstY=dstY1}
   return hasil
  }finally{decoder.recycle()}
 }catch(e:OutOfMemoryError){
  target?.let{if(!it.isRecycled)it.recycle()}
  return null
 }catch(e:Exception){
  target?.let{if(!it.isRecycled)it.recycle()}
  return null}}

/**
 * Decode ekspor satu sel dari Uri memakai kebutuhanDecodeEkspor:
 * panorama/portrait ekstrem tidak buram karena sumbu pendeknya
 * tidak ikut terpotong batas sisi terpanjang, memori dibatasi
 * piksel total, dan granularitas sampel pangkat dua ditutup
 * decode presisi per strip. Orientasi EXIF dikembalikan sebagai
 * koreksi untuk matriks gambar, bukan salinan bitmap.
 */
fun decodeEkspor(ctx:Context,uri:Uri,lebarSelPx:Int,tinggiSelPx:Int,
 penuh:Boolean,rotasi:Float=0f,skala:Float=1f,
 maksPiksel:Long=MAKS_PIKSEL_BITMAP_EKSPOR,
 maksSisi:Int=MAKS_SISI_BITMAP_EKSPOR):HasilDecodeEkspor?{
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
 val config=if(pakaiRgb565Ekspor(batas.outMimeType))
  Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
 if(kebutuhan.presisi){
  val (targetW,targetH)=targetDecodePresisi(
   kebutuhan.lebarDibutuhkan,kebutuhan.tinggiDibutuhkan,
   tukarSumbu)
  val presisi=decodePresisiStrip(ctx,uri,batas.outWidth,
   batas.outHeight,targetW,targetH,kebutuhan.sampel,config)
  if(presisi!=null)return HasilDecodeEkspor(presisi,koreksi)}
 // Jalur sampel biasa, juga cadangan bila strip tidak bisa:
 // sampel dinaikkan sampai hasil masuk anggaran memori.
 var sampel=kebutuhan.sampel
 while(sampel<SAMPEL_MAKS){
  val hw=bagiAtas(batas.outWidth,sampel)
  val hh=bagiAtas(batas.outHeight,sampel)
  if(hw.toLong()*hh>anggaran||
   max(hw,hh)>maksSisi.coerceAtLeast(1))sampel*=2
  else break}
 val opsi=BitmapFactory.Options().apply{
  inSampleSize=sampel;inPreferredConfig=config}
 var bitmap=ctx.contentResolver.openInputStream(uri)?.use{
  BitmapFactory.decodeStream(it,null,opsi)}?:return null
 try{
  // Pengaman terakhir decoder OEM yang membulatkan sampel.
  bitmap=kecilkanKeBatasMemori(bitmap,
   anggaran,maksSisi.coerceAtLeast(1))
  return HasilDecodeEkspor(bitmap,koreksi)
 }catch(e:OutOfMemoryError){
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

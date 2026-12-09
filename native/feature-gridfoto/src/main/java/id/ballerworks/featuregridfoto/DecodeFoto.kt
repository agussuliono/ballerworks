package id.ballerworks.featuregridfoto
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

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

fun decodeSampel(ctx:Context,uri:Uri,maks:Int=1600):Bitmap?{
 val batas=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,batas)}
 if(batas.outWidth<=0||batas.outHeight<=0)return null
 val opsi=BitmapFactory.Options().apply{
  inSampleSize=hitungSampelDecode(batas.outWidth,batas.outHeight,maks)}
 var bitmap=ctx.contentResolver.openInputStream(uri)?.use{
  BitmapFactory.decodeStream(it,null,opsi)}?:return null
 try{
 // Pengaman terakhir: decoder OEM yang membulatkan sampel tidak boleh melewati batas.
 bitmap=kecilkanBilaPerlu(bitmap,maks)
 val orientasi=try{
  ctx.contentResolver.openInputStream(uri)?.use{
   ExifInterface(it).getAttributeInt(
    ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)}
   ?:ExifInterface.ORIENTATION_NORMAL
 }catch(e:Exception){ExifInterface.ORIENTATION_NORMAL}
 val matriks=matriksOrientasiExif(orientasi)?:return bitmap
 val tegak=try{
  Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matriks,true)
 }catch(e:Exception){return bitmap}
 if(tegak!==bitmap){bitmap.recycle();bitmap=tegak}
 return kecilkanBilaPerlu(bitmap,maks)
 }catch(e:Exception){
  // Gagal di tengah pemrosesan: bitmap sumber tidak boleh bocor.
  if(!bitmap.isRecycled)bitmap.recycle()
  return null
 }
}

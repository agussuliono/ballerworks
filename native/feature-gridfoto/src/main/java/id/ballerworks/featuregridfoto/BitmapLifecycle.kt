package id.ballerworks.featuregridfoto
import android.graphics.Bitmap

/**
 * Kunci bersama ekspor dan pembebasan bitmap sumber: recycle tidak boleh
 * berjalan saat ekspor masih menggambar bitmap yang sama, dan sebaliknya.
 */
internal val kunciBitmapSumber=Any()

/** Item lama yang tidak lagi dipakai daftar baru (perbandingan identitas). */
fun <T> yangDibebaskan(lama:List<T>,baru:List<T>):List<T> =
 lama.filter{ item -> baru.none{ it===item } }

/** Bebaskan bitmap yang tidak lagi dimiliki layar, kecuali yang masih dipakai. */
fun bebaskanBitmaps(bitmaps:List<Bitmap>,kecuali:List<Bitmap> =emptyList()){
 synchronized(kunciBitmapSumber){
  yangDibebaskan(bitmaps,kecuali).forEach{
   if(!it.isRecycled)it.recycle()
  }
 }
}

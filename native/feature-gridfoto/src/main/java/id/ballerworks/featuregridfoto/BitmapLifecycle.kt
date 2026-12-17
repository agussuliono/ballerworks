package id.ballerworks.featuregridfoto
import android.graphics.Bitmap
import java.util.concurrent.locks.ReentrantLock

/**
 * Kunci bersama gambar ekspor dari bitmap sumber dan pembebasan bitmap:
 * recycle tidak boleh berjalan saat ekspor masih menggambar bitmap yang
 * sama. Kunci hanya ditahan selama menggambar, tidak selama kompresi
 * JPEG, sehingga hapus foto tidak menunggu kompresi selesai.
 */
internal val kunciBitmapSumber=ReentrantLock()

/** Item lama yang tidak lagi dipakai daftar baru (perbandingan identitas). */
fun <T> yangDibebaskan(lama:List<T>,baru:List<T>):List<T> =
 lama.filter{ item -> baru.none{ it===item } }

/**
 * Bebaskan bitmap yang tidak lagi dimiliki layar, kecuali yang masih
 * dipakai. Bila ekspor sedang menggambar, pembebasan diantrekan di
 * thread latar supaya thread UI tidak pernah menunggu kunci.
 */
fun bebaskanBitmaps(bitmaps:List<Bitmap>,kecuali:List<Bitmap> =emptyList()){
 val target=yangDibebaskan(bitmaps,kecuali)
 if(target.isEmpty())return
 fun bebaskan(){target.forEach{if(!it.isRecycled)it.recycle()}}
 if(kunciBitmapSumber.tryLock()){
  try{bebaskan()}finally{kunciBitmapSumber.unlock()}
 }else{
  Thread{
   kunciBitmapSumber.lock()
   try{bebaskan()}finally{kunciBitmapSumber.unlock()}
  }.apply{isDaemon=true;start()}
 }
}

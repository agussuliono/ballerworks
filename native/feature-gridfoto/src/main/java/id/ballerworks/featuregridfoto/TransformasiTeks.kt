package id.ballerworks.featuregridfoto

import androidx.compose.ui.geometry.Offset
import id.ballerworks.coredata.Pengaturan
import id.ballerworks.coredata.normalisasiRotasiTeks
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Seluruh transformasi tersimpan dalam koordinat papan, bukan piksel layar. */
internal data class TransformasiTeks(val pusat:Offset,val ukuran:Float,val rotasi:Float){
 companion object {
  val Awal=TransformasiTeks(Offset(.5f,.8f),11f,0f)
  fun dari(p:Pengaturan)=TransformasiTeks(Offset(p.gfTeksX,p.gfTeksY),
   p.gfTeksUkuran,p.gfTeksRotasi)
 }
 fun ke(p:Pengaturan)=p.copy(gfTeksX=pusat.x,gfTeksY=pusat.y,
  gfTeksUkuran=ukuran,gfTeksRotasi=normalisasiRotasiTeks(rotasi))
}

/** 1.6% papan menjaga anti-alias/ujung bayangan dari clip sudut
 * papan 5dp di viewport kompak. Dipakai hanya untuk clamp, bukan hit test. */
internal const val MARGIN_AMAN_TEKS=.016f

internal data class UkuranKaryaTeks(val lebar:Float,val tinggi:Float){
 /** AABB dari bidang glyph/padding/stroke, bukan hanya baseline huruf. */
 fun putar(derajat:Float):UkuranKaryaTeks{
  val a=Math.toRadians(normalisasiRotasiTeks(derajat).toDouble())
  val c=abs(cos(a)).toFloat(); val s=abs(sin(a)).toFloat()
  return UkuranKaryaTeks(lebar*c+tinggi*s,lebar*s+tinggi*c)
 }
}
internal fun putarOffset(p:Offset,derajat:Float):Offset{
 val a=Math.toRadians(normalisasiRotasiTeks(derajat).toDouble())
 val c=cos(a).toFloat();val s=sin(a).toFloat()
 return Offset(p.x*c-p.y*s,p.x*s+p.y*c)
}

/** Hit test inverse-rotate: bidang sentuh minimum 48dp; sudut kosong
 * di luar bidang rotasi tidak menelan gestur foto. */
internal fun kenaTeks(titik:Offset,transform:TransformasiTeks,
 ukuran:UkuranKaryaTeks,minimal:Float):Boolean{
 val lokal=putarOffset(titik-transform.pusat,-transform.rotasi)
 return abs(lokal.x)<=maxOf(ukuran.lebar,minimal)/2f&&
  abs(lokal.y)<=maxOf(ukuran.tinggi,minimal)/2f
}

/** Update mentah mempertahankan jangkar cubit dan sudut bebas.
 * Menjepit ukuran tidak menyebabkan pusat melompat saat mencapai batas. */
internal fun transformasiTeksDariGestur(awal:TransformasiTeks,
 centroidLama:Offset,centroidBaru:Offset,zoom:Float,deltaRotasi:Float):TransformasiTeks{
 val ukuranAwal=if(awal.ukuran.isFinite())awal.ukuran.coerceIn(UKURAN_TEKS_MIN,UKURAN_TEKS_MAX) else 11f
 val z=if(zoom.isFinite()&&zoom>0f)zoom else 1f
 val ukuran=(ukuranAwal*z).coerceIn(UKURAN_TEKS_MIN,UKURAN_TEKS_MAX)
 val d=if(deltaRotasi.isFinite())deltaRotasi else 0f
 val pusat=centroidBaru+putarOffset((awal.pusat-centroidLama)*(ukuran/ukuranAwal),d)
 return TransformasiTeks(pusat,ukuran,normalisasiRotasiTeks(awal.rotasi+d))
}
internal data class PanduanTransformasiTeks(val transform:TransformasiTeks,
 val x:Float?,val y:Float?,val sudut:Float?)
internal fun snapTransformasiTeks(mentah:TransformasiTeks,
 ukuran:UkuranKaryaTeks,ambang:Float,snapSudut:Boolean=true,
 sementara:Boolean=false):PanduanTransformasiTeks{
 val target=if(snapSudut)snapRotasi(mentah.rotasi) else mentah.rotasi
 val rotasi=if(snapSudut&&sementara)snapRotasiHalus(mentah.rotasi) else target
 val luar=ukuran.putar(rotasi)
 val posisi=snapPosisiTeks(mentah.pusat,
  luar.lebar+2f*MARGIN_AMAN_TEKS,luar.tinggi+2f*MARGIN_AMAN_TEKS,ambang)
 val asal=jagaPusatTeks(mentah.pusat,luar.lebar+2f*MARGIN_AMAN_TEKS,
  luar.tinggi+2f*MARGIN_AMAN_TEKS)
 val pusat=if(sementara)Offset(
  tarikMagnetTeks(asal.x,posisi.panduanX,ambang),
  tarikMagnetTeks(asal.y,posisi.panduanY,ambang)) else posisi.posisi
 val cardinal=target.takeIf{snapSudut&&it%90f==0f}
 return PanduanTransformasiTeks(mentah.copy(pusat=pusat,rotasi=rotasi),
  posisi.panduanX,posisi.panduanY,cardinal)
}

/** Tarikan magnet kontinu pada batas zona, keras hanya saat melepas. */
internal fun tarikMagnetTeks(mentah:Float,target:Float?,ambang:Float):Float{
 if(target==null||!ambang.isFinite()||ambang<=0f)return mentah
 val zona=ambang.coerceAtMost(.035f)
 val d=abs(mentah-target)/zona
 val f=((d-.45f)/.55f).coerceIn(0f,1f)
 val easing=f*f*(3f-2f*f)
 return target+(mentah-target)*easing
}

/** Riwayat lokal transformasi teks saja; tanpa bitmap, isi teks, atau laporan.
 * Satu entri per aksi selesai, bukan per frame. Cabang baru menghapus redo. */
internal data class RiwayatTransformasiTeks(
 val sebelum:List<TransformasiTeks> = emptyList(),
 val sesudah:List<TransformasiTeks> = emptyList()){
 fun catat(awal:TransformasiTeks,akhir:TransformasiTeks)=
  if(awal==akhir)this else copy(sebelum=(sebelum+awal).takeLast(24),sesudah=emptyList())
 fun urungkan(kini:TransformasiTeks):Pair<RiwayatTransformasiTeks,TransformasiTeks>?=
  sebelum.lastOrNull()?.let{copy(sebelum=sebelum.dropLast(1),
   sesudah=(sesudah+kini).takeLast(24)) to it}
 fun ulangi(kini:TransformasiTeks):Pair<RiwayatTransformasiTeks,TransformasiTeks>?=
  sesudah.lastOrNull()?.let{copy(sebelum=(sebelum+kini).takeLast(24),
   sesudah=sesudah.dropLast(1)) to it}
}

internal fun batasiTransformasiTeks(t:TransformasiTeks,ukuran:UkuranKaryaTeks):TransformasiTeks{
 val luar=ukuran.putar(t.rotasi)
 return t.copy(pusat=jagaPusatTeks(t.pusat,
  luar.lebar+2f*MARGIN_AMAN_TEKS,luar.tinggi+2f*MARGIN_AMAN_TEKS))
}

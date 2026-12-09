package id.ballerworks.coredata
import android.content.Context

/**
 * Pengaturan permanen BallerWorks: disimpan di SharedPreferences
 * "ballerworks" — nama berkas yang sama dengan yang dibaca galeri v5.12
 * (kunci "tema") — supaya tema/tanggal otomatis/getar/toleransi Flexlink
 * dan setup Grid Foto selamat dari aplikasi ditutup, bukan hanya sesi.
 * Foto Grid Foto TIDAK disimpan (aturan v5.12: foto mulai kosong).
 */
data class Pengaturan(
 val tema:String="sistem",            // gelap|terang|sistem
 val tanggalOtomatis:Boolean=true,
 val getar:Boolean=true,
 val tolBawah:Int=-10,
 val tolAtas:Int=60,
 // Setup Grid Foto (autosave v5.12 tanpa data foto)
 val gfGap:Int=6, val gfPad:Int=0, val gfRadius:Int=0,
 val gfBg:String="#000000", val gfTepiBulat:Boolean=false,
 val gfKolomKustom:Int=2, val gfBarisKustom:Int=2,
 val gfTeks:String="BCP G5", val gfTeksUkuran:Float=11f,
 val gfTeksGaya:String="shadow",      // polos|tepi|shadow|kustom
 val gfTeksWarna:String="#ffffff",
 val gfTepiOn:Boolean=false, val gfTepiWarna:String="#0B1220",
 val gfTepiTebal:Int=15, val gfTimbul:Boolean=false,
 val gfBayanganOn:Boolean=true, val gfBayanganWarna:String="#0B1220",
 val gfBayanganSet:Boolean=false,
 val gfLatarOn:Boolean=false, val gfLatarWarna:String="#0B1220",
 /** Pola favorit per jumlah foto (gfPolaFav v5.12): "8=ref8;6=grid6". */
 val gfPolaFav:String=""
){
 fun polaFavorit(jumlah:Int):String? =
  gfPolaFav.split(';').firstNotNullOfOrNull{ entri ->
   val p=entri.split('=',limit=2)
   if(p.size==2&&p[0].toIntOrNull()==jumlah&&p[1].isNotBlank())p[1] else null }
 fun denganPolaFavorit(jumlah:Int,kunci:String):Pengaturan{
  if(jumlah !in 1..10||kunci=="custom"||kunci.isBlank())return this
  val peta=gfPolaFav.split(';').mapNotNull{ entri ->
   val p=entri.split('=',limit=2)
   val n=p.getOrNull(0)?.toIntOrNull()
   if(n!=null&&p.size==2&&p[1].isNotBlank())n to p[1] else null }.toMap().toMutableMap()
  peta[jumlah]=kunci
  return copy(gfPolaFav=peta.entries.sortedBy{it.key}
   .joinToString(";"){"${it.key}=${it.value}"})
 }
 private fun warnaSah(hex:String,bawaan:String):String=
  if(hex.matches(Regex("#[0-9a-fA-F]{6}")))hex else bawaan
 /** Nilai dijepit ke rentang v5.12 agar data rusak tidak merusak layar. */
 fun ternormalisasi():Pengaturan=copy(
  tema=if(tema in setOf("gelap","terang","sistem"))tema else "sistem",
  tolBawah=tolBawah.coerceIn(-999,999), tolAtas=tolAtas.coerceIn(-999,999),
  gfGap=gfGap.coerceIn(0,60), gfPad=gfPad.coerceIn(0,80),
  gfRadius=gfRadius.coerceIn(0,60),
  gfKolomKustom=gfKolomKustom.coerceIn(1,5),
  gfBarisKustom=gfBarisKustom.coerceIn(1,5),
  gfTeks=gfTeks.take(40),
  gfTeksUkuran=if(gfTeksUkuran.isNaN()||gfTeksUkuran.isInfinite())11f
   else gfTeksUkuran.coerceIn(4f,22f),
  gfTeksGaya=if(gfTeksGaya in setOf("polos","tepi","shadow","kustom"))gfTeksGaya else "shadow",
  gfTepiTebal=gfTepiTebal.coerceIn(6,30),
  gfBg=warnaSah(gfBg,"#000000"),gfTeksWarna=warnaSah(gfTeksWarna,"#ffffff"),
  gfTepiWarna=warnaSah(gfTepiWarna,"#0B1220"),
  gfBayanganWarna=warnaSah(gfBayanganWarna,"#0B1220"),
  gfLatarWarna=warnaSah(gfLatarWarna,"#0B1220"),
  gfPolaFav=gfPolaFav.split(';').mapNotNull{entri->
   val q=entri.split('=',limit=2);val n=q.getOrNull(0)?.toIntOrNull()
   if(n!=null&&n in 1..10&&q.size==2&&q[1].isNotBlank()&&q[1]!="custom")
    "$n=${q[1]}" else null}.distinct().take(10).joinToString(";"))
}

object PenyimpananPengaturan{
 private const val BERKAS="ballerworks"
 /**
  * Muat per-kunci (P1-8): satu kunci bertipe salah/rusak hanya kunci
  * itu yang kembali bawaan; kunci lain tidak ikut hilang dan tidak
  * tertimpa default saat simpan berikutnya.
  */
 fun muat(ctx:Context):Pengaturan{
  val p=ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE)
  val b=Pengaturan()
  fun teks(k:String,d:String)=try{p.getString(k,d)?:d}catch(e:Exception){d}
  fun bool(k:String,d:Boolean)=try{p.getBoolean(k,d)}catch(e:Exception){d}
  fun angka(k:String,d:Int)=try{p.getInt(k,d)}catch(e:Exception){d}
  fun desimal(k:String,d:Float)=try{p.getFloat(k,d)}catch(e:Exception){d}
  return Pengaturan(
   tema=teks("tema",b.tema),
   tanggalOtomatis=bool("tanggalOtomatis",b.tanggalOtomatis),
   getar=bool("getar",b.getar),
   tolBawah=angka("tolBawah",b.tolBawah),tolAtas=angka("tolAtas",b.tolAtas),
   gfGap=angka("gfGap",b.gfGap),gfPad=angka("gfPad",b.gfPad),
   gfRadius=angka("gfRadius",b.gfRadius),gfBg=teks("gfBg",b.gfBg),
   gfTepiBulat=bool("gfTepiBulat",b.gfTepiBulat),
   gfKolomKustom=angka("gfKolomKustom",b.gfKolomKustom),
   gfBarisKustom=angka("gfBarisKustom",b.gfBarisKustom),
   gfTeks=teks("gfTeks",b.gfTeks),
   gfTeksUkuran=desimal("gfTeksUkuran",b.gfTeksUkuran),
   gfTeksGaya=teks("gfTeksGaya",b.gfTeksGaya),
   gfTeksWarna=teks("gfTeksWarna",b.gfTeksWarna),
   gfTepiOn=bool("gfTepiOn",b.gfTepiOn),
   gfTepiWarna=teks("gfTepiWarna",b.gfTepiWarna),
   gfTepiTebal=angka("gfTepiTebal",b.gfTepiTebal),
   gfTimbul=bool("gfTimbul",b.gfTimbul),
   gfBayanganOn=bool("gfBayanganOn",b.gfBayanganOn),
   gfBayanganWarna=teks("gfBayanganWarna",b.gfBayanganWarna),
   gfBayanganSet=bool("gfBayanganSet",b.gfBayanganSet),
   gfLatarOn=bool("gfLatarOn",b.gfLatarOn),
   gfLatarWarna=teks("gfLatarWarna",b.gfLatarWarna),
   gfPolaFav=teks("gfPolaFav","")
  ).ternormalisasi()
 }
 fun simpan(ctx:Context,p:Pengaturan){
  val n=p.ternormalisasi()
  ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE).edit()
   .putString("tema",n.tema)
   .putBoolean("tanggalOtomatis",n.tanggalOtomatis)
   .putBoolean("getar",n.getar)
   .putInt("tolBawah",n.tolBawah).putInt("tolAtas",n.tolAtas)
   .putInt("gfGap",n.gfGap).putInt("gfPad",n.gfPad)
   .putInt("gfRadius",n.gfRadius).putString("gfBg",n.gfBg)
   .putBoolean("gfTepiBulat",n.gfTepiBulat)
   .putInt("gfKolomKustom",n.gfKolomKustom)
   .putInt("gfBarisKustom",n.gfBarisKustom)
   .putString("gfTeks",n.gfTeks).putFloat("gfTeksUkuran",n.gfTeksUkuran)
   .putString("gfTeksGaya",n.gfTeksGaya)
   .putString("gfTeksWarna",n.gfTeksWarna)
   .putBoolean("gfTepiOn",n.gfTepiOn)
   .putString("gfTepiWarna",n.gfTepiWarna)
   .putInt("gfTepiTebal",n.gfTepiTebal)
   .putBoolean("gfTimbul",n.gfTimbul)
   .putBoolean("gfBayanganOn",n.gfBayanganOn)
   .putString("gfBayanganWarna",n.gfBayanganWarna)
   .putBoolean("gfBayanganSet",n.gfBayanganSet)
   .putBoolean("gfLatarOn",n.gfLatarOn)
   .putString("gfLatarWarna",n.gfLatarWarna)
   .putString("gfPolaFav",n.gfPolaFav)
   .apply()
 }
}

/**
 * Draft entry Laporan persisten (P1-6, cermin simpanDraft v5.12):
 * nilai kolom, Akhir Pekan, tanggal+manual, mesin, shift. Catatan
 * SENGAJA tidak disimpan (v5.12 tidak memulihkan catatan draft).
 */
data class DraftLaporan(
 val nilai:String="",            // 10 kolom dipisah |
 val akhirPekan:Boolean=false,
 val tanggalMillis:Long=0L,val tanggalManual:Boolean=false,
 val mesin:String="",val shift:Int=1,val caseSig:String?=null)

object PenyimpananDraft{
 private const val BERKAS="ballerworks"
 fun muat(ctx:Context):DraftLaporan?{
  val p=ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE)
  if(!p.contains("draftNilai"))return null
  fun teks(k:String,d:String)=try{p.getString(k,d)?:d}catch(e:Exception){d}
  fun bool(k:String,d:Boolean)=try{p.getBoolean(k,d)}catch(e:Exception){d}
  return DraftLaporan(
   nilai=teks("draftNilai",""),
   akhirPekan=bool("draftAkhirPekan",false),
   tanggalMillis=try{p.getLong("draftTanggal",0L)}catch(e:Exception){0L},
   tanggalManual=bool("draftTanggalManual",false),
   mesin=teks("draftMesin",teks("mesinTerakhir","")),
   shift=(try{p.getInt("draftShift",1)}catch(e:Exception){1}).coerceIn(1,3),
   caseSig=try{p.getString("draftCaseSig",null)}catch(e:Exception){null})
 }
 fun simpan(ctx:Context,d:DraftLaporan){
  ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE).edit()
   .putString("draftNilai",d.nilai)
   .putBoolean("draftAkhirPekan",d.akhirPekan)
   .putLong("draftTanggal",d.tanggalMillis)
   .putBoolean("draftTanggalManual",d.tanggalManual)
   .putString("draftMesin",d.mesin)
   .putString("mesinTerakhir",d.mesin)
   .putInt("draftShift",d.shift)
   .putString("draftCaseSig",d.caseSig)
   .apply()
 }
 fun mesinTerakhir(ctx:Context):String=
  try{ctx.getSharedPreferences(BERKAS,Context.MODE_PRIVATE)
   .getString("mesinTerakhir","")?:""}catch(e:Exception){""}
}

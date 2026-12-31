package id.ballerworks.coredata

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Immutable snapshot of a locally saved valid report. Saving is not proof that
 * a WhatsApp message was sent. Exact duplicates are idempotent across restarts. */
data class EntriRiwayat(
 val draft: DraftLaporan,
 val nettoPres: Int,
 val counterCase: Int,
 val nettoPack: Int,
 val statusFlexlink: String,
 val isiPesan: String,
 val tolBawah: Int,
 val tolAtas: Int,
 val disimpanMillis: Long = System.currentTimeMillis()
) {
 val id: String get() = identitasRiwayat(this)
 val tanggalIso: String get() = tanggalRiwayat(draft.tanggalMillis, "yyyy-MM-dd")
 val tanggalLokal: String get() = tanggalRiwayat(draft.tanggalMillis, "dd/MM/yyyy")
 val indeksCari: String get() =
  "$tanggalIso $tanggalLokal ${draft.mesin.trim()} shift ${draft.shift}".lowercase(Locale.ROOT)
}

private val zonaRiwayat = ZoneId.of("UTC")
fun tanggalRiwayat(millis: Long, pola: String): String =
 Instant.ofEpochMilli(millis).atZone(zonaRiwayat).toLocalDate().format(DateTimeFormatter.ofPattern(pola,Locale.ROOT))

/** Hash all meaningful fields using byte length framing, excluding save time and draft sequence. */
fun identitasRiwayat(r: EntriRiwayat): String {
 val d=r.draft
 val fields=listOf(d.nilai,d.akhirPekan.toString(),tanggalRiwayat(d.tanggalMillis,"yyyy-MM-dd"),
  d.mesin.trim().uppercase(Locale.ROOT),d.shift.toString(),d.caseSig.orEmpty(),d.catatan,
  r.nettoPres.toString(),r.counterCase.toString(),r.nettoPack.toString(),r.statusFlexlink,
  r.isiPesan,r.tolBawah.toString(),r.tolAtas.toString())
 val md=MessageDigest.getInstance("SHA-256")
 fields.forEach{value->
  val bytes=value.toByteArray(StandardCharsets.UTF_8)
  md.update(bytes.size.toString().toByteArray(StandardCharsets.UTF_8));md.update(byteArrayOf(0))
  md.update(bytes)
 }
 return md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
}

fun kataCariRiwayat(cari:String):List<String> =
 cari.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter{it.isNotBlank()}.take(12)
fun cocokRiwayat(r:EntriRiwayat,cari:String):Boolean =
 kataCariRiwayat(cari).all{it in r.indeksCari}

/** A private, transaction-backed SQLite archive; no network or permission needed.
 * No retention cleanup or overwrite of older distinct versions. */
class PenyimpananRiwayat private constructor(ctx:Context):
 SQLiteOpenHelper(ctx.applicationContext,"ballerworks_riwayat.db",null,1) {
 override fun onCreate(db:SQLiteDatabase){
  db.execSQL("""CREATE TABLE laporan (
   id TEXT PRIMARY KEY NOT NULL, nilai TEXT NOT NULL, akhir INTEGER NOT NULL,
   tanggal INTEGER NOT NULL, mesin TEXT NOT NULL, shift INTEGER NOT NULL,
   case_sig TEXT, catatan TEXT NOT NULL, netto_pres INTEGER NOT NULL,
   counter_case INTEGER NOT NULL, netto_pack INTEGER NOT NULL, flex TEXT NOT NULL,
   pesan TEXT NOT NULL, tol_bawah INTEGER NOT NULL, tol_atas INTEGER NOT NULL,
   disimpan INTEGER NOT NULL, indeks TEXT NOT NULL)""")
  db.execSQL("CREATE INDEX laporan_waktu ON laporan(tanggal DESC,disimpan DESC)")
 }
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){
  error("Migrasi riwayat ${oldVersion} ke ${newVersion} belum tersedia")
 }
 /** true if newly inserted, false if already saved. Exceptions are reported to UI. */
 fun simpan(r:EntriRiwayat):Boolean{
  val d=r.draft
  require(d.mesin.isNotBlank()&&d.shift in 1..3&&d.tanggalMillis>0)
  val cv=ContentValues().apply{
   put("id",r.id);put("nilai",d.nilai);put("akhir",if(d.akhirPekan)1 else 0)
   put("tanggal",d.tanggalMillis);put("mesin",d.mesin.trim());put("shift",d.shift)
   put("case_sig",d.caseSig);put("catatan",d.catatan);put("netto_pres",r.nettoPres)
   put("counter_case",r.counterCase);put("netto_pack",r.nettoPack);put("flex",r.statusFlexlink)
   put("pesan",r.isiPesan);put("tol_bawah",r.tolBawah);put("tol_atas",r.tolAtas)
   put("disimpan",r.disimpanMillis);put("indeks",r.indeksCari)
  }
  val db=writableDatabase
  if(db.insertWithOnConflict("laporan",null,cv,SQLiteDatabase.CONFLICT_IGNORE)!=-1L)return true
  val exists=db.query("laporan",arrayOf("id"),"id=?",arrayOf(r.id),null,null,null,"1").use{it.moveToFirst()}
  if(exists)return false
  error("Riwayat tidak tersimpan")
 }
 fun cari(teks:String,offset:Int=0,batas:Int=50):List<EntriRiwayat>{
  val terms=kataCariRiwayat(teks)
  val selection=terms.takeIf{it.isNotEmpty()}?.joinToString(" AND "){"instr(indeks,?)>0"}
  val limit="${offset.coerceAtLeast(0)}, ${batas.coerceIn(1,100)}"
  return readableDatabase.query("laporan",null,selection,terms.takeIf{it.isNotEmpty()}?.toTypedArray(),
   null,null,"tanggal DESC, disimpan DESC, id DESC",limit).use{c->
    buildList{while(c.moveToNext())add(baca(c))}}
 }
 private fun baca(c:Cursor):EntriRiwayat {
  fun s(n:String)=c.getString(c.getColumnIndexOrThrow(n)).orEmpty()
  fun l(n:String)=c.getLong(c.getColumnIndexOrThrow(n))
  fun i(n:String)=c.getInt(c.getColumnIndexOrThrow(n))
  return EntriRiwayat(DraftLaporan(s("nilai"),i("akhir")!=0,l("tanggal"),true,s("mesin"),
   i("shift"),c.getString(c.getColumnIndexOrThrow("case_sig")),s("catatan")),
   i("netto_pres"),i("counter_case"),i("netto_pack"),s("flex"),s("pesan"),i("tol_bawah"),i("tol_atas"),l("disimpan"))
 }
 companion object {
  @Volatile private var instance:PenyimpananRiwayat?=null
  fun dari(ctx:Context):PenyimpananRiwayat = instance?:synchronized(this){
   instance?:PenyimpananRiwayat(ctx).also{instance=it}}
 }
}

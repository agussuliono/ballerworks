package id.ballerworks.coredata
import java.security.MessageDigest
data class PaketMigrasi(val formatVersion:Int,val sourceVersion:String,val jumlahRecord:Int,val isi:String,val checksum:String)
object Migrasi{
 fun checksum(isi:String):String=MessageDigest.getInstance("SHA-256").digest(isi.toByteArray()).joinToString(""){"%02x".format(it)}
 fun buat(sourceVersion:String,record:List<String>):PaketMigrasi{
  val isi=record.joinToString("\n");return PaketMigrasi(1,sourceVersion,record.size,isi,checksum(isi))}
 fun valid(p:PaketMigrasi):Boolean=p.formatVersion==1&&p.checksum==checksum(p.isi)&&
  (if(p.isi.isEmpty())p.jumlahRecord==0 else p.isi.split("\n").size==p.jumlahRecord)
 /** Import idempotent: record yang sudah ada tidak digandakan. */
 fun importKe(p:PaketMigrasi,tujuan:MutableSet<String>):Int{
  require(valid(p)){"Checksum/format paket migrasi tidak valid"}
  if(p.isi.isEmpty())return 0
  var baru=0; for(r in p.isi.split("\n"))if(tujuan.add(r))baru++; return baru
 }
}

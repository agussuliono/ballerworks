package id.ballerworks.coredomain
import kotlin.math.*

/**
 * Domain laporan produksi BallerWorks — port persis hitungForm /
 * nilaiKolomJumlah / teksSalinRingkas v5.12 (fondasi.js + state.js),
 * termasuk status valid/belum/tidak, galat kolom terstruktur, Case
 * Total Hasil semi-otomatis, dan gerbang Akhir Pekan. Tanpa Android.
 */
object Konversi{
 const val PRES_PER_BAL=20; const val PRES_PER_CASE=80; const val PRES_PER_PALET=2400
 const val PACK_PER_PRES=10; const val CASE_PER_PALET=30; const val BAL_PER_CASE=4; const val MAKS_KOLOM=999999
}
data class Komponen(val palet:Int=0,val case:Int=0,val bal:Int=0,val pres:Int=0){
 fun kePres()=palet*Konversi.PRES_PER_PALET+case*Konversi.PRES_PER_CASE+bal*Konversi.PRES_PER_BAL+pres
}

/** Hasil parse satu kolom: nilai null + galat null = kosong sah. */
data class NilaiKolom(val nilai:Int?=null,val galat:String?=null){
 val kosong get()=nilai==null&&galat==null
}

data class InputLaporan(
 val sisa:Komponen,val totalCase:Int,val totalBal:Int,val totalPres:Int,
 val counterPrinting:Int?=null,val counterFlexlink:Int?=null,
 val akhirPekan:Boolean=false,val balAktual:Int?=null,val presAktual:Int?=null,
 val tolBawah:Int=-10,val tolAtas:Int=60)

/** Input mentah per kolom (string entry) untuk status & galat persis v5.12. */
data class InputMentah(
 val sisaCase:String="",val sisaBal:String="",val sisaPres:String="",
 val totalCase:String="",val totalBal:String="",val totalPres:String="",
 val counterPrinting:String="",val counterFlexlink:String="",
 val akhirPekan:Boolean=false,val balAktual:String="",val presAktual:String="",
 val tolBawah:Int=-10,val tolAtas:Int=60)

data class HasilLaporan(
 val totalPalet:Int,val uraian:Komponen,val nettoPres:Int,val nettoPack:Int,
 val counterCase:Int,val nettoPresTampil:Int,val selisihFlexlink:Int?,val statusFlexlink:String,
 val status:String="valid",val pesanTidakValid:String="",
 val paletSiap:Boolean=true,val lengkap:Boolean=true,
 val aktualKurang:Boolean=false,val aktualSebagian:Boolean=false,
 val caseOtomatis:Int?=null,val caseSig:String?=null,val caseBedaOtomatis:Boolean=false,
 val galatKolom:Map<String,String?> =emptyMap())

object HitungProduksi{
 fun uraianHasil(sisa:Komponen,total:Komponen):Komponen{
  var palet=total.palet-sisa.palet; var case=total.case-sisa.case
  var bal=total.bal-sisa.bal; var pres=total.pres-sisa.pres
  if(pres<0){val p=ceil(-pres.toDouble()/Konversi.PRES_PER_BAL).toInt();pres+=p*Konversi.PRES_PER_BAL;bal-=p}
  if(bal<0){val p=ceil(-bal.toDouble()/Konversi.BAL_PER_CASE).toInt();bal+=p*Konversi.BAL_PER_CASE;case-=p}
  if(case<0){val p=ceil(-case.toDouble()/Konversi.CASE_PER_PALET).toInt();case+=p*Konversi.CASE_PER_PALET;palet-=p}
  if(case>=Konversi.CASE_PER_PALET){val naik=case/Konversi.CASE_PER_PALET;palet+=naik;case-=naik*Konversi.CASE_PER_PALET}
  return Komponen(palet,case,bal,pres)
 }
 fun paletDariFlexlink(flexlink:Int,sisa:Komponen,totalCase:Int,totalBal:Int,totalPres:Int,akhirPekan:Boolean,balAktual:Int?,presAktual:Int?):Int?{
  var flex=flexlink
  if(akhirPekan){
   if(balAktual==null||presAktual==null)return null
   flex=flexlink-(balAktual*Konversi.PRES_PER_BAL+presAktual)
  }
  val sisaSetara=sisa.case*Konversi.PRES_PER_CASE
  val nonPalet=totalCase*Konversi.PRES_PER_CASE+(if(akhirPekan)0 else totalBal*Konversi.PRES_PER_BAL+totalPres)
  return max(0,floor((sisaSetara+flex-nonPalet).toDouble()/Konversi.PRES_PER_PALET+0.5).toInt())
 }
 fun paletDariPrinting(counterPrinting:Int,sisaCase:Int):Int=
  floor((counterPrinting+sisaCase).toDouble()/Konversi.CASE_PER_PALET).toInt()

 fun hitung(input:InputLaporan):HasilLaporan{
  val totalBal=if(input.akhirPekan)0 else input.totalBal
  val totalPres=if(input.akhirPekan)0 else input.totalPres
  // Palet: Flexlink dulu; bila Flexlink tak bisa (Akhir Pekan aktual
  // belum lengkap) jatuh ke Counter Printing, bukan 0 (P1-3).
  val dariFlexlink=input.counterFlexlink?.let{
   paletDariFlexlink(it,input.sisa,input.totalCase,totalBal,totalPres,
    input.akhirPekan,input.balAktual,input.presAktual)}
  val dariPrinting=input.counterPrinting?.let{paletDariPrinting(it,input.sisa.case)}
  val palet=dariFlexlink?:dariPrinting?:0
  val paletSiap=dariFlexlink!=null||dariPrinting!=null
  val caseOtomatis=if(input.counterPrinting!=null)
   input.sisa.case+input.counterPrinting-Konversi.CASE_PER_PALET*(dariPrinting?:0) else null
  val total=Komponen(palet,input.totalCase,totalBal,totalPres)
  val nettoPres=total.kePres()-input.sisa.kePres()
  val aktual=if(input.akhirPekan)(input.balAktual?:0)*Konversi.PRES_PER_BAL+(input.presAktual?:0) else 0
  val tampil=nettoPres+aktual
  val selisih=input.counterFlexlink?.let{tampil-it}
  // Toleransi tidak ditukar diam-diam di domain. Nilai tersimpan
  // dinormalisasi di Pengaturan dan masukan terbalik dari pemanggil
  // lain menghasilkan rentang kosong sehingga status Periksa.
  val lo=input.tolBawah;val hi=input.tolAtas
  val statusFlex=when{selisih==null->"Belum diisi";selisih in lo..hi->"Cocok";else->"Periksa"}
  val uraian=uraianHasil(input.sisa,total)
  return HasilLaporan(palet,uraian,nettoPres,nettoPres*Konversi.PACK_PER_PRES,
   uraian.palet*Konversi.CASE_PER_PALET+uraian.case,tampil,selisih,statusFlex,
   paletSiap=paletSiap,caseOtomatis=caseOtomatis)
 }

 /**
  * Hitung dari string entry mentah persis hitungForm v5.12: status,
  * galat per kolom, kelengkapan, aktual kurang/sebagian, Case otomatis
  * + tanda tangan sumber + peringatan beda. Kolom kosong dihitung 0
  * untuk tampilan progresif, tetapi status tetap "belum".
  */
 fun hitungMentah(m:InputMentah):HasilLaporan{
  val sisaCase=parseKolomJumlah(m.sisaCase);val sisaBal=parseKolomJumlah(m.sisaBal)
  val sisaPres=parseKolomJumlah(m.sisaPres)
  val totalCase=parseKolomJumlah(m.totalCase)
  val totalBal=if(m.akhirPekan)NilaiKolom(0) else parseKolomJumlah(m.totalBal)
  val totalPres=if(m.akhirPekan)NilaiKolom(0) else parseKolomJumlah(m.totalPres)
  val printing=parseKolomJumlah(m.counterPrinting)
  val flex=parseKolomJumlah(m.counterFlexlink)
  val balAkt=parseKolomJumlah(m.balAktual);val presAkt=parseKolomJumlah(m.presAktual)
  val galat=mapOf(
   "sisaCase" to sisaCase.galat,"sisaBal" to sisaBal.galat,"sisaPres" to sisaPres.galat,
   "totalCase" to totalCase.galat,"totalBal" to totalBal.galat,"totalPres" to totalPres.galat,
   "printing" to printing.galat,"flex" to flex.galat,
   "balAktual" to balAkt.galat,"presAktual" to presAkt.galat)
  val kolomWajib=listOf(sisaCase,sisaBal,sisaPres,totalCase,totalBal,totalPres)
  val adaGalatKolom=kolomWajib.any{it.galat!=null}
  val adaKosong=kolomWajib.any{it.kosong}
  var lengkap=!adaGalatKolom&&!adaKosong
  val aktualKurang=m.akhirPekan&&(balAkt.nilai==null||presAkt.nilai==null)
  if(aktualKurang)lengkap=false
  val aktualSebagian=m.akhirPekan&&((balAkt.nilai==null)!=(presAkt.nilai==null))
  val dasar=hitung(InputLaporan(
   Komponen(0,sisaCase.nilai?:0,sisaBal.nilai?:0,sisaPres.nilai?:0),
   totalCase.nilai?:0,totalBal.nilai?:0,totalPres.nilai?:0,
   counterPrinting=printing.nilai,counterFlexlink=flex.nilai,
   akhirPekan=m.akhirPekan,
   balAktual=if(m.akhirPekan)balAkt.nilai else null,
   presAktual=if(m.akhirPekan)presAkt.nilai else null,
   tolBawah=m.tolBawah,tolAtas=m.tolAtas))
  val caseOtomatis=if(printing.nilai!=null&&sisaCase.nilai!=null)
   sisaCase.nilai+printing.nilai-
    Konversi.CASE_PER_PALET*paletDariPrinting(printing.nilai,sisaCase.nilai) else null
  val caseSig=if(caseOtomatis==null)null else "${printing.nilai}|${sisaCase.nilai}"
  val caseBeda=caseOtomatis!=null&&totalCase.galat==null&&
   totalCase.nilai!=null&&totalCase.nilai!=caseOtomatis
  val adaGalatCounter=flex.galat!=null||printing.galat!=null||
   (m.akhirPekan&&(balAkt.galat!=null||presAkt.galat!=null))
  val g=Konversi.CASE_PER_PALET*dasar.uraian.palet+
   ((totalCase.nilai?:0)-(sisaCase.nilai?:0))
  val status=when{
   adaGalatKolom||adaGalatCounter->"tidak"
   !lengkap||!dasar.paletSiap->"belum"
   dasar.nettoPres<0||g<0->"tidak"
   else->"valid"}
  val pesan=when{
   adaGalatKolom->"Ada angka yang tidak valid. Perbaiki kolom yang bertanda."
   printing.galat!=null->"Counter Printing tidak valid: ${printing.galat}. Betulkan atau kosongkan."
   flex.galat!=null->"Counter Flexlink tidak valid: ${flex.galat}. Betulkan atau kosongkan."
   m.akhirPekan&&(balAkt.galat!=null||presAkt.galat!=null)->
    "Bal/Pres Aktual tidak valid: ${balAkt.galat?:presAkt.galat}. Betulkan angkanya."
   g<0->"Cek lagi: Case Sisa Awal atau Palet Total Hasil ada yang salah ketik."
   else->"Total Hasil lebih kecil dari Sisa Awal. Periksa lagi angkanya."}
  return dasar.copy(status=status,pesanTidakValid=pesan,lengkap=lengkap,
   aktualKurang=aktualKurang,aktualSebagian=aktualSebagian,
   caseOtomatis=caseOtomatis,caseSig=caseSig,caseBedaOtomatis=caseBeda,
   galatKolom=galat)
 }

 /**
  * Parser kolom persis nilaiKolomJumlah v5.12, aman overflow: bagian
  * berdigit banyak ditolak sebagai "Terlalu besar" sebelum toLong,
  * tidak pernah melempar NumberFormatException (P0-1).
  */
 fun parseKolomJumlah(s:String):NilaiKolom{
  val t=s.trim(); if(t.isEmpty())return NilaiKolom()
  if(!t.contains("+"))return parseKolom(t)
  if(t.contains("-"))return NilaiKolom(galat="Tidak boleh negatif")
  if(t.contains(".")||t.contains(","))return NilaiKolom(galat="Bilangan bulat saja, tanpa desimal")
  if(!t.all{it.isDigit()||it=='+'})return NilaiKolom(galat="Isi dengan angka dan tanda + saja")
  val bagian=t.split("+")
  if(bagian.any{it.isEmpty()})return NilaiKolom(galat="Penjumlahan belum lengkap")
  var total=0L
  for(b in bagian){
   if(b.trimStart('0').length>7)
    return NilaiKolom(galat="Terlalu besar (maks ${fmt(Konversi.MAKS_KOLOM)})")
   total+=b.toLongOrNull()?:return NilaiKolom(galat="Terlalu besar (maks ${fmt(Konversi.MAKS_KOLOM)})")
   if(total>Konversi.MAKS_KOLOM)
    return NilaiKolom(galat="Terlalu besar (maks ${fmt(Konversi.MAKS_KOLOM)})")
  }
  return NilaiKolom(total.toInt())
 }
 fun parseKolom(s:String):NilaiKolom{
  val t=s.trim(); if(t.isEmpty())return NilaiKolom()
  if(t=="-")return NilaiKolom(galat="Tidak boleh negatif")
  if(t.matches(Regex("-?\\d+"))){
   if(t.startsWith("-"))return NilaiKolom(galat="Tidak boleh negatif")
   if(t.trimStart('0').length>7)
    return NilaiKolom(galat="Terlalu besar (maks ${fmt(Konversi.MAKS_KOLOM)})")
   val n=t.toLongOrNull()?:return NilaiKolom(galat="Terlalu besar (maks ${fmt(Konversi.MAKS_KOLOM)})")
   if(n>Konversi.MAKS_KOLOM)
    return NilaiKolom(galat="Terlalu besar (maks ${fmt(Konversi.MAKS_KOLOM)})")
   return NilaiKolom(n.toInt())
  }
  if(t.contains(".")||t.contains(","))return NilaiKolom(galat="Bilangan bulat saja, tanpa desimal")
  return NilaiKolom(galat="Isi dengan angka saja")
 }
 fun nilaiKolomJumlah(s:String):Int?=parseKolomJumlah(s).nilai

 /**
  * Pindah Bal/Pres dua arah Akhir Pekan. Isi mentah dipindah apa
  * adanya sehingga ekspresi seperti 2+1 tetap ekspresi di kolom
  * tujuan dan kolom sumber dikosongkan. Sumber kosong tidak
  * menimpa tujuan yang sudah terisi supaya nilai lama tidak
  * hilang. Hasil berurutan totalBal totalPres balAktual
  * presAktual.
  */
 fun pindahBalPresAkhirPekan(totalBal:String,totalPres:String,
  balAktual:String,presAktual:String,nyala:Boolean):List<String>{
  if(nyala){
   val balBaru=if(totalBal.isEmpty())balAktual else totalBal
   val presBaru=if(totalPres.isEmpty())presAktual else totalPres
   val totalBalBaru=if(totalBal.isEmpty())totalBal else ""
   val totalPresBaru=if(totalPres.isEmpty())totalPres else ""
   return listOf(totalBalBaru,totalPresBaru,balBaru,presBaru)}
  val totalBalBaru=if(balAktual.isEmpty())totalBal else balAktual
  val totalPresBaru=if(presAktual.isEmpty())totalPres else presAktual
  val balBaru=if(balAktual.isEmpty())balAktual else ""
  val presBaru=if(presAktual.isEmpty())presAktual else ""
  return listOf(totalBalBaru,totalPresBaru,balBaru,presBaru)}

 /**
  * Bentuk total ekspresi persis bentukTotalEkspresi v5.12: ekspresi
  * sah tampil sebagai totalnya saat kolom tidak aktif (13+5 jadi
  * 18) sedangkan isi mentah tetap disimpan apa adanya sehingga
  * kolom yang disentuh lagi menampilkan ekspresi aslinya.
  * Ekspresi belum sah (mis. tanda tambah di ujung) tampil mentah.
  */
 fun bentukTotalEkspresi(s:String):String{
  if(!s.contains("+"))return s
  return nilaiKolomJumlah(s)?.toString()?:s
 }

 fun fmt(n:Int):String{
  val neg=n<0; val d=abs(n.toLong()).toString(); val sb=StringBuilder()
  for((i,c) in d.withIndex()){if(i>0&&(d.length-i)%3==0)sb.append('.');sb.append(c)}
  return (if(neg)"-" else "")+sb.toString()
 }
 /**
  * Teks WA: mesin / uraian / [Sisa Ball·Press akhir pekan] /
  * Netto Pres · Counter Case / [Catatan]. Mesin kosong tidak diganti
  * "Mesin" diam-diam — gerbang kirim menolaknya (P0-2).
  */
 fun teksSalin(mesin:String,hasil:HasilLaporan,catatan:String="",
  sisaAktual:Pair<Int,Int>?=null):String{
  val u=hasil.uraian
  val baris=mutableListOf(mesin.trim(),
   "${fmt(u.palet)} Palet \u00B7 ${fmt(u.case)} Case \u00B7 ${fmt(u.bal)} Bal \u00B7 ${fmt(u.pres)} Pres")
  if(sisaAktual!=null)
   baris.add("Sisa ${fmt(sisaAktual.first)} Ball \u00B7 ${fmt(sisaAktual.second)} Press")
  baris.add("${fmt(hasil.nettoPresTampil)} Pres \u00B7 ${fmt(hasil.counterCase)} Case")
  if(catatan.trim().isNotEmpty())baris.add("Catatan: ${catatan.trim()}")
  return baris.joinToString("\n")
 }
}

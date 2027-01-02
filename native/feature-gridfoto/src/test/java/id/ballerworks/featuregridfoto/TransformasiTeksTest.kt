package id.ballerworks.featuregridfoto

import androidx.compose.ui.geometry.Offset
import id.ballerworks.coredata.Pengaturan
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TransformasiTeksTest {
 @Test fun cubitPutarTetapPadaJangkar(){
  val awal=TransformasiTeks(Offset(.7f,.5f),11f,0f)
  val hasil=transformasiTeksDariGestur(awal,Offset(.5f,.5f),Offset(.5f,.5f),2f,90f)
  assertEquals(22f,hasil.ukuran)
  assertEquals(90f,hasil.rotasi)
  assertEquals(.5f,hasil.pusat.x,.0001f)
  assertEquals(.9f,hasil.pusat.y,.0001f)
 }
 @Test fun rotasiDiklemMenurutBidangPutar(){
  val ukuran=UkuranKaryaTeks(.8f,.2f)
  val hasil=batasiTransformasiTeks(TransformasiTeks(Offset(.95f,.95f),11f,90f),ukuran)
  assertEquals(.884f,hasil.pusat.x,.0001f)
  assertEquals(.584f,hasil.pusat.y,.0001f)
  assertTrue(kenaTeks(Offset(.884f,.95f),hasil,ukuran,.1f))
  assertFalse(kenaTeks(Offset(.65f,.6f),hasil,ukuran,.1f))
 }
 @Test fun karyaBergayaDiTepiTetapDalamPapanSemuaSudut(){
  val dim=UkuranKaryaTeks(.72f,.21f)
  for(sudut in 0..359 step 3){
   val luar=dim.putar(sudut.toFloat())
   for(titik in listOf(Offset(-1f,-1f),Offset(2f,-1f),Offset(-1f,2f),Offset(2f,2f))){
    val t=TransformasiTeks(titik,22f,sudut.toFloat())
    val hasil=batasiTransformasiTeks(t,dim)
    val snap=snapTransformasiTeks(t,dim,.02f,false).transform
    for(p in listOf(hasil,snap)){
     assertTrue(p.pusat.x-luar.lebar/2f>=MARGIN_AMAN_TEKS-.0001f)
     assertTrue(p.pusat.y-luar.tinggi/2f>=MARGIN_AMAN_TEKS-.0001f)
     assertTrue(p.pusat.x+luar.lebar/2f<=1f-MARGIN_AMAN_TEKS+.0001f)
     assertTrue(p.pusat.y+luar.tinggi/2f<=1f-MARGIN_AMAN_TEKS+.0001f)
    }
   }
  }
 }
 @Test fun snapSudutTidakMengubahMentah(){
  val awal=TransformasiTeks(Offset(.5f,.5f),11f,88f)
  val dim=UkuranKaryaTeks(.4f,.1f)
  val snap=snapTransformasiTeks(awal,dim,.01f)
  assertEquals(90f,snap.transform.rotasi)
  assertEquals(90f,snap.sudut)
  assertEquals(88f,awal.rotasi)
  assertEquals(96f,snapTransformasiTeks(awal.copy(rotasi=96f),dim,.01f).transform.rotasi)
 }
 @Test fun batasUkuranDanDataBasi(){
  val lama=Pengaturan()
  assertEquals(0f,lama.gfTeksRotasi)
  assertEquals(0f,lama.copy(gfTeksRotasi=Float.NaN).ternormalisasi().gfTeksRotasi)
  assertEquals(330f,lama.copy(gfTeksRotasi=-30f).ternormalisasi().gfTeksRotasi)
  assertTrue(setupEksporBerubah(lama,lama.copy(gfTeksRotasi=45f)))
  val besar=transformasiTeksDariGestur(TransformasiTeks.Awal,Offset(.5f,.8f),Offset(.5f,.8f),100f,0f)
  assertEquals(32f,besar.ukuran)
  assertEquals(4f,transformasiTeksDariGestur(besar,besar.pusat,besar.pusat,.001f,0f).ukuran)
  assertEquals(lama.gfTeksX,TransformasiTeks.Awal.ke(lama.copy(gfTeksRotasi=45f)).gfTeksX)
  assertEquals(0f,TransformasiTeks.Awal.ke(lama.copy(gfTeksRotasi=45f)).gfTeksRotasi)
 }

 @Test fun magnetLembutKontinuDanSnapFinalTepat(){
  val target=.5f;val zona=.02f
  assertEquals(target,tarikMagnetTeks(.505f,target,zona),.0001f)
  assertEquals(.52f,tarikMagnetTeks(.52f,target,zona),.0001f)
  assertTrue(kotlin.math.abs(tarikMagnetTeks(.5199f,target,zona)-.52f)<.001f)
  val dim=UkuranKaryaTeks(.3f,.15f)
  val t=TransformasiTeks(Offset(.515f,.5f),11f,88f)
  val frame=snapTransformasiTeks(t,dim,zona,sementara=true)
  val final=snapTransformasiTeks(t,dim,zona)
  assertTrue(frame.transform.pusat.x in .5f..t.pusat.x)
  assertEquals(.5f,final.transform.pusat.x,.0001f)
  assertEquals(90f,final.transform.rotasi)
 }
 @Test fun undoRedoTransformasiBukanIsiAtauFoto(){
  val a=TransformasiTeks.Awal
  val b=a.copy(pusat=Offset(.4f,.4f),ukuran=14f)
  val c=b.copy(rotasi=30f)
  var h=RiwayatTransformasiTeks().catat(a,b).catat(b,c)
  assertEquals(h,h.catat(c,c))
  val (undo,tujuan)=requireNotNull(h.urungkan(c));assertEquals(b,tujuan)
  val (redo,hasil)=requireNotNull(undo.ulangi(b));assertEquals(c,hasil)
  assertEquals(h,redo)
  val cabang=undo.catat(b,a)
  assertNull(cabang.ulangi(a))
  assertEquals(b,requireNotNull(cabang.urungkan(a)).second)
 }
 @Test fun riwayatTerbatasTanpaDuplikasi(){
  var h=RiwayatTransformasiTeks()
  val a=TransformasiTeks.Awal
  repeat(100){i->h=h.catat(a.copy(rotasi=i.toFloat()),a.copy(rotasi=i+1f))}
  assertEquals(24,h.sebelum.size)
  assertEquals(99f,h.sebelum.last().rotasi)
 }
}

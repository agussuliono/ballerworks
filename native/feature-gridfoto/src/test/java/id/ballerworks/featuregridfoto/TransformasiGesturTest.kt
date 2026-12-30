package id.ballerworks.featuregridfoto
import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class TransformasiGesturTest{
 private fun dekat(a:Float,b:Float){
  assertTrue(abs(a-b)<0.001f,"$a != $b")}

 @Test fun dataLamaEmpatBidangTetapTerbaca(){
  val sels=parseSelsTersimpan("2,0.1,-0.2,0;1.5,0,0,1")
  assertEquals(12,sels.size)
  dekat(2f,sels[0].scale);dekat(0.1f,sels[0].off.x)
  dekat(-0.2f,sels[0].off.y);assertFalse(sels[0].penuh)
  dekat(0f,sels[0].rotasi)
  assertFalse(sels[0].balikH);assertFalse(sels[0].balikV)
  assertTrue(sels[1].penuh)
  // Sel tanpa data jatuh ke bawaan.
  dekat(1f,sels[2].scale);assertTrue(sels[2].penuh)}

 @Test fun dataRusakNonFiniteJatuhKeBawaanPerBidang(){
  val sels=parseSelsTersimpan(
   "NaN,Infinity,-Infinity,1,NaN,1,0;"+
   "Infinity,0.25,0.25,0,-Infinity,0,1;rusak")
  dekat(1f,sels[0].scale);dekat(0f,sels[0].off.x)
  dekat(0f,sels[0].off.y);dekat(0f,sels[0].rotasi)
  assertTrue(sels[0].balikH);assertFalse(sels[0].balikV)
  dekat(1f,sels[1].scale);dekat(0.25f,sels[1].off.x)
  dekat(0f,sels[1].rotasi);assertTrue(sels[1].balikV)
  dekat(1f,sels[2].scale);assertTrue(sels[2].penuh)}

 @Test fun nilaiFiniteDiLuarRentangDijepitDanRotasiDinormalkan(){
  val sels=parseSelsTersimpan(
   "999,5,-5,1,450,1,1;0.0001,0,0,1,-90,0,0")
  dekat(16f,sels[0].scale);dekat(1f,sels[0].off.x)
  dekat(-1f,sels[0].off.y);dekat(90f,sels[0].rotasi)
  dekat(0.01f,sels[1].scale);dekat(270f,sels[1].rotasi)}

 @Test fun serialisasiTidakPernahMenulisNonFinite(){
  val rusak=Sel(Float.NaN,Offset(Float.POSITIVE_INFINITY,0f),
   true,Float.NEGATIVE_INFINITY,true,false)
  val teks=serialisasiSels(listOf(rusak))
  assertFalse(teks.contains("NaN"));assertFalse(teks.contains("Infinity"))
  val balik=parseSelsTersimpan(teks)[0]
  dekat(1f,balik.scale);dekat(0f,balik.off.x);dekat(0f,balik.rotasi)
  assertTrue(balik.balikH)}

 @Test fun snapRotasiNonFiniteAman(){
  dekat(0f,snapRotasi(Float.NaN))
  dekat(0f,snapRotasi(Float.POSITIVE_INFINITY))}

 @Test fun snapRotasiHalusKontinuTanpaLompatan(){
  // Tepi zona snap: nilai tampil menyambung nilai mentah,
  // bukan melompat dari kardinal ke mentah.
  dekat(6f,snapRotasiHalus(6f));dekat(84f,snapRotasiHalus(84f))
  dekat(0f,snapRotasiHalus(0f));dekat(90f,snapRotasiHalus(90f))
  // Di dekat kardinal tarikan kuat, di tengah zona sebagian.
  assertTrue(snapRotasiHalus(1f)<0.2f)
  assertTrue(snapRotasiHalus(3f) in 1f..2f)
  assertTrue(snapRotasiHalus(359f)>359.8f)
  // Monoton naik melewati zona snap.
  var sebelum=-1f
  for(i in 0..24){val v=snapRotasiHalus(i*0.5f)
   assertTrue(v>=sebelum);sebelum=v}
  dekat(0f,snapRotasiHalus(Float.NaN))}

 @Test fun usapDuaJariDominanMenjadiBalik(){
  assertEquals(BalikDuaJari.HORIZONTAL,
   klasifikasiBalikDuaJari(Offset(120f,30f),1f,0f,false))
  assertEquals(BalikDuaJari.HORIZONTAL,
   klasifikasiBalikDuaJari(Offset(-120f,-30f),1.05f,5f,false))
  assertEquals(BalikDuaJari.VERTIKAL,
   klasifikasiBalikDuaJari(Offset(30f,-120f),0.95f,-5f,false))}

 @Test fun cubitPutarUsapDiagonalTidakMenjadiBalik(){
  // Cubit nyata membatalkan balik walau usap besar.
  assertNull(klasifikasiBalikDuaJari(Offset(160f,0f),1.4f,0f,false))
  assertNull(klasifikasiBalikDuaJari(Offset(160f,0f),0.7f,0f,false))
  // Rotasi nyata membatalkan balik.
  assertNull(klasifikasiBalikDuaJari(Offset(160f,0f),1f,30f,false))
  // Usap diagonal tanpa arah dominan bukan balik.
  assertNull(klasifikasiBalikDuaJari(Offset(120f,100f),1f,0f,false))
  // Usap terlalu pendek bukan balik.
  assertNull(klasifikasiBalikDuaJari(Offset(60f,0f),1f,0f,false))
  // Satu gestur hanya boleh membalik sekali.
  assertNull(klasifikasiBalikDuaJari(Offset(160f,0f),1f,0f,true))
  // Nilai rusak tidak pernah menjadi balik.
  assertNull(klasifikasiBalikDuaJari(
   Offset(Float.NaN,0f),1f,0f,false))}

 @Test fun ketukDuaJariResetHanyaTanpaGerak(){
  assertTrue(ketukDuaJariLayakReset(180,4f,1f,0f))
  assertFalse(ketukDuaJariLayakReset(400,4f,1f,0f))
  assertFalse(ketukDuaJariLayakReset(180,60f,1f,0f))
  assertFalse(ketukDuaJariLayakReset(180,4f,1.3f,0f))
  assertFalse(ketukDuaJariLayakReset(180,4f,1f,20f))
  assertFalse(ketukDuaJariLayakReset(180,Float.NaN,1f,0f))}

 /**
  * Golden pemetaan titik transformasi yang sama untuk editor dan
  * ekspor: titik relatif pusat diskala bertanda balik lalu dirotasi
  * lalu digeser pecahan papan. Nilai harapan dihitung manual.
  */
 private fun petakan(par:ParameterTransformasi,
  titik:Offset):Offset{
  val x=titik.x*par.skalaX;val y=titik.y*par.skalaY
  val rad=Math.toRadians(par.rotasi.toDouble())
  return Offset(
   (x*cos(rad)-y*sin(rad)).toFloat()+par.geserX,
   (x*sin(rad)+y*cos(rad)).toFloat()+par.geserY)}

 @Test fun goldenRotasiBalikEditorDanEksporSelaras(){
  val transform=Sel(scale=2f,off=Offset(0.1f,-0.05f),penuh=true,
   rotasi=90f,balikH=true,balikV=false)
  // Editor skala dasar 1: titik (1,0) -> skala (-2,0) -> rotasi 90
  // -> (0,-2) lalu geser (0.1,-0.05).
  val editor=petakan(parameterTransformasi(transform,1f),
   Offset(1f,0f))
  dekat(0.1f,editor.x);dekat(-2.05f,editor.y)
  // Ekspor skala dasar 3 hanya mengalikan skala bertanda dan
  // rotasi serta geser pecahan papan identik.
  val parEkspor=parameterTransformasi(transform,3f)
  dekat(-6f,parEkspor.skalaX);dekat(6f,parEkspor.skalaY)
  dekat(90f,parEkspor.rotasi);dekat(0.1f,parEkspor.geserX)
  dekat(-0.05f,parEkspor.geserY)
  val ekspor=petakan(parEkspor,Offset(1f,0f))
  dekat(0.1f,ekspor.x);dekat(-6.05f,ekspor.y)}

 @Test fun goldenBalikVertikalDanRotasiBebas(){
  val transform=Sel(scale=1f,off=Offset.Zero,penuh=false,
   rotasi=180f,balikH=false,balikV=true)
  // Titik (1,1): balik V -> (1,-1), rotasi 180 -> (-1,1).
  val hasil=petakan(parameterTransformasi(transform,1f),
   Offset(1f,1f))
  dekat(-1f,hasil.x);dekat(1f,hasil.y)
  // Transformasi rusak tidak menghasilkan parameter non-finite.
  val rusak=parameterTransformasi(
   Sel(Float.NaN,Offset(Float.NaN,Float.NaN),true,
    Float.POSITIVE_INFINITY),Float.NaN)
  assertTrue(rusak.skalaX.isFinite()&&rusak.skalaY.isFinite()&&
   rusak.rotasi.isFinite()&&rusak.geserX.isFinite()&&
   rusak.geserY.isFinite())}

 @Test fun skalaPenggunaTidakRatchetSaatRotasi(){
  // Putar 0->45: tampilan naik ke cover, pengguna tetap 1.
  var pengguna=skalaPenggunaBerikut(1f,1f,1f)
  dekat(1f,pengguna)
  // Sistem v5.12: zoom pengguna tetap 1, yang naik adalah
  // skala dasar cover sadar rotasi. Kebutuhan sumbu gambar
  // cos45*(0,33+0,5)=0,5869; dasar Crop 0,5/900 dan sumbu
  // pendek foto 900 memberi rasio 1,1738 kali epsilon
  // 1,003, bukan akar dua (sel dan foto tidak persegi).
  dekat(1f,skalaTampilGestur(pengguna,true,1600,900,
   0.33f,0.5f,45f))
  dekat(1.1773f,skalaDasarV512(true,1600,900,0.33f,0.5f,
   45f)/skalaDasarPenuh(1600,900,0.33f,0.5f))
  // Putar kembali 0: tampilan kembali 1, bukan zoom permanen.
  dekat(1f,skalaTampilGestur(pengguna,true,1600,900,
   0.33f,0.5f,0f))
  // Cubit pengguna tetap dihormati dan dijepit 1..4.
  pengguna=skalaPenggunaBerikut(pengguna,2f,1f);dekat(2f,pengguna)
  dekat(4f,skalaPenggunaBerikut(pengguna,9f,1f))
  dekat(1f,skalaPenggunaBerikut(pengguna,0.01f,1f))}

 @Test fun geserJangkarRotasiCentroidTetap(){
  // Centroid 200px kanan pusat, putar 30: titik bawah
  // centroid tetap, geser berubah sebesar rotasi vektornya.
  val geser=geserJangkarRotasi(Offset(200f,0f),Offset.Zero,
   Offset.Zero,30f)
  // Urutan render: titik tampil = rotasi(vektor foto)+geser.
  // Vektor foto di bawah centroid sebelum putar adalah
  // centroid-geserLama (bukan centroid-geserBaru), lalu
  // vektor itu dirotasi delta dan ditambah geserBaru.
  val titik=putarVektor(Offset(200f,0f)-Offset.Zero,30f)+geser
  dekat(200f,titik.x);dekat(0f,titik.y)
  assertTrue(abs(geser.y)>10f)
  // Pusat dan geser lama bukan nol: titik yang sama tetap
  // persis di centroid sesudah rotasi delta.
  val centroid=Offset(300f,50f);val pusat=Offset(100f,50f)
  val geserLama=Offset(20f,-10f)
  val geserBaru=geserJangkarRotasi(centroid,pusat,
   geserLama,30f)
  val titikBaru=pusat+putarVektor(
   centroid-pusat-geserLama,30f)+geserBaru
  dekat(centroid.x,titikBaru.x);dekat(centroid.y,titikBaru.y)}

 @Test fun jepitPinggirV512PenuhTanpaRuangKosong(){
  // Bukti video HP Mas 2026-12-30: disentuh pinggirnya
  // dan dizoom penuh muncul ruang kosong di kolase.
  // clampOffset v5.12: geser ekstrem zoom 1 dan zoom 4
  // dan rotasi bebas tidak pernah membuka sudut sel.
  for(zoom in listOf(1f,2f,4f))
   for(rot in listOf(0f,10f,45f,80f,170f)){
    val off=jepitGeserV512(Offset(0.9f,-0.9f),true,
     1600,900,0.33f,0.5f,zoom,rot)
    val dasar=skalaDasarV512(true,1600,900,0.33f,0.5f,rot)
    val hw=1600f*dasar*zoom/2f;val hh=900f*dasar*zoom/2f
    val rad=Math.toRadians(rot.toDouble())
    val c=cos(rad).toFloat();val sn=sin(rad).toFloat()
    for(sx in listOf(-1f,1f))for(sy in listOf(-1f,1f)){
     val dx=sx*0.33f/2f-off.x;val dy=sy*0.5f/2f-off.y
     assertTrue(abs(dx*c+dy*sn)<=hw+0.0001f,
      "sudut x kosong zoom $zoom rot $rot")
     assertTrue(abs(-dx*sn+dy*c)<=hh+0.0001f,
      "sudut y kosong zoom $zoom rot $rot")}}}
 @Test fun pasV512FotoTerotasiUtuhDiDalamSel(){
  // fitScale v5.12 sadar rotasi: seluruh foto terotasi
  // muat di sel dan clampOffset Pas menjaga geser ekstrem
  // tetap di dalam bingkai sel.
  for(rot in listOf(0f,15f,45f,90f)){
   val dasar=skalaDasarV512(false,1600,900,0.33f,0.5f,rot)
   val rad=Math.toRadians(rot.toDouble())
   val c=abs(cos(rad)).toFloat();val sn=abs(sin(rad)).toFloat()
   assertTrue((1600f*c+900f*sn)*dasar<=0.33f+0.0001f)
   assertTrue((1600f*sn+900f*c)*dasar<=0.5f+0.0001f)
   val off=jepitGeserV512(Offset(0.9f,0.9f),false,
    1600,900,0.33f,0.5f,1f,rot)
   // clampOffset Pas v5.12 menjaga foto di dalam bingkai
   // sel terotasi: pusat foto hasil jepit tetap di dalam
   // sel walau geser awal ekstrem, bukan lari keluar.
   assertTrue(abs(off.x)<=0.33f/2f+0.0001f,
    "pusat foto keluar x rot $rot")
   assertTrue(abs(off.y)<=0.5f/2f+0.0001f,
    "pusat foto keluar y rot $rot")}}
 @Test fun potongGraphemeTidakMemecahEmoji(){
  val teks="A\uD83D\uDE00B"
  assertEquals("A\uD83D\uDE00",potongGrapheme(teks,2))
  assertEquals(teks,potongGrapheme(teks,40))}
}

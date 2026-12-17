package id.ballerworks.featuregridfoto
import kotlin.math.abs
import kotlin.math.ln

/**
 * Pola Grid Foto persis v5.12 (LAYOUTS + computeCells gridfoto.js):
 * tiap pola hanya untuk jumlah foto yang pas + Kustom selalu terakhir,
 * Acuan 8 Foto pertama untuk 8 foto. Geometri sel relatif 0..1 terhadap
 * papan persegi; gap/pad px pada kanvas acuan 2400 v5.12.
 */
data class Pola(val kunci:String,val nama:String,val slot:Int)
data class SelPola(val x:Float,val y:Float,val w:Float,val h:Float)

val SEMUA_POLA=listOf(
 Pola("ref8","Acuan 8 Foto",8),
 Pola("single","1 Foto",1),
 Pola("cols2","2 Samping",2),Pola("rows2","2 Tumpuk",2),
 Pola("hero2l","Besar+1",2),Pola("hero2t","Besar Atas+1",2),
 Pola("cols3","3 Samping",3),Pola("rows3","3 Tumpuk",3),
 Pola("hero-left","Besar+2",3),Pola("hero-top","Besar Atas",3),
 Pola("hero-center","Besar Tengah",3),
 Pola("grid4","Grid 2×2",4),Pola("hero4l","Besar+3",4),
 Pola("hero4t","Besar Atas+3",4),Pola("rows121","1-2-1",4),
 Pola("five32","3-2",5),Pola("five23","2-3",5),
 Pola("five14","Besar+4",5),Pola("hero5t","Besar Atas+4",5),
 Pola("grid6","Grid 3×2",6),Pola("grid6b","Grid 2×3",6),
 Pola("hero6l","Besar+5",6),Pola("six123","1-2-3",6),
 Pola("seven34","3-4",7),Pola("seven223","2-2-3",7),
 Pola("seven16","Besar+6",7),Pola("hero7t","Besar Atas+6",7),
 Pola("grid8-2x4","8 · 2×4",8),Pola("grid8-4x2","8 · 4×2",8),
 Pola("eight332","8 · 3-3-2",8),Pola("hero8","8 · Besar+7",8),
 Pola("grid9","9 · 3×3",9),Pola("nine234","9 · 2-3-4",9),
 Pola("nine18","9 · Besar+8",9),Pola("hero9t","9 · Besar Atas+8",9),
 Pola("grid10-2x5","10 · 2×5",10),Pola("grid10-5x2","10 · 5×2",10),
 Pola("ten334","10 · 3-3-4",10),Pola("ten19","10 · Besar+9",10),
 Pola("custom","Kustom",0))

fun polaDariKunci(kunci:String):Pola =
 SEMUA_POLA.firstOrNull{it.kunci==kunci}?:SEMUA_POLA.last()

/** Pola yang ditawarkan untuk jumlah foto ini (filteredLayouts v5.12). */
fun polaUntuk(jumlah:Int):List<Pola>{
 val daftar=SEMUA_POLA.filter{it.kunci=="custom"||it.slot==jumlah}
 return daftar.sortedWith(compareBy(
  {if(it.kunci=="ref8")0 else if(it.kunci=="custom")2 else 1}))
}

/** Pola bawaan per jumlah foto (defaultLayout v5.12). */
fun polaBawaan(jumlah:Int):Pola=polaDariKunci(when(jumlah){
 0,8->"ref8";1->"single";2->"cols2";3->"hero-left";4->"grid4"
 5->"five32";6->"grid6";7->"seven34";9->"grid9";10->"grid10-5x2"
 else->"custom"})

fun slotPola(pola:Pola,kolomKustom:Int,barisKustom:Int):Int =
 if(pola.kunci=="custom")kolomKustom*barisKustom else pola.slot

/**
 * Penjaga slot Kustom: grid diperbesar sampai semua foto muat dan
 * menyusut mengikuti jumlah nyata sesudah foto dihapus, supaya
 * setup lama tidak menciptakan slot kosong. Penyusutan memilih
 * kolom/baris tidak melebihi bentuk awal dengan slot kosong paling
 * sedikit; seri diputuskan sumbu terkecil paling besar (grid tidak
 * runtuh jadi satu strip), lalu rasio bentuk paling dekat bentuk
 * awal dan orientasi awal (kolom>=baris tetap kolom>=baris). Bentuk
 * yang sudah pas jumlah foto tidak berubah. Jumlah 0 menjadi 1x1.
 */
fun jagaSlotKustom(jumlah:Int,kolom:Int,baris:Int):Pair<Int,Int>{
 if(jumlah<=0)return 1 to 1
 var k=kolom.coerceIn(1,5);var b=baris.coerceIn(1,5)
 while(k*b<jumlah){ if(k<=b&&k<5)k++ else if(b<5)b++ else break }
 if(k*b==jumlah)return k to b
 val rasioAwal=ln(k.toDouble()/b)
 var terbaik=k to b
 var kosongTerbaik=k*b-jumlah
 var bedaRasioTerbaik=0.0
 for(kk in 1..k)for(bb in 1..b){
  val kosong=kk*bb-jumlah
  if(kosong<0)continue
  val bedaRasio=abs(ln(kk.toDouble()/bb)-rasioAwal)
  val sumbuKecil=minOf(kk,bb)
  val sumbuKecilTerbaik=minOf(terbaik.first,terbaik.second)
  // Satu slot kosong diterima demi bentuk proporsional; strip
  // satu baris tidak menang hanya karena kosongnya nol.
  fun kelasKosong(v:Int)=if(v<=1)0 else v
  val kelas=kelasKosong(kosong)
  val kelasTerbaik=kelasKosong(kosongTerbaik)
  val lebihBaik=kelas<kelasTerbaik||
   (kelas==kelasTerbaik&&sumbuKecil>sumbuKecilTerbaik)||
   (kelas==kelasTerbaik&&sumbuKecil==sumbuKecilTerbaik&&
    kosong<kosongTerbaik)||
   (kelas==kelasTerbaik&&sumbuKecil==sumbuKecilTerbaik&&
    kosong==kosongTerbaik&&bedaRasio<bedaRasioTerbaik-1e-9)||
   (kelas==kelasTerbaik&&sumbuKecil==sumbuKecilTerbaik&&
    kosong==kosongTerbaik&&
    abs(bedaRasio-bedaRasioTerbaik)<=1e-9&&
    ((k>=b&&kk>=bb&&terbaik.first<terbaik.second)||
     (k<b&&kk<bb&&terbaik.first>=terbaik.second)))
  if(lebihBaik){terbaik=kk to bb;kosongTerbaik=kosong
   bedaRasioTerbaik=bedaRasio}}
 return terbaik
}

/** Geometri sel computeCells v5.12, dinormalisasi 0..1. */
fun selPola(pola:Pola,kolomKustom:Int=2,barisKustom:Int=2,
 gapPx:Int=6,padPx:Int=0):List<SelPola>{
 val W=2400f;val H=2400f;val p=padPx.toFloat();val g=gapPx.toFloat()
 val ix=p;val iy=p
 val iw=maxOf(10f,W-2*p);val ih=maxOf(10f,H-2*p)
 val sel=mutableListOf<SelPola>()
 fun cell(x:Float,y:Float,w:Float,h:Float){sel.add(SelPola(x/W,y/H,w/W,h/H))}
 fun grid(cols:Int,rows:Int){
  val cw=(iw-g*(cols-1))/cols;val ch=(ih-g*(rows-1))/rows
  for(r in 0 until rows)for(c in 0 until cols)
   cell(ix+c*(cw+g),iy+r*(ch+g),cw,ch)}
 fun rowsOf(counts:List<Int>){
  val rh=(ih-g*(counts.size-1))/counts.size
  counts.forEachIndexed{ri,n->
   val cw=(iw-g*(n-1))/n
   for(c in 0 until n)cell(ix+c*(cw+g),iy+ri*(rh+g),cw,rh)}}
 when(pola.kunci){
  "single"->cell(ix,iy,iw,ih)
  "cols2"->grid(2,1);"rows2"->grid(1,2);"cols3"->grid(3,1)
  "grid4"->grid(2,2);"grid6"->grid(3,2);"grid6b"->grid(2,3)
  "grid8-2x4"->grid(2,4);"grid8-4x2"->grid(4,2);"grid9"->grid(3,3)
  "grid10-2x5"->grid(2,5);"grid10-5x2"->grid(5,2)
  "five32"->rowsOf(listOf(3,2));"seven34"->rowsOf(listOf(3,4))
  "rows3"->grid(1,3);"rows121"->rowsOf(listOf(1,2,1))
  "five23"->rowsOf(listOf(2,3));"six123"->rowsOf(listOf(1,2,3))
  "seven223"->rowsOf(listOf(2,2,3));"nine234"->rowsOf(listOf(2,3,4))
  "hero2l"->{val a=(iw-g)*0.58f;cell(ix,iy,a,ih);cell(ix+a+g,iy,iw-g-a,ih)}
  "hero2t"->{val b=(ih-g)*0.58f;cell(ix,iy,iw,b);cell(ix,iy+b+g,iw,ih-g-b)}
  "hero4l"->{val a=(iw-g)*0.58f;val r=iw-g-a;val h=(ih-2*g)/3
   cell(ix,iy,a,ih);for(i in 0..2)cell(ix+a+g,iy+i*(h+g),r,h)}
  "hero4t"->{val b=(ih-g)*0.58f;val w=(iw-2*g)/3
   cell(ix,iy,iw,b);for(j in 0..2)cell(ix+j*(w+g),iy+b+g,w,ih-g-b)}
  "hero5t"->{val b=(ih-g)*0.52f;val w=(iw-3*g)/4
   cell(ix,iy,iw,b);for(j in 0..3)cell(ix+j*(w+g),iy+b+g,w,ih-g-b)}
  "hero6l"->{val a=(iw-g)*0.55f;val r=iw-g-a;val h=(ih-4*g)/5
   cell(ix,iy,a,ih);for(i in 0..4)cell(ix+a+g,iy+i*(h+g),r,h)}
  "hero7t"->{val b=(ih-g)*0.5f;val w=(iw-2*g)/3;val h=(ih-g-b-g)/2
   cell(ix,iy,iw,b);for(r in 0..1)for(c in 0..2)
    cell(ix+c*(w+g),iy+b+g+r*(h+g),w,h)}
  "hero9t"->{val b=(ih-g)*0.46f;val w=(iw-3*g)/4;val h=(ih-g-b-g)/2
   cell(ix,iy,iw,b);for(r in 0..1)for(c in 0..3)
    cell(ix+c*(w+g),iy+b+g+r*(h+g),w,h)}
  "ten19"->{val a=(iw-g)*0.46f;val r=iw-g-a;val w=(r-2*g)/3;val h=(ih-2*g)/3
   cell(ix,iy,a,ih);for(rr in 0..2)for(c in 0..2)
    cell(ix+a+g+c*(w+g),iy+rr*(h+g),w,h)}
  "eight332"->rowsOf(listOf(3,3,2));"ten334"->rowsOf(listOf(3,3,4))
  "custom"->grid(kolomKustom.coerceIn(1,5),barisKustom.coerceIn(1,5))
  "ref8"->{
   val avail=iw-2*g;val lw=avail*0.298f;val mw=avail*0.404f
   val rw=avail-lw-mw;val lx=ix;val mx=ix+lw+g;val rx=mx+mw+g
   val rh=(ih-2*g)/3;val th=(ih-g)*0.51f;val bh=(ih-g)-th
   cell(lx,iy,lw,rh);cell(mx,iy,mw,th);cell(rx,iy,rw,rh)
   cell(lx,iy+rh+g,lw,rh);cell(rx,iy+rh+g,rw,rh)
   cell(lx,iy+2*(rh+g),lw,rh);cell(mx,iy+th+g,mw,bh)
   cell(rx,iy+2*(rh+g),rw,rh)}
  "hero-left"->{val lw=(iw-g)*0.58f;val rw=iw-g-lw;val rh=(ih-g)/2
   cell(ix,iy,lw,ih);cell(ix+lw+g,iy,rw,rh);cell(ix+lw+g,iy+rh+g,rw,rh)}
  "hero-top"->{val th=(ih-g)*0.58f;val bh=ih-g-th;val bw=(iw-g)/2
   cell(ix,iy,iw,th);cell(ix,iy+th+g,bw,bh);cell(ix+bw+g,iy+th+g,bw,bh)}
  "hero-center"->{val cw=(iw-2*g)*0.58f;val sw=(iw-2*g-cw)/2
   cell(ix,iy,sw,ih);cell(ix+sw+g,iy,cw,ih);cell(ix+sw+g+cw+g,iy,sw,ih)}
  "five14"->{val lw=(iw-g)*0.55f;val rw=iw-g-lw;val rh=(ih-g*3)/4
   cell(ix,iy,lw,ih);for(i in 0..3)cell(ix+lw+g,iy+i*(rh+g),rw,rh)}
  "seven16"->{val lw=(iw-g)*0.5f;val rw=iw-g-lw;val cw=(rw-g)/2
   val rh=(ih-g*2)/3;cell(ix,iy,lw,ih)
   for(r in 0..2)for(c in 0..1)cell(ix+lw+g+c*(cw+g),iy+r*(rh+g),cw,rh)}
  "hero8"->{val lw=(iw-g)*0.52f;val rw=iw-g-lw;val cw=(rw-g)/2
   val rh=(ih-g*3)/4;cell(ix,iy,lw,ih);var idx=0
   for(r in 0..3)for(c in 0..1){if(idx<7){
    cell(ix+lw+g+c*(cw+g),iy+r*(rh+g),cw,rh);idx++}}}
  "nine18"->{val lw=(iw-g)*0.5f;val rw=iw-g-lw;val cw=(rw-g)/2
   val rh=(ih-g*3)/4;cell(ix,iy,lw,ih)
   for(r in 0..3)for(c in 0..1)cell(ix+lw+g+c*(cw+g),iy+r*(rh+g),cw,rh)}
  else->cell(ix,iy,iw,ih)
 }
 return sel
}

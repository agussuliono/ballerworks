package id.ballerworks.featuregridfoto
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.ballerworks.coredesignsystem.IkonFacet

enum class JenisIkonGF(val facet:String){
 GANTI("replace"),TAMBAH("plus"),HAPUS("trash"),PUTAR_KIRI("left"),PUTAR_KANAN("right"),
 BALIK_H("flipH"),BALIK_V("flipV"),POLA_TAJAM("pola"),CENTANG("check"),DOCK_TEKS("text"),
 BANTUAN("help"),CARI("search"),URUT("sort"),BINTANG("star"),RESET("reset"),FOTO("photo"),
 KURANG("minus"),TEPI("edge"),BAYANG("shadow"),POSISI("position"),WARNA("color"),JARAK("spacing"),SUDUT("corner")
}
@Composable fun IkonGF(jenis:JenisIkonGF,warna:Color,ukuran:Dp=24.dp)=
 IkonFacet(jenis.facet,warna,ukuran)

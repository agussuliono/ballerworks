package id.ballerworks.coredesignsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Facet Workspace Refined: original 24-unit solid glyphs, one source
 * for editor, gallery, reporting and preferences. No platform glyph font.
 * Paths are parsed once per composed icon. Negative spaces use EvenOdd.
 */
private data class FacetPart(val data:String,val rotation:Float=0f,
 val mirror:Boolean=false,val evenOdd:Boolean=false)
private val facetGlyphs:Map<String,List<FacetPart>> = mapOf(
 "laporan" to listOf(FacetPart("M3 21V13h5v8ZM9.5 21V8h5v13ZM16 21V3h5v18Z",0f,false,false)),
 "grid" to listOf(FacetPart("M4.1 3.0H9.9Q11.0 3.0 11.0 4.1V9.9Q11.0 11.0 9.9 11.0H4.1Q3.0 11.0 3.0 9.9V4.1Q3.0 3.0 4.1 3.0Z",0f,false,false),FacetPart("M4.1 13.0H9.9Q11.0 13.0 11.0 14.1V19.9Q11.0 21.0 9.9 21.0H4.1Q3.0 21.0 3.0 19.9V14.1Q3.0 13.0 4.1 13.0Z",0f,false,false),FacetPart("M14.1 3.0H19.9Q21.0 3.0 21.0 4.1V9.9Q21.0 11.0 19.9 11.0H14.1Q13.0 11.0 13.0 9.9V4.1Q13.0 3.0 14.1 3.0Z",0f,false,false),FacetPart("M14.1 13.0H19.9Q21.0 13.0 21.0 14.1V19.9Q21.0 21.0 19.9 21.0H14.1Q13.0 21.0 13.0 19.9V14.1Q13.0 13.0 14.1 13.0Z",0f,false,false)),
 "gear" to listOf(FacetPart("M12.00 2.80L13.79 2.98L14.79 5.26L16.06 5.93L18.51 5.49L19.65 6.89L18.74 9.21L19.16 10.58L21.20 12.00L21.02 13.79L18.74 14.79L18.07 16.06L18.51 18.51L17.11 19.65L14.79 18.74L13.42 19.16L12.00 21.20L10.21 21.02L9.21 18.74L7.94 18.07L5.49 18.51L4.35 17.11L5.26 14.79L4.84 13.42L2.80 12.00L2.98 10.21L5.26 9.21L5.93 7.94L5.49 5.49L6.89 4.35L9.21 5.26L10.58 4.84Z M12 8.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 1 0 0-7Z",0f,false,true)),
 "back" to listOf(FacetPart("M15.2 4.2 7 12l8.2 7.8 2.2-2.4L11.8 12l5.6-5.4Z",0f,false,false)),
 "next" to listOf(FacetPart("M15.2 4.2 7 12l8.2 7.8 2.2-2.4L11.8 12l5.6-5.4Z",0f,true,false)),
 "close" to listOf(FacetPart("M6 3.7 12 9.7l6-6L20.3 6l-6 6 6 6-2.3 2.3-6-6-6 6L3.7 18l6-6-6-6Z",0f,false,false)),
 "moon" to listOf(FacetPart("M20.5 15.2A9.3 9.3 0 1 1 8 3.3a8 8 0 0 0 12.5 11.9Z",0f,false,false)),
 "sun" to listOf(FacetPart("M7.0 12.0a5.0 5.0 0 1 0 10.0 0a5.0 5.0 0 1 0 -10.0 0Z",0f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",0f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",45f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",90f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",135f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",180f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",225f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",270f,false,false),FacetPart("M10.8 1.2h2.4v4.0h-2.4Z",315f,false,false)),
 "device" to listOf(FacetPart("M7 2h10l1 1v18l-1 1H7l-1-1V3ZM8.8 5v12h6.4V5ZM10 18.8v1.5h4v-1.5Z",0f,false,true)),
 "calendar" to listOf(FacetPart("M3 6h4V3h3v3h4V3h3v3h4v15H3ZM6 11v7h12v-7Z",0f,false,true),FacetPart("M8 12.5h3v3H8ZM13 12.5h3v3h-3Z",0f,false,false)),
 "vibrate" to listOf(FacetPart("M8.5 3h7v18h-7ZM10.5 5v12h3V5Z",0f,false,true),FacetPart("M2 8l2-2 3 4-2 2 2 2-3 4-2-2 2-4ZM22 8l-2-2-3 4 2 2-2 2 3 4 2-2-2-4Z",0f,false,false)),
 "tolerance" to listOf(FacetPart("M2 5h20v2H2ZM2 11h20v2H2ZM2 17h20v2H2Z",0f,false,false),FacetPart("M14.0 3.0H17.0Q18.0 3.0 18.0 4.0V8.0Q18.0 9.0 17.0 9.0H14.0Q13.0 9.0 13.0 8.0V4.0Q13.0 3.0 14.0 3.0Z",0f,false,false),FacetPart("M6.0 9.0H9.0Q10.0 9.0 10.0 10.0V14.0Q10.0 15.0 9.0 15.0H6.0Q5.0 15.0 5.0 14.0V10.0Q5.0 9.0 6.0 9.0Z",0f,false,false),FacetPart("M16.0 15.0H19.0Q20.0 15.0 20.0 16.0V20.0Q20.0 21.0 19.0 21.0H16.0Q15.0 21.0 15.0 20.0V16.0Q15.0 15.0 16.0 15.0Z",0f,false,false)),
 "refresh" to listOf(FacetPart("M20 3v8h-8l3-3a6 6 0 0 0-9 4H3a9 9 0 0 1 14-6ZM4 21v-8h8l-3 3a6 6 0 0 0 9-4h3a9 9 0 0 1-14 6Z",0f,false,false)),
 "info" to listOf(FacetPart("M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20ZM10.5 6h3v3h-3ZM10.5 11h3v7h-3Z",0f,false,true)),
 "theme" to listOf(FacetPart("M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20ZM12 5v14a7 7 0 0 0 0-14Z",0f,false,true)),
 "details" to listOf(FacetPart("M5 2h10l5 5v15H5ZM14 4v5h4ZM8 11v2h9v-2ZM8 15v2h9v-2ZM8 19v1h6v-1Z",0f,false,true)),
 "send" to listOf(FacetPart("M2.5 10.2 21.5 2.8l-6.7 18.4-4.5-7.2 7.6-7.5-9.5 5.5Z",0f,false,false)),
 "backspace" to listOf(FacetPart("M9 4h13v16H9L2 12ZM10.5 8.5 9 10l2 2-2 2 1.5 1.5 2-2 2 2L16 14l-2-2 2-2-1.5-1.5-2 2Z",0f,false,true)),
 "replace" to listOf(FacetPart("M15 2 22 8l-7 6v-4H3V6h12ZM9 22l-7-6 7-6v4h12v4H9Z",0f,false,false)),
 "plus" to listOf(FacetPart("M11.200000000000001 4.0H12.8Q13.600000000000001 4.0 13.600000000000001 4.8V19.2Q13.600000000000001 20.0 12.8 20.0H11.200000000000001Q10.4 20.0 10.4 19.2V4.8Q10.4 4.0 11.200000000000001 4.0Z",0f,false,false),FacetPart("M4.8 10.4H19.2Q20.0 10.4 20.0 11.200000000000001V12.8Q20.0 13.600000000000001 19.2 13.600000000000001H4.8Q4.0 13.600000000000001 4.0 12.8V11.200000000000001Q4.0 10.4 4.8 10.4Z",0f,false,false)),
 "trash" to listOf(FacetPart("M4 5h4V3h8v2h4v2.5H4ZM6 9h12l-.9 12H6.9ZM9.2 11v7h1.8v-7ZM13 11v7h1.8v-7Z",0f,false,true)),
 "left" to listOf(FacetPart("M2 8 8 2v4h5a8 8 0 0 1 8 8h-4a4 4 0 0 0-4-4H8v4Z",0f,false,false),FacetPart("M10 15h10v7H10Z",0f,false,false)),
 "flipH" to listOf(FacetPart("M2 12l8-9v18ZM22 12l-8-9v18ZM11 2h2v20h-2Z",0f,false,false)),
 "pola" to listOf(FacetPart("M4.1 3.0H11.4Q12.5 3.0 12.5 4.1V19.9Q12.5 21.0 11.4 21.0H4.1Q3.0 21.0 3.0 19.9V4.1Q3.0 3.0 4.1 3.0Z",0f,false,false),FacetPart("M14.9 3.0H20.1Q21.0 3.0 21.0 3.9V7.1Q21.0 8.0 20.1 8.0H14.9Q14.0 8.0 14.0 7.1V3.9Q14.0 3.0 14.9 3.0Z",0f,false,false),FacetPart("M14.9 9.5H20.1Q21.0 9.5 21.0 10.4V13.6Q21.0 14.5 20.1 14.5H14.9Q14.0 14.5 14.0 13.6V10.4Q14.0 9.5 14.9 9.5Z",0f,false,false),FacetPart("M14.9 16.0H20.1Q21.0 16.0 21.0 16.9V20.1Q21.0 21.0 20.1 21.0H14.9Q14.0 21.0 14.0 20.1V16.9Q14.0 16.0 14.9 16.0Z",0f,false,false)),
 "check" to listOf(FacetPart("M2 12.5 5 9.5l4.5 4.5L20 3.8 23 7 9.5 20.5Z",0f,false,false)),
 "text" to listOf(FacetPart("M3 4h18v4h-3V7h-4.3v11h3v3H7.3v-3h3V7H6v1H3Z",0f,false,false)),
 "help" to listOf(FacetPart("M4.5 8a7.5 7.5 0 0 1 15 0c0 4.5-6 5-6 8h-3c0-4.5 6-5 6-8a4.5 4.5 0 1 0-9 0Z M10.5 18h3v3h-3Z",0f,false,false)),
 "search" to listOf(FacetPart("M10 2.6a7.4 7.4 0 1 0 5 12.9l5.3 5.3 2-2-5.4-5.4A7.4 7.4 0 0 0 10 2.6ZM10 5.7a4.3 4.3 0 1 1 0 8.6 4.3 4.3 0 1 1 0-8.6Z",0f,false,true)),
 "sort" to listOf(FacetPart("M3 7 8 2l5 5H10v15H6V7ZM15 3h7v3h-7ZM15 10h5v3h-5ZM15 17h3v3h-3Z",0f,false,false)),
 "star" to listOf(FacetPart("M12.00 3.00L14.41 8.68L20.56 9.22L15.90 13.27L17.29 19.28L12.00 16.10L6.71 19.28L8.10 13.27L3.44 9.22L9.59 8.68Z",0f,false,false)),
 "reset" to listOf(FacetPart("M3 3h4v4a9 9 0 1 1 3 14l1-3a6 6 0 1 0-3-11h4v4H3Z",0f,false,false),FacetPart("M9.8 13.0a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0Z",0f,false,false)),
 "photo" to listOf(FacetPart("M3 4h18l1 1v14l-1 1H3l-1-1V5ZM5 7v10l4.5-5 4 4 3-3L19 16V7ZM15.5 8a1.5 1.5 0 1 0 0 3 1.5 1.5 0 1 0 0-3Z",0f,false,true)),
 "minus" to listOf(FacetPart("M4.8 10.4H19.2Q20.0 10.4 20.0 11.200000000000001V12.8Q20.0 13.600000000000001 19.2 13.600000000000001H4.8Q4.0 13.600000000000001 4.0 12.8V11.200000000000001Q4.0 10.4 4.8 10.4Z",0f,false,false)),
 "edge" to listOf(FacetPart("M3 3h7v2.5H5.5V10H3ZM21 3v7h-2.5V5.5H14V3ZM21 21h-7v-2.5h4.5V14H21ZM3 21v-7h2.5v4.5H10V21Z",0f,false,false),FacetPart("M8.5 8.5h7v7h-7ZM10.5 10.5v3h3v-3Z",0f,false,true)),
 "shadow" to listOf(FacetPart("M2 2h14v14H2ZM7 18h11V7h4v15H7Z",0f,false,false)),
 "position" to listOf(FacetPart("M3 3h18v18H3ZM6 6v12h12V6Z",0f,false,true),FacetPart("M10.7 10.0H13.3Q14.0 10.0 14.0 10.7V13.3Q14.0 14.0 13.3 14.0H10.7Q10.0 14.0 10.0 13.3V10.7Q10.0 10.0 10.7 10.0Z",0f,false,false)),
 "color" to listOf(FacetPart("M12 2c4 6 8 10 8 13a8 8 0 1 1-16 0c0-3 4-7 8-13Z",0f,false,false)),
 "spacing" to listOf(FacetPart("M4.0 4.0H5.5Q6.5 4.0 6.5 5.0V19.0Q6.5 20.0 5.5 20.0H4.0Q3.0 20.0 3.0 19.0V5.0Q3.0 4.0 4.0 4.0Z",0f,false,false),FacetPart("M18.5 4.0H20.0Q21.0 4.0 21.0 5.0V19.0Q21.0 20.0 20.0 20.0H18.5Q17.5 20.0 17.5 19.0V5.0Q17.5 4.0 18.5 4.0Z",0f,false,false),FacetPart("M7.5 12 11 8.5V11h2V8.5l3.5 3.5L13 15.5V13h-2v2.5Z",0f,false,false)),
 "corner" to listOf(FacetPart("M3 21V12A9 9 0 0 1 12 3h9v3.5h-9a5.5 5.5 0 0 0-5.5 5.5v9ZM16 19h5v2h-5Z",0f,false,false)),
 "right" to listOf(FacetPart("M2 8 8 2v4h5a8 8 0 0 1 8 8h-4a4 4 0 0 0-4-4H8v4Z",0f,true,false),FacetPart("M10 15h10v7H10Z",0f,true,false)),
 "flipV" to listOf(FacetPart("M2 12l8-9v18ZM22 12l-8-9v18ZM11 2h2v20h-2Z",90f,false,false)),
 "down" to listOf(FacetPart("M15.2 4.2 7 12l8.2 7.8 2.2-2.4L11.8 12l5.6-5.4Z",90f,false,false)),
 "up" to listOf(FacetPart("M15.2 4.2 7 12l8.2 7.8 2.2-2.4L11.8 12l5.6-5.4Z",-90f,false,false)),
)
val FACET_GLYPH_IDS:Set<String> get()=facetGlyphs.keys
@Composable fun IkonFacet(id:String,warna:Color,ukuran:Dp=24.dp){
 val bagian=facetGlyphs.getValue(id)
 val paths=remember(id){bagian.map{p->
  PathParser().parsePathString(p.data).toPath().apply{
   if(p.evenOdd)fillType=PathFillType.EvenOdd
  }
 }}
 Canvas(Modifier.size(ukuran)){
  val s=minOf(size.width,size.height)/24f
  val cv=drawContext.canvas
  cv.save();cv.translate((size.width-24f*s)/2f,(size.height-24f*s)/2f)
  cv.scale(s,s)
  bagian.forEachIndexed{i,p->
   cv.save()
   if(p.mirror){cv.translate(24f,0f);cv.scale(-1f,1f)}
   if(p.rotation!=0f){cv.translate(12f,12f);cv.rotate(p.rotation);cv.translate(-12f,-12f)}
   drawPath(paths[i],warna)
   cv.restore()
  }
  cv.restore()
 }
}

package id.ballerworks.featuregridfoto
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
class FacetLayoutTest {
 @Test fun regularDisplayReservesFiveFullTargetsWithGaps(){
  assertEquals(280f, facetConsoleHeight(760f,"pola",1f),0.01f)
  assertTrue(facetConsoleHeight(760f,"teks",1f)>=350f)
 }
 @Test fun compactKeyboardKeepsCanvasAndIndependentScrollableControls(){
  for(h in listOf(160f,240f,480f,550f,760f)){
   val pane=facetConsoleHeight(h,"teks",1f)
   assertTrue(pane>=0f && pane<h)
   assertTrue(h-pane>=minOf(96f,h*.22f)-.01f)
  }
 }
 @Test fun largeFontDoesNotEatCanvas(){
  val normal=facetConsoleHeight(640f,"foto",1f)
  val large=facetConsoleHeight(640f,"foto",2f)
  assertTrue(large>=normal && large<=544f)
 }
 @Test fun allEditorGlyphsResolveInSharedCatalog(){
  val keys=id.ballerworks.coredesignsystem.FACET_GLYPH_IDS
  assertEquals(43,keys.size)
  assertEquals(23,JenisIkonGF.entries.size)
  assertTrue(JenisIkonGF.entries.all{it.facet in keys})
  assertTrue(listOf("laporan","grid","gear","details","send","backspace","calendar","theme","refresh").all{it in keys})
 }
 @Test fun panelCannotCoverCanvasAtAnyCompactHeight(){
  for(h in 64..1000 step 8) for(mode in listOf("pola","foto","jarak","sudut","teks","teks-warna"))
   for(scale in listOf(1f,1.3f,2f)){
    val pane=facetConsoleHeight(h.toFloat(),mode,scale)
    assertTrue(pane>=0&&h-pane>=minOf(96f,h*.22f)-.01f)
   }
 }
 @Test fun galleryThumbMatchesBiggerTilesWithoutFullResolution(){
  assertEquals(256,facetThumbSize(112f))
  assertEquals(384,facetThumbSize(366f))
  assertEquals(576,facetThumbSize(553f))
  assertEquals(768,facetThumbSize(2000f))
 }
}

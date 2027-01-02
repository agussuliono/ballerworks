package id.ballerworks.featuregridfoto
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
class FacetLayoutTest {
 @Test fun regularDisplayReservesLumenDeck(){
  assertEquals(236f, lumenConsoleHeight(760f,"pola",1f),0.01f)
  assertEquals(414f,lumenConsoleHeight(760f,"teks-warna",1f),0.01f)
  assertEquals(308f,lumenConsoleHeight(760f,"foto",1f),0.01f)
 }
 @Test fun compactKeyboardKeepsCanvasAndIndependentScrollableControls(){
  for(h in listOf(160f,240f,480f,550f,760f)){
   val pane=lumenConsoleHeight(h,"teks",1f)
   assertTrue(pane>=0f && pane<h)
   assertTrue(h-pane-minOf(8f,h*.1f)>=minOf(96f,h*.22f)-.01f)
  }
 }
 @Test fun largeFontDoesNotEatCanvas(){
  val normal=lumenConsoleHeight(640f,"foto",1f)
  val large=lumenConsoleHeight(640f,"foto",2f)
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
  for(h in 64..1000 step 8) for(mode in listOf("pola","pola-kustom","foto","jarak","sudut","teks-warna","teks-tepi","teks-bayangan"))
   for(scale in listOf(1f,1.3f,2f)){
    val pane=lumenConsoleHeight(h.toFloat(),mode,scale)
    assertTrue(pane>=0&&h-pane>=minOf(96f,h*.22f)-.01f)
   }
 }
 @Test fun patternTilesPreserve48DpAndFitFourPhotoBoard(){
  assertEquals(60f,lumenUkuranPola(341f,5),0.01f)
  assertTrue(lumenUkuranPola(265f,5)>=48f)
  assertTrue(5*lumenUkuranPola(265f,5)+4*6f<=265f+.01f)
  assertTrue(6*lumenUkuranPola(265f,6)+5*6f>265f) // scroll, never tiny icons
  assertEquals(48f,lumenUkuranPola(Float.NaN,0),0.01f)
 }
 @Test fun deckHandlesExtremelyShortOrInvalidViewport(){
  for(h in listOf(0f,1f,8f,32f,64f)){
   val pane=lumenConsoleHeight(h,"teks-tepi",2f)
   assertTrue(pane>=0f&&pane+minOf(8f,h*.1f)<=h+.01f)
  }
  assertEquals(0f,lumenConsoleHeight(Float.NaN,"foto",1f),0.01f)
 }
 @Test fun galleryThumbMatchesBiggerTilesWithoutFullResolution(){
  assertEquals(256,facetThumbSize(112f))
  assertEquals(384,facetThumbSize(366f))
  assertEquals(576,facetThumbSize(553f))
  assertEquals(768,facetThumbSize(2000f))
 }
 @Test fun shortViewportReservesAtLeastOneThirdCanvasBeforeScrollableTools(){
  for(h in listOf(240f,360f,480f,550f,640f)) for(scale in listOf(1f,1.3f,2f)){
   val margin=minOf(8f,h*.1f)
   val remaining=h-lumenConsoleHeight(h,"teks-warna",scale)-margin
   assertTrue(remaining>=minOf(208f,h*.32f)-.01f,"canvas=$remaining h=$h font=$scale")
  }
  assertEquals(176f,lumenCanvasMin(550f),.01f)
  assertEquals(208f,lumenCanvasMin(760f),.01f)
  assertEquals(0f,lumenCanvasMin(Float.NaN),.01f)
 }
 @Test fun trayCanBorrowOnlyEqualOrLargerCachedThumbClasses(){
  assertEquals(listOf(256,320,384,448,512,576,640,704,768),kelasThumbSekurangnya(256))
  assertEquals(listOf(576,640,704,768),kelasThumbSekurangnya(576))
  assertEquals(listOf(768),kelasThumbSekurangnya(768))
 }
}

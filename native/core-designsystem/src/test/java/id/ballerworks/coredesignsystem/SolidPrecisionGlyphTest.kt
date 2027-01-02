package id.ballerworks.coredesignsystem

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Shared catalog contract: semantic IDs, clean single-color geometry and exact
 * mirrored transform pairs. Native draw/readability is checked by render QA. */
class SolidPrecisionGlyphTest {
 @Test fun allExistingPublicIconIdsRemainAvailable(){
  val required=setOf("photo","pola","spacing","corner","text","replace","plus",
   "trash","left","right","flipH","flipV","reset","edge","shadow","position",
   "color","minus","star","help","search","sort","check","back","next","down",
   "up","close","grid","laporan","details","send","backspace","refresh","gear",
   "theme","moon","sun","device","calendar","vibrate","tolerance","info")
  assertEquals(required,FACET_GLYPH_IDS)
  assertTrue(facetGlyphs.values.all{it.isNotEmpty()})
 }
 @Test fun mirroredPairsUseExactlyTheSameGeometry(){
  fun mirror(left:String,right:String){
   assertEquals(facetGlyphs.getValue(left).map{it.copy(mirror=!it.mirror)},
    facetGlyphs.getValue(right),"$left/$right")
  }
  mirror("left","right")
  mirror("back","next")
  assertEquals(facetGlyphs.getValue("flipH").map{it.copy(rotation=90f)},
   facetGlyphs.getValue("flipV"))
  assertEquals(facetGlyphs.getValue("down").map{it.copy(rotation=180f)},
   facetGlyphs.getValue("up"))
  assertNotEquals(facetGlyphs.getValue("left"),facetGlyphs.getValue("reset"))
 }
 @Test fun cutoutsAndRoundStrokesAreNotPaintedUnderlays(){
  val cuts=listOf("photo","trash","details","backspace","help","search","gear",
   "theme","device","calendar","vibrate","info")
  for(id in cuts){
   assertTrue(facetGlyphs.getValue(id).any{it.evenOdd&&it.strokeWidth==0f},
    "Negative space in $id must be native")
  }
  assertTrue(facetGlyphs.values.flatten().all{
   it.opacity==1f && it.strokeWidth in 0f..3.1f && it.data.startsWith("M",ignoreCase=true)
  })
  assertEquals(3,facetGlyphs.getValue("pola").size)
  assertEquals(3,facetGlyphs.getValue("spacing").size)
  assertEquals(2,facetGlyphs.getValue("corner").size)
  assertEquals(1,facetGlyphs.getValue("plus").size)
  assertEquals(1,facetGlyphs.getValue("text").size)
 }
 @Test fun opticalWeightIsBoundedAndPreservesPairedGlyphs(){
  assertEquals(1.08f,facetOpticalScale("text"))
  assertEquals(1.08f,facetOpticalScale("plus"))
  assertEquals(1.12f,facetOpticalScale("close"))
  assertEquals(1f,facetOpticalScale("photo"))
  for((l,r) in listOf("left" to "right","back" to "next","flipH" to "flipV","down" to "up"))
   assertEquals(facetOpticalScale(l),facetOpticalScale(r))
  assertTrue(FACET_GLYPH_IDS.all{facetOpticalScale(it) in 1f..1.12f})
 }
}

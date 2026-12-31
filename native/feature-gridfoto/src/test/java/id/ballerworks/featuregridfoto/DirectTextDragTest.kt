package id.ballerworks.featuregridfoto
import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
class DirectTextDragTest{
 @Test fun oldPositionTabRestoresToColor(){
  assertEquals("warna",normalisasiSubTeks("posisi"))
  assertEquals("warna",normalisasiSubTeks("unknown"))
  assertEquals("tepi",normalisasiSubTeks("tepi"))
  assertEquals("bayangan",normalisasiSubTeks("bayangan"))
 }
 @Test fun snapGuidesMatchPositionAndAxisIsIndependent(){
  val s=snapPosisiTeks(Offset(.51f,.64f),.1f,.1f,.02f)
  assertEquals(Offset(.5f,.64f),s.posisi)
  assertEquals(.5f,s.panduanX)
  assertNull(s.panduanY)
 }
 @Test fun rawPositionCanLeaveSnapWithTinyMoves(){
  var hasil=Offset.Zero
  for(i in 0..50) hasil=snapPosisiTeks(Offset(.48f+i*.002f,.8f),.12f,.08f,.02f).posisi
  assertTrue(hasil.x>.56f)
  assertEquals(.8f,hasil.y)
 }
 @Test fun longTextStaysOnCanvasAndSnapsToClampedAnchor(){
  val s=snapPosisiTeks(Offset(.1f,.79f),.74f,.2f,.02f)
  assertEquals(Offset(.37f,.8f),s.posisi)
  assertEquals(.37f,s.panduanX)
 }
 @Test fun invalidThresholdCannotSnapAndHugeThresholdIsCapped(){
  assertNull(snapPosisiTeks(Offset(.51f,.51f),.1f,.1f,Float.NaN).panduanX)
  assertNull(snapPosisiTeks(Offset(.55f,.55f),.1f,.1f,9f).panduanX)
 }
}

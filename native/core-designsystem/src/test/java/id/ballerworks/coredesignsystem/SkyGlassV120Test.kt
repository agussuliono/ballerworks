package id.ballerworks.coredesignsystem
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Sky Glass preview parity: assert the actual shared text brushes and colour hierarchy. */
class SkyGlassV120Test {
 private fun luminance(c: Color): Double {
  fun channel(v: Float): Double = if(v <= .04045f) v/12.92 else Math.pow((v+.055)/1.055,2.4)
  return .2126*channel(c.red)+.7152*channel(c.green)+.0722*channel(c.blue)
 }
 private fun contrast(a:Color,b:Color):Double {
  val l1=luminance(a);val l2=luminance(b)
  return (maxOf(l1,l2)+.05)/(minOf(l1,l2)+.05)
 }
 @Test fun sameGradientForSixLightMetricsAndNettoPack(){
  assertEquals(Color(0xFF7C3AED),SkyGlass.AngkaHasilVioletTerang)
  assertEquals(Color(0xFF0284C7),SkyGlass.AngkaHasilCyanTerang)
  assertSame(SkyGlass.brushAngkaHasil(false),SkyGlass.brushCounterCase(false))
  assertSame(SkyGlass.brushAngkaHasil(false),SkyGlass.brushNetto(false))
  assertSame(SkyGlass.brushAngkaHasil(false),SkyGlass.brushRincianPack(false))
  for(bg in listOf(Color(0xFFE0E9FC),Color(0xFFE7F0FF),Color(0xFFECF2FF))){
   // Large bold results: 3:1. Table-sized output: 4.5:1.
   assertTrue(contrast(SkyGlass.AngkaHasilVioletTerang,bg)>=3.0)
   assertTrue(contrast(SkyGlass.AngkaHasilCyanTerang,bg)>=3.0)
   assertTrue(contrast(SkyGlass.warnaOutputKecil(false),bg)>=4.5)
   assertTrue(contrast(SkyGlass.angkaKolom(false,"totalCase"),bg)>=4.5)
  }
 }
 @Test fun opaqueDockAndContrastActions(){
  assertEquals(1f,SkyGlass.DockTerang.alpha)
  assertEquals(1f,SkyGlass.DockGelap.alpha)
  assertTrue(contrast(Color.White,SkyGlass.StudioPrimaryStart)>=4.5)
  assertTrue(contrast(Color.White,SkyGlass.StudioPrimaryEnd)>=4.5)
  assertTrue(contrast(Color.White,SkyGlass.HijauWA)>=4.5)
  assertTrue(contrast(SkyGlass.diAksen(true),Color(0xFF22D3EE))>=4.5)
  assertEquals(230,MotionBallerWorks.NILAI_MS)
  assertEquals(200,MotionBallerWorks.RINCIAN_KELUAR_MS)
 }
}

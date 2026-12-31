package id.ballerworks.coredesignsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Contrast of actual translucent fields over their representative surfaces. */
class WorkspaceContrastTest {
 private fun lum(c:Color):Double{
  fun lin(v:Float)=if(v<=.04045f)v/12.92 else Math.pow((v+.055)/1.055,2.4)
  return .2126*lin(c.red)+.7152*lin(c.green)+.0722*lin(c.blue)
 }
 private fun contrast(a:Color,b:Color):Double{
  val x=lum(a);val y=lum(b)
  return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
 }
 @Test fun editableAndAutomaticFieldContrast(){
  for(gelap in listOf(false,true)){
   val surfaces=if(gelap)listOf(Color(0xFF172A41),Color(0xFF263951))
    else listOf(Color(0xFFF4F8FF),Color(0xFFE8EFFA))
   for(surface in surfaces)for(auto in listOf(false,true)){
    val field=SkyGlass.workspaceField(gelap,auto).compositeOver(surface)
    for(key in listOf("sisaCase","totalCase","flex"))
     assertTrue(contrast(SkyGlass.angkaKolom(gelap,key),field)>=4.5,"$gelap $auto $key")
   }
  }
 }
 @Test fun oneShotSheenDuration(){
  assertTrue(MotionBallerWorks.KILAU_MS in 700..1100)
 }
 @Test fun resultMetricsStayLegibleAcrossGlassStops(){
  for(bg in listOf(Color(0xFFF6F4FF),Color(0xFFEDE6FF),Color(0xFFE1F3FA))){
   assertTrue(contrast(SkyGlass.AngkaHasilVioletTerang,bg)>=3.0)
   assertTrue(contrast(SkyGlass.AngkaHasilCyanTerang,bg)>=3.0)
   assertTrue(contrast(SkyGlass.warnaOutputKecil(false),bg)>=4.5)
  }
 }
}

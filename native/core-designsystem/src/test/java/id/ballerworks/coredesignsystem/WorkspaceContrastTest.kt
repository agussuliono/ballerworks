package id.ballerworks.coredesignsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import androidx.compose.ui.graphics.SolidColor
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
 @Test fun ceramicFieldsUseDepthAndRetainFocusErrorContrast(){
  for(gelap in listOf(true,false)){
   val p=CeramicSlate.palet(gelap)
   assertEquals(null,SkyGlass.workspaceFieldOutline(gelap))
   for(panel in listOf(p.panelAtas,p.panelBawah)){
    for(field in listOf(p.fieldAtas,p.fieldBawah)){
     assertTrue(lum(field)<lum(panel),"Recessed field $gelap")
     assertTrue(contrast(SkyGlass.angkaEntry(gelap),field)>=4.5)
     assertTrue(contrast(p.fokus,field)>=3.0)
     assertTrue(contrast(p.fokus,panel)>=3.0)
     assertTrue(contrast(SkyGlass.warn(gelap),field)>=3.0)
    }
   }
  }
 }
 @Test fun darkEditableNumbersUseOneFamily(){
  for(key in listOf("sisaCase","sisaBal","sisaPres","totalCase","totalBal","totalPres","printing","flex","balAktual","presAktual"))
   assertEquals(SkyGlass.angkaEntry(true),SkyGlass.angkaKolom(true,key),key)
  assertEquals(SkyGlass.angkaEntry(true),SkyGlass.toleransiAngka(true))
  assertEquals(SkyGlass.angkaEntry(true),SkyGlass.angkaKolom(true,"totalPalet"))
  assertEquals(Color(0xFFF2F7FF),SkyGlass.angkaEntry(true))
  assertEquals(Color(0xFF173350),SkyGlass.angkaEntry(false))
  assertEquals(SkyGlass.angkaEntry(false),SkyGlass.toleransiAngka(false))
 }
 @Test fun solidLimeOutputDarkOnlyAndShared(){
  val brush=SkyGlass.brushAngkaHasil(true)
  assertEquals(Color(0xFFBEF279),SkyGlass.LimeOutputGelap)
  assertEquals(SolidColor(SkyGlass.LimeOutputGelap),brush)
  assertEquals(SkyGlass.LimeOutputGelap,SkyGlass.warnaOutputKecil(true))
  assertSame(brush,SkyGlass.brushNetto(true))
  assertSame(brush,SkyGlass.brushCounterCase(true))
  assertSame(brush,SkyGlass.brushRincianNettoPres(true))
  assertSame(brush,SkyGlass.brushOutputKecil(true))
  assertSame(brush,SkyGlass.brushRincianPack(true))
  assertEquals(SolidColor(Color(0xFF5036A3)),SkyGlass.brushOutputKecil(false))
  assertSame(SkyGlass.brushAngkaHasil(false),SkyGlass.brushNetto(false))
  for(bg in listOf(Color(0xFF344665),Color(0xFF28324F),Color(0xFF353360),Color(0xFF3C4B64)))
   assertTrue(contrast(SkyGlass.LimeOutputGelap,bg)>=4.5)
 }
 @Test fun settingsEntrySharesActiveThemeColorWithReadableContrast(){
  for(gelap in listOf(false,true)){
   assertTrue(contrast(SkyGlass.pengaturanIkon(gelap),SkyGlass.pilTemaAktif(gelap))>=4.5)
   assertTrue(contrast(SkyGlass.toleransiAngka(gelap),SkyGlass.pilTemaAktif(gelap))>=4.5)
  }
 }
 @Test fun resultMetricsStayLegibleAcrossGlassStops(){
  for(bg in listOf(Color(0xFFF6F4FF),Color(0xFFEDE6FF),Color(0xFFE1F3FA))){
   assertTrue(contrast(SkyGlass.AngkaHasilVioletTerang,bg)>=3.0)
   assertTrue(contrast(SkyGlass.AngkaHasilCyanTerang,bg)>=3.0)
   assertTrue(contrast(SkyGlass.warnaOutputKecil(false),bg)>=4.5)
  }
 }
}

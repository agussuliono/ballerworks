package id.ballerworks.coredesignsystem

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Exact approved A stops and contrast of the real shared material. */
class CeramicSlateTest {
 private fun lum(c:Color):Double {
  fun v(a:Float):Double=if(a<=.04045f)a/12.92 else Math.pow((a+.055)/1.055,2.4)
  return .2126*v(c.red)+.7152*v(c.green)+.0722*v(c.blue)
 }
 private fun contrast(a:Color,b:Color):Double {
  val x=lum(a);val y=lum(b);return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
 }
 @Test fun exactCeramicSlateApprovedStops(){
  fun stops(p:PaletCeramicSlate)=listOf(p.latarAtas,p.latarBawah,p.cahayaAmbient,
   p.panelAtas,p.panelBawah,p.fieldAtas,p.fieldBawah,p.keyAtas,p.keyBawah,
   p.trayAtas,p.trayBawah,p.aksiAtas,p.aksiBawah,p.pilihanAtas,p.pilihanBawah,p.fokus)
  assertEquals(listOf(0xFF152332,0xFF111C2A,0xFF2D4155,0xFF293C51,0xFF213144,
   0xFF142434,0xFF182A3B,0xFF31485D,0xFF263849,0xFF172637,0xFF142131,
   0xFF83DDE9,0xFF72CEE0,0xFF264D61,0xFF254252,0xFF72DFEB).map{Color(it)},stops(CeramicSlate.gelap))
  assertEquals(listOf(0xFFD9E2EA,0xFFE8EDF2,0xFFF2F6FA,0xFFFCFDFF,0xFFF3F6FA,
   0xFFE0E7EF,0xFFE9EEF4,0xFFFFFFFF,0xFFE8EEF3,0xFFD9E3EC,0xFFD6DFE7,
   0xFF2056A0,0xFF1F4E91,0xFFD8E5F8,0xFFD5E3F6,0xFF1756B0).map{Color(it)},stops(CeramicSlate.terang))
  for(gelap in listOf(true,false)){
   val p=CeramicSlate.palet(gelap)
   stops(p).forEach{assertEquals(1f,it.alpha)}
   assertSame(p.panel,SkyGlass.brushWorkspaceGlass(gelap,false))
   assertSame(p.panel,SkyGlass.brushWorkspaceGlass(gelap,true))
   assertSame(p.panel,SkyGlass.studioPanel(gelap))
   assertSame(p.panel,SkyGlass.permukaanLembar(gelap))
   assertSame(p.tray,SkyGlass.permukaanDock(gelap))
   assertSame(p.aksi,SkyGlass.brushTombolUtama(gelap))
   assertEquals(p.pilihanAtas,SkyGlass.pilTemaAktif(gelap))
  }
 }
 @Test fun allCeramicStopsRetainContrastAndOutputColors(){
  assertEquals(Color(0xFFF2F7FF),SkyGlass.angkaEntry(true))
  assertEquals(Color(0xFF173350),SkyGlass.angkaEntry(false))
  assertEquals(Color(0xFFBEF279),SkyGlass.LimeOutputGelap)
  assertEquals(Color(0xFF7C3AED),SkyGlass.AngkaHasilVioletTerang)
  assertEquals(Color(0xFF0284C7),SkyGlass.AngkaHasilCyanTerang)
  for(gelap in listOf(true,false)){
   val p=CeramicSlate.palet(gelap)
   for(panel in listOf(p.panelAtas,p.panelBawah)){
    assertTrue(contrast(SkyGlass.teks(gelap),panel)>=4.5)
    assertTrue(contrast(SkyGlass.redup(gelap),panel)>=4.5)
    assertTrue(contrast(p.fokus,panel)>=3.0)
    assertTrue(contrast(SkyGlass.warn(gelap),panel)>=3.0)
    val output=if(gelap)listOf(SkyGlass.LimeOutputGelap)
     else listOf(SkyGlass.AngkaHasilVioletTerang,SkyGlass.AngkaHasilCyanTerang)
    output.forEach{assertTrue(contrast(it,panel)>=3.0)}
    assertTrue(contrast(SkyGlass.warnaOutputKecil(gelap),panel)>=4.5)
   }
   for(field in listOf(p.fieldAtas,p.fieldBawah)){
    assertTrue(contrast(SkyGlass.angkaEntry(gelap),field)>=4.5)
    assertTrue(contrast(p.fokus,field)>=3.0)
    assertTrue(contrast(SkyGlass.warn(gelap),field)>=3.0)
   }
   listOf(p.keyAtas,p.keyBawah).forEach{assertTrue(contrast(SkyGlass.teks(gelap),it)>=4.5)}
   listOf(p.trayAtas,p.trayBawah).forEach{assertTrue(contrast(SkyGlass.teks(gelap),it)>=4.5)}
   listOf(p.aksiAtas,p.aksiBawah).forEach{assertTrue(contrast(SkyGlass.diAksen(gelap),it)>=4.5)}
   listOf(p.pilihanAtas,p.pilihanBawah).forEach{
    assertTrue(contrast(SkyGlass.pengaturanIkon(gelap),it)>=4.5)
    assertTrue(contrast(SkyGlass.toleransiAngka(gelap),it)>=4.5)
    assertTrue(contrast(p.fokus,it)>=3.0)
   }
  }
 }
 @Test fun satinDepthUsesOneSubtleElevationHierarchy(){
  assertEquals(5f,CeramicSlate.ElevasiPanel.value)
  assertEquals(4f,CeramicSlate.ElevasiTray.value)
  assertEquals(2f,CeramicSlate.ElevasiKey.value)
 }
}

package id.ballerworks.featurelaporan
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class PrecisionInputTest{
 @Test fun ketikanSahTetapSamaDanKetukanNihilTidakMengubah(){
  assertNull(nilaiKetikanBerikut("","+"))
  assertNull(nilaiKetikanBerikut("","⌫"))
  assertNull(nilaiKetikanBerikut("0","0"))
  assertEquals("7",nilaiKetikanBerikut("0","7"))
  assertEquals("12+",nilaiKetikanBerikut("12","+"))
  assertNull(nilaiKetikanBerikut("12+","+"))
  assertEquals("12+3",nilaiKetikanBerikut("12+","3"))
  assertEquals("12+",nilaiKetikanBerikut("12+3","⌫"))
  assertNull(nilaiKetikanBerikut("1".repeat(23),"9"))
 }
 @Test fun ruangPendekTidakMengorbankanFontBesarAtauLayoutDiam(){
  assertTrue(rapatRuangInput(640f,1f,true,false))
  assertFalse(rapatRuangInput(640f,1f,false,false))
  assertFalse(rapatRuangInput(640f,2f,true,true))
  assertFalse(rapatRuangInput(780f,1f,true,false))
  assertTrue(rapatRuangInput(780f,1f,false,true))
  assertFalse(rapatRuangInput(873f,1f,false,true))
 }
}

package id.ballerworks.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SplashV512Test {
 @Test fun orbitSatuKaliTanpaLompatanAtauLoop(){
  assertEquals(0f,progresOrbitSplash(-1f),0.0001f)
  assertEquals(0f,progresOrbitSplash(.10f),0.0001f)
  assertEquals(1f,progresOrbitSplash(.62f),0.0001f)
  var last=0f
  for(i in 0..1000){
   val next=progresOrbitSplash(i/1000f)
   assertTrue(next in 0f..1f && next>=last)
   last=next
  }
  assertEquals(1f,last,0.0001f)
  assertEquals(0f,progresOrbitSplash(Float.NaN),0.0001f)
  assertEquals(0f,progresOrbitSplash(Float.POSITIVE_INFINITY),0.0001f)
 }
 @Test fun durasiRingkasDanReducedMotion(){
  assertTrue(DURASI_SPLASH_MS in 740..900)
  assertEquals(260L,DURASI_SPLASH_KURANGI_MS)
 }
}

package id.ballerworks.coredesignsystem

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class MotionStudioTest {
    @Test fun gerakLayarMulaiHalusDanSelesaiTepat() {
        assertEquals(0.82f, MotionBallerWorks.alphaMasuk(0f), .001f)
        assertEquals(1f, MotionBallerWorks.alphaMasuk(1f), .001f)
        assertEquals(8f, MotionBallerWorks.geserMasuk(0f), .001f)
        assertEquals(0f, MotionBallerWorks.geserMasuk(1f), .001f)
        assertEquals(1f, MotionBallerWorks.alphaMasuk(Float.NaN), .001f)
        assertTrue(MotionBallerWorks.TEKAN_MS < MotionBallerWorks.LEPAS_MS)
        assertTrue(MotionBallerWorks.LAYAR_MS in 180..300)
    }
    @Test fun frequentNumPadFeedbackIsLocalAndShorterThanOrdinaryButtons(){
        assertTrue(MotionBallerWorks.NUMPAD_TEKAN_MS < MotionBallerWorks.TEKAN_MS)
        assertTrue(MotionBallerWorks.NUMPAD_LEPAS_MS < MotionBallerWorks.LEPAS_MS)
        assertTrue(MotionBallerWorks.NUMPAD_LEPAS_MS in 100..160)
        assertTrue(MotionBallerWorks.NUMPAD_SKALA in 0.97f..0.985f)
    }
}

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
}

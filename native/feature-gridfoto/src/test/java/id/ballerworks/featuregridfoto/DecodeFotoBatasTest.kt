package id.ballerworks.featuregridfoto

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DecodeFotoBatasTest {
    @Test fun metadataEkstremTidakOverflowAtauLoop() {
        assertEquals(1 shl 30, hitungSampelDecode(Int.MAX_VALUE, 1, 1))
        val k = kebutuhanDecodeEkspor(Int.MAX_VALUE, 1, 4096, 1, penuh = true)
        assertTrue(k.sampel > 0)
        assertTrue(k.lebarHasil in 1..MAKS_SISI_BITMAP_EKSPOR)
        assertTrue(k.pikselHasil <= MAKS_PIKSEL_BITMAP_EKSPOR)
    }

    @Test fun stripDecodeAdaptifMenjagaMemori() {
        val normal = tinggiStripTargetAman(6000, 4000, 2828, 1)
        assertTrue(normal in 1..384)
        val panorama = tinggiStripTargetAman(32000, 2000, 1000, 1)
        assertTrue(panorama in 1 until normal)
        assertEquals(0, tinggiStripTargetAman(Int.MAX_VALUE, 2000, 1000, 1))
        assertEquals(0, tinggiStripTargetAman(0, 2, 10, 1))
    }
}

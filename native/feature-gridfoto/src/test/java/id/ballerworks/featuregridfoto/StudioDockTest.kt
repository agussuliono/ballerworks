package id.ballerworks.featuregridfoto

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class StudioDockTest {
    @Test fun dockPilihAksiSesuaiKapasitas() {
        assertEquals(ModeGaleri.AWAL, bilaFotoDock(0,-1))
        assertEquals(ModeGaleri.TAMBAH, bilaFotoDock(5,2))
        assertEquals(ModeGaleri.GANTI_SATU, bilaFotoDock(10,3))
        assertNull(bilaFotoDock(10,-1))
    }
}

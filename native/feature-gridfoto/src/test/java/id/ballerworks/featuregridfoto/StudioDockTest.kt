package id.ballerworks.featuregridfoto

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class StudioDockTest {
    @Test fun panelReplacesDockWithoutDoubleCounting() {
        assertEquals(0f, studioVisibleOverlap(360f,360f,72f,16f,0f,8f))
        assertEquals(282f, studioVisibleOverlap(360f,30f,72f,16f,0f,8f))
        assertEquals(312f, studioVisibleOverlap(360f,0f,72f,16f,0f,8f))
        assertEquals(362f, studioVisibleOverlap(360f,0f,72f,16f,50f,8f))
    }
    @Test fun boardFittedWithStudioPanelOnShortScreen() {
        val visible=studioVisibleOverlap(270f,20f,72f,16f,0f,8f)
        val fit=fitPapanDiAtasSheet(450f,328f,0f,visible)
        val top=(450f-328f)/2f+fit.geserPapanY
        assertTrue(top>=-0.01f)
        assertTrue(top+328f*fit.skala<=450f-visible+0.01f)
        assertTrue(fit.skala in 0f..1f)
    }
    @Test fun dockPilihAksiSesuaiKapasitas() {
        assertEquals(ModeGaleri.AWAL, bilaFotoDock(0,-1))
        assertEquals(ModeGaleri.TAMBAH, bilaFotoDock(5,2))
        assertEquals(ModeGaleri.GANTI_SATU, bilaFotoDock(10,3))
        assertNull(bilaFotoDock(10,-1))
    }
}

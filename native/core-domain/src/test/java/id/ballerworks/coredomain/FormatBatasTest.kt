package id.ballerworks.coredomain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FormatBatasTest {
    @Test fun formatBatasIntTidakRusak() {
        assertEquals("-2.147.483.648", HitungProduksi.fmt(Int.MIN_VALUE))
        assertEquals("2.147.483.647", HitungProduksi.fmt(Int.MAX_VALUE))
        assertEquals("0", HitungProduksi.fmt(0))
        assertEquals("-1.000", HitungProduksi.fmt(-1000))
    }
}

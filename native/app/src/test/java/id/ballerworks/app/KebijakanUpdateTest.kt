package id.ballerworks.app

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class KebijakanUpdateTest {
    private val tag = "native-v1.0.19"
    private val nama = "BallerWorks-1.0.19.apk"
    private val url = "https://github.com/agussuliono/ballerworks/releases/download/$tag/$nama"
    private val sha = "a".repeat(64)

    @Test fun hanyaRilisNativeYangDikenal() {
        assertTrue(KebijakanUpdate.lebihBaru(tag, "1.0.18"))
        assertTrue(KebijakanUpdate.lebihBaru("native-v1.0.19", "native-v1.0.18"))
        assertTrue(KebijakanUpdate.lebihBaru("native-v0.20", "0.19"))
        assertFalse(KebijakanUpdate.lebihBaru(tag, "1.0.19"))
        assertNull(KebijakanUpdate.versiTag("v9.0.0"))
        assertNull(KebijakanUpdate.versiTag("native-v1.2.3-beta"))
        assertNull(KebijakanUpdate.versiTag("native-v9999999999999.1"))
    }

    @Test fun alamatAsetHarusPersisDanHttps() {
        assertTrue(KebijakanUpdate.urlRilisSah(url, tag, nama))
        assertTrue(KebijakanUpdate.urlRilisSah("$url.sha256", tag, "$nama.sha256"))
        assertFalse(KebijakanUpdate.urlRilisSah(url.replace("1.0.19/", "1.0.20/"), tag, nama))
        assertFalse(KebijakanUpdate.urlRilisSah(url + "?x=y", tag, nama))
        assertFalse(KebijakanUpdate.urlRilisSah(url.replace("https", "http"), tag, nama))
        assertFalse(KebijakanUpdate.hostUnduhanSah("https://github.com.evil.example/file"))
        assertFalse(KebijakanUpdate.hostUnduhanSah("https://user@github.com/file"))
        assertFalse(KebijakanUpdate.hostUnduhanSah("http://release-assets.githubusercontent.com/file"))
        assertTrue(KebijakanUpdate.hostUnduhanSah("https://release-assets.githubusercontent.com/file?token=abc"))
    }

    @Test fun shaDanPenandaTidakBolehAmbigu() {
        assertEquals(sha, KebijakanUpdate.shaPendamping("$sha  ../$nama\n", nama))
        assertEquals(sha, KebijakanUpdate.shaPendamping(sha.uppercase(), nama))
        assertNull(KebijakanUpdate.shaPendamping("$sha  lain.apk", nama))
        assertNull(KebijakanUpdate.shaPendamping("$sha\n$sha", nama))
        assertNull(KebijakanUpdate.shaPendamping("prefix$sha", nama))
        assertEquals(sha, KebijakanUpdate.digestGitHub("sha256:$sha"))
        assertNull(KebijakanUpdate.digestGitHub("md5:$sha"))
        assertTrue(KebijakanUpdate.penandaSama(setOf("a"), setOf("a")))
        assertFalse(KebijakanUpdate.penandaSama(setOf("a"), setOf("a", "b")))
        assertFalse(KebijakanUpdate.penandaSama(emptySet(), emptySet()))
    }
}

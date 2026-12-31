package id.ballerworks.app

import java.net.URI

/** Aturan rilis native dipisahkan dari Android/jaringan agar bisa diuji. */
internal object KebijakanUpdate {
    private val polaVersi = Regex("""[0-9]{1,6}(?:\.[0-9]{1,6}){1,2}""")
    private val polaSha = Regex("[0-9a-fA-F]{64}")
    private val hostAset = setOf("github.com", "objects.githubusercontent.com",
        "release-assets.githubusercontent.com")
    private const val PATH = "/agussuliono/ballerworks/releases/download/"

    fun versiTag(tag: String): String? =
        tag.removePrefix("native-v").takeIf { tag.startsWith("native-v") && polaVersi.matches(it) }

    fun lebihBaru(tag: String, versiLokal: String): Boolean {
        val a = versiTag(tag)?.split('.')?.map { it.toInt() } ?: return false
        val b = (versiTag(versiLokal) ?: versiLokal.takeIf { polaVersi.matches(it) })
            ?.split('.')?.map { it.toInt() } ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun namaApk(tag: String): List<String> {
        val versi = versiTag(tag) ?: return emptyList()
        return listOf("BallerWorks-$versi.apk", "BallerWorks-native-v$versi.apk")
    }

    private fun uriHttps(url: String): URI? = try {
        URI(url).takeIf { it.scheme == "https" && it.userInfo == null &&
            it.fragment == null && (it.port == -1 || it.port == 443) }
    } catch (_: Exception) { null }

    /** URL awal harus menunjuk repo, tag, dan nama aset yang persis. */
    fun urlRilisSah(url: String, tag: String, nama: String): Boolean {
        if (nama !in namaApk(tag) && nama !in namaApk(tag).map { "$it.sha256" }) return false
        val uri = uriHttps(url) ?: return false
        return uri.host == "github.com" && uri.rawQuery == null &&
            uri.rawPath == "$PATH$tag/$nama"
    }

    /** Setiap redirect diperiksa sebelum jaringan mengikuti URL berikutnya. */
    fun hostUnduhanSah(url: String): Boolean = uriHttps(url)?.host in hostAset

    fun digestGitHub(teks: String): String? =
        teks.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
            ?.takeIf { polaSha.matches(it) }?.lowercase()

    fun shaPendamping(teks: String, namaApk: String): String? {
        val baris = teks.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (baris.size != 1) return null
        val bidang = baris.single().split(Regex("\\s+"), limit = 2)
        val sha = bidang.firstOrNull()?.takeIf { polaSha.matches(it) } ?: return null
        val nama = bidang.getOrNull(1)?.removePrefix("*")?.removePrefix("../")?.removePrefix("./")
        if (nama != null && nama != namaApk) return null
        return sha.lowercase()
    }

    fun penandaSama(terpasang: Set<String>, arsip: Set<String>): Boolean =
        terpasang.isNotEmpty() && terpasang == arsip
}

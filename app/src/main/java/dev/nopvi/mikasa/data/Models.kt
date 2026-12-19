package dev.nopvi.mikasa.data

import android.content.Context
import androidx.compose.runtime.Immutable
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class DistroMeta(
    val label: String, val family: String, val base: String, val pkg: String,
    val icon: String, val gradient: List<String>, val chart: String
)

@Immutable
data class Distro(
    val id: String, val filename: String, val bytes: Long, val sha256: String,
    val url: String, val meta: DistroMeta
) {
    val sizeMb: Double get() = bytes / 1048576.0
}

data class Catalog(val tag: String, val date: String, val distros: List<Distro>, val json: String, val live: Boolean = false)

object Network {
    val client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS).build()
}

class RootfsCatalog(private val context: Context) {
    private val metadata = JSONObject(context.assets.open("distro_meta.json").bufferedReader().use { it.readText() })
    fun bundled(): Catalog = parse(context.assets.open("manifest.json").bufferedReader().use { it.readText() })
    suspend fun sync(): Catalog = withContext(Dispatchers.IO) {
        Network.client.newCall(Request.Builder().url(MANIFEST_URL).build()).execute().use { response ->
            check(response.isSuccessful) { "Manifest: HTTP ${response.code}" }
            parse(requireNotNull(response.body).string()).copy(live = true)
        }
    }
    fun parse(json: String): Catalog {
        val obj = JSONObject(json)
        val entries = obj.getJSONArray("distros")
        val distros = (0 until entries.length()).map { i ->
            val d = entries.getJSONObject(i)
            val id = d.getString("distro")
            require(id.matches(Regex("[a-z0-9][a-z0-9-]{0,63}"))) { "Invalid distro ID" }
            require(d.optString("arch", "arm64") == "arm64") { "Unsupported architecture" }
            val url = d.getString("download_url")
            require(url.startsWith("https://github.com/nopvi/rootfs/releases/download/")) { "Unexpected release host" }
            val filename = d.getString("filename")
            require(filename.matches(Regex("[a-zA-Z0-9._-]+\\.tar\\.(gz|xz|zst)"))) { "Unsupported archive" }
            val sha = d.optString("sha256").lowercase()
            require(sha.matches(Regex("[0-9a-f]{64}"))) { "Missing SHA-256 for $id" }
            val m = metadata.optJSONObject(id)
            val colors = Regex("#[0-9a-fA-F]{6}").findAll(m?.optString("grad") ?: "#0A84FF #5E5CE6").map { it.value }.toList()
            val meta = DistroMeta(m?.optString("label") ?: if (id == "artix") "Artix Linux" else id,
                m?.optString("family") ?: if (id == "artix") "Arch" else "Independent",
                m?.optString("base") ?: "unknown", m?.optString("pkg") ?: if (id == "artix") "pacman" else "unknown",
                m?.optString("svg") ?: "linux", colors, m?.optString("chart") ?: "#0A84FF")
            Distro(id, filename, d.getLong("size_bytes").also { require(it > 0) }, sha, url, meta)
        }
        require(distros.map { it.id }.distinct().size == distros.size)
        return Catalog(obj.getString("release_tag"), obj.optString("generated_at"), distros, obj.toString(2))
    }
    companion object { const val MANIFEST_URL = "https://github.com/nopvi/rootfs/releases/latest/download/manifest.json" }
}

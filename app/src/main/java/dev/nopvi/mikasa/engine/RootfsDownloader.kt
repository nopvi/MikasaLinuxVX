package dev.nopvi.mikasa.engine

import dev.nopvi.mikasa.data.Distro
import dev.nopvi.mikasa.data.Network
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

enum class TransferPhase { Downloading, Paused, Verifying, Ready, Installing, Installed, Cancelled, Failed }
data class Transfer(val phase: TransferPhase, val bytes: Long = 0, val total: Long = 0,
    val speed: Long = 0, val etaSeconds: Long? = null, val message: String = "")
class TransferInterrupted(val paused: Boolean) : IOException(if (paused) "Download paused" else "Download cancelled")

class RootfsDownloader(private val directory: File, private val client: OkHttpClient = Network.client) {
    private class Control { @Volatile var paused = false; @Volatile var cancelled = false; @Volatile var call: Call? = null }
    private val controls = ConcurrentHashMap<String, Control>()
    init { directory.mkdirs() }
    fun archive(d: Distro) = File(directory, "${d.id}-${d.sha256.take(16)}-${d.filename}")
    fun pause(id: String) { controls[id]?.let { it.paused = true; it.call?.cancel() } }
    fun cancel(id: String) { controls[id]?.let { it.cancelled = true; it.call?.cancel() } }
    fun discardPartial(d: Distro) { File(archive(d).path + ".part").delete(); File(archive(d).path + ".etag").delete() }

    suspend fun download(d: Distro, progress: (Transfer) -> Unit): File = withContext(Dispatchers.IO) {
        val control = Control()
        check(controls.putIfAbsent(d.id, control) == null) { "Download already running" }
        val target = archive(d)
        val part = File(target.path + ".part")
        val etag = File(target.path + ".etag")
        fun checkControl() { if (control.paused || control.cancelled) throw TransferInterrupted(control.paused && !control.cancelled) }
        try {
            if (target.exists() && target.length() == d.bytes) {
                verify(target, d.sha256) { checkControl() }
                progress(Transfer(TransferPhase.Ready, d.bytes, d.bytes))
                return@withContext target
            }
            if (part.length() > d.bytes) { part.delete(); etag.delete() }
            if (part.length() != d.bytes) {
                var offset = part.length()
                val request = Request.Builder().url(d.url).header("Accept-Encoding", "identity").apply {
                    if (offset > 0) {
                        header("Range", "bytes=$offset-")
                        if (etag.exists() && etag.readText().isNotBlank()) header("If-Range", etag.readText())
                    }
                }.build()
                val call = client.newCall(request)
                control.call = call
                checkControl()
                call.execute().use { response ->
                    checkControl()
                    check(response.code == 200 || response.code == 206) { "Download: HTTP ${response.code}" }
                    if (response.code == 200) offset = 0
                    else {
                        val range = Regex("bytes (\\d+)-(\\d+)/(\\d+)").matchEntire(response.header("Content-Range").orEmpty())
                        check(range != null && range.groupValues[1].toLong() == offset && range.groupValues[3].toLong() == d.bytes) { "Invalid resume range" }
                    }
                    etag.writeText(response.header("ETag").orEmpty())
                    val body = requireNotNull(response.body)
                    RandomAccessFile(part, "rw").use { file ->
                        if (offset == 0L) file.setLength(0)
                        file.seek(offset)
                        var done = offset
                        var checkpoint = done
                        var last = System.nanoTime()
                        progress(Transfer(TransferPhase.Downloading, done, d.bytes))
                        body.byteStream().use { stream ->
                            val bytes = ByteArray(128 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive(); checkControl()
                                val n = stream.read(bytes)
                                if (n < 0) break
                                check(done + n <= d.bytes) { "Release exceeds manifest size" }
                                file.write(bytes, 0, n); done += n
                                val now = System.nanoTime()
                                if (now - last >= 250_000_000L) {
                                    val speed = ((done - checkpoint) * 1_000_000_000.0 / (now - last)).toLong()
                                    progress(Transfer(TransferPhase.Downloading, done, d.bytes, speed, if (speed > 0) (d.bytes - done) / speed else null))
                                    last = now; checkpoint = done
                                }
                            }
                            file.fd.sync()
                        }
                    }
                }
            }
            check(part.length() == d.bytes) { "Incomplete archive: ${part.length()} / ${d.bytes} bytes" }
            progress(Transfer(TransferPhase.Verifying, d.bytes, d.bytes))
            verify(part, d.sha256) { checkControl() }
            checkControl()
            check(part.renameTo(target)) { "Cannot finalize download" }
            etag.delete()
            progress(Transfer(TransferPhase.Ready, d.bytes, d.bytes, message = "SHA-256 verified"))
            target
        } catch (e: Exception) {
            if (control.cancelled) { part.delete(); etag.delete() }
            if (control.paused || control.cancelled) throw TransferInterrupted(control.paused && !control.cancelled)
            if (e is ChecksumMismatch) { part.delete(); target.delete(); etag.delete() }
            throw e
        } finally { control.call?.cancel(); controls.remove(d.id, control) }
    }
    class ChecksumMismatch : IOException("SHA-256 mismatch; archive discarded")
    companion object {
        fun verify(file: File, expected: String, check: () -> Unit = {}) {
            require(expected.matches(Regex("[0-9a-fA-F]{64}")))
            val hash = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(128 * 1024)
                while (true) { check(); val n = input.read(buffer); if (n < 0) break; hash.update(buffer, 0, n) }
            }
            val actual = hash.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, ignoreCase = true)) throw ChecksumMismatch()
        }
    }
}

package dev.nopvi.mikasa.engine

import dev.nopvi.mikasa.data.Distro
import dev.nopvi.mikasa.data.DistroMeta
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class RootfsDownloaderTest {
    private val content = "rootfs fixture with complete payload"
    private fun distro(server: MockWebServer, sha: String = digest(content)) = Distro("alpine", "alpine-arm64-core.tar.gz", content.length.toLong(), sha, server.url("/image").toString(), DistroMeta("Alpine", "Minimal", "alpine", "apk", "alpinelinux", listOf("#000000", "#ffffff"), "#000000"))
    private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
    private fun directory() = Files.createTempDirectory("download-test-").toFile().apply { deleteOnExit() }
    @Test fun verifiesAndAtomicallyFinalizes() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody(content))
            val d = distro(server); val loader = RootfsDownloader(directory())
            val phases = mutableListOf<TransferPhase>()
            val file = loader.download(d) { phases += it.phase }
            assertEquals(content, file.readText())
            assertFalse(File(file.path + ".part").exists())
            assertEquals(TransferPhase.Ready, phases.last())
        }
    }
    @Test fun resumesWithRangeAndEntityValidator() = runBlocking {
        MockWebServer().use { server ->
            val d = distro(server); val loader = RootfsDownloader(directory())
            File(loader.archive(d).path + ".part").writeText(content.take(7))
            File(loader.archive(d).path + ".etag").writeText("\"release-a\"")
            server.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 7-${content.length - 1}/${content.length}").setBody(content.drop(7)))
            assertEquals(content, loader.download(d) {}.readText())
            val request = server.takeRequest()
            assertEquals("bytes=7-", request.getHeader("Range")); assertEquals("\"release-a\"", request.getHeader("If-Range"))
        }
    }
    @Test fun serverIgnoringRangeRestartsWithoutDuplicatingBytes() = runBlocking {
        MockWebServer().use { server ->
            val d = distro(server); val loader = RootfsDownloader(directory())
            File(loader.archive(d).path + ".part").writeText(content.take(12))
            server.enqueue(MockResponse().setBody(content))
            assertEquals(content, loader.download(d) {}.readText())
        }
    }
    @Test fun rejectsWrongResumeOffset() = runBlocking {
        MockWebServer().use { server ->
            val d = distro(server); val loader = RootfsDownloader(directory())
            File(loader.archive(d).path + ".part").writeText(content.take(7))
            server.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-${content.length - 1}/${content.length}").setBody(content))
            val result = runCatching { loader.download(d) {} }
            assertTrue(result.exceptionOrNull()?.message?.contains("resume range") == true)
            assertFalse(loader.archive(d).exists())
        }
    }
    @Test fun discardsChecksumMismatch() = runBlocking {
        MockWebServer().use { server ->
            val d = distro(server, "0".repeat(64)); val loader = RootfsDownloader(directory())
            server.enqueue(MockResponse().setBody(content))
            assertTrue(runCatching { loader.download(d) {} }.exceptionOrNull() is RootfsDownloader.ChecksumMismatch)
            assertFalse(loader.archive(d).exists()); assertFalse(File(loader.archive(d).path + ".part").exists())
        }
    }
    @Test fun completePartialIsVerifiedWithoutNetworkRequest() = runBlocking {
        MockWebServer().use { server ->
            val d = distro(server); val loader = RootfsDownloader(directory())
            File(loader.archive(d).path + ".part").writeText(content)
            assertEquals(content, loader.download(d) {}.readText())
            assertEquals(0, server.requestCount)
        }
    }
}

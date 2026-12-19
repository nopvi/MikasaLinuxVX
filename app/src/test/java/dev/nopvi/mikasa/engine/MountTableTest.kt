package dev.nopvi.mikasa.engine

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class MountTableTest {
    private fun query(command: String): Pair<Int, String> {
        val fixture = Files.createTempFile("mountinfo-", ".txt").toFile()
        try {
            fixture.writeText("""
                42 1 0:1 / / rw - rootfs rootfs rw
                54 42 0:20 / /data/local/linux_rootfs/alpine/proc rw - proc proc rw
                55 42 0:21 / /data/local/linux_rootfs/alpine/dev rw - tmpfs tmpfs rw
                56 42 0:22 / /data/local/linux_rootfs/alpine-old/proc rw - proc proc rw
            """.trimIndent() + "\n")
            val script = MountTable.functions.replace("/proc/self/mountinfo", RootShell.quote(fixture.path)) + "\n" + command
            val process = ProcessBuilder("/bin/sh", "-c", script).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            return process.waitFor() to output
        } finally { fixture.delete() }
    }
    @Test fun recordsExactMountIdentity() {
        assertEquals(0 to "54:/data/local/linux_rootfs/alpine/proc", query("mount_record /data/local/linux_rootfs/alpine/proc"))
        assertEquals(1, query("mount_record /data/local/linux_rootfs/alpine").first)
    }
    @Test fun descendantChecksRespectDirectoryBoundaries() {
        assertEquals(0, query("has_mounts /data/local/linux_rootfs/alpine").first)
        assertEquals(1, query("has_mounts /data/local/linux_rootfs/alp").first)
        assertEquals(1, query("has_mounts /data/local/linux_rootfs/debian").first)
    }
}

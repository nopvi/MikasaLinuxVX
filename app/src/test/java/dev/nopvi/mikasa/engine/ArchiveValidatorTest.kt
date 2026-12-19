package dev.nopvi.mikasa.engine

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.tar.TarConstants
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

class ArchiveValidatorTest {
    private fun archive(entries: List<TarArchiveEntry>): File {
        val file = Files.createTempFile("rootfs-", ".tar.gz").toFile()
        file.deleteOnExit()
        TarArchiveOutputStream(GZIPOutputStream(file.outputStream())).use { tar ->
            entries.forEach { e -> tar.putArchiveEntry(e); if (e.size > 0) tar.write(ByteArray(e.size.toInt())); tar.closeArchiveEntry() }
        }
        return file
    }
    @Test fun acceptsLinuxAbsoluteSymlinkWithoutWritingThroughIt() {
        val file = TarArchiveEntry("usr/bin/sh").apply { size = 4 }
        val link = TarArchiveEntry("bin", TarConstants.LF_SYMLINK).apply { linkName = "/usr/bin" }
        assertEquals(2, ArchiveValidator.inspect(archive(listOf(file, link))).entries)
    }
    @Test fun rejectsSymlinkPivotEvenWhenLinkAppearsLast() {
        val entry = TarArchiveEntry("escape/file").apply { size = 1 }
        val link = TarArchiveEntry("escape", TarConstants.LF_SYMLINK).apply { linkName = "/data" }
        assertThrows(IllegalArgumentException::class.java) { ArchiveValidator.inspect(archive(listOf(entry, link))) }
    }
    @Test fun rejectsParentTraversalAndAbsolutePaths() {
        listOf("../data", "safe/../../data", "/data/local/tmp", "bad\nname").forEach { name ->
            assertThrows(IllegalArgumentException::class.java) { ArchiveValidator.safeName(name) }
        }
        assertEquals("usr/bin/sh", ArchiveValidator.safeName("./usr//bin/sh"))
    }
    @Test fun rejectsHardlinkToSymlink() {
        val sym = TarArchiveEntry("sym", TarConstants.LF_SYMLINK).apply { linkName = "/etc/passwd" }
        val hard = TarArchiveEntry("hard", TarConstants.LF_LINK).apply { linkName = "sym" }
        assertThrows(IllegalArgumentException::class.java) { ArchiveValidator.inspect(archive(listOf(sym, hard))) }
    }
    @Test fun acceptsHardlinkToRegularMember() {
        val regular = TarArchiveEntry("usr/bin/tool").apply { size = 8 }
        val hard = TarArchiveEntry("usr/bin/alias", TarConstants.LF_LINK).apply { linkName = "usr/bin/tool" }
        assertEquals(8L, ArchiveValidator.inspect(archive(listOf(regular, hard))).expandedBytes)
    }
    @Test fun rejectsDuplicateFileOverwrite() {
        val a = TarArchiveEntry("file").apply { size = 1 }
        assertThrows(IllegalArgumentException::class.java) { ArchiveValidator.inspect(archive(listOf(a, a))) }
    }
    @Test fun rejectsMetadataSymlinkClobber() {
        val link = TarArchiveEntry(".mikasa-installed", TarConstants.LF_SYMLINK).apply { linkName = "/data/important" }
        assertThrows(IllegalArgumentException::class.java) { ArchiveValidator.inspect(archive(listOf(link))) }
    }
}

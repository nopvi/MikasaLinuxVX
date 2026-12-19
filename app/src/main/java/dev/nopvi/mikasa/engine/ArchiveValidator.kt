package dev.nopvi.mikasa.engine

import com.github.luben.zstd.ZstdInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.tukaani.xz.XZInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** Validate the complete entry graph before privileged extraction, including later symlink entries. */
object ArchiveValidator {
    data class Inventory(val entries: Int, val expandedBytes: Long)
    fun open(file: File): InputStream {
        val input = file.inputStream().buffered(128 * 1024)
        return try {
            when {
                file.name.endsWith(".tar.gz") -> GZIPInputStream(input, 128 * 1024)
                file.name.endsWith(".tar.xz") -> XZInputStream(input, 256 * 1024)
                file.name.endsWith(".tar.zst") -> ZstdInputStream(input)
                else -> error("Unsupported compression")
            }
        } catch (e: Throwable) { input.close(); throw e }
    }
    fun safeName(raw: String): String {
        require(!raw.startsWith('/') && raw.none { it.code < 32 || it == '\\' }) { "Unsafe archive path: $raw" }
        val parts = raw.split('/').filter { it.isNotEmpty() && it != "." }
        require(parts.none { it == ".." }) { "Archive path traversal" }
        return parts.joinToString("/")
    }
    fun inspect(file: File, progress: (String) -> Unit = {}): Inventory {
        val entries = HashMap<String, Char>()
        val hardlinks = HashMap<String, String>()
        var count = 0
        var expanded = 0L
        TarArchiveInputStream(open(file)).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                val name = safeName(entry.name)
                if (name.isEmpty() && entry.isDirectory) continue
                require(!name.substringBefore('/').startsWith(".mikasa")) { "Reserved rootfs metadata path" }
                require(name.isNotEmpty() && !entry.isSparse) { "Unsupported tar entry" }
                val kind = when {
                    entry.isSymbolicLink -> 's'
                    entry.isLink -> 'h'
                    entry.isDirectory -> 'd'
                    entry.isFile -> 'f'
                    else -> error("Special device entries are not accepted: $name")
                }
                val previous = entries.put(name, kind)
                require(previous == null || (kind == 'd' && previous == 'd')) { "Duplicate archive path: $name" }
                if (kind == 'h') hardlinks[name] = safeName(entry.linkName)
                if (kind == 's') require(entry.linkName.isNotEmpty() && entry.linkName.none { it.code < 32 })
                require(entry.size >= 0 && entry.size <= 64L * 1024 * 1024 * 1024) { "Archive entry too large" }
                expanded += entry.size
                require(expanded <= 64L * 1024 * 1024 * 1024 && ++count <= 1_000_000) { "Archive exceeds installation limit" }
                if (count % 512 == 0) progress("Inspecting $count entries · $name")
            }
        }
        fun checkParents(path: String) {
            var parent = path.substringBeforeLast('/', "")
            while (parent.isNotEmpty()) {
                require(entries[parent] == null || entries[parent] == 'd') { "Archive writes through a link: $path" }
                parent = parent.substringBeforeLast('/', "")
            }
        }
        for (name in entries.keys) checkParents(name)
        for ((_, target) in hardlinks) {
            checkParents(target)
            require(entries[target] == 'f') { "Unsafe hard link: $target" }
        }
        require(count > 0) { "Empty rootfs" }
        progress("Validated $count entries · ${expanded / 1048576} MB expanded")
        return Inventory(count, expanded)
    }
}

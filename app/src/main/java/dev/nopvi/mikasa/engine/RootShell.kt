package dev.nopvi.mikasa.engine

import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

data class ShellResult(val code: Int, val output: String) {
    fun checked(): String { check(code == 0) { output.ifBlank { "Root command failed ($code)" } }; return output }
}

class RootShell {
    @Volatile var mountMaster = false
        private set
    @Volatile var executable: String = "su"
        private set
    fun arguments(command: String): List<String> = listOf(executable) + (if (mountMaster) listOf("-M") else emptyList()) + listOf("-c", command)
    suspend fun detect(): Boolean = withContext(Dispatchers.IO) {
        val candidates = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su", "su")
        for (candidate in candidates) {
            try {
                val p = ProcessBuilder(candidate, "--help").redirectErrorStream(true).start()
                if (!p.waitFor(3, TimeUnit.SECONDS)) { p.destroyForcibly(); continue }
                val help = p.inputStream.bufferedReader().use { it.readText() }
                executable = candidate
                mountMaster = help.contains("mount-master")
                return@withContext run("id -u", timeoutSeconds = 30).let { it.code == 0 && it.output.trim() == "0" }
            } catch (_: Exception) { }
        }
        false
    }
    suspend fun run(command: String, input: InputStream? = null, timeoutSeconds: Long = 30,
        log: (String) -> Unit = {}): ShellResult = withContext(Dispatchers.IO) {
        val process = ProcessBuilder(arguments("export PATH=/system/bin:/system/xbin:/sbin:/data/adb/magisk:\$PATH\n$command"))
            .redirectErrorStream(true).start()
        try {
            supervisorScope {
                val output = async(Dispatchers.IO) {
                    val tail = ArrayDeque<String>()
                    process.inputStream.bufferedReader().useLines { lines -> lines.forEach { line ->
                        log(line); tail.addLast(line); if (tail.size > 200) tail.removeFirst()
                    } }
                    tail.joinToString("\n")
                }
                val writer = async(Dispatchers.IO) {
                    process.outputStream.use { out -> if (input != null) input.use { it.copyTo(out, 128 * 1024) } }
                }
                if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    error("Root command timed out after $timeoutSeconds seconds")
                }
                val result = ShellResult(process.exitValue(), output.await())
                try { writer.await() } catch (e: Exception) { if (result.code == 0) throw e }
                result
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
            input?.close()
        }
    }
    companion object {
        fun quote(value: String): String { require('\u0000' !in value); return "'" + value.replace("'", "'\\''") + "'" }
    }
}

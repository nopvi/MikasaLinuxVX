package dev.nopvi.mikasa.engine

import org.junit.Assert.*
import org.junit.Test

class ChrootCommandTest {
    @Test fun shellQuotePreservesLiterals() {
        assertEquals("'a'\\''b'", RootShell.quote("a'b"))
        assertEquals("'\$(touch /tmp/no)'", RootShell.quote("\$(touch /tmp/no)"))
        assertThrows(IllegalArgumentException::class.java) { RootShell.quote("x\u0000y") }
    }
    @Test fun validatesDistroBeforeRootExecution() {
        val engine = ChrootEngine()
        listOf("../system", "alpine;reboot", "Alpine", "").forEach { id -> assertThrows(IllegalArgumentException::class.java) { engine.path(id) } }
        assertEquals("/data/local/linux_rootfs/alpine", engine.path("alpine"))
    }
    @Test fun rejectsGuiEnvironmentInjection() {
        val engine = ChrootEngine()
        assertThrows(IllegalArgumentException::class.java) { engine.sessionCommand("alpine", "abc", GuiConfig(display = ":0;reboot")) }
        assertThrows(IllegalArgumentException::class.java) { engine.sessionCommand("alpine", "abc", GuiConfig(runtimeDir = "/tmp/../../data")) }
        assertTrue(engine.sessionCommand("alpine", "abc", GuiConfig(pixman = true)).contains("WLR_RENDERER=pixman"))
    }
    @Test fun interactiveAndGuiCommandsHaveValidPosixSyntax() {
        val engine = ChrootEngine()
        val commands = listOf(null, GuiConfig(), GuiConfig(mode = GuiMode.Wayland)).map { engine.sessionCommand("debian", "abc-123", it) } +
            listOf(engine.mountCommand("debian"), engine.unmountCommand("debian"))
        commands.forEach { command ->
            val process = ProcessBuilder("/bin/sh", "-n").redirectErrorStream(true).start()
            process.outputStream.bufferedWriter().use { it.write(command) }
            val errors = process.inputStream.bufferedReader().readText()
            assertEquals(errors, 0, process.waitFor())
        }
    }
}

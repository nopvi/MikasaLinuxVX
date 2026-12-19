package dev.nopvi.mikasa.engine

import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalEmulator
import java.util.Properties

/** Adapter to the vendored, tested VT parser shared by the PTY reader and Canvas renderer. */
class AnsiParser(private val emulator: () -> TerminalEmulator?) {
    fun feed(bytes: ByteArray) { emulator()?.append(bytes, bytes.size) }
    fun setScheme(name: String) {
        val palette = when (name) {
            "Catppuccin" -> listOf("#45475a", "#f38ba8", "#a6e3a1", "#f9e2af", "#89b4fa", "#f5c2e7", "#94e2d5", "#bac2de", "#585b70", "#f38ba8", "#a6e3a1", "#f9e2af", "#89b4fa", "#f5c2e7", "#94e2d5", "#a6adc8")
            "Nord" -> listOf("#3b4252", "#bf616a", "#a3be8c", "#ebcb8b", "#81a1c1", "#b48ead", "#88c0d0", "#e5e9f0", "#4c566a", "#bf616a", "#a3be8c", "#ebcb8b", "#81a1c1", "#b48ead", "#8fbcbb", "#eceff4")
            else -> listOf("#231824", "#ff6482", "#91cf9c", "#ebd096", "#8bb9ed", "#e05294", "#8ed2c9", "#e3d5df", "#736475", "#ff8aa1", "#b5e4bd", "#f6dfac", "#afd3ff", "#f49cc5", "#b4ece4", "#f5eff4")
        }
        val properties = Properties().apply {
            palette.forEachIndexed { i, color -> setProperty("color$i", color) }
            setProperty("foreground", when (name) { "Nord" -> "#eceff4"; "Catppuccin" -> "#cdd6f4"; else -> "#f5eff4" })
            setProperty("background", when (name) { "Nord" -> "#2e3440"; "Catppuccin" -> "#1e1e2e"; else -> "#120d12" })
            setProperty("cursor", if (name == "Mikasa") "#e05294" else "#cdd6f4")
        }
        TerminalColors.COLOR_SCHEME.updateWith(properties)
        emulator()?.mColors?.reset()
    }
}

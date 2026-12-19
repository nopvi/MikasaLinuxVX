@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nopvi.mikasa.data.AppRepository
import dev.nopvi.mikasa.ui.theme.*

@Composable
fun SettingsScreen(repo: AppRepository) {
    val a by repo.preferences.state.collectAsState()
    val p = repo.preferences
    val c = LocalWebColors.current
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            p.update { it.copy(wallpaper = uri.toString()) }
        }.onFailure { repo.tell(it.message ?: "Cannot open wallpaper") }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SectionTitle(tr("Settings", "Pengaturan"), tr("Make this space yours.", "Sesuaikan ruang Anda.")) }
        item {
            Glass(Modifier.fillMaxWidth()) {
                Txt(tr("Appearance", "Tampilan"), weight = FontWeight.Bold, size = 18)
                ToggleRow(tr("Dark appearance", "Tampilan gelap"), a.dark) { p.update { it.copy(dark = !it.dark) } }
                Txt(tr("Accent", "Aksen"), size = 12, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Rose", "Gold", "Lavender").forEach { name -> Pill(name, primary = a.accent == name, small = true, onClick = { p.update { it.copy(accent = name) } }) }
                }
                Hairline()
                Txt(tr("Wallpaper", "Wallpaper"), size = 12, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Mikasa", small = true, primary = a.wallpaper == "Mikasa", onClick = { p.update { it.copy(wallpaper = "Mikasa") } })
                    Pill(tr("Solid", "Polos"), small = true, primary = a.wallpaper == "None", onClick = { p.update { it.copy(wallpaper = "None") } })
                    Pill(tr("Choose image", "Pilih gambar"), small = true, primary = a.wallpaper.startsWith("content:"), icon = "image", onClick = { picker.launch(arrayOf("image/*")) })
                }
                Hairline()
                Txt(tr("Language", "Bahasa"), size = 12, color = c.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("English", small = true, primary = a.language == "en", onClick = { p.update { it.copy(language = "en") } })
                    Pill("Indonesia", small = true, primary = a.language == "id", onClick = { p.update { it.copy(language = "id") } })
                }
            }
        }
        item {
            Glass(Modifier.fillMaxWidth()) {
                Txt("Terminal", size = 18, weight = FontWeight.Bold)
                Txt("JetBrains Mono · ligatures · 10,000 scrollback lines", size = 12, color = c.muted)
                SliderRow(tr("Font size", "Ukuran font"), a.fontSize, 8f..32f, "${a.fontSize.toInt()} sp") { size -> p.update { it.copy(fontSize = size) } }
                SliderRow(tr("Background opacity", "Opasitas latar"), a.terminalOpacity, .1f..1f, "${(a.terminalOpacity * 100).toInt()}%") { opacity -> p.update { it.copy(terminalOpacity = opacity) } }
                ToggleRow(tr("Blur wallpaper", "Blur wallpaper"), a.terminalBlur) { p.update { it.copy(terminalBlur = !it.terminalBlur) } }
                Txt(tr("Color scheme", "Skema warna"), size = 12, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Mikasa", "Catppuccin", "Nord").forEach { scheme -> Pill(scheme, small = true, primary = a.scheme == scheme, onClick = { p.update { it.copy(scheme = scheme) } }) }
                }
                Hairline()
                Txt(tr("Cursor style", "Gaya kursor"), size = 12, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Block" to 0, "Beam" to 2, "Underline" to 1).forEach { (name, cursor) -> Pill(name, small = true, primary = a.cursor == cursor, onClick = { p.update { it.copy(cursor = cursor) } }) }
                }
                ToggleRow(tr("Smooth cursor blink", "Kedip kursor halus"), a.blink) { p.update { it.copy(blink = !it.blink) } }
            }
        }
        item {
            Glass(Modifier.fillMaxWidth()) {
                Txt("MikasaLinuxVX 1.0.0", weight = FontWeight.Bold)
                Txt(tr("Native Kotlin + Compose · Android 8.0+\nArtwork and release catalog: nopvi/rootfs\nTerminal emulator and Canvas renderer: Termux\nTypeface: JetBrains Mono (OFL)",
                    "Kotlin + Compose native · Android 8.0+\nArtwork dan katalog rilis: nopvi/rootfs\nEmulator terminal dan renderer Canvas: Termux\nFont: JetBrains Mono (OFL)"), size = 12, color = c.muted)
            }
        }
    }
}

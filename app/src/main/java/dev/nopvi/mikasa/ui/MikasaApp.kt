@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import android.content.Intent
import android.net.Uri
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nopvi.mikasa.R
import dev.nopvi.mikasa.data.AppRepository
import dev.nopvi.mikasa.data.Distro
import dev.nopvi.mikasa.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun MikasaApp(repo: AppRepository) {
    val appearance by repo.preferences.state.collectAsState()
    var page by rememberSaveable { mutableStateOf("Home") }
    var menu by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Distro?>(null) }
    val message by repo.message.collectAsState()
    val pendingDownload by repo.pendingDownload.collectAsState()
    val context = LocalContext.current
    SideEffect {
        (context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !appearance.dark
                isAppearanceLightNavigationBars = !appearance.dark
            }
        }
    }
    val navigate: (String) -> Unit = { page = it; menu = false }
    BackHandler(page != "Home" || menu) { if (menu) menu = false else page = "Home" }
    LaunchedEffect(message) { if (message != null) { delay(6500); repo.message.value = null } }
    MikasaTheme(appearance) {
        val c = LocalWebColors.current
        val donateUnavailable = tr("Cannot open Saweria. Please install a browser.", "Tidak dapat membuka Saweria. Pasang browser terlebih dahulu.")
        Wallpaper {
            Column(Modifier.widthIn(max = 1152.dp).fillMaxSize().safeDrawingPadding().imePadding().align(Alignment.TopCenter)) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp).height(56.dp).glass(50f, nav = true).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(painterResource(R.drawable.ic_mikasa_logo), "MikasaLinux", Modifier.size(32.dp).clip(RoundedCornerShape(26)).clickable { navigate("Home") }, colorFilter = ColorFilter.tint(c.text))
                    Txt("MikasaLinux", Modifier.weight(1f).clickable { navigate("Home") }, size = 14, weight = FontWeight.SemiBold, maxLines = 1)
                    IconButton("telegram", "Telegram @nopsgsi", onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/nopsgsi"))) } })
                    IconButton("hand-heart", tr("Donate via Saweria", "Donasi lewat Saweria"), onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://saweria.co/Apheyfzl"))) }
                            .onFailure { repo.tell(donateUnavailable) }
                    })
                    IconButton(if (appearance.dark) "sun" else "moon", tr("Toggle theme", "Ganti tema"), onClick = { repo.preferences.update { it.copy(dark = !it.dark) } })
                    IconButton("menu", tr("Navigation menu", "Menu navigasi"), selected = menu, onClick = { menu = !menu })
                }
                if (menu) Glass(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), radius = 24f, padding = 12, nav = true) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Distros", "Sizes", "Quickstart", "Pipeline", "Manifest").forEach { destination -> Pill(destination, small = true, selected = page == destination, onClick = { navigate(destination) }) }
                        Pill("GitHub", icon = "github", primary = true, small = true, onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/nopvi/rootfs"))) } })
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (page) {
                        "Home" -> DashboardScreen(repo, navigate) { detail = it }
                        "Distros" -> DistroHubScreen(repo, { detail = it }) { navigate("Terminal") }
                        "Containers" -> ContainerScreen(repo, { navigate("Terminal") }, { navigate("Distros") })
                        "Terminal" -> KittyTerminalScreen(repo)
                        "Settings" -> SettingsScreen(repo)
                        else -> ReferenceScreen(page, repo)
                    }
                    message?.let { text ->
                        Row(Modifier.align(Alignment.BottomCenter).padding(12.dp).glass(22f, nav = true).clickable { repo.message.value = null }.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Glyph("info", tint = c.accent)
                            Txt(text, Modifier.weight(1f), size = 12, maxLines = 6)
                            Glyph("x")
                        }
                    }
                }
                if (page != "Terminal" || !WindowInsets.isImeVisible) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).glass(26f, nav = true).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(Triple("Home", "house", tr("Home", "Beranda")), Triple("Distros", "layout-grid", "Distros"),
                        Triple("Containers", "package", tr("Containers", "Kontainer")), Triple("Terminal", "terminal", "Terminal"),
                        Triple("Settings", "settings", tr("Settings", "Setelan"))).forEach { (destination, icon, label) ->
                        val selected = page == destination
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { navigate(destination) }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Glyph(icon, Modifier.size(20.dp), if (selected) c.accent else c.muted)
                            Txt(label, size = 10, color = if (selected) c.accent else c.muted, weight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
            detail?.let { DistroDetails(it, repo) { detail = null } }
            pendingDownload?.let { RootfsDownloadConfirmation(it, repo::confirmDownload, repo::dismissDownload) }
        }
    }
}

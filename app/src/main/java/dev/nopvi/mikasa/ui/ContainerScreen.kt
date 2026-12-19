@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.nopvi.mikasa.data.AppRepository
import dev.nopvi.mikasa.engine.*
import dev.nopvi.mikasa.ui.theme.*

@Composable
fun ContainerScreen(repo: AppRepository, terminal: () -> Unit, distros: () -> Unit) {
    val containers by repo.engine.containers.collectAsState()
    val catalog by repo.catalog.collectAsState()
    val transfers by repo.transfers.collectAsState()
    val logs by repo.logs.collectAsState()
    val work by repo.work.collectAsState()
    var guiFor by rememberSaveable { mutableStateOf<String?>(null) }
    val c = LocalWebColors.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SectionTitle(tr("Containers", "Kontainer"), "/data/local/linux_rootfs", action = { IconButton("refresh-cw", "Refresh containers", onClick = repo::refreshRoot) }) }
        if (containers.isEmpty()) item {
            Glass(Modifier.fillMaxWidth(), radius = 28f, padding = 24) {
                Glyph("package", Modifier.size(32.dp), c.accent)
                Txt(tr("Your Linux, on Android.", "Linux Anda, di Android."), size = 22, weight = FontWeight.Bold)
                Txt(tr("Download a distribution, verify it, then install its root filesystem. Your sessions and mounts appear here.", "Unduh distribusi, verifikasi, lalu instal root filesystem. Sesi dan mount Anda akan tampil di sini."), color = c.muted)
                Pill(tr("Browse Distros", "Jelajahi Distro"), primary = true, onClick = distros)
            }
        }
        items(containers, key = { it.id }) { container ->
            val d = catalog.distros.find { it.id == container.id }
            Glass(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (d != null) DistroIcon(d)
                    Column(Modifier.weight(1f)) {
                        Txt(d?.meta?.label ?: container.id, size = 18, weight = FontWeight.Bold)
                        Txt(if (container.mounted) tr("Mounted · ${container.sessions} sessions", "Terpasang · ${container.sessions} sesi") else tr("Installed · stopped", "Terinstal · berhenti"), size = 12, color = if (container.mounted) LiveGreen else c.muted)
                    }
                }
                Txt(container.path, mono = true, size = 11, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(tr("Terminal", "Terminal"), icon = "terminal", primary = true, enabled = "open:${container.id}" !in work, onClick = { repo.openContainer(container.id); terminal() })
                    Pill("Phosh", icon = "monitor", onClick = { guiFor = container.id })
                    if (container.mounted) Pill(tr("Unmount", "Lepas mount"), small = true, enabled = container.sessions == 0 && "unmount:${container.id}" !in work, onClick = { repo.unmount(container.id) })
                }
            }
        }
        if (transfers.isNotEmpty()) item { SectionTitle(tr("Downloads", "Unduhan"), tr("Verified release archives", "Arsip rilis terverifikasi")) }
        items(catalog.distros.filter { transfers.containsKey(it.id) }, key = { "transfer-${it.id}" }) { d ->
            val t = transfers.getValue(d.id)
            Glass(Modifier.fillMaxWidth()) {
                Txt(d.meta.label, weight = FontWeight.Bold)
                TransferProgress(t)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (t.phase) {
                        TransferPhase.Downloading -> {
                            Pill(tr("Pause", "Jeda"), small = true, onClick = { repo.pause(d.id) })
                            Pill(tr("Cancel", "Batal"), small = true, onClick = { repo.cancel(d) })
                        }
                        TransferPhase.Paused, TransferPhase.Failed, TransferPhase.Cancelled -> {
                            Pill(tr("Resume / retry", "Lanjut / coba lagi"), small = true, primary = true, onClick = { repo.download(d) })
                            if (t.phase == TransferPhase.Paused) Pill(tr("Cancel", "Batal"), small = true, onClick = { repo.cancel(d) })
                        }
                        TransferPhase.Ready -> if (containers.none { it.id == d.id }) Pill(tr("Install rootfs", "Instal rootfs"), icon = "package", primary = true, onClick = { repo.install(d) })
                        else -> Unit
                    }
                }
            }
        }
        if (logs.isNotEmpty()) item {
            Glass(Modifier.fillMaxWidth()) {
                Txt(tr("Operation log", "Log operasi"), weight = FontWeight.SemiBold)
                val scroll = rememberScrollState()
                LaunchedEffect(logs.size, logs.lastOrNull()) { scroll.scrollTo(scroll.maxValue) }
                SelectionContainer { Txt(logs.joinToString("\n"), Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(scroll), size = 11, mono = true, color = c.muted) }
            }
        }
    }
    guiFor?.let { id -> GuiDialog(id, repo, { guiFor = null }) { config -> repo.openContainer(id, config); guiFor = null; terminal() } }
}

@Composable
private fun GuiDialog(id: String, repo: AppRepository, dismiss: () -> Unit, launch: (GuiConfig) -> Unit) {
    var mode by rememberSaveable { mutableStateOf("X11") }
    var display by rememberSaveable { mutableStateOf(":0") }
    var wayland by rememberSaveable { mutableStateOf("wayland-0") }
    var runtime by rememberSaveable { mutableStateOf("/tmp") }
    var pixman by rememberSaveable { mutableStateOf(true) }
    val c = LocalWebColors.current
    val context = LocalContext.current
    Dialog(onDismissRequest = dismiss) {
        Glass(Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState()), radius = 32f, padding = 24, nav = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Phosh · $id", Modifier.weight(1f), size = 20, weight = FontWeight.Bold)
                IconButton("x", "Close GUI setup", onClick = dismiss)
            }
            Txt(tr("Launch a nested Linux desktop through an existing display server.", "Jalankan desktop Linux nested melalui display server yang sudah aktif."), color = c.muted, size = 13)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("X11", "Wayland").forEach { choice -> Pill(choice, small = true, primary = mode == choice, onClick = { mode = choice }) }
            }
            Field(display, { display = it }, "DISPLAY")
            Field(wayland, { wayland = it }, "WAYLAND_DISPLAY")
            Field(runtime, { runtime = it }, "XDG_RUNTIME_DIR")
            ToggleRow("WLR_RENDERER=pixman · Mali", pixman) { pixman = !pixman }
            Txt(tr("Install phoc, phosh and dbus in the container. For X11, start Termux:X11 :0 with its socket under /data/local/tmp/.X11-unix. For Wayland, place the parent socket in the shared runtime directory. Phosh packages are not included in core rootfs images.",
                "Instal phoc, phosh, dan dbus di kontainer. Untuk X11, jalankan Termux:X11 :0 dengan socket di /data/local/tmp/.X11-unix. Untuk Wayland, gunakan socket compositor induk di direktori runtime bersama. Paket Phosh tidak termasuk dalam rootfs inti."), size = 12, color = c.muted)
            Pill("Open Termux:X11", icon = "monitor", onClick = {
                val intent = context.packageManager.getLaunchIntentForPackage("com.termux.x11")
                if (intent != null) context.startActivity(intent) else repo.tell("Termux:X11 is not installed")
            })
            Pill(tr("Launch Phosh", "Jalankan Phosh"), primary = true, onClick = { launch(GuiConfig(if (mode == "X11") GuiMode.X11 else GuiMode.Wayland, display, wayland, runtime, pixman)) })
        }
    }
}

@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.termux.view.TerminalView
import dev.nopvi.mikasa.data.AppRepository
import dev.nopvi.mikasa.engine.PtySession
import dev.nopvi.mikasa.ui.theme.*

@Composable
fun KittyTerminalScreen(repo: AppRepository) {
    val sessions by repo.sessions.collectAsState()
    val activeId by repo.activeSession.collectAsState()
    val appearance by repo.preferences.state.collectAsState()
    val containers by repo.engine.containers.collectAsState()
    val work by repo.work.collectAsState()
    var choosing by remember { mutableStateOf(false) }
    val active = sessions.find { it.id == activeId }
    val c = LocalWebColors.current
    val terminalBackground = when (appearance.scheme) { "Nord" -> Color(0xFF2E3440); "Catppuccin" -> Color(0xFF1E1E2E); else -> Color(0xFF120D12) }
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp).glass(20f, fill = terminalBackground.copy(alpha = appearance.terminalOpacity), blur = appearance.terminalBlur)) {
        Row(Modifier.fillMaxWidth().background(c.surface).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(sessions, key = { it.id }) { session -> SessionTab(session, activeId == session.id, { repo.activeSession.value = session.id }, { repo.closeSession(session) }) }
            }
            IconButton("plus", tr("New terminal tab", "Tab terminal baru"), onClick = { choosing = true })
        }
        if (active == null) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Glyph("terminal", Modifier.size(40.dp), Color(0xFFE05294))
                Spacer(Modifier.height(16.dp))
                Txt("Mikasa Terminal", size = 24, weight = FontWeight.Bold, color = Color(0xFFF5EFF4))
                Spacer(Modifier.height(8.dp))
                Txt(tr("A native canvas. A real shell.", "Canvas native. Shell sungguhan."), color = Color(0xFFC2B2C0))
                Spacer(Modifier.height(20.dp))
                Pill(if (work.any { it.startsWith("open:") }) tr("Opening session…", "Membuka sesi…") else tr("New session", "Sesi baru"), primary = true, icon = "plus", onClick = { choosing = true })
            }
        } else {
            val title by active.title.collectAsState()
            val running by active.running.collectAsState()
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt(title, Modifier.weight(1f), size = 11, mono = true, color = Color(0xFFC2B2C0), maxLines = 1)
                IconButton("copy", "Copy selection", onClick = active::copySelection)
                IconButton("clipboard", "Paste", onClick = active::paste)
                IconButton("keyboard", "Keyboard", onClick = active::showKeyboard)
            }
            key(active.id) {
                AndroidView(factory = { context -> TerminalView(context, null).also { active.attach(it) } },
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp),
                    update = { active.configure(appearance) }, onRelease = { active.detach(it) })
            }
            if (!running) Txt(tr("Session ended. Open a new tab to reconnect.", "Sesi berakhir. Buka tab baru untuk terhubung kembali."), Modifier.padding(10.dp), size = 12, color = Color(0xFFEBD096))
            ExtraKeys(active)
        }
    }
    if (choosing) Dialog(onDismissRequest = { choosing = false }) {
        Glass(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), radius = 28f, padding = 24, nav = true) {
            Txt(tr("New terminal", "Terminal baru"), size = 22, weight = FontWeight.Bold)
            containers.forEach { container -> Pill(container.id, icon = "terminal", onClick = { repo.openContainer(container.id); choosing = false }) }
            Pill(tr("Android shell · app UID", "Shell Android · UID aplikasi"), icon = "terminal", onClick = { repo.openLocal(); choosing = false })
            if (containers.isEmpty()) Txt(tr("Install a distribution to start a chroot session.", "Instal distribusi untuk memulai sesi chroot."), size = 13, color = c.muted)
            Pill(tr("Close", "Tutup"), small = true, onClick = { choosing = false })
        }
    }
}

@Composable
private fun SessionTab(session: PtySession, active: Boolean, select: () -> Unit, close: () -> Unit) {
    val title by session.title.collectAsState()
    val running by session.running.collectAsState()
    val c = LocalWebColors.current
    Row(Modifier.clip(RoundedCornerShape(10.dp)).background(if (active) c.soft else Color.Transparent)
        .clickable(onClick = select).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(if (running) "●" else "○", size = 9, color = if (active) c.accent else c.muted)
        Txt(title, Modifier.widthIn(max = 140.dp), size = 12, weight = if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
        Box(Modifier.size(24.dp).clickable(onClick = close), contentAlignment = Alignment.Center) { Glyph("x", description = "Close $title") }
    }
}

@Composable
private fun ExtraKeys(session: PtySession) {
    val ctrl by session.ctrl.collectAsState()
    val alt by session.alt.collectAsState()
    val c = LocalWebColors.current
    LazyRow(Modifier.fillMaxWidth().background(c.elevated).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(listOf("Esc", "Tab", "Ctrl", "Alt", "↑", "↓", "←", "→", "/", "-", "|", "~")) { key ->
            Box(Modifier.height(42.dp).widthIn(min = 42.dp).clip(RoundedCornerShape(8.dp))
                .background(if (key == "Ctrl" && ctrl || key == "Alt" && alt) c.accent else c.surface)
                .clickable { session.key(key) }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                Txt(key, mono = true, size = 12)
            }
        }
    }
}

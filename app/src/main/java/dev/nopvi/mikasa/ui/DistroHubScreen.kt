@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nopvi.mikasa.data.*
import dev.nopvi.mikasa.BuildConfig
import dev.nopvi.mikasa.engine.TransferPhase
import dev.nopvi.mikasa.ui.theme.*

@Composable
fun DistroHubScreen(repo: AppRepository, details: (Distro) -> Unit, terminal: () -> Unit) {
    val catalog by repo.catalog.collectAsState()
    val transfers by repo.transfers.collectAsState()
    val containers by repo.engine.containers.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    var family by rememberSaveable { mutableStateOf("All") }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var table by rememberSaveable { mutableStateOf(false) }
    val c = LocalWebColors.current
    val clipboard = LocalClipboardManager.current
    val filtered = remember(catalog, search, family, sort) {
        val items = catalog.distros.filter { d -> (family == "All" || d.meta.family == family) &&
            listOf(d.id, d.filename, d.meta.label, d.meta.family, d.meta.base, d.meta.pkg).any { it.contains(search.trim(), true) } }
        when (sort) { 1 -> items.sortedBy { it.bytes }; 2 -> items.sortedByDescending { it.bytes }; 3 -> items.sortedBy { it.meta.label }; else -> items }
    }
    LazyVerticalGrid(columns = if (table) GridCells.Fixed(1) else GridCells.Adaptive(300.dp),
        contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle("Distros", if (BuildConfig.FOSS_ARTWORK) tr("Distro initials · DNS preset 8.8.8.8 / 1.1.1.1", "Inisial distro · DNS 8.8.8.8 / 1.1.1.1")
                else tr("Official vector marks · DNS preset 8.8.8.8 / 1.1.1.1", "Ikon vektor resmi · DNS 8.8.8.8 / 1.1.1.1"),
                action = { Txt(tr("${filtered.size} of ${catalog.distros.size}", "${filtered.size} dari ${catalog.distros.size}"), size = 12, color = c.muted) })
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Glass(Modifier.fillMaxWidth(), radius = 26f, padding = 12, gap = 12) {
                Field(search, { search = it }, tr("Search distro, family, package manager…", "Cari distro, keluarga, pengelola paket…"), Modifier.fillMaxWidth(), "search")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(listOf("Sort: Default", "Size: Smallest", "Size: Largest", "Name: A–Z")[sort], small = true, onClick = { sort = (sort + 1) % 4 })
                    Spacer(Modifier.weight(1f))
                    IconButton("layout-grid", "Grid view", selected = !table, onClick = { table = false })
                    IconButton("list", "Table view", selected = table, onClick = { table = true })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Debian", "Security", "Arch", "RPM", "SUSE", "Minimal", "Independent").forEach { name ->
                        val count = if (name == "All") catalog.distros.size else catalog.distros.count { it.meta.family == name }
                        if (count > 0) Pill("$name $count", small = true, primary = family == name, onClick = { family = name })
                    }
                }
            }
        }
        if (filtered.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Glass(Modifier.fillMaxWidth()) {
                Txt(tr("No distributions found", "Distribusi tidak ditemukan"), weight = FontWeight.Bold)
                Pill(tr("Reset filters", "Hapus filter"), onClick = { search = ""; family = "All" })
            }
        }
        if (table && filtered.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Glass(Modifier.fillMaxWidth(), padding = 0, gap = 0) {
                Column(Modifier.horizontalScroll(rememberScrollState()).width(1020.dp)) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        listOf("DISTRO" to 220, "BASE IMAGE" to 200, "FAMILY" to 110, "SIZE" to 110, "SHA-256" to 180, "ACTIONS" to 160).forEach { (label, width) ->
                            Txt(label, Modifier.width(width.dp), size = 11, weight = FontWeight.SemiBold, color = c.muted)
                        }
                    }
                    Hairline()
                    filtered.forEach { d ->
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.width(220.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                DistroIcon(d, 36)
                                Column { Txt(d.meta.label, size = 13, weight = FontWeight.SemiBold); Txt(d.id, size = 11, mono = true, color = c.muted) }
                            }
                            Txt(d.meta.base, Modifier.width(200.dp).padding(end = 16.dp), size = 12, mono = true, color = c.muted, maxLines = 1)
                            Box(Modifier.width(110.dp)) {
                                Txt(d.meta.family, Modifier.background(c.surface, RoundedCornerShape(50)).border(1.dp, c.border, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 2.dp), size = 11, weight = FontWeight.SemiBold)
                            }
                            Txt(mb(d.bytes), Modifier.width(110.dp), size = 12, mono = true, weight = FontWeight.SemiBold)
                            Row(Modifier.width(180.dp).clickable { clipboard.setText(AnnotatedString(d.sha256)) }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Txt(d.sha256.take(12) + "...", size = 12, mono = true, color = c.muted)
                                Glyph("copy", Modifier.size(12.dp), c.muted)
                            }
                            Row(Modifier.width(160.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Pill("CLI", small = true, onClick = { details(d) })
                                Txt("GET", Modifier.clip(RoundedCornerShape(50)).background(c.soft).border(1.dp, c.accent.copy(alpha = .32f), RoundedCornerShape(50))
                                    .clickable { repo.download(d) }.padding(horizontal = 14.dp, vertical = 6.dp), size = 12, weight = FontWeight.Bold, color = c.accent)
                            }
                        }
                        Hairline()
                    }
                }
            }
        }
        if (!table) items(filtered, key = { it.id }) { d ->
            val get = { if (containers.any { it.id == d.id }) { repo.openContainer(d.id); terminal() } else repo.download(d) }
            DistroCard(d, transfers[d.id], containers.any { it.id == d.id }, get, { details(d) })
        }
    }
}

fun downloadSnippet(d: Distro) = "curl -fSLO \"${d.url}\"\ncurl -fSLO \"${d.url}.sha256\"\nsha256sum -c \"${d.filename}.sha256\""

@Composable
fun RootfsDownloadConfirmation(d: Distro, confirm: () -> Unit, dismiss: () -> Unit) {
    val c = LocalWebColors.current
    Dialog(onDismissRequest = dismiss) {
        Glass(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), radius = 28f, padding = 24) {
            Txt(tr("Download rootfs?", "Unduh rootfs?"), size = 22, weight = FontWeight.Bold)
            Txt("${d.meta.label} · ${mb(d.bytes)}", color = c.gold, weight = FontWeight.SemiBold)
            Txt(tr("This downloads a Linux rootfs from GitHub. It contains executable software that F-Droid has not reviewed. The SHA-256 check verifies it against the catalog.",
                "Ini akan mengunduh rootfs Linux dari GitHub. Isinya berupa perangkat lunak yang dapat dijalankan dan belum diperiksa F-Droid. Pemeriksaan SHA-256 mencocokkannya dengan katalog."), color = c.muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(tr("Cancel", "Batal"), Modifier.weight(1f), onClick = dismiss)
                Pill(tr("Download", "Unduh"), Modifier.weight(1f), primary = true, onClick = confirm)
            }
        }
    }
}

@Composable
fun DistroDetails(d: Distro, repo: AppRepository, dismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val c = LocalWebColors.current
    val transfers by repo.transfers.collectAsState()
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 680.dp).glass(32f, nav = true).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DistroIcon(d)
                Column(Modifier.weight(1f)) { Txt(d.meta.label, size = 20, weight = FontWeight.Bold); Txt(d.filename, size = 11, mono = true, color = c.muted) }
                IconButton("x", "Close details", onClick = dismiss)
            }
            Hairline()
            listOf(tr("Size", "Ukuran") to "${mb(d.bytes)} (${d.bytes} B)", "Family" to d.meta.family, "Base image" to d.meta.base).forEach { (label, value) ->
                Column { Txt(label, size = 12, color = c.muted); Txt(value, size = 12, mono = true, weight = FontWeight.SemiBold) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt("SHA-256 Checksum", Modifier.weight(1f), size = 12, weight = FontWeight.SemiBold)
                IconButton("copy", "Copy SHA-256", onClick = { clipboard.setText(AnnotatedString(d.sha256)) })
            }
            SelectionContainer { Txt(d.sha256, size = 11, mono = true, color = c.gold) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt(tr("Download & Verify", "Unduh & Verifikasi"), Modifier.weight(1f), size = 12, weight = FontWeight.SemiBold)
                IconButton("copy", "Copy download command", onClick = { clipboard.setText(AnnotatedString(downloadSnippet(d))) })
            }
            SelectionContainer { Txt(downloadSnippet(d), Modifier.horizontalScroll(rememberScrollState()), size = 11, mono = true) }
            transfers[d.id]?.let { TransferProgress(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(tr("Get ${d.filename.substringAfterLast(".tar")}", "Unduh ${d.filename.substringAfterLast(".tar")}"), primary = true, icon = "download", onClick = { repo.download(d) })
                if (transfers[d.id]?.phase == TransferPhase.Ready) Pill(tr("Install", "Instal"), icon = "package", onClick = { repo.install(d); dismiss() })
            }
        }
    }
}

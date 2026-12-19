@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nopvi.mikasa.data.AppRepository
import dev.nopvi.mikasa.data.Distro
import dev.nopvi.mikasa.data.RootfsCatalog
import dev.nopvi.mikasa.engine.RootStatus
import dev.nopvi.mikasa.ui.theme.*

@Composable
fun DashboardScreen(repo: AppRepository, navigate: (String) -> Unit, details: (Distro) -> Unit) {
    val catalog by repo.catalog.collectAsState()
    val root by repo.engine.status.collectAsState()
    val transfers by repo.transfers.collectAsState()
    val containers by repo.engine.containers.collectAsState()
    val syncing by repo.syncing.collectAsState()
    val c = LocalWebColors.current
    val clipboard = LocalClipboardManager.current
    val smallest = catalog.distros.minByOrNull { it.bytes }
    val largest = catalog.distros.maxByOrNull { it.bytes }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Glass(Modifier.fillMaxWidth(), radius = 32f, padding = 24, gap = 20) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.clip(RoundedCornerShape(50)).background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(50)).clickable { navigate("Manifest") }
                        .padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFE05294)))
                        Txt(catalog.tag, size = 12, mono = true, weight = FontWeight.SemiBold)
                    }
                    Txt("Updated " + catalog.date.replace('T', ' ').take(16) + " UTC", Modifier.padding(vertical = 4.dp), size = 12, color = c.muted)
                    if (catalog.live) Txt("Live", Modifier.background(Color(0x26E05294), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp), color = LiveGreen, size = 11, weight = FontWeight.SemiBold)
                }
                BasicText(buildAnnotatedString {
                    append("Mikasa")
                    withStyle(SpanStyle(color = c.accent)) { append("Linux") }
                    append(" Rootfs.")
                }, style = TextStyle(color = c.text, fontSize = 30.sp, fontFamily = SansFont,
                    fontWeight = FontWeight.Bold, letterSpacing = (-.75).sp, lineHeight = 31.8.sp))
                val indonesian = LocalAppearance.current.language == "id"
                val summary = buildAnnotatedString {
                    append(if (indonesian) "Rootfs inti " else "Minimal core ")
                    appendInlineContent("architecture", "linux/arm64")
                    append(if (indonesian) " minimal yang dibangun otomatis melalui GitHub Actions dengan checksum SHA-256 terverifikasi dan " else " tarballs built automatically on GitHub Actions with verified SHA-256 checksums and ")
                    appendInlineContent("manifest", "manifest.json")
                    append(".")
                }
                BasicText(summary, style = TextStyle(color = c.muted, fontSize = 15.sp, fontFamily = SansFont, lineHeight = 24.375.sp),
                    inlineContent = mapOf("architecture" to codeChip("linux/arm64"), "manifest" to codeChip("manifest.json")))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(tr("Browse Distros", "Jelajahi Distro"), icon = "download", primary = true, onClick = { navigate("Distros") })
                    Pill(tr("Copy Manifest URL", "Salin URL Manifest"), icon = "link", onClick = { clipboard.setText(AnnotatedString(RootfsCatalog.MANIFEST_URL)); repo.tell("Manifest URL copied") })
                    Pill(if (syncing) tr("Syncing…", "Menyinkronkan…") else "Sync", icon = "refresh-cw", enabled = !syncing, onClick = repo::syncCatalog)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Metric(tr("PUBLISHED", "TERSEDIA"), catalog.distros.size.toString(), "/ 21 matrix", Modifier.weight(1f))
                    Metric(tr("SMALLEST", "TERKECIL"), smallest?.let { mb(it.bytes) } ?: "—", smallest?.id.orEmpty(), Modifier.weight(1f), c.gold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Metric(tr("LARGEST", "TERBESAR"), largest?.let { mb(it.bytes) } ?: "—", largest?.id.orEmpty(), Modifier.weight(1f))
                    Metric(tr("TOTAL SIZE", "UKURAN TOTAL"), formatBytes(catalog.distros.sumOf { it.bytes }), "tar.gz", Modifier.weight(1f))
                }
            }
        }
        item {
            Glass(Modifier.fillMaxWidth(), radius = 24f) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Glyph("shield-check", tint = if (root == RootStatus.Granted) LiveGreen else c.gold)
                    Column(Modifier.weight(1f)) {
                        Txt(when (root) { RootStatus.Granted -> tr("Root connected", "Root terhubung"); RootStatus.Checking -> tr("Checking root…", "Memeriksa root…"); RootStatus.Denied -> tr("Root unavailable", "Root tidak tersedia") }, weight = FontWeight.SemiBold)
                        Txt(tr("${containers.size} containers · Native ARM64", "${containers.size} kontainer · ARM64 Native"), size = 12, color = c.muted)
                    }
                    IconButton("refresh-cw", "Check root", onClick = repo::refreshRoot)
                }
                if (root == RootStatus.Denied) Txt(tr("Browse and download images, or open an Android shell. Installing and running Linux requires root access.", "Jelajahi dan unduh image, atau buka shell Android. Instalasi dan menjalankan Linux membutuhkan akses root."), color = c.muted, size = 12)
            }
        }
        item { Spacer(Modifier.height(12.dp)); SectionTitle(tr("Distributions", "Distribusi"), tr("Core rootfs. Ready to deploy.", "Rootfs inti. Siap digunakan.")) }
        items(catalog.distros.take(6), key = { it.id }) { d ->
            DistroCard(d, transfers[d.id], containers.any { it.id == d.id }, onGet = {
                if (containers.any { it.id == d.id }) { repo.openContainer(d.id); navigate("Terminal") } else repo.download(d)
            }, onDetails = { details(d) })
        }
        item { Pill(tr("View all ${catalog.distros.size} distros", "Lihat ${catalog.distros.size} distro"), primary = true, onClick = { navigate("Distros") }) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Sizes", "Quickstart", "Pipeline", "Manifest").forEach { tab -> Pill(tab, small = true, onClick = { navigate(tab) }) }
            }
        }
        item { Txt("MikasaLinux · powered by nopvi/rootfs", size = 12, color = c.muted) }
    }
}

@Composable
private fun codeChip(text: String): InlineTextContent {
    val c = LocalWebColors.current
    return InlineTextContent(Placeholder((text.length * 7.8 + 14).sp, 24.sp, PlaceholderVerticalAlign.TextCenter)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Txt(text, size = 13, mono = true, lineHeight = 1.3f)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, caption: String, modifier: Modifier = Modifier, valueColor: Color = LocalWebColors.current.text) {
    Glass(modifier, radius = 24f, gap = 6) {
        Txt(label, size = 11, color = LocalWebColors.current.muted, weight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Txt(value, Modifier.weight(1f, fill = false).alignByBaseline(), size = 24, weight = FontWeight.Bold, color = valueColor, lineHeight = 1.333f)
            Txt(caption, Modifier.alignByBaseline(), size = 12, color = LocalWebColors.current.muted, weight = FontWeight.Medium, lineHeight = 1.333f)
        }
    }
}

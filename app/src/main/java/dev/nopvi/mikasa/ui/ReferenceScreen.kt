@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import dev.nopvi.mikasa.data.AppRepository
import dev.nopvi.mikasa.data.Distro
import dev.nopvi.mikasa.ui.theme.*
import kotlin.math.ln
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun ReferenceScreen(page: String, repo: AppRepository) {
    val catalog by repo.catalog.collectAsState()
    val c = LocalWebColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var logarithmic by rememberSaveable { mutableStateOf(false) }
    var distroId by rememberSaveable { mutableStateOf("alpine") }
    var qsTab by rememberSaveable { mutableStateOf("Verify") }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { context.contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(catalog.json) } }.onFailure { repo.tell(it.message.orEmpty()) }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SectionTitle(page, when (page) {
            "Sizes" -> tr("Compressed tarball comparison synced with active filters.", "Perbandingan arsip terkompresi sesuai filter aktif.")
            "Quickstart" -> tr("Copy ready-to-run shell commands for any distro.", "Salin perintah shell siap pakai untuk distro pilihan.")
            "Manifest" -> "Embedded snapshot of ${catalog.tag}."
            else -> tr("Automated GitHub Actions workflows powering releases.", "Workflow GitHub Actions otomatis untuk menerbitkan rilis.")
        }) }
        when (page) {
            "Sizes" -> {
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Linear", small = true, selected = !logarithmic, onClick = { logarithmic = false })
                    Pill("Log", small = true, selected = logarithmic, onClick = { logarithmic = true })
                } }
                item { Glass(Modifier.fillMaxWidth(), radius = 28f) { SizeChart(catalog.distros, logarithmic) } }
            }
            "Quickstart" -> {
                item {
                    Glass(Modifier.fillMaxWidth(), radius = 28f) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            catalog.distros.forEach { d -> Pill(d.id, small = true, selected = distroId == d.id, onClick = { distroId = d.id }) }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Verify", "Extract", "Build", "API").forEach { tab -> Pill(tab, small = true, selected = qsTab == tab, onClick = { qsTab = tab }) }
                        }
                        val d = catalog.distros.find { it.id == distroId } ?: catalog.distros.first()
                        val code = when (qsTab) {
                            "Extract" -> "mkdir -p './rootfs-${d.id}'\ntar -xzpf '${d.filename}' -C './rootfs-${d.id}' --numeric-owner"
                            "Build" -> "git clone https://github.com/nopvi/rootfs.git\ncd rootfs\n./scripts/build-arm64-rootfs.sh ${d.id}"
                            "API" -> "curl -fsSL '${dev.nopvi.mikasa.data.RootfsCatalog.MANIFEST_URL}' | jq '.distros[] | select(.distro == \"${d.id}\")'"
                            else -> downloadSnippet(d)
                        }
                        Txt(tr("Verify integrity with sha256sum before extracting", "Verifikasi integritas dengan sha256sum sebelum ekstraksi"), size = 12, color = c.muted)
                        SelectionContainer { Txt(code, Modifier.horizontalScroll(rememberScrollState()), size = 12, mono = true, color = c.gold) }
                        Pill(tr("Copy", "Salin"), small = true, icon = "copy", onClick = { clipboard.setText(AnnotatedString(code)) })
                    }
                }
            }
            "Pipeline" -> {
                items(listOf(
                    Triple("cpu", "Matrix Build", "Runs build-arm64-rootfs.sh on push to main or manual dispatch. Publishes tarballs, .sha256, and manifest.json tagged rootfs-YYYY.MM.DD-HHMM."),
                    Triple("globe", "Pages Deploy", "Deploys static assets from docs/ straight to nopvi.github.io/rootfs automatically on update."),
                    Triple("wrench", "CI Auto-Repair", "Watches failed workflow runs to diagnose upstream base image or script issues across the 21-distro matrix.")
                )) { (icon, title, body) ->
                    Glass(Modifier.fillMaxWidth(), radius = 26f, padding = 20, gap = 12) {
                        val gradient = when (icon) {
                            "cpu" -> listOf(Color(0xFFE05294), Color(0xFF7D224E))
                            "globe" -> listOf(Color(0xFF8F8A9E), Color(0xFF422D37))
                            else -> listOf(Color(0xFFD4A559), Color(0xFF8F2448))
                        }
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(26)).background(Brush.linearGradient(gradient)), contentAlignment = Alignment.Center) { Glyph(icon, Modifier.size(20.dp), Color.White) }
                        Column {
                            Txt(title, size = 16, weight = FontWeight.Bold)
                            Txt(when (icon) { "cpu" -> "build-rootfs.yml"; "globe" -> "pages.yml"; else -> "opencode-autofix.yml" }, size = 11, mono = true, color = c.muted)
                        }
                        Txt(body, size = 13, color = c.muted)
                    }
                }
            }
            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(tr("Copy", "Salin"), small = true, icon = "copy", onClick = { clipboard.setText(AnnotatedString(catalog.json)) })
                        Pill("Download JSON", small = true, primary = true, icon = "download", onClick = { save.launch("manifest.json") })
                    }
                }
                item {
                    Glass(Modifier.fillMaxWidth(), radius = 28f) {
                        val highlighted = remember(catalog.json, c) { buildAnnotatedString {
                            append(catalog.json)
                            Regex("\"(?:[^\"\\\\]|\\\\.)*\"\\s*:?|\\b(?:true|false|null|[0-9]+(?:\\.[0-9]+)?)\\b").findAll(catalog.json).forEach { match ->
                                val color = if (match.value.trimEnd().endsWith(":")) c.jsonKey else if (match.value.startsWith('"')) c.jsonString else c.jsonNumber
                                addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
                            }
                        } }
                        SelectionContainer { BasicText(highlighted, Modifier.horizontalScroll(rememberScrollState()), style = TextStyle(color = c.text, fontFamily = MonoFont, fontSize = 11.sp, lineHeight = 17.sp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SizeChart(distros: List<Distro>, logarithmic: Boolean) {
    val c = LocalWebColors.current
    val sorted = remember(distros) { distros.sortedBy { it.bytes } }
    var selected by remember { mutableStateOf<Distro?>(null) }
    Canvas(Modifier.fillMaxWidth().height(288.dp).pointerInput(sorted) {
        detectTapGestures { p ->
            val left = 56.dp.toPx()
            val index = ((p.x - left) / (size.width - left) * sorted.size).toInt()
            selected = sorted.getOrNull(index)
        }
    }) {
        if (sorted.isEmpty()) return@Canvas
        val canvas = drawContext.canvas.nativeCanvas
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 11.sp.toPx(); typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL) }
        val left = 56.dp.toPx(); val bottom = size.height - 66.dp.toPx(); val top = 8.dp.toPx()
        val maximum = sorted.maxOf { it.sizeMb }
        val minimumLog = floor(log10(sorted.minOf { it.sizeMb }))
        val maximumLog = ceil(log10(maximum))
        val ceiling = ceil(maximum / 50.0) * 50.0
        val ticks = if (logarithmic) (minimumLog.toInt()..maximumLog.toInt()).map { 10.0.pow(it) } else (0..4).map { ceiling * it / 4 }
        fun position(value: Double): Float {
            val fraction = if (logarithmic) (log10(value) - minimumLog) / (maximumLog - minimumLog) else value / ceiling
            return bottom - (fraction * (bottom - top)).toFloat()
        }
        ticks.forEach { value ->
            val y = position(value)
            paint.color = c.border.toArgb(); paint.strokeWidth = 1.dp.toPx()
            canvas.drawLine(left, y, size.width, y, paint)
            paint.color = c.muted.toArgb(); paint.textAlign = android.graphics.Paint.Align.RIGHT
            val label = if (value < 1 && value > 0) "$value MB" else "${value.toInt()} MB"
            canvas.drawText(label, left - 6.dp.toPx(), y + 4.dp.toPx(), paint)
        }
        val slot = (size.width - left) / sorted.size
        val barWidth = (slot * .72f).coerceAtMost(28.dp.toPx())
        val skip = ceil(36.dp.toPx() / slot).toInt().coerceAtLeast(1)
        sorted.forEachIndexed { index, d ->
            val x = left + slot * (index + .5f)
            paint.color = android.graphics.Color.parseColor(d.meta.chart)
            canvas.drawRoundRect(x - barWidth / 2, position(d.sizeMb), x + barWidth / 2, bottom, 10.dp.toPx(), 10.dp.toPx(), paint)
            if (index % skip == 0) {
                paint.color = c.muted.toArgb(); paint.textAlign = android.graphics.Paint.Align.RIGHT
                canvas.save(); canvas.rotate(-45f, x, bottom + 12.dp.toPx())
                canvas.drawText(d.id, x, bottom + 12.dp.toPx(), paint); canvas.restore()
            }
        }
    }
    selected?.let { Txt("${it.meta.label} · ${mb(it.bytes)} (${it.bytes} bytes)", size = 12, color = c.muted) }
}

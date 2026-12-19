@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package dev.nopvi.mikasa.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nopvi.mikasa.R
import dev.nopvi.mikasa.BuildConfig
import dev.nopvi.mikasa.data.Distro
import dev.nopvi.mikasa.engine.Transfer
import dev.nopvi.mikasa.engine.TransferPhase
import dev.nopvi.mikasa.ui.theme.*
import java.util.Locale

@Composable fun tr(en: String, id: String) = if (LocalAppearance.current.language == "id") id else en
fun mb(bytes: Long) = String.format(Locale.US, "%.2f MB", bytes / 1048576.0)
fun formatBytes(bytes: Long) = when {
    bytes >= 1073741824L -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
    bytes >= 1048576L -> mb(bytes)
    else -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
}
@Composable
fun Txt(text: String, modifier: Modifier = Modifier, size: Int = 14, color: Color = LocalWebColors.current.text,
    weight: FontWeight = FontWeight.Normal, mono: Boolean = false, maxLines: Int = Int.MAX_VALUE, lineHeight: Float = 1.45f) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size.sp, fontFamily = if (mono) MonoFont else SansFont,
        fontWeight = weight, lineHeight = (size * lineHeight).sp), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
@Composable
fun Glyph(name: String, modifier: Modifier = Modifier, tint: Color = LocalWebColors.current.text, description: String? = null) {
    val context = LocalContext.current
    val id = remember(name) { context.resources.getIdentifier("ic_${name.replace('-', '_')}", "drawable", context.packageName).takeIf { it != 0 } ?: R.drawable.ic_linux }
    Image(painterResource(id), description, modifier.size(16.dp), colorFilter = ColorFilter.tint(tint))
}
@Composable
fun Glass(modifier: Modifier = Modifier, radius: Float = 26f, padding: Int = 16, nav: Boolean = false, gap: Int = 14,
    content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.glass(radius, nav).padding((padding + 1).dp), verticalArrangement = Arrangement.spacedBy(gap.dp), content = content)
}
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, icon: String? = null, primary: Boolean = false,
    selected: Boolean = false, enabled: Boolean = true, small: Boolean = false, onClick: () -> Unit) {
    val c = LocalWebColors.current
    val shape = RoundedCornerShape(50)
    val background = if (primary) Modifier.background(Brush.linearGradient(c.gradient)) else Modifier.background(if (selected) c.solid else c.surface)
    Row(modifier.alpha(if (enabled) 1f else .45f).clip(shape).then(background)
        .border(1.dp, if (primary) Color.Transparent else c.border, shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = if (small) 13.dp else if (primary) 21.dp else 17.dp, vertical = if (small) 7.dp else 11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Glyph(it, tint = if (primary) Color.White else c.muted) }
        Txt(text, size = if (small) 12 else 14, color = if (primary) Color.White else c.text, weight = if (primary || small) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
@Composable
fun IconButton(icon: String, description: String, modifier: Modifier = Modifier, selected: Boolean = false, onClick: () -> Unit) {
    val c = LocalWebColors.current
    Box(modifier.size(36.dp).clip(RoundedCornerShape(50)).background(if (selected) c.solid else c.surface)
        .border(1.dp, c.border, RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) { Glyph(icon) }
}
@Composable
fun SectionTitle(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(title, size = if (LocalConfiguration.current.screenWidthDp >= 640) 28 else 24, weight = FontWeight.Bold)
            subtitle?.let { Txt(it, size = 13, color = LocalWebColors.current.muted) }
        }
        action?.invoke()
    }
}
@Composable fun Hairline() { Box(Modifier.fillMaxWidth().height(1.dp).background(LocalWebColors.current.border)) }
@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, icon: String? = null) {
    val c = LocalWebColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    Row(modifier.clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        icon?.let { Glyph(it, tint = c.muted) }
        BasicTextField(value, onChange, modifier = Modifier.weight(1f).semantics { contentDescription = hint },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            singleLine = true, textStyle = TextStyle(color = c.text, fontSize = 14.sp, fontFamily = SansFont), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
            decorationBox = { inner -> Box { if (value.isEmpty()) Txt(hint, color = c.muted); inner() } })
        if (value.isNotEmpty()) Box(Modifier.clickable { onChange("") }.semantics { contentDescription = "Clear" }) { Glyph("x", tint = c.muted) }
    }
}
@Composable
fun DistroIcon(d: Distro, size: Int = 56) {
    val colors = d.meta.gradient.map { Color(android.graphics.Color.parseColor(it)) }
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(26)).background(Brush.linearGradient(colors))
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .03f), Color.Black.copy(alpha = .08f))))
        .border(1.dp, Color.White.copy(alpha = .18f), RoundedCornerShape(26)).padding((size * 3f / 14f).dp), contentAlignment = Alignment.Center) {
        if (BuildConfig.FOSS_ARTWORK) {
            Txt(d.id.take(2).uppercase(Locale.ROOT), size = size / 3, color = Color.White, weight = FontWeight.Bold, mono = true, maxLines = 1)
        } else Glyph(d.meta.icon, Modifier.fillMaxSize(), Color.White)
    }
}
@Composable
fun DistroCard(d: Distro, transfer: Transfer? = null, installed: Boolean = false, onGet: () -> Unit, onDetails: () -> Unit) {
    val c = LocalWebColors.current
    val clipboard = LocalClipboardManager.current
    Glass(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DistroIcon(d)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Txt(d.meta.label, size = 15, weight = FontWeight.Bold, maxLines = 1, lineHeight = 1.25f)
                Txt("${d.meta.family} · ${d.meta.pkg}", size = 12, color = c.muted, maxLines = 1)
                Txt(mb(d.bytes), size = 11, color = c.muted, mono = true)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(c.soft)
                .border(1.dp, c.accent.copy(alpha = .32f), RoundedCornerShape(50))
                .clickable(role = Role.Button, onClick = onGet).padding(horizontal = 16.dp, vertical = 6.dp)) {
                Txt(if (installed) tr("OPEN", "BUKA") else tr("GET", "UNDUH"), size = 12, color = c.accent, weight = FontWeight.Bold)
            }
        }
        Hairline()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.weight(1f).clickable { clipboard.setText(AnnotatedString(d.sha256)) }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph("shield-check", Modifier.size(14.dp), c.gold)
                Txt(d.sha256.take(10) + "..." + d.sha256.takeLast(4), size = 11, mono = true, color = c.muted, maxLines = 1)
            }
            Pill("CLI", small = true, onClick = onDetails)
        }
        if (transfer != null && transfer.phase !in listOf(TransferPhase.Cancelled, TransferPhase.Installed)) TransferProgress(transfer)
    }
}
@Composable
fun TransferProgress(t: Transfer) {
    val c = LocalWebColors.current
    val ratio = if (t.total > 0) (t.bytes.toFloat() / t.total).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(c.surface).progressSemantics(ratio)) {
            Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(c.accent))
        }
        Txt("${t.phase} · ${mb(t.bytes)} / ${mb(t.total)}", size = 11, color = c.muted, mono = true)
        if (t.speed > 0) Txt("${mb(t.speed)}/s · ETA ${t.etaSeconds ?: "—"}s", size = 11, color = c.gold, mono = true)
        if (t.message.isNotBlank()) Txt(t.message, size = 11, color = c.muted)
    }
}
@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueLabel: String, onChange: (Float) -> Unit) {
    val c = LocalWebColors.current
    val currentChange by rememberUpdatedState(onChange)
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Txt(label); Txt(valueLabel, mono = true, color = c.accent, size = 12) }
        Canvas(Modifier.fillMaxWidth().height(40.dp).semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(value, range)
            setProgress { currentChange(it.coerceIn(range)); true }
        }.pointerInput(range) { detectTapGestures { p -> currentChange(range.start + (p.x / size.width).coerceIn(0f, 1f) * (range.endInclusive - range.start)) } }
            .pointerInput(range) { detectDragGestures { change, _ -> change.consume(); currentChange(range.start + (change.position.x / size.width).coerceIn(0f, 1f) * (range.endInclusive - range.start)) } }) {
            val y = size.height / 2f
            drawLine(c.surface, Offset(0f, y), Offset(size.width, y), 5.dp.toPx())
            drawLine(c.accent, Offset(0f, y), Offset(size.width * fraction, y), 5.dp.toPx())
            drawCircle(c.text, 7.dp.toPx(), Offset(size.width * fraction, y))
        }
    }
}
@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: () -> Unit) {
    val c = LocalWebColors.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch, onClick = onChange).semantics { toggleableState = if (checked) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off }
        .padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, Modifier.weight(1f))
        Box(Modifier.width(46.dp).height(27.dp).clip(RoundedCornerShape(50)).background(if (checked) c.accent else c.surface).padding(3.dp), contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(21.dp).clip(RoundedCornerShape(50)).background(Color.White))
        }
    }
}

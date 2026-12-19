package dev.nopvi.mikasa.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicBlur
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.nopvi.mikasa.R
import dev.nopvi.mikasa.data.Appearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

val LocalWebColors = staticCompositionLocalOf { DarkWebColors }
val LocalAppearance = staticCompositionLocalOf { Appearance() }
val MonoFont = FontFamily(Font(R.font.jetbrains_mono))
val SansFont = FontFamily.SansSerif
object WebDimensions {
    val cardRadius = 26.dp
    val heroRadius = 32.dp
    val metricRadius = 24.dp
    val glassBlur = 22.dp
    val navBlur = 30.dp
    const val WallpaperY = .18f
    const val GlassSaturation = 1.65f
    const val NavSaturation = 1.90f
}
data class Backdrop(val normal: ImageBitmap, val card: ImageBitmap, val nav: ImageBitmap, val size: IntSize)
private val LocalBackdrop = staticCompositionLocalOf<State<Backdrop?>> { mutableStateOf(null) }

@Composable
fun MikasaTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val base = if (appearance.dark) DarkWebColors else LightWebColors
    val colors = when (appearance.accent) {
        "Gold" -> base.copy(accent = base.gold, gradient = listOf(base.gold, Color(0xFF8F2448)), soft = base.gold.copy(alpha = .2f), glow = base.gold.copy(alpha = .34f))
        "Lavender" -> base.copy(accent = Color(0xFFB49AC9), gradient = listOf(Color(0xFFB49AC9), Color(0xFF6F5F71)), soft = Color(0x33B49AC9), glow = Color(0x55B49AC9))
        else -> base
    }
    CompositionLocalProvider(LocalWebColors provides colors, LocalAppearance provides appearance, content = content)
}

@Composable
fun Wallpaper(content: @Composable BoxScope.() -> Unit) {
    val appearance = LocalAppearance.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val backdrop = remember { mutableStateOf<Backdrop?>(null) }
    LaunchedEffect(size, appearance.wallpaper) {
        backdrop.value = if (size.width > 0 && size.height > 0 && appearance.wallpaper != "None") withContext(Dispatchers.Default) {
            runCatching { loadBackdrop(context, appearance.wallpaper, size, density) }.getOrNull()
        } else null
    }
    val c = LocalWebColors.current
    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Box(Modifier.fillMaxSize().testTag(if (backdrop.value != null || appearance.wallpaper == "None") "wallpaper-ready" else "wallpaper-loading").onSizeChanged { size = it }.drawWithCache {
            onDrawBehind {
                drawRect(c.bg)
                backdrop.value?.let { drawImage(it.normal, dstSize = size, filterQuality = FilterQuality.High) }
                drawRect(Brush.verticalGradient(c.scrim))
            }
        }, content = content)
    }
}

@Suppress("DEPRECATION")
private fun loadBackdrop(context: Context, choice: String, viewport: IntSize, density: Float): Backdrop {
    val source = if (choice == "Mikasa") BitmapFactory.decodeResource(context.resources, R.drawable.mikasa_wallpaper)
    else run {
        val uri = Uri.parse(choice)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = 1
        while (max(options.outWidth, options.outHeight) / options.inSampleSize > 2048) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
    }
    requireNotNull(source)
    val normal = Bitmap.createBitmap(viewport.width, viewport.height, Bitmap.Config.ARGB_8888)
    val scale = max(viewport.width.toFloat() / source.width, viewport.height.toFloat() / source.height)
    val w = source.width * scale; val h = source.height * scale
    val left = (viewport.width - w) / 2f; val top = (viewport.height - h) * WebDimensions.WallpaperY
    Canvas(normal).drawBitmap(source, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
    source.recycle()
    val rs = RenderScript.create(context)
    fun blur(bitmap: Bitmap, sigmaPixels: Float): Bitmap {
        val reduction = max(1f, sigmaPixels / 10.6f)
        val sample = if (reduction > 1f) Bitmap.createScaledBitmap(bitmap,
            max(1, (bitmap.width / reduction).toInt()), max(1, (bitmap.height / reduction).toInt()), true) else bitmap
        val result = Bitmap.createBitmap(sample.width, sample.height, Bitmap.Config.ARGB_8888)
        val input = Allocation.createFromBitmap(rs, sample)
        val output = Allocation.createFromBitmap(rs, result)
        val script = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs))
        script.setRadius(((sigmaPixels / reduction - .6f) / .4f).coerceIn(.1f, 25f))
        script.setInput(input); script.forEach(output); output.copyTo(result)
        script.destroy(); input.destroy(); output.destroy()
        if (sample !== bitmap) sample.recycle()
        return result
    }
    val card = blur(normal, 22f * density)
    val nav = blur(normal, 30f * density)
    val smooth = blur(normal, 1.5f * density)
    rs.destroy(); normal.recycle()
    return Backdrop(smooth.asImageBitmap(), card.asImageBitmap(), nav.asImageBitmap(), viewport)
}

@Composable
fun Modifier.glass(radius: Float = 26f, nav: Boolean = false, fill: Color? = null, blur: Boolean = true): Modifier {
    val colors = LocalWebColors.current
    val dark = LocalAppearance.current.dark
    val backdrop = LocalBackdrop.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInRoot() }.drawWithCache {
        val r = radius.dp.toPx()
        val path = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, androidx.compose.ui.geometry.CornerRadius(r))) }
        val saturation = android.graphics.ColorMatrix().apply { setSaturation(if (nav) WebDimensions.NavSaturation else WebDimensions.GlassSaturation) }
        val filter = ColorFilter.colorMatrix(ColorMatrix(saturation.array))
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (fill ?: if (nav) colors.elevated else colors.card).toArgb()
            setShadowLayer((if (dark) if (nav) 42f else 38f else if (nav) 32f else 30f).dp.toPx(), 0f,
                (if (dark) if (nav) 16f else 14f else if (nav) 12f else 10f).dp.toPx(), (if (nav) colors.navShadow else colors.shadow).toArgb())
        }
        onDrawWithContent {
            clipPath(path, ClipOp.Difference) {
                drawContext.canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, shadow)
            }
            clipPath(path) {
                if (blur) backdrop.value?.let { b ->
                    drawImage(if (nav) b.nav else b.card, dstOffset = IntOffset(-origin.x.toInt(), -origin.y.toInt()), dstSize = b.size, colorFilter = filter, filterQuality = FilterQuality.High)
                    drawRect(Brush.verticalGradient(colors.scrim, startY = -origin.y, endY = b.size.height - origin.y))
                }
                drawRect(fill ?: if (nav) colors.elevated else colors.card)
                this@onDrawWithContent.drawContent()
                drawPath(path, colors.border, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                drawLine(colors.specular, Offset(r, .5.dp.toPx()), Offset(size.width - r, .5.dp.toPx()), 1.dp.toPx())
            }
        }
    }
}

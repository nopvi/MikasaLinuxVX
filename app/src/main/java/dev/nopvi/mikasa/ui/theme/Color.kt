package dev.nopvi.mikasa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class WebColors(
    val bg: Color, val elevated: Color, val card: Color, val solid: Color,
    val surface: Color, val hover: Color, val border: Color, val specular: Color,
    val text: Color, val muted: Color, val accent: Color, val gradient: List<Color>,
    val glow: Color, val soft: Color, val gold: Color, val lavender: Color,
    val scrim: List<Color>, val shadow: Color, val navShadow: Color,
    val jsonKey: Color, val jsonString: Color, val jsonNumber: Color
)

fun rgba(hex: Long, alpha: Float) = Color(hex).copy(alpha = alpha)
val DarkWebColors = WebColors(
    Color(0xFF120D12), rgba(0xFF181118, .62f), rgba(0xFF160F16, .54f), rgba(0xFF3A2434, .82f),
    rgba(0xFFD4BCCE, .12f), rgba(0xFFD94C8E, .22f), rgba(0xFFE8D0E2, .16f), rgba(0xFFFFE8F4, .18f),
    Color(0xFFF5EFF4), Color(0xFFC2B2C0), Color(0xFFE05294), listOf(Color(0xFFE05294), Color(0xFF9B295E)),
    rgba(0xFFE05294, .34f), rgba(0xFFE05294, .20f), Color(0xFFEBD096), Color(0xFF8F8A9E),
    listOf(rgba(0xFF100B10, .38f), rgba(0xFF100B10, .52f)), rgba(0xFF08040A, .42f), rgba(0xFF08040A, .52f),
    Color(0xFFF06BA8), Color(0xFFEBD096), Color(0xFFC4B5FD)
)
val LightWebColors = WebColors(
    Color(0xFFECE7EF), rgba(0xFFF8F3F9, .66f), rgba(0xFFF8F3F9, .58f), rgba(0xFFFFFCFF, .92f),
    rgba(0xFF58344C, .10f), rgba(0xFF9E2A61, .16f), rgba(0xFF543048, .16f), rgba(0xFFFFFFFF, .85f),
    Color(0xFF1C131A), Color(0xFF5A4654), Color(0xFFA62B65), listOf(Color(0xFFC23B7B), Color(0xFF7D224E)),
    rgba(0xFFA62B65, .30f), rgba(0xFFA62B65, .14f), Color(0xFF9C7224), Color(0xFF6F5F71),
    listOf(rgba(0xFFF5F0F7, .42f), rgba(0xFFECE5F0, .54f)), rgba(0xFF20121C, .12f), rgba(0xFF20121C, .14f),
    Color(0xFFA62B65), Color(0xFF7A5612), Color(0xFF5B3F8C)
)
val LiveGreen = Color(0xFF30D158)

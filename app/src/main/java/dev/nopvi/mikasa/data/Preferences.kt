package dev.nopvi.mikasa.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Appearance(
    val dark: Boolean = true, val accent: String = "Rose", val wallpaper: String = "Mikasa",
    val language: String = "en", val fontSize: Float = 14f, val terminalOpacity: Float = .72f,
    val scheme: String = "Mikasa", val cursor: Int = 0, val blink: Boolean = true,
    val terminalBlur: Boolean = true
)

class Preferences(context: Context) {
    private val store = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(Appearance(
        store.getBoolean("dark", true), store.getString("accent", "Rose")!!,
        store.getString("wallpaper", "Mikasa")!!, store.getString("language", "en")!!,
        store.getFloat("fontSize", 14f), store.getFloat("opacity", .72f),
        store.getString("scheme", "Mikasa")!!, store.getInt("cursor", 0),
        store.getBoolean("blink", true), store.getBoolean("blur", true)
    ))
    val state = mutable.asStateFlow()
    fun update(transform: (Appearance) -> Appearance) {
        val a = transform(mutable.value)
        mutable.value = a
        store.edit().putBoolean("dark", a.dark).putString("accent", a.accent)
            .putString("wallpaper", a.wallpaper).putString("language", a.language)
            .putFloat("fontSize", a.fontSize).putFloat("opacity", a.terminalOpacity)
            .putString("scheme", a.scheme).putInt("cursor", a.cursor)
            .putBoolean("blink", a.blink).putBoolean("blur", a.terminalBlur).apply()
    }
}

package dev.nopvi.mikasa.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import com.termux.terminal.TerminalSession
import com.termux.terminal.KeyHandler
import com.termux.view.TerminalView
import dev.nopvi.mikasa.R
import dev.nopvi.mikasa.data.Appearance
import dev.nopvi.mikasa.data.Preferences
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class PtySession(
    val id: String, val distroId: String?, val label: String, command: List<String>,
    private val context: Context, private val preferences: Preferences,
    private val onExit: (PtySession) -> Unit
) {
    private var viewRef = WeakReference<TerminalView>(null)
    private val titleMutable = MutableStateFlow(label)
    val title = titleMutable.asStateFlow()
    private val runningMutable = MutableStateFlow(true)
    val running = runningMutable.asStateFlow()
    val ctrl = MutableStateFlow(false)
    val alt = MutableStateFlow(false)
    private var appliedScheme = ""
    private val callbacks = object : TerminalCallbacks() {
        override fun getTerminalCursorStyle() = preferences.state.value.cursor
        override fun onTextChanged(changedSession: TerminalSession) { viewRef.get()?.onScreenUpdated() }
        override fun onTitleChanged(changedSession: TerminalSession) { titleMutable.value = changedSession.title?.take(120)?.takeIf { it.isNotBlank() } ?: label }
        override fun onSessionFinished(finishedSession: TerminalSession) {
            runningMutable.value = false
            titleMutable.value = "$label · exit ${finishedSession.exitStatus}"
            viewRef.get()?.onScreenUpdated()
            onExit(this@PtySession)
        }
        override fun onColorsChanged(session: TerminalSession) { viewRef.get()?.invalidate() }
        override fun onEmulatorSet() { configure(preferences.state.value) }
        override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
            if (viewRef.get()?.isSelectingText == true) copy(text.orEmpty())
        }
        override fun onPasteTextFromClipboard(session: TerminalSession?) { paste() }
        override fun onSingleTapUp(e: MotionEvent?) { showKeyboard() }
        override fun onScale(scale: Float): Float {
            if (scale < .9f || scale > 1.1f) {
                preferences.update { it.copy(fontSize = (it.fontSize * scale).coerceIn(8f, 32f)) }
                configure(preferences.state.value)
                return 1f
            }
            return scale
        }
        override fun readControlKey() = ctrl.value
        override fun readAltKey() = alt.value
        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean {
            ctrl.value = false; alt.value = false
            return false
        }
        override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?): Boolean {
            if (e?.isCtrlPressed == true && e.isShiftPressed && keyCode == KeyEvent.KEYCODE_V) { paste(); return true }
            if (e?.isCtrlPressed == true && e.isShiftPressed && keyCode == KeyEvent.KEYCODE_C) { copySelection(); return true }
            return false
        }
    }
    val terminal = TerminalSession(command.first(), context.filesDir.path, command.toTypedArray(),
        arrayOf("TERM=xterm-256color", "COLORTERM=truecolor", "LANG=C.UTF-8", "HOME=${context.filesDir.path}",
            "PATH=/system/bin:/system/xbin:/sbin:/data/adb/magisk", "TMPDIR=${context.cacheDir.path}", "ANDROID_ROOT=/system", "ANDROID_DATA=/data"), 10000, callbacks)
    private val ansi = AnsiParser { terminal.emulator }

    init { terminal.updateSize(80, 24, 9, 18); configure(preferences.state.value) }
    fun attach(view: TerminalView) {
        viewRef.get()?.setTerminalCursorBlinkerState(false, false)
        viewRef = WeakReference(view)
        view.setTerminalViewClient(callbacks)
        view.setTextSize(fontPixels(preferences.state.value.fontSize))
        view.setTypeface(ResourcesCompat.getFont(context, R.font.jetbrains_mono))
        view.attachSession(terminal)
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        view.isFocusableInTouchMode = true
        configure(preferences.state.value)
    }
    fun detach(view: TerminalView) {
        view.setTerminalCursorBlinkerState(false, false)
        view.stopTextSelectionMode()
        if (viewRef.get() === view) viewRef.clear()
    }
    fun configure(a: Appearance) {
        if (appliedScheme != a.scheme) { ansi.setScheme(a.scheme); appliedScheme = a.scheme }
        terminal.emulator?.setCursorStyle()
        viewRef.get()?.let { view ->
            view.setTextSize(fontPixels(a.fontSize))
            view.setTerminalCursorBlinkerState(false, false)
            view.mRenderer.mSmoothCursorBlink = a.blink
            view.invalidate()
        }
    }
    fun key(label: String) {
        when (label) {
            "Ctrl" -> ctrl.value = !ctrl.value
            "Alt" -> alt.value = !alt.value
            "Esc" -> terminal.write("\u001b")
            "Tab" -> terminal.write("\t")
            "↑", "↓", "←", "→" -> {
                val code = mapOf("↑" to KeyEvent.KEYCODE_DPAD_UP, "↓" to KeyEvent.KEYCODE_DPAD_DOWN, "←" to KeyEvent.KEYCODE_DPAD_LEFT, "→" to KeyEvent.KEYCODE_DPAD_RIGHT).getValue(label)
                val modifiers = (if (ctrl.value) KeyHandler.KEYMOD_CTRL else 0) or (if (alt.value) KeyHandler.KEYMOD_ALT else 0)
                viewRef.get()?.handleKeyCode(code, modifiers)
                ctrl.value = false; alt.value = false
            }
            else -> label.codePoints().forEach { code -> viewRef.get()?.inputCodePoint(TerminalView.KEY_EVENT_SOURCE_SOFT_KEYBOARD, code, ctrl.value, alt.value) }
        }
    }
    fun showKeyboard() {
        viewRef.get()?.let { view -> view.requestFocus(); (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(view, InputMethodManager.SHOW_IMPLICIT) }
    }
    fun copySelection() {
        val view = viewRef.get() ?: return
        val text = view.selectedText?.takeIf { it.isNotBlank() } ?: view.storedSelectedText
        if (!text.isNullOrBlank()) copy(text)
    }
    private fun copy(text: String) { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Terminal", text)) }
    fun paste() {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = manager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString() ?: return
        terminal.emulator?.paste(text)
    }
    fun finish() { terminal.finishIfRunning() }
    private fun fontPixels(size: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, context.resources.displayMetrics).toInt()
}

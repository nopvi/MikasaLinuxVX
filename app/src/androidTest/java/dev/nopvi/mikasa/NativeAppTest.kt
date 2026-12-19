package dev.nopvi.mikasa

import android.os.Build
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.github.luben.zstd.Zstd
import dev.nopvi.mikasa.data.Appearance
import dev.nopvi.mikasa.engine.ArchiveValidator
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runner.Description
import org.junit.rules.TestWatcher
import java.io.File

@RunWith(AndroidJUnit4::class)
class NativeAppTest {
    @get:Rule(order = 0) val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule(order = 1) val failures = object : TestWatcher() {
        override fun failed(error: Throwable, description: Description) { Log.e("NativeAppTest", description.methodName, error) }
    }
    @Before fun setup() {
        MountLifecycleFixture.write(InstrumentationRegistry.getInstrumentation().targetContext)
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("pm grant dev.nopvi.mikasa android.permission.POST_NOTIFICATIONS").close()
        }
        compose.runOnIdle { (compose.activity.application as MikasaApplication).repository.preferences.update { Appearance(blink = false) } }
        compose.waitUntil(30000) { compose.onAllNodesWithTag("wallpaper-ready").fetchSemanticsNodes().isNotEmpty() }
        saveScreen("dashboard")
    }
    @Test fun catalogFiltersNativeCards() {
        compose.onAllNodesWithText("Distros").onLast().performClick()
        compose.onNodeWithContentDescription("Search distro, family, package manager…").performTextInput("alpine")
        compose.onNodeWithContentDescription("Search distro, family, package manager…").performImeAction()
        compose.onNodeWithText("1 of 19").assertIsDisplayed()
        compose.onNodeWithText("Alpine Linux").performScrollTo().assertIsDisplayed()
        saveScreen("catalog")
    }
    @Test fun rootfsDownloadCanBeCancelledBeforeItStarts() {
        val repo = (compose.activity.application as MikasaApplication).repository
        compose.onAllNodesWithText("Distros").onLast().performClick()
        compose.onNodeWithContentDescription("Search distro, family, package manager…").performTextInput("alpine")
        compose.onNodeWithContentDescription("Search distro, family, package manager…").performImeAction()
        compose.onNodeWithText("Alpine Linux").performScrollTo()
        compose.onNodeWithText("GET").performClick()
        compose.onNodeWithText("Download rootfs?").assertIsDisplayed()
        compose.runOnIdle {
            assertFalse(repo.work.value.contains("download:alpine"))
            assertNull(repo.transfers.value["alpine"])
        }
        saveScreen("download-consent")
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Download rootfs?").assertDoesNotExist()
        compose.runOnIdle {
            assertNull(repo.pendingDownload.value)
            assertFalse(repo.work.value.contains("download:alpine"))
            assertNull(repo.transfers.value["alpine"])
        }
    }
    @Test fun nativePtyExecutesShellAndParsesOscTitle() {
        val repo = (compose.activity.application as MikasaApplication).repository
        compose.onNodeWithText("Terminal").performClick()
        compose.onNodeWithText("New session").performClick()
        compose.onNodeWithText("Android shell · app UID").performClick()
        compose.waitUntil(30000) { repo.sessions.value.isNotEmpty() }
        val session = repo.sessions.value.last()
        compose.runOnIdle {
            session.terminal.write("printf '\\116\\101\\124\\111\\126\\105\\137\\120\\124\\131\\137\\117\\113\\n'; printf '\\033]0;kitty-native-test\\007'\n")
        }
        compose.waitUntil(15000) { session.title.value == "kitty-native-test" }
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Terminal").performClick()
        compose.onAllNodesWithText("kitty-native-test").onLast().assertIsDisplayed()
        saveScreen("terminal")
        compose.runOnIdle {
            assertTrue(session.terminal.pid > 0)
            assertTrue(session.terminal.emulator.screen.transcriptText.contains("NATIVE_PTY_OK"))
            assertTrue(session.terminal.emulator.mColumns >= 4)
            repo.closeSession(session)
        }
        compose.waitUntil(10000) { !session.running.value }
    }
    @Test fun zstdNativeLibraryDecodesArchiveStream() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val expected = "native zstd decoder".toByteArray()
        val file = File(context.cacheDir, "stream-test.tar.zst")
        try {
            file.writeBytes(Zstd.compress(expected))
            assertArrayEquals(expected, ArchiveValidator.open(file).use { it.readBytes() })
        } finally { file.delete() }
    }
    @Test fun vectorAssetsInflateWithFrameworkParser() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (BuildConfig.FOSS_ARTWORK) {
            assertEquals(0, context.resources.getIdentifier("ic_debian", "drawable", context.packageName))
            context.resources.openRawResource(R.drawable.mikasa_wallpaper).use {
                val header = ByteArray(8)
                assertEquals(8, it.read(header))
                assertArrayEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a), header)
            }
        }
        val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
        try {
            val icons = R.drawable::class.java.declaredFields.filter { it.name.startsWith("ic_") }.map { it.name to it.getInt(null) } +
                ("ic_launcher" to R.mipmap.ic_launcher)
            for ((name, id) in icons) {
                val drawable = requireNotNull(ResourcesCompat.getDrawable(context.resources, id, context.theme)) { name }
                bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
                drawable.setBounds(0, 0, 72, 72)
                drawable.draw(Canvas(bitmap))
                val pixels = IntArray(72 * 72)
                bitmap.getPixels(pixels, 0, 72, 0, 0, 72, 72)
                assertTrue("Empty icon: $name", pixels.any { it ushr 24 != 0 })
            }
        } finally { bitmap.recycle() }
    }
    private fun saveScreen(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "screenshots").apply { mkdirs() }
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot()) { "Cannot capture app windows" }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}

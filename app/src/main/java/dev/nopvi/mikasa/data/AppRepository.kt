package dev.nopvi.mikasa.data

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dev.nopvi.mikasa.engine.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AppRepository(private val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val preferences = Preferences(context)
    val engine = ChrootEngine()
    private val source = RootfsCatalog(context)
    private val catalogMutable = MutableStateFlow(source.bundled())
    val catalog = catalogMutable.asStateFlow()
    val syncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    private val downloader = RootfsDownloader(File(context.filesDir, "downloads"))
    private val transferMutable = MutableStateFlow<Map<String, Transfer>>(emptyMap())
    val transfers = transferMutable.asStateFlow()
    private val sessionMutable = MutableStateFlow<List<PtySession>>(emptyList())
    val sessions = sessionMutable.asStateFlow()
    val activeSession = MutableStateFlow<String?>(null)
    val logs = MutableStateFlow<List<String>>(emptyList())
    val work = MutableStateFlow<Set<String>>(emptySet())
    private val pendingDownloadMutable = MutableStateFlow<Distro?>(null)
    val pendingDownload = pendingDownloadMutable.asStateFlow()
    private val pendingLogs = ArrayDeque<String>()
    private var lastLogUpdate = 0L

    init { restoreDownloads() }
    fun tell(text: String) { message.value = text }
    private fun restoreDownloads() {
        catalog.value.distros.forEach { d ->
            val file = downloader.archive(d)
            if (file.exists()) transferMutable.update { it + (d.id to Transfer(TransferPhase.Ready, file.length(), d.bytes, message = "Saved archive; verified again before install")) }
            else if (File(file.path + ".part").exists()) transferMutable.update { it + (d.id to Transfer(TransferPhase.Paused, File(file.path + ".part").length(), d.bytes)) }
        }
    }
    fun syncCatalog() {
        if (syncing.value) return
        scope.launch {
            syncing.value = true
            try { catalogMutable.value = source.sync(); restoreDownloads(); tell("Synced ${catalog.value.tag}") }
            catch (e: Exception) { tell("Using saved snapshot · ${e.message}") }
            finally { syncing.value = false }
        }
    }
    fun refreshRoot() { scope.launch {
        try { engine.checkRoot() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { tell(e.message ?: "Cannot inspect root filesystems") }
    } }
    @Synchronized fun log(line: String) {
        pendingLogs.addLast(line.take(500))
        while (pendingLogs.size > 500) pendingLogs.removeFirst()
        val now = System.nanoTime()
        if (now - lastLogUpdate > 100_000_000L) { logs.value = pendingLogs.toList(); lastLogUpdate = now }
    }
    @Synchronized private fun flushLogs() { logs.value = pendingLogs.toList() }
    private fun startService() { ContextCompat.startForegroundService(context, Intent(context, SessionService::class.java)) }
    fun syncService() {
        if (work.value.isNotEmpty() || sessions.value.any { it.running.value } || engine.containers.value.any { it.mounted }) {
            try { startService() } catch (e: Exception) { tell(e.message ?: "Return to the app to resume the session service") }
        }
        else context.stopService(Intent(context, SessionService::class.java))
    }
    private fun task(key: String, block: suspend () -> Unit) {
        if (key in work.value) return
        work.update { it + key }
        try { startService() } catch (e: Exception) { work.update { it - key }; tell(e.message ?: "Cannot start foreground service"); return }
        scope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { log("Error: ${e.message}"); tell(e.message ?: "Operation failed") }
            finally { work.update { it - key }; flushLogs(); syncService() }
        }
    }
    fun download(d: Distro) {
        if ("download:${d.id}" !in work.value) pendingDownloadMutable.value = d
    }
    fun dismissDownload() { pendingDownloadMutable.value = null }
    fun confirmDownload() {
        val distro = pendingDownloadMutable.value ?: return
        pendingDownloadMutable.value = null
        startDownload(distro)
    }
    private fun startDownload(d: Distro) = task("download:${d.id}") {
        try { downloader.download(d) { t -> transferMutable.update { it + (d.id to t) } } }
        catch (e: TransferInterrupted) { transferMutable.update { it + (d.id to (it[d.id] ?: Transfer(TransferPhase.Paused)).copy(phase = if (e.paused) TransferPhase.Paused else TransferPhase.Cancelled)) } }
        catch (e: Exception) { transferMutable.update { it + (d.id to Transfer(TransferPhase.Failed, message = e.message.orEmpty())) }; throw e }
    }
    fun pause(id: String) { downloader.pause(id) }
    fun cancel(d: Distro) {
        if ("download:${d.id}" in work.value) downloader.cancel(d.id)
        else { downloader.discardPartial(d); transferMutable.update { it + (d.id to Transfer(TransferPhase.Cancelled)) } }
    }
    fun install(d: Distro) = task("install:${d.id}") {
        check(engine.status.value == RootStatus.Granted) { "Grant root access before installing" }
        check("download:${d.id}" !in work.value) { "Wait for download verification" }
        transferMutable.update { it + (d.id to Transfer(TransferPhase.Installing, message = "Inspecting archive")) }
        try {
            engine.install(d, downloader.archive(d), ::log)
            transferMutable.update { it + (d.id to Transfer(TransferPhase.Installed, d.bytes, d.bytes)) }
        } catch (e: Exception) {
            transferMutable.update { it + (d.id to Transfer(TransferPhase.Ready, d.bytes, d.bytes, message = e.message.orEmpty())) }
            throw e
        }
    }
    fun openLocal() = task("local-terminal") { createSession(null, "Android shell", listOf("/system/bin/sh", "-l")) }
    fun openContainer(id: String, gui: GuiConfig? = null) = task("open:$id") {
        engine.acquire(id)
        val token = UUID.randomUUID().toString()
        try {
            val command = engine.root.arguments(engine.sessionCommand(id, token, gui))
            createSession(id, if (gui == null) "$id · shell" else "$id · Phosh", command, token)
        } catch (e: Exception) { engine.release(id); throw e }
    }
    private fun createSession(distro: String?, title: String, command: List<String>, id: String = UUID.randomUUID().toString()) {
        val session = PtySession(id, distro, title, command, context, preferences) { ended ->
            scope.launch {
                try { if (ended.distroId != null) engine.release(ended.distroId) }
                catch (e: Exception) { tell(e.message.orEmpty()); log("Unmount: ${e.message}"); runCatching { engine.refresh() } }
                finally { syncService() }
            }
        }
        sessionMutable.update { it + session }; activeSession.value = session.id
    }
    fun closeSession(session: PtySession) = task("close:${session.id}") {
        if (session.running.value && session.distroId != null) engine.stopSession(session.distroId, session.id)
        session.finish()
        sessionMutable.update { it - session }
        if (activeSession.value == session.id) activeSession.value = sessions.value.lastOrNull()?.id
    }
    fun unmount(id: String) = task("unmount:$id") { engine.unmount(id) }
    fun pauseDownloads() { catalog.value.distros.forEach { downloader.pause(it.id) } }
    fun stopAll() {
        pauseDownloads()
        sessions.value.toList().forEach(::closeSession)
    }
}

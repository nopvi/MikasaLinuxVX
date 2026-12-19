package dev.nopvi.mikasa.engine

import android.os.Build
import android.os.StatFs
import dev.nopvi.mikasa.data.Distro
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class RootStatus { Checking, Granted, Denied }
data class Container(val id: String, val path: String, val mounted: Boolean, val sessions: Int = 0)
enum class GuiMode { Wayland, X11 }
data class GuiConfig(val mode: GuiMode = GuiMode.X11, val display: String = ":0",
    val waylandDisplay: String = "wayland-0", val runtimeDir: String = "/tmp", val pixman: Boolean = true)

class ChrootEngine(val root: RootShell = RootShell()) {
    private val gate = Mutex()
    private val counts = mutableMapOf<String, Int>()
    private val statusMutable = MutableStateFlow(RootStatus.Checking)
    val status = statusMutable.asStateFlow()
    private val containersMutable = MutableStateFlow<List<Container>>(emptyList())
    val containers = containersMutable.asStateFlow()
    private var detected = false

    suspend fun checkRoot() {
        statusMutable.value = try {
            val ok = if (!detected) root.detect().also { detected = it }
                else root.run("id -u").let { it.code == 0 && it.output.trim() == "0" }
            if (ok) RootStatus.Granted else RootStatus.Denied
        } catch (_: Exception) { RootStatus.Denied }
        if (statusMutable.value == RootStatus.Granted) refresh()
    }
    fun path(id: String): String { requireId(id); return "$BASE/$id" }
    private fun requireId(id: String) { require(id.matches(Regex("[a-z0-9][a-z0-9-]{0,63}"))) }
    private fun q(s: String) = RootShell.quote(s)
    private val preamble = """
        set -eu
        fail() { echo "${'$'}*" >&2; exit 1; }
        mkdir -p '$BASE'
        [ "${'$'}(readlink -f '$BASE')" = '$BASE' ] || fail 'Rootfs base must not be a symlink'
        chmod 700 '$BASE'
        ${MountTable.functions}
        tool() {
          name="${'$'}1"; shift
          if command -v "${'$'}name" >/dev/null 2>&1; then "${'$'}name" "${'$'}@"
          elif [ -x /data/adb/magisk/busybox ]; then /data/adb/magisk/busybox "${'$'}name" "${'$'}@"
          else /system/bin/toybox "${'$'}name" "${'$'}@"; fi
        }
    """.trimIndent()

    suspend fun refresh() = gate.withLock { refreshLocked() }
    private suspend fun refreshLocked() {
        val output = root.run("""
            $preamble
            for p in '$BASE'/*; do
              [ -f "${'$'}p/.mikasa-installed" ] || continue
              [ ! -L "${'$'}p" ] || continue
              m=0
              if has_mounts "${'$'}p"; then m=1; fi
              echo "${'$'}{p##*/}|${'$'}m"
            done
        """.trimIndent()).checked()
        containersMutable.value = output.lineSequence().mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 2 || !parts[0].matches(Regex("[a-z0-9][a-z0-9-]{0,63}"))) null
            else Container(parts[0], path(parts[0]), parts[1] == "1", counts[parts[0]] ?: 0)
        }.toList()
    }

    suspend fun install(distro: Distro, archive: File, log: (String) -> Unit) = gate.withLock {
        check(status.value == RootStatus.Granted) { "Root access required" }
        check(Build.SUPPORTED_ABIS.contains("arm64-v8a")) { "These rootfs images require an ARM64 device" }
        val dest = path(distro.id)
        withContext(Dispatchers.IO) {
            log("Verifying SHA-256 before extraction")
            RootfsDownloader.verify(archive, distro.sha256)
            val inventory = ArchiveValidator.inspect(archive, log)
            check(StatFs(archive.parentFile!!.path).availableBytes > inventory.expandedBytes + 128L * 1024 * 1024) { "Insufficient space on /data" }
        }
        val stage = "$BASE/.install-${distro.id}-${UUID.randomUUID()}"
        val lock = "$BASE/.install-${distro.id}.lock"
        root.run("$preamble\n[ ! -e ${q(dest)} ] || fail 'Container already exists'\nmkdir ${q(lock)}\nmkdir -m 700 ${q(stage)}").checked()
        try {
            log("Extracting ${distro.filename}")
            root.run("""
                $preamble
                tool tar -xvpf - -C ${q(stage)} --numeric-owner
                [ -e ${q("$stage/bin/sh")} ] || [ -L ${q("$stage/bin")} ] || fail 'Archive has no /bin/sh'
                printf '%s\n' ${q(distro.sha256)} > ${q("$stage/.mikasa-installed")}
                [ ! -e ${q(dest)} ] || fail 'Destination changed during installation'
                mv ${q(stage)} ${q(dest)}
            """.trimIndent(), input = withContext(Dispatchers.IO) { ArchiveValidator.open(archive) }, timeoutSeconds = 3600, log = log).checked()
            log("Installed ${distro.meta.label} at $dest")
        } finally {
            root.run("$preamble\n[ ! -d ${q(stage)} ] || rm -rf -- ${q(stage)}\nrmdir ${q(lock)}").checked()
            refreshLocked()
        }
    }

    internal fun mountCommand(id: String): String {
        val dest = path(id)
        return """
                $preamble
                r=${q(dest)}
                [ -f "${'$'}r/.mikasa-installed" ] || fail 'Container is not installed'
                [ "${'$'}(readlink -f "${'$'}r")" = "${'$'}r" ] || fail 'Invalid container path'
                ledger='$BASE/.mounts-$id'
                touch "${'$'}ledger"
                owned=''
                rollback() {
                  for target in ${'$'}owned; do umount "${'$'}target" || true; done
                }
                trap rollback EXIT
                mounted() { mount_record "${'$'}1" >/dev/null; }
                for dir in proc sys dev sdcard tmp data data/local data/local/tmp run; do
                  target="${'$'}r/${'$'}dir"
                  [ ! -L "${'$'}target" ] || fail "Mount target is a link: ${'$'}dir"
                  parent="${'$'}{target%/*}"
                  [ "${'$'}(readlink -f "${'$'}parent")" = "${'$'}parent" ] || fail 'Unsafe mount parent'
                  mkdir -p "${'$'}target"
                  [ "${'$'}(readlink -f "${'$'}target")" = "${'$'}target" ] || fail "Mount target is a link: ${'$'}dir"
                done
                attach() {
                  source="${'$'}1"; target="${'$'}r/${'$'}2"; kind="${'$'}3"
                  if mounted "${'$'}target"; then
                    record=${'$'}(mount_record "${'$'}target")
                    grep -Fx "${'$'}record" "${'$'}ledger" >/dev/null || fail "Mount is not owned by Mikasa: ${'$'}target"
                    return
                  fi
                  if [ "${'$'}kind" = proc ]; then tool mount -t proc proc "${'$'}target"
                  else tool mount --bind "${'$'}source" "${'$'}target"; fi
                  owned="${'$'}target ${'$'}owned"
                  tool mount -o private none "${'$'}target"
                  mount_record "${'$'}target" >> "${'$'}ledger"
                }
                attach proc proc proc
                attach /sys sys bind
                attach /dev dev bind
                attach /dev/pts dev/pts bind
                attach /sdcard sdcard bind
                attach /data/local/tmp tmp bind
                attach /data/local/tmp data/local/tmp bind
                trap - EXIT
                echo 'Mounted proc, sys, dev, dev/pts, sdcard and data/local/tmp'
            """.trimIndent()
    }

    suspend fun acquire(id: String): String = gate.withLock {
        val dest = path(id)
        if ((counts[id] ?: 0) == 0) root.run(mountCommand(id)).checked()
        counts[id] = (counts[id] ?: 0) + 1
        refreshLocked()
        dest
    }

    suspend fun release(id: String) = gate.withLock {
        counts[id] = ((counts[id] ?: 0) - 1).coerceAtLeast(0)
        if (counts[id] == 0) unmountLocked(id)
        refreshLocked()
    }
    suspend fun unmount(id: String) = gate.withLock {
        check((counts[id] ?: 0) == 0) { "Close terminal sessions first" }
        unmountLocked(id)
        refreshLocked()
    }
    private suspend fun unmountLocked(id: String) {
        root.run(unmountCommand(id)).checked()
    }
    internal fun unmountCommand(id: String): String {
        val dest = path(id)
        return """
            $preamble
            r=${q(dest)}
            [ "${'$'}(readlink -f "${'$'}r")" = "${'$'}r" ] || fail 'Invalid container path'
            for p in /proc/[0-9]*/root; do
              target=${'$'}(readlink "${'$'}p" 2>/dev/null || true)
              case "${'$'}target" in "${'$'}r"|"${'$'}r"/*) fail "Container has running processes: ${'$'}p";; esac
            done
            ledger='$BASE/.mounts-$id'
            for dir in data/local/tmp tmp sdcard dev/pts dev sys proc; do
              target="${'$'}r/${'$'}dir"
              if record=${'$'}(mount_record "${'$'}target"); then
                [ -f "${'$'}ledger" ] && grep -Fx "${'$'}record" "${'$'}ledger" >/dev/null || fail 'Refusing to unmount an unowned mount'
                tool umount "${'$'}target" || fail "Mount busy: ${'$'}target"
              fi
            done
            rm -f -- "${'$'}ledger"
        """.trimIndent()
    }

    fun sessionCommand(id: String, token: String, gui: GuiConfig? = null): String {
        require(token.matches(Regex("[a-f0-9-]+")))
        val r = path(id)
        val inner = buildString {
            append("export HOME=/root USER=root LOGNAME=root TERM=xterm-256color COLORTERM=truecolor PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; ")
            append("umask 022; echo \$\$ > /run/mikasa-$token.pid; cd /root 2>/dev/null || cd /; ")
            if (gui == null) append("exec /bin/sh -l")
            else {
                require(gui.display.matches(Regex(":[0-9]+(\\.[0-9]+)?"))) { "DISPLAY must be local, for example :0" }
                require(gui.waylandDisplay.matches(Regex("[A-Za-z0-9._-]+"))) { "Invalid Wayland socket name" }
                require(gui.runtimeDir.matches(Regex("/(tmp|run/user/[0-9]+)"))) { "Runtime directory must be /tmp or /run/user/<uid>" }
                append("export XDG_RUNTIME_DIR=${q(gui.runtimeDir)} XDG_SESSION_TYPE=wayland DISPLAY=${q(gui.display)} WAYLAND_DISPLAY=${q(gui.waylandDisplay)}; ")
                append("export WLR_BACKENDS=${if (gui.mode == GuiMode.X11) "x11" else "wayland"}; ")
                if (gui.pixman) append("export WLR_RENDERER=pixman WLR_NO_HARDWARE_CURSORS=1; ")
                append("command -v phoc >/dev/null && command -v dbus-run-session >/dev/null || { echo 'Install phoc and dbus inside this distro first'; exit 127; }; ")
                append("desktop=\$(command -v phosh-session || command -v phosh || true); [ -n \"\$desktop\" ] || { echo 'Install phosh inside this distro first'; exit 127; }; ")
                if (gui.mode == GuiMode.Wayland) append("[ -S \"\$XDG_RUNTIME_DIR/\$WAYLAND_DISPLAY\" ] || { echo 'Parent Wayland socket is unavailable'; exit 1; }; ")
                else append("[ -S /tmp/.X11-unix/X${gui.display.drop(1).substringBefore('.')} ] || { echo 'Start Termux:X11 and share /data/local/tmp first'; exit 1; }; ")
                append("exec dbus-run-session phoc -E \"\$desktop\"")
            }
        }
        return """
            $preamble
            mount_record ${q("$r/proc")} >/dev/null || fail 'Mount namespace differs from manager'
            tool chroot ${q(r)} /bin/sh -c ${q(inner)}
        """.trimIndent()
    }

    suspend fun stopSession(id: String, token: String) {
        require(token.matches(Regex("[a-f0-9-]+")))
        val r = path(id)
        root.run("""
            $preamble
            f=${q("$r/run/mikasa-$token.pid")}
            if [ -f "${'$'}f" ]; then
              pid=${'$'}(cat "${'$'}f")
              case "${'$'}pid" in ''|*[!0-9]*) fail 'Invalid session PID';; esac
              if [ "${'$'}(readlink /proc/"${'$'}pid"/root 2>/dev/null || true)" = ${q(r)} ]; then kill -HUP "${'$'}pid"; fi
              rm -f -- "${'$'}f"
            fi
        """.trimIndent()).checked()
    }
    companion object { const val BASE = "/data/local/linux_rootfs" }
}

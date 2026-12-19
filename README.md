&lt;div align=&quot;center&quot;&gt;
  &lt;img src=&quot;app/src/main/res/drawable-nodpi/mikasa_logo.png&quot; alt=&quot;MikasaLinuxVX&quot; width=&quot;88&quot; /&gt;
  &lt;h1&gt;MikasaLinuxVX&lt;/h1&gt;
  &lt;p&gt;Native Android chroot manager and PTY terminal for ARM64 Linux rootfs images.&lt;/p&gt;
  &lt;p&gt;
    &lt;a href=&quot;https://github.com/nopvi/MikasaLinuxVX/releases/latest&quot;&gt;&lt;img src=&quot;https://img.shields.io/github/v/release/nopvi/MikasaLinuxVX?style=flat-square&amp;color=e11d48&amp;label=release&quot; alt=&quot;Release&quot; /&gt;&lt;/a&gt;
    &lt;a href=&quot;https://github.com/nopvi/MikasaLinuxVX/actions/workflows/android-build.yml&quot;&gt;&lt;img src=&quot;https://img.shields.io/github/actions/workflow/status/nopvi/MikasaLinuxVX/android-build.yml?branch=main&amp;style=flat-square&amp;label=ci&quot; alt=&quot;CI&quot; /&gt;&lt;/a&gt;
    &lt;img src=&quot;https://img.shields.io/badge/Android-8.0%2B_(API_26--35)-3ddc84?style=flat-square&quot; alt=&quot;Android 8.0+&quot; /&gt;
    &lt;img src=&quot;https://img.shields.io/badge/ABI-arm64--v8a_%7C_x86__64-27272a?style=flat-square&quot; alt=&quot;ABI&quot; /&gt;
    &lt;a href=&quot;LICENSE&quot;&gt;&lt;img src=&quot;https://img.shields.io/badge/license-GPLv3-52525b?style=flat-square&quot; alt=&quot;GPL-3.0&quot; /&gt;&lt;/a&gt;
  &lt;/p&gt;
  &lt;p&gt;
    &lt;a href=&quot;https://github.com/nopvi/MikasaLinuxVX/releases/latest&quot;&gt;Download APK&lt;/a&gt;
    &amp;nbsp;&amp;middot;&amp;nbsp;
    &lt;a href=&quot;https://nopvi.github.io/rootfs/&quot;&gt;Rootfs Catalog&lt;/a&gt;
    &amp;nbsp;&amp;middot;&amp;nbsp;
    &lt;a href=&quot;docs/releases/1.0.0.md&quot;&gt;Release Notes&lt;/a&gt;
    &amp;nbsp;&amp;middot;&amp;nbsp;
    &lt;a href=&quot;https://t.me/anothernopV&quot;&gt;Telegram&lt;/a&gt;
  &lt;/p&gt;
&lt;/div&gt;

MikasaLinuxVX is a native Kotlin and Jetpack Compose app for browsing, downloading, verifying, and running Linux distributions from the [nopvi/rootfs](https://www.google.com/search?q=https%3A%2F%2Fnopvi.github.io%2Frootfs%2F) catalog inside a chroot on Android. There is no WebView. Terminal rendering runs on an Android Canvas backed by Termux's VT/ANSI parser and a JNI PTY.

## Install

Download `MikasaLinuxVX-1.0.0.apk` and its checksum file from [Releases](https://www.google.com/search?q=https%3A%2F%2Fgithub.com%2Fnopvi%2FMikasaLinuxVX%2Freleases%2Flatest), then verify before installing:

```sh
sha256sum -c MikasaLinuxVX-1.0.0.apk.sha256
```

The release APK uses its own signing certificate. If you previously installed a debug build, back up your downloads before uninstalling it; installed containers in `/data/local/linux_rootfs` are kept separate from the app data.

### Requirements

| Component | Requirement |
| --- | --- |
| Android | 8.0+ (API 26), target API 35 |
| Architecture | `arm64-v8a` for published rootfs images (`x86_64` is included for UI and Android-shell testing) |
| Root | `su` (Magisk / KernelSU) for chroot install, mount, and shell sessions |
| Shell applets | Working `mount`, `umount`, `chroot`, and `tar` from system tools or Magisk BusyBox |

Running a local **Android shell (app UID)** works without root. SELinux stays enabled; if a device policy blocks a root operation, the raw error is surfaced in the UI.

## What's Inside

- **Distro hub:** Browse the catalog with search, family filters, size sorting, SHA-256 display, and copyable download commands. Syncs against the release manifest without fabricating URLs or checksums.
- **Resumable downloader:** Tracks bytes, speed, and ETA with pause/resume/cancel in Containers. Resumed requests validate `Content-Range` with `If-Range` carrying the saved ETag, falling back to a clean restart if the server responds with `200`.
- **Verified extraction:** Re-checks SHA-256 before extraction. Gzip, XZ, and Zstandard decompress in-app, and the full tar entry graph is scanned to reject absolute paths, path traversal, special devices, duplicate overwrites, unsafe hardlinks, and writes through symlink ancestors. Extracted images land in a staging folder on `/data` and are atomically renamed to `/data/local/linux_rootfs/<distro>`.
- **Managed mounts:** Sessions share a per-container lease. The first session binds `/proc`, `/sys`, `/dev`, `/dev/pts`, `/sdcard`, and `/data/local/tmp` (also bound to `/tmp` for display sockets) as private mounts and records them in a ledger. Closing the last session runs a reverse-order unmount with no lazy or forced unmount.
- **PTY terminal:** Multi-tab terminal with one PTY per tab (`/dev/ptmx`, `TIOCSWINSZ`). Supports 16/256/24-bit color, UTF-8, wide and combining characters, alternate screen, bracketed paste, OSC titles, scrollback, text selection, pinch-to-zoom, IME/hardware keys, and an extra-keys row. Ships with JetBrains Mono.
- **Appearance & settings:** Light/dark mode, accent colors, terminal color schemes, cursor styles, opacity, custom wallpaper via the system document picker (no broad storage permission needed), and English/Indonesian UI.

## Bundled Catalog Snapshot

The app ships with snapshot `rootfs-2026.12.14-1821` (19 ARM64 core rootfs archives):

| Family | Distributions |
| --- | --- |
| Debian | Debian, Debian Sid, Ubuntu, Ubuntu LTS |
| Security | Kali Linux, Parrot OS |
| Arch | Arch Linux ARM, Manjaro |
| Independent | Void Linux, Gentoo |
| RPM | Fedora, AlmaLinux, Rocky Linux, CentOS Stream, Oracle Linux |
| SUSE | openSUSE TW, openSUSE Leap |
| Minimal | Alpine Linux, BusyBox |

## Phosh / Display Bridge

Core rootfs tarballs do not include a desktop environment, and no compositor is bundled in this APK. After installing `phoc`, `phosh` (or `phosh-session`), and D-Bus inside a compatible distro:

- **Termux:X11:** Start Termux:X11 externally so its `:0` socket is exposed under `/data/local/tmp/.X11-unix`. Launch with `WLR_BACKENDS=x11` and `DISPLAY=:0`. On Mali GPUs, `WLR_RENDERER=pixman` and `WLR_NO_HARDWARE_CURSORS=1` may be needed.
- **Wayland:** Expose a parent compositor socket in the runtime directory and launch with `WLR_BACKENDS=wayland` and `WAYLAND_DISPLAY=wayland-0`.

The launcher validates the parent socket and runs `dbus-run-session phoc -E phosh-session` inside a PTY (falling back to `phosh` if `phosh-session` is missing).

## Recovery Notes

A foreground service keeps downloads, mounts, and terminal sessions alive across navigation and rotation. Force-stopping the app can skip shell cleanup. If that happens:

1. Reopen MikasaLinuxVX and inspect persisted mounts in **Containers**.
2. Stop any lingering processes rooted in the container through your root manager, then tap **Unmount** again.
3. If an installation was killed mid-flight, only remove leftover `.install-<id>*` staging folders after confirming no extraction process is running.

## Building from Source

Requires JDK 17, Android SDK 35, build-tools `35.0.0`, and NDK `27.2.12479018`. Set `ANDROID_HOME` or add `sdk.dir=...` to a local `local.properties`.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Project Layout

```text
app/src/main/java/dev/nopvi/mikasa/
  data/       # manifest repository, models, persisted preferences
  engine/     # chroot, mount ledger, rootfs downloader, tar validator, PTY, service
  ui/         # Compose screens (dashboard, distro hub, containers, terminal, settings)
terminal-emulator/   # vendored Termux VT/ANSI parser + JNI PTY (termux.c)
terminal-view/       # vendored Termux Canvas renderer and selection handles
tools/               # Lucide SVG converter, reference sync, device-check script
docs/                # validation notes, reference tokens, release notes
third_party/         # upstream licenses and notices
```

## Verification & Status

GitHub Actions (`Android build`) runs Python converter tests, debug build, unit tests, lint, and an Android 35 emulator instrumentation job covering UI, PTY output, OSC titles, Zstandard decoding, vector rendering, and rooted mount/unmount reuse checks. See [docs/VALIDATION.md](https://www.google.com/search?q=docs%2FVALIDATION.md) for details.

Full ARM64 chroot and Phosh sessions on physical devices still require hardware validation across kernels and SELinux policies.

## License

MikasaLinuxVX is licensed under **GPL-3.0-only**. See [LICENSE](https://www.google.com/search?q=LICENSE) and [LICENSE.md](https://www.google.com/search?q=LICENSE.md).

Third-party code, fonts, and artwork keep their original licenses and ownership — see [third\_party/NOTICE.md](https://www.google.com/search?q=third_party%2FNOTICE.md) for Termux, JetBrains Mono (OFL), Lucide (ISC), Commons Compress, XZ, zstd-jni, OkHttp, and distro logo attributions.

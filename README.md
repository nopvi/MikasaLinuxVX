# MikasaLinuxVX

Native Android rootfs manager for the [nopvi/rootfs catalog](https://nopvi.github.io/rootfs/). Kotlin, Jetpack Compose Foundation, Android Canvas terminal and a JNI PTY. Minimum Android 8.0 (API 26), target API 35. ARM64 runs the published rootfs images; x86_64 is included for UI and Android-shell testing.

[Download the signed release](https://github.com/nopvi/MikasaLinuxVX/releases/latest) · [Release notes](docs/releases/1.0.0.md)

## Build

Use JDK 17, Android SDK 35, build-tools 35.0.0 and NDK 27.2.12479018. Set `ANDROID_HOME` or put `sdk.dir=…` in an untracked `local.properties`.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. The `Android build` workflow runs the same checks on pushes, pull requests and manual dispatch, and uploads the APK and verification reports. A second job runs native UI, PTY and decoder tests on Android 35 and uploads device screenshots.

For a signed release, keep the keystore and a private properties file outside the checkout. Set `storeFile` (absolute, or relative to the properties file), `storePassword`, `keyAlias` and `keyPassword` there, then run:

```sh
MIKASA_SIGNING_PROPERTIES=/private/path/release-signing.properties ./gradlew :app:assembleRelease :app:lintRelease
```

The signed APK is `app/build/outputs/apk/release/app-release.apk`. Without the environment variable, release builds remain unsigned. The Gradle configuration rejects signing files or keystores inside the checkout; `.gitignore` also excludes common key and credential filenames. Keys and passwords stay on the local machine, and the GitHub workflow uses debug signing only. Back up the private signing files securely and reuse the same key for app updates. A release signed with a different certificate cannot replace an installed debug APK.

## Native interface

The reference's original wallpaper, logo, 16 distro SVGs, pinned Lucide icons, release manifest, colors and gradients are bundled. Cards use the original 26 dp radius, 32 dp hero, 24 dp metric cards, rose accents, layered scrims and blurred/saturated wallpaper. `Color.kt` and `Theme.kt` contain the extracted light/dark tokens; `docs/reference/design.css` preserves their source. Android's system sans font follows the reference's Roboto fallback; Apple SF fonts are not redistributed. Terminal text uses bundled JetBrains Mono with ligatures.

Distros, Sizes, Quickstart, Pipeline and Manifest remain accessible from the header menu. Native Containers, Terminal and Settings are added to the bottom navigation. Wallpaper selection uses the system document picker with persisted URI permission; downloads use app-private storage, so broad storage permissions are unnecessary. English/Indonesian UI, accent choices and terminal preferences persist across restarts.

The reference snapshot contains 19 distributions and no Artix release. Catalog synchronization accepts new entries from the release manifest rather than inventing download URLs or checksums.

## Downloads and installation

1. **Get** downloads a release archive with byte counts, speed and ETA. Manage pause/resume/cancel in Containers.
2. Each resumed request validates `Content-Range`; `If-Range` carries the saved ETag. A server returning 200 restarts the partial file. SHA-256 must match the manifest before the archive is renamed to its ready path.
3. **Install rootfs** verifies the checksum again and scans the complete tar entry graph before running a privileged tar extraction. Gzip, XZ and Zstandard decompress inside the app. Absolute member paths, traversal, special devices, duplicate file overwrites, unsafe hardlinks and writes through symlink ancestors are rejected.
4. Extract into a staging directory on `/data`; preserve numeric ownership and modes, then atomically rename to `/data/local/linux_rootfs/<distro>`. Existing containers are never overwritten.

Root is requested via `su` and rechecked while the activity is visible. Magisk/KernelSU mount-master mode is used when advertised. The device must provide working `mount`, `umount`, `chroot` and `tar` applets through its system tools or Magisk BusyBox. Mount propagation uses `mount -o private none <target>`, which works with Android Toybox without reading `/etc/fstab`. Mount-table queries use shell builtins, so `awk` is unnecessary. SELinux stays enabled; device policies can reject a root operation, and the actual error is surfaced in the UI.

## Sessions and mounts

The first session mounts `/proc`, `/sys`, `/dev`, `/dev/pts`, `/sdcard` and `/data/local/tmp`. The latter is also bound to `/tmp` for display sockets. Bind mounts are made private and recorded in an ownership ledger. Sessions share a per-container lease; the last session attempts reverse-order unmount. Busy mounts or other processes rooted in the container prevent unmounting. The Containers screen offers an explicit retry; there is no lazy or forced unmount.

A foreground service keeps user-started operations and sessions alive across navigation, rotation and backgrounding. Android force-stop or process termination cannot guarantee shell cleanup. Reopen the app to inspect persisted containers/mounts, stop remaining processes using your root manager, then retry Unmount. Interrupted installation staging directories and lock files are retained if the process is killed; inspect and remove an abandoned `.install-<id>*` directory only after confirming no extraction process remains.

The terminal uses Termux's maintained ANSI/VT parser and Canvas renderer, with 16/256/24-bit colors, styles, alternate screen, UTF-8, wide/combining characters, bracketed paste, OSC titles, scrollback, selection handles, IME and hardware keys. JNI opens `/dev/ptmx`, creates a controlling terminal, forks/execs `su -c …`, forwards output and resizes via `TIOCSWINSZ`. Each tab has its own PTY. Long-press selects text, pinch changes font size, and the extra-keys strip exposes Esc/Tab/Ctrl/Alt/arrows and punctuation. **Android shell · app UID** is a genuine local diagnostic session available without root.

## Phosh / Wayland

Install `phoc`, `phosh`/`phosh-session` and a working D-Bus session inside a compatible distro first. Core rootfs releases do not contain a desktop.

- **X11:** install/start Termux:X11 separately, exposing its `:0` socket under `/data/local/tmp/.X11-unix`. Configure the bridge's own access control. Launch Phosh with `WLR_BACKENDS=x11`, `DISPLAY=:0` and optionally `WLR_RENDERER=pixman` / `WLR_NO_HARDWARE_CURSORS=1` for Mali compatibility.
- **Wayland:** run a parent Wayland compositor and share its socket in the selected runtime directory, then use `WLR_BACKENDS=wayland` and `WAYLAND_DISPLAY=wayland-0`.

The app validates the parent socket and runs `dbus-run-session phoc -E phosh-session` in a PTY, falling back to the `phosh` executable when `phosh-session` is absent. Server setup, socket permissions and distro package compatibility remain device-specific. A compositor is not bundled into this APK.

## Verification

Unit tests exercise malicious archive graphs, digest failures, interrupted/resumed download semantics, mount-table queries, command quoting and GUI parameter validation. The vendored emulator's upstream regression suite covers ANSI parsing and screen-buffer behavior. Android tests load and draw every vector with the framework parser. The rooted CI emulator also executes the production mount/unmount scripts twice, checks mount reuse and verifies that the host `/dev` and `/dev/pts` mount identities remain intact. See `docs/VALIDATION.md` for executed checks and device validation requirements.

## Licenses

See `LICENSE.md` and `third_party/NOTICE.md`. Upstream source notices and font/icon licenses are included. The web artwork's ownership remains unchanged.

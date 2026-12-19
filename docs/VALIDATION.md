# Validation

Local verification on 2026-12-19:

- Debug app and Android test APK compiled for API 35 with minimum API 26.
- 19 application unit tests and 147 upstream terminal regression tests passed; no failures or skipped tests.
- Five SVG conversion tests passed. A browser comparison of the 16 distro vectors and 29 Lucide vectors found identical geometry apart from circle rasterization differences of at most 7/255 per color channel at 256 pixels. Framework drawable inflation and drawing are also checked on Android.
- Android lint passed with zero errors. Warnings include retained upstream APIs, resource recommendations and the platform blur compatibility path.
- Alpine and BusyBox archives from the bundled release matched their SHA-256 values; their tar entry graphs contained no special-device members or writes through symlink ancestors.
- ARM64 native libraries have load-segment alignment of at least 16 KB. The x86_64 Zstandard library uses 4 KB segments; this ABI is intended for conventional emulator testing.
- Both jobs passed in [run 50443184530](https://github.com/nopvi/MikasaLinuxVX/actions/runs/50443184530). All four Android 35 instrumentation tests passed: native PTY execution and OSC title parsing across screen changes, catalog filtering, Zstandard decoding and framework vector inflation/drawing. The app crash log was empty.
- The production mount scripts passed on the same rooted Android 35 emulator: mount all seven targets, acquire again without stacking mounts, unmount in reverse order and preserve host `/dev` and `/dev/pts` mount identities (`MOUNT_LIFECYCLE_OK`).
- The local Android 35 emulator could not start in this host environment (no KVM; the software fallback failed while initializing the modem). The workflow's `device-check` job uses a KVM-backed Android 35 emulator to exercise native navigation, PTY execution/OSC title handling and Zstandard decoding, and publishes screenshots plus instrumentation output.

The bundled artwork and extracted CSS were inspected against a browser rendering at a 360 dp mobile viewport. Pixel-perfect parity across Android devices is not established. Rooted ARM64 mount/chroot and real Wayland/Phosh sessions still require device acceptance checks below.

Device acceptance checks:

- Android 26 and 35: cold launch, permission denial, dark/light theme, system font scaling, rotation, wallpaper persistence and offline catalog.
- Compare the original web page and native screen at equal viewport width, density and font scale. Verify the wallpaper crop, gradients, font metrics, card radii, shadows and icon shapes.
- Root grant/deny/revoke: no ANR, useful error, restored root status when the app resumes.
- Download interruption, pause/resume, process restart, cancelled partial removal, storage exhaustion and checksum mismatch.
- Install gzip/XZ/Zstandard on ARM64. Verify ownership, permissions, symlinks and shell startup. Confirm the host `/dev` mount tree remains unchanged.
- Open two chroot tabs; close the first and ensure the second keeps its mounts. Exit the last, confirm reverse unmount. Keep a background daemon alive and confirm busy mounts are reported rather than forced.
- Run shell, vim/top, UTF-8/combining text, 256-color and 24-bit samples, resize, scroll, select/copy, bracketed paste, Ctrl+C, Alt keys, hardware keyboard and IME input.
- Start a real parent Wayland server or Termux:X11 socket, then launch Phosh. Test both GPU rendering and the pixman fallback on Mali.
- Force-stop while a container runs; reopen, inspect ledger/mount recovery, and verify no unrelated mount or process is modified.

# Third-party code and artwork

- `terminal-emulator/src` and `terminal-view/src`: Termux, revision `e2b18af452cd4a67e349e85a2de74b226613717b`, https://github.com/termux/termux-app. Upstream license statement is in `termux-LICENSE.md`; original Apache 2.0 notices are retained in source. Local changes enable font ligatures, transparent idle Canvas, smooth cursor blinking, 16 KB PTY library alignment, and public ParcelFileDescriptor APIs for Android 35. JNI provides a real controlling PTY and resize notifications.
- Distro SVGs, Mikasa logo, wallpaper, release snapshot and CSS: https://nopvi.github.io/rootfs/. Source fingerprint and extracted tokens are in `docs/reference/`. Distro names and logos belong to their respective projects; artwork rights remain with the original owners.
- Lucide 0.460.0: https://lucide.dev, ISC license in `Lucide-LICENSE`. Paths converted to Android Vector Drawable without changing geometry.
- JetBrains Mono: https://github.com/JetBrains/JetBrainsMono, SIL Open Font License in `JetBrainsMono-OFL.txt`.
- Commons Compress (Apache 2.0), XZ for Java (public domain), zstd-jni (BSD 2-Clause), OkHttp (Apache 2.0), AndroidX (Apache 2.0) and Kotlin (Apache 2.0) are resolved through Maven Central / Google Maven.

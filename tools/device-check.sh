#!/usr/bin/env bash
set -euo pipefail
mkdir -p device-results
variant=${MIKASA_VARIANT:-standard}
case "$variant" in standard|fdroid) ;; *) exit 2 ;; esac
adb shell wm size 540x960
adb shell wm density 240
adb shell input keyevent 82
adb install -r "device-apks/app/app-$variant-debug.apk"
adb install -r "device-apks/test/app-$variant-debug-androidTest.apk"
adb shell pm grant dev.nopvi.mikasa android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am instrument -w -r dev.nopvi.mikasa.test/androidx.test.runner.AndroidJUnitRunner | tee device-results/instrumentation.txt
adb logcat -d > device-results/logcat.txt
adb logcat -d -s AndroidRuntime:E > device-results/crashes.txt
adb pull /sdcard/Android/data/dev.nopvi.mikasa/files/screenshots device-results/screenshots || true
adb root
adb wait-for-device
adb shell sh /sdcard/Android/data/dev.nopvi.mikasa/files/mount-check.sh | tee device-results/mount-lifecycle.txt
grep -q '^MOUNT_LIFECYCLE_OK' device-results/mount-lifecycle.txt
grep -qE '^OK \([0-9]+ tests?\)' device-results/instrumentation.txt

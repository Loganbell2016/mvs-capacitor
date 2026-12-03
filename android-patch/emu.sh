#!/bin/bash
# Test run: builds a debug copy of the Android app, opens it in an Android emulator and takes screenshots.
OUT=$CM_BUILD_DIR/out
mkdir -p $OUT
bash android-patch/prepare.sh > $OUT/prepare.txt 2>&1 || { echo PREPARE FAILED; tail -60 $OUT/prepare.txt; }
cd android && ./gradlew assembleDebug > $OUT/gradle.txt 2>&1; echo "gradle exit $?"; grep -E "error|FAIL|BUILD" $OUT/gradle.txt | head -40; cd ..
APK=android/app/build/outputs/apk/debug/app-debug.apk
ls -la $APK || exit 0

EMU=$ANDROID_HOME/emulator/emulator
[ -x "$EMU" ] || EMU=$(which emulator)
echo "AVDs: $($EMU -list-avds | tr '\n' ' ')"
AVD=$($EMU -list-avds | head -1)
$EMU -avd "$AVD" -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > $OUT/emu.txt 2>&1 &
adb wait-for-device
for i in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 4; done
adb shell settings put global window_animation_scale 0
adb shell input keyevent 82
adb install -r $APK
SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); W=${SIZE%x*}; H=${SIZE#*x}
echo "screen $W x $H"
adb logcat -c
adb shell am start -n com.munfordvillesports.app/.MainActivity
sleep 30; adb exec-out screencap -p > $OUT/a1-launch.png
sleep 20; adb exec-out screencap -p > $OUT/a2-launch-later.png
# Tap the middle bottom tab (Team Chat), then the last one (Me).
adb shell input tap $((W/2)) $((H - H*95/1000)); sleep 12; adb exec-out screencap -p > $OUT/a3-tab-middle.png
adb shell input tap $((W*9/10)) $((H - H*95/1000)); sleep 12; adb exec-out screencap -p > $OUT/a4-tab-last.png
adb shell input keyevent 4; sleep 8; adb exec-out screencap -p > $OUT/a5-back.png
adb logcat -d | grep -iE "chromium|AndroidRuntime|FATAL|munfordville" | tail -120 > $OUT/logcat.txt
echo "--- logcat"; grep -iE "FATAL|Exception|Uncaught" $OUT/logcat.txt | head -30
ls -la $OUT
exit 0

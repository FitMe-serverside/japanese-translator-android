#!/usr/bin/env bash
# Takes store screenshots on the CI emulator using the debug-only "demo" extra.
set -e
PKG=com.japanese.translator.voice.camera.interpreter
adb install -r test-debug.apk
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher || true
sleep 20
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
mkdir -p shots
n=0
while IFS= read -r line; do
  [ -z "$line" ] && continue
  n=$((n+1))
  b=$(printf '%s' "$line" | base64 -w0)
  adb shell am force-stop $PKG < /dev/null
  adb shell am start -n $PKG/com.goodmakers.jptranslator.MainActivity --es demo "$b" < /dev/null
  sleep 8
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS < /dev/null || true
  sleep 2
  adb exec-out screencap -p < /dev/null > shots/s$n.png
done < demo/scenes.jsonl
ls -la shots

#!/usr/bin/env bash
# Intended for a disposable Android emulator only. Never clear an installed user's data.
set -euo pipefail
apk=${1:?supply APK}
id=${2:?supply application ID}
count=${3:-10}
mkdir -p device-results
adb wait-for-device
until [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; do sleep 2; done
adb install -r -t "$apk"
adb shell input keyevent 82
adb shell pm grant "$id" android.permission.POST_NOTIFICATIONS
for n in $(seq 1 "$count"); do
    adb shell am force-stop "$id"
    adb logcat -c
    adb shell am start -W -n "$id/com.euthopiar.MainActivity" | tee "device-results/start-$n.txt"
    sleep 8
    adb logcat -d -b crash >"device-results/crash-$n.txt"
    adb logcat -d -s ActivityManager:E >"device-results/system-$n.txt"
    adb exec-out screencap -p >"device-results/start-$n.png"
    grep -q 'Status: ok' "device-results/start-$n.txt"
    if grep -Fq "Process: $id," "device-results/crash-$n.txt" ||
       grep -Fq "ANR in $id" "device-results/system-$n.txt"; then exit 1; fi
    adb shell pidof "$id"
    adb shell dumpsys window |grep 'mCurrentFocus'|grep -F "$id/"
done

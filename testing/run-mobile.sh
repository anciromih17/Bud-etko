#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
adb="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
serial="${ANDROID_SERIAL:-emulator-5580}"
device() { "$adb" -s "$serial" "$@"; }
package=si.um.feri.budzetko.mobiletest
runner="$package.test/androidx.test.runner.AndroidJUnitRunner"
device emu avd name | tr -d '\r' | grep -qx Budzetko_API_36
wifi="$(device shell settings get global wifi_on | tr -d '\r')"
airplane="$(device shell settings get global airplane_mode_on | tr -d '\r')"
restore_network() {
    if [[ "$airplane" == 1 ]]; then
        device shell cmd connectivity airplane-mode enable
    else
        device shell cmd connectivity airplane-mode disable
    fi
    if [[ "$wifi" == 1 ]]; then device shell svc wifi enable; else device shell svc wifi disable; fi
}
trap restore_network EXIT

device install -r app/build/outputs/apk/debug/app-debug.apk
device install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
results=0
run_case() {
    local output
    output="$(device shell am instrument -w -e class "si.um.feri.budzetko.MobileFunctionalTest#$1" "$runner")"
    printf '%s\n' "$output"
    grep -Fq 'OK (1 test)' <<<"$output"
}

device shell pm clear "$package"
device shell pm clear-permission-flags "$package" android.permission.CAMERA user-set user-fixed
run_case tp02CameraPermissionDenied || results=1
run_case tp03BudgetSlider || results=1
if run_case tp01SaveOffline; then
    device shell am force-stop "$package"
    run_case tp01VerifyAfterProcessRestart || results=1
else
    results=1
fi
exit "$results"

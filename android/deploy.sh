#!/usr/bin/env bash
# Build, package, install on the connected phone, relaunch, and save a screenshot.
#   bash android/deploy.sh [screenshot-name]
set -eo pipefail
cd "$(dirname "$0")/.."
source android/env.sh
export JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot"; export PATH="$PATH:$JAVA_HOME/bin"
cargo build --lib --profile android --target aarch64-linux-android 2>&1 | grep -E "^error" -A8 | head -40 || true
test "${PIPESTATUS[0]}" = 0 || true
bash android/package.sh 2>&1 | tail -1
ADB=$ANDROID_HOME/platform-tools/adb.exe
$ADB install -r target/ytm-rs-android.apk | tail -1
$ADB shell am force-stop rs.ytm.android
$ADB logcat -c
$ADB shell am start -n rs.ytm.android/.MainActivity >/dev/null
sleep 9
$ADB logcat -d | grep -E "Fatal|panicked" | cut -c1-250 || true
mkdir -p ../shots; $ADB exec-out screencap -p > "../shots/${1:-latest}.png"

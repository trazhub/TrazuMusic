#!/usr/bin/env bash
# Builds the APK from the library cargo made:  source android/env.sh && bash android/package.sh
# Output: target/ytm-rs-android.apk (signed with a debug key, fine for installing on your own phone).
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION=$(grep -m1 "^version" Cargo.toml | cut -d\" -f2)
VERSION_CODE=${VERSION_CODE:-2}   # raise this with every release: Android only updates to a higher number
SDK=/c/Users/Garv/Android/Sdk
BT=$SDK/build-tools/34.0.0
OUT=target/apk
rm -rf "$OUT"; mkdir -p "$OUT/lib/arm64-v8a"
cp target/aarch64-linux-android/android/libytm_rs.so "$OUT/lib/arm64-v8a/"
# C++ runtime, if the library asks for it (openh264).
NDK_LIBCXX=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/windows-x86_64/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so
cp "$NDK_LIBCXX" "$OUT/lib/arm64-v8a/"
RES_ARGS=()
if [ -d android/res ]; then
  "$BT/aapt2.exe" compile --dir android/res -o "$OUT/res.zip"
  RES_ARGS=(-R "$OUT/res.zip")
fi
"$BT/aapt2.exe" link -o "$OUT/base.apk" -I "$SDK/platforms/android-34/android.jar" --manifest android/AndroidManifest.xml --version-name "$VERSION" --version-code "$VERSION_CODE" --min-sdk-version 26 --target-sdk-version 34 "${RES_ARGS[@]}"
(cd "$OUT" && jar uf base.apk lib)
# Java side (WebView sign-in): compile, dex, add to the APK.
AJ="$SDK/platforms/android-34/android.jar"
mkdir -p "$OUT/jclasses" "$OUT/dex"
javac --release 8 -g:none -Xlint:-options -cp "$AJ" -d "$OUT/jclasses" android/java/rs/ytm/android/*.java
"$BT/d8.bat" --lib "$AJ" --min-api 26 --output "$OUT/dex" $(find "$OUT/jclasses" -name '*.class')
(cd "$OUT/dex" && jar uf ../base.apk classes.dex)
"$BT/zipalign.exe" -f -p 4 "$OUT/base.apk" "$OUT/aligned.apk"
KS=$HOME/.android/debug.keystore
if [ ! -f "$KS" ]; then
  mkdir -p "$HOME/.android"
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi
"$BT/apksigner.bat" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out target/ytm-rs-android.apk "$OUT/aligned.apk"
echo "built target/ytm-rs-android.apk"

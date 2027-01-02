#!/usr/bin/env bash
# Standalone test-only APK; never modifies or requests permissions for BallerWorks.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
out="${1:?output directory required}"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Android SDK required}}"
jar="$(find "$sdk/platforms" -name android.jar | sort -V | tail -n1)"
bt="$(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n1)"
test -f "$jar"
test -x "$bt/d8"
mkdir -p "$out/classes" "$out/dex"
javac --release 8 -cp "$jar" -d "$out/classes" "$here/SeedInstrumentation.java"
"$bt/d8" --min-api 29 --lib "$jar" --output "$out/dex" $(find "$out/classes" -name '*.class')
"$bt/aapt" package -f -M "$here/AndroidManifest.xml" -I "$jar" -F "$out/unsigned.apk"
(cd "$out/dex" && zip -q -j "$out/unsigned.apk" classes.dex)
keytool -genkeypair -keystore "$out/fixture.jks" -storepass android -keypass android \
    -alias fixture -keyalg RSA -keysize 2048 -validity 1 -dname CN=CI-Media-Fixture >/dev/null 2>&1
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
"$bt/apksigner" sign --ks "$out/fixture.jks" --ks-pass pass:android --key-pass pass:android \
    --out "$out/media-fixture.apk" "$out/aligned.apk"
"$bt/apksigner" verify "$out/media-fixture.apk"

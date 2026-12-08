#!/usr/bin/env bash
# Build manual APK BallerWorks v4.20 (mengikuti alur v4.18).
# Jalankan dari direktori ballerworks-android.
set -euo pipefail
PROJ="$(cd "$(dirname "$0")/../.." && pwd)"
JDK="$HOME/workspace/tools/jdk17"
SDK="$HOME/workspace/tools/android-sdk"
BT="$SDK/build-tools/34.0.0"
export PATH="$JDK/bin:$PATH"
cd "$PROJ"

rm -rf build/manual/compiled build/manual/dex build/manual/gen build/manual/classes \
       build/manual/unsigned.apk build/manual/aligned.apk build/manual/BallerWorks.apk \
       build/manual/BallerWorks.apk.idsig build/manual/res.zip
mkdir -p build/manual/compiled build/manual/dex build/manual/gen build/manual/classes

echo "== 1. aapt2 compile =="
"$BT/aapt2" compile --dir app/src/main/res -o build/manual/res.zip

echo "== 2. aapt2 link =="
"$BT/aapt2" link -o build/manual/unsigned.apk \
  --manifest app/src/main/AndroidManifest.xml \
  -I "$SDK/platforms/android-34/android.jar" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --auto-add-overlay \
  --java build/manual/gen \
  -A app/src/main/assets \
  -R build/manual/res.zip

echo "== 3. javac =="
"$JDK/bin/javac" -encoding UTF-8 -source 17 -target 17 -nowarn \
  -cp "$SDK/platforms/android-34/android.jar" \
  -d build/manual/classes \
  -sourcepath build/manual/gen \
  $(find app/src/main/java -name "*.java") $(find build/manual/gen -name "*.java")

echo "== 4. d8 =="
"$BT/d8" --output build/manual/dex $(find build/manual/classes -name "*.class")

echo "== 5. classes.dex ke APK =="
(cd build/manual/dex && zip -j ../unsigned.apk classes.dex)

echo "== 6. zipalign =="
"$BT/zipalign" -f -p 4 build/manual/unsigned.apk build/manual/aligned.apk

echo "== 7. apksigner =="
"$BT/apksigner" sign \
  --ks /home/hatch/workspace/tools/ballerworks-release.keystore \
  --ks-pass file:/home/hatch/workspace/tools/.ballerworks-release-pass \
  --ks-key-alias ballerworks \
  --out build/manual/BallerWorks.apk build/manual/aligned.apk

echo "== 8. verify =="
"$BT/apksigner" verify -v build/manual/BallerWorks.apk
BADGING="$("$BT/aapt2" dump badging build/manual/BallerWorks.apk)"
echo "$BADGING" | grep -E "package:|application-label"
echo "$BADGING" | grep -q "versionCode='45' versionName='4.20'" || { echo "ASSERT GAGAL: badging bukan 45/4.20"; exit 1; }
echo "ASSERT OK: versionCode 45 / versionName 4.20"
sha256sum build/manual/BallerWorks.apk
echo "BUILD OK: build/manual/BallerWorks.apk"

#!/usr/bin/env bash
# Builds Headset Mic without Gradle: aapt2 + javac + d8 + apksigner.
# Usage: ./build.sh
#   KEYSTORE=/path/key.jks KEYSTORE_PASS=secret KEY_ALIAS=k ./build.sh   (release signing)
# Without KEYSTORE, a throwaway key is generated (fine for testing, not for updates).
set -euo pipefail
cd "$(dirname "$0")"

BUILD_TOOLS_VER=37.0.0
BUILD_TOOLS_ZIP=build-tools_r37_linux.zip
PLATFORM=android-37.0
PLATFORM_ZIP=platform-37.0_r02.zip

SDK="${SDK_DIR:-$PWD/.sdk}"
BT="$SDK/build-tools/$BUILD_TOOLS_VER"
AJ="$SDK/platforms/$PLATFORM/android.jar"

if [ ! -x "$BT/aapt2" ]; then
  mkdir -p "$SDK/build-tools" && tmp=$(mktemp -d)
  curl -fsSL -o "$tmp/bt.zip" "https://dl.google.com/android/repository/$BUILD_TOOLS_ZIP"
  unzip -q "$tmp/bt.zip" -d "$tmp" && mv "$tmp"/android-* "$BT" && rm -rf "$tmp"
fi
if [ ! -f "$AJ" ]; then
  mkdir -p "$SDK/platforms" && tmp=$(mktemp -d)
  curl -fsSL -o "$tmp/pf.zip" "https://dl.google.com/android/repository/$PLATFORM_ZIP"
  unzip -q "$tmp/pf.zip" -d "$tmp" && mv "$tmp"/android-* "$SDK/platforms/$PLATFORM" && rm -rf "$tmp"
fi

OUT=build
rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/dex"

"$BT/aapt2" link --manifest app/AndroidManifest.xml -I "$AJ" -o "$OUT/base.apk"
javac -nowarn --release 8 -Xlint:-options -classpath "$AJ" -d "$OUT/classes" $(find app/src -name '*.java')
"$BT/d8" --min-api 31 --lib "$AJ" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

if [ -z "${KEYSTORE:-}" ]; then
  echo "No KEYSTORE given: signing with a throwaway test key."
  KEYSTORE="$OUT/test.jks"; KEYSTORE_PASS=testtest; KEY_ALIAS=k
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
    -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Headset Mic test" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KEYSTORE_PASS" --ks-key-alias "${KEY_ALIAS:-k}" \
  --out "$OUT/HeadsetMic.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$OUT/HeadsetMic.apk"
echo "Built $OUT/HeadsetMic.apk"

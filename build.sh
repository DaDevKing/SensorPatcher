#!/usr/bin/env bash
# Lightweight Termux Android build: aapt2 -> ecj/javac -> d8/dx -> zip -> zipalign -> apksigner
set -euo pipefail
cd "$(dirname "$0")"

PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
MIN_SDK=24
TARGET_SDK=28
OUT=build
KS="$HOME/.studio/debug.keystore"

step() { echo "==> $*"; }
die()  { echo "ERROR: $*" >&2; exit 1; }

ANDROID_JAR="${ANDROID_JAR:-}"
if [ -z "$ANDROID_JAR" ]; then
  for c in "$HOME/.studio/android.jar" "$PREFIX/share/android/android.jar" \
           "$PREFIX/share/aapt/android.jar" "$HOME"/android-sdk/platforms/android-*/android.jar; do
    if [ -f "$c" ]; then ANDROID_JAR="$c"; break; fi
  done
fi
[ -f "$ANDROID_JAR" ] || die "android.jar not found (run setup.sh or set ANDROID_JAR)"

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

step "aapt2 compile + link"
LINK_RES=()
if [ -d res ] && [ -n "$(ls -A res 2>/dev/null)" ]; then
  aapt2 compile --dir res -o "$OUT/res.zip"
  LINK_RES=("$OUT/res.zip")
fi
ASSET_ARGS=()
if [ -d assets ]; then ASSET_ARGS=(-A assets); fi
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml --java "$OUT/gen" \
  --min-sdk-version "$MIN_SDK" --target-sdk-version "$TARGET_SDK" \
  --version-code 1 --version-name 1.0 --auto-add-overlay \
  "${ASSET_ARGS[@]}" -o "$OUT/base.apk" "${LINK_RES[@]}"

step "compile java"
find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
[ -s "$OUT/sources.txt" ] || die "no Java sources found in src/"
if command -v javac >/dev/null 2>&1; then
  javac -source 8 -target 8 -nowarn -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" \
      -d "$OUT/classes" $(cat "$OUT/sources.txt")
elif command -v ecj >/dev/null 2>&1; then
  ecj -nowarn -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" \
      -d "$OUT/classes" $(cat "$OUT/sources.txt")
else
  echo "No Java compiler found" >&2; exit 1
fi

step "dex"
CLASSES="$(find "$OUT/classes" -name '*.class')"
[ -n "$CLASSES" ] || die "no classes were compiled"
if command -v d8 >/dev/null 2>&1; then
  d8 --release --min-api "$MIN_SDK" --lib "$ANDROID_JAR" --output "$OUT/dex" $CLASSES
else
  dx --dex --min-sdk-version="$MIN_SDK" --output="$OUT/dex/classes.dex" "$OUT/classes"
fi
[ -f "$OUT/dex/classes.dex" ] || die "dex step produced no classes.dex"

step "package"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
( cd "$OUT/dex" && zip -q -j ../unsigned.apk classes.dex )
if command -v zipalign >/dev/null 2>&1; then
  zipalign -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
else
  cp "$OUT/unsigned.apk" "$OUT/aligned.apk"
fi

step "sign"
mkdir -p "$(dirname "$KS")"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null
fi
apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/app-debug.apk" "$OUT/aligned.apk"
rm -f "$OUT/app-debug.apk.idsig"

APK="$OUT/app-debug.apk"
DEST_DIR="/sdcard/Download/SensorPatcher"
DEST="$DEST_DIR/controller-bridge-debug.apk"
FALLBACK_DIR="$HOME/storage/downloads/SensorPatcher"
FALLBACK="$FALLBACK_DIR/controller-bridge-debug.apk"

step "copy apk to Downloads"
COPIED=""
if mkdir -p "$DEST_DIR" 2>/dev/null && cp -f "$APK" "$DEST" 2>/dev/null; then
  COPIED="$DEST"
elif mkdir -p "$FALLBACK_DIR" 2>/dev/null && cp -f "$APK" "$FALLBACK" 2>/dev/null; then
  COPIED="$FALLBACK"
else
  echo "WARN: Could not copy APK to Downloads. If storage is not set up, run: termux-setup-storage" >&2
  echo "WARN: Tried: $DEST and $FALLBACK" >&2
fi

step "done: $APK"
if [ -n "$COPIED" ]; then
  echo "COPIED: $COPIED"
fi
echo "LOGCAT: adb logcat -c && adb logcat AndroidRuntime:E MainActivity:D *:S"

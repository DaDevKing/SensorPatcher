#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
ANDROID_JAR="${ANDROID_JAR:-$HOME/.studio/android.jar}"
OUT=build/test
rm -rf "$OUT"
mkdir -p "$OUT/classes"
find src tests -name '*.java' > "$OUT/sources.txt"
if command -v ecj >/dev/null 2>&1; then
  ecj -nowarn -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" -d "$OUT/classes" $(cat "$OUT/sources.txt")
elif command -v javac >/dev/null 2>&1; then
  javac -source 8 -target 8 -nowarn -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" -d "$OUT/classes" $(cat "$OUT/sources.txt")
else
  echo "No java compiler found" >&2; exit 1
fi
CLASSES=$(find "$OUT/classes" -name '*.class')
if command -v d8 >/dev/null 2>&1; then
  rm -f "$OUT/classes.dex"
  d8 --release --min-api 24 --lib "$ANDROID_JAR" --output "$OUT" $CLASSES
else
  rm -f "$OUT/classes.dex"
  dx --dex --min-sdk-version=24 --output="$OUT/classes.dex" "$OUT/classes"
fi
[ -f "$OUT/classes.dex" ] || { echo "classes.dex not produced" >&2; exit 1; }
chmod 444 "$OUT/classes.dex"
dalvikvm -cp "$OUT/classes.dex" com.studio.controllerbridge.TestRunner

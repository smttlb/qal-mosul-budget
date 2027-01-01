#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
BUILD_DIR="$ROOT_DIR/build"
SDK_DIR="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK_DIR/build-tools/35.0.0"
PLATFORM_JAR="$SDK_DIR/platforms/android-35/android.jar"

AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/compiled" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$BUILD_DIR/out"

echo "[1/6] Compiling Android resources with aapt2..."
"$AAPT2" compile --dir "$ANDROID_DIR/res" -o "$BUILD_DIR/compiled/resources.zip"

echo "[2/6] Linking APK base & generating R.java..."
"$AAPT2" link \
  -I "$PLATFORM_JAR" \
  --manifest "$ANDROID_DIR/AndroidManifest.xml" \
  -A "$ANDROID_DIR/assets" \
  --java "$BUILD_DIR/gen" \
  -o "$BUILD_DIR/unaligned.apk" \
  "$BUILD_DIR/compiled/resources.zip"

echo "[3/6] Compiling Java sources..."
javac --release 11 \
  -cp "$PLATFORM_JAR" \
  -d "$BUILD_DIR/classes" \
  "$BUILD_DIR/gen/com/qal/mosulbudget/R.java" \
  "$ANDROID_DIR/src/com/qal/mosulbudget/QalFileProvider.java" \
  "$ANDROID_DIR/src/com/qal/mosulbudget/QalWidgetProvider.java" \
  "$ANDROID_DIR/src/com/qal/mosulbudget/MainActivity.java"

echo "[4/6] Converting bytecode to DEX with d8..."
CLASS_FILES=$(find "$BUILD_DIR/classes" -name "*.class")
"$D8" --min-api 24 --lib "$PLATFORM_JAR" --output "$BUILD_DIR/dex" $CLASS_FILES

echo "[5/6] Packaging classes.dex & aligning APK..."
(cd "$BUILD_DIR/dex" && zip -q "$BUILD_DIR/unaligned.apk" classes.dex)
"$ZIPALIGN" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk"

echo "[6/6] Signing APK..."
KEYSTORE_DIR="${QAL_KEYSTORE_DIR:-$HOME/.qal-keystore}"
mkdir -p "$KEYSTORE_DIR"
KEYSTORE="$KEYSTORE_DIR/qal-release.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -alias qal_key \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass qalmosul2026 -keypass qalmosul2026 \
    -dname "CN=Jaibi Mosul Budget, OU=Mobile, O=Jaibi, L=Mosul, S=Nineveh, C=IQ" >/dev/null 2>&1
fi

OUT_APK="$BUILD_DIR/out/Jaibi-v5.3.apk"
"$APKSIGNER" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias qal_key \
  --ks-pass pass:qalmosul2026 \
  --key-pass pass:qalmosul2026 \
  --out "$OUT_APK" \
  "$BUILD_DIR/aligned.apk"

"$APKSIGNER" verify --verbose "$OUT_APK" | head -n 5
ls -lh "$OUT_APK"
echo "APK built successfully: $OUT_APK"

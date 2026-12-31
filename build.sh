#!/usr/bin/env bash
# Compila Sudoku.apk usando directamente las herramientas del Android SDK (sin Gradle).
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-/opt/android-sdk}"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
OUT=build

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "==> Iconos"
python3 make_icons.py

echo "==> Recursos (aapt2)"
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$PLATFORM" --manifest AndroidManifest.xml \
    --min-sdk-version 21 --target-sdk-version 35 \
    --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"

echo "==> Java (javac)"
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$PLATFORM" -d "$OUT/classes" \
    $(find src "$OUT/gen" -name '*.java')

echo "==> DEX (d8)"
"$BT/d8" --release --min-api 21 --lib "$PLATFORM" --output "$OUT/dex" \
    $(find "$OUT/classes" -name '*.class')

echo "==> Empaquetado"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "==> Firma"
if [ ! -f sudoku.keystore ]; then
    keytool -genkeypair -keystore sudoku.keystore -storepass sudoku123 -keypass sudoku123 \
        -alias sudoku -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Sudoku, O=Antigravity, C=ES" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks sudoku.keystore --ks-pass pass:sudoku123 --key-pass pass:sudoku123 \
    --ks-key-alias sudoku --out Sudoku.apk "$OUT/aligned.apk"
"$BT/apksigner" verify Sudoku.apk

echo "==> Listo: $(pwd)/Sudoku.apk ($(du -h Sudoku.apk | cut -f1))"

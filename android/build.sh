#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Construction de l'APK EKOLAN Collecte sans Gradle ni Android Studio.
# Outils requis (paquets Debian/Ubuntu) :
#   apt-get install aapt android-sdk-build-tools apksigner zipalign \
#                   android-sdk-platform-23 libandroid-23-java
# plus tools/dalvik-dx.jar (compilateur DEX, téléchargé depuis Maven Central).
# ---------------------------------------------------------------------------
set -euo pipefail
cd "$(dirname "$0")"

ANDROID_JAR="${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}"
AAPT2="${AAPT2:-aapt2}"
DX_JAR="${DX_JAR:-tools/dalvik-dx.jar}"
MIN_SDK=23
TARGET_SDK=33
APP_NAME="EKOLAN-Collecte"
VERSION="1.0"
OUT="dist/${APP_NAME}-${VERSION}.apk"
KS="keystore/ekolan.jks"
KS_PASS="${KS_PASS:-ekolan2024}"

if [ ! -f "$DX_JAR" ]; then
  echo "==> Téléchargement du compilateur DEX"
  mkdir -p tools
  curl -sSL -o "$DX_JAR" \
    https://repo1.maven.org/maven2/com/jakewharton/android/repackaged/dalvik-dx/16.0.1/dalvik-dx-16.0.1.jar
fi

echo "==> Nettoyage"
rm -rf build
mkdir -p build/gen build/classes dist keystore

echo "==> 1/7 Compilation des ressources (aapt2 compile)"
"$AAPT2" compile --dir app/res -o build/res.zip

echo "==> 2/7 Édition de liens des ressources + manifeste binaire (aapt2 link)"
"$AAPT2" link \
  -o build/base.apk \
  -I "$ANDROID_JAR" \
  --manifest app/AndroidManifest.xml \
  --java build/gen \
  --min-sdk-version "$MIN_SDK" \
  --target-sdk-version "$TARGET_SDK" \
  build/res.zip

echo "==> 3/7 Compilation Java"
find app/src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 --release 8 -nowarn \
  -classpath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "==> 4/7 Conversion en bytecode DEX"
java -cp "$DX_JAR" com.android.dx.command.Main \
  --dex --min-sdk-version "$MIN_SDK" \
  --output=build/classes.dex build/classes

echo "==> 5/7 Assemblage de l'APK"
cp build/base.apk build/unsigned.apk
( cd build && zip -q -X unsigned.apk classes.dex )

echo "==> 6/7 Alignement (zipalign)"
zipalign -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -f "$KS" ]; then
  echo "==> Génération de la clé de signature (keystore local, non versionné)"
  keytool -genkeypair -v -keystore "$KS" \
    -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -alias ekolan -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=EKOLAN Collecte, O=EKOLAN, OU=SIG, C=CI" >/dev/null
fi

echo "==> 7/7 Signature (apksigner, schémas v1+v2+v3)"
apksigner sign \
  --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
  --ks-key-alias ekolan \
  --out "$OUT" build/aligned.apk

echo
apksigner verify --print-certs "$OUT" | sed -n '1,6p'
echo
ls -l "$OUT"
echo "APK prêt : $OUT"

#!/usr/bin/env bash
# Exécute les tests fonctionnels (Robolectric) sur la JVM.
# Nécessite un build préalable : ./build.sh (pour build/base.apk et build/gen).
set -euo pipefail
cd "$(dirname "$0")"

[ -f build/base.apk ] || { echo "Lancez d'abord ./build.sh"; exit 1; }

ROOT="$(pwd)"
rm -rf test-jvm/src/main/java
mkdir -p test-jvm/src/main/java
cp -r app/src/org test-jvm/src/main/java/
cp -r build/gen/org/ekolan/collecte/R.java test-jvm/src/main/java/org/ekolan/collecte/

cat > test-jvm/src/test/resources/com/android/tools/test_config.properties <<CFG
android_merged_manifest=$ROOT/app/AndroidManifest.xml
android_merged_resources=$ROOT/app/res
android_merged_assets=$ROOT/app/assets
android_custom_package=org.ekolan.collecte
CFG

cd test-jvm
mvn -q -B test

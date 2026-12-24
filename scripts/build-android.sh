#!/usr/bin/env bash
# Genera el APK de Cat2. Uso: scripts/build-android.sh
# Con CAT2_KEYSTORE (+ CAT2_KEYSTORE_PASSWORD, CAT2_KEY_ALIAS, CAT2_KEY_PASSWORD) genera también el APK de release firmado.
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE="./gradlew"; [ -x "$GRADLE" ] && [ -f gradle/wrapper/gradle-wrapper.jar ] || GRADLE="gradle"

python3 scripts/preflight.py android

VERSION="$(sed -n 's/^cat2.versionName=//p' gradle.properties)"
mkdir -p dist/android

echo ">> Pruebas de la lógica común"
$GRADLE :shared:desktopTest :media-engine:desktopTest

echo ">> APK de depuración (instalable, firmado con la clave de depuración)"
$GRADLE :androidApp:assembleDebug
cp androidApp/build/outputs/apk/debug/*.apk "dist/android/Cat2-${VERSION}-debug.apk"

if [ -n "${CAT2_KEYSTORE:-}" ]; then
  echo ">> APK de release firmado"
  $GRADLE :androidApp:assembleRelease
  cp androidApp/build/outputs/apk/release/*.apk "dist/android/Cat2-${VERSION}-release.apk"
fi

( cd dist/android && sha256sum *.apk > SHA256SUMS-android.txt && cat SHA256SUMS-android.txt )
if command -v apksigner >/dev/null; then
  for apk in dist/android/*.apk; do apksigner verify --print-certs "$apk" | head -3; done
fi
echo "Listo: dist/android/"

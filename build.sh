#!/bin/sh
# ============================================================
#  One-button OUYA APK build (Linux / macOS)
#  Needs: JDK 11 or 17 (JAVA_HOME set) + Android SDK (ANDROID_HOME
#  set, or sdk.dir in local.properties) with platform 30 and
#  build-tools 30.0.3 installed.
#  ./build.sh /path/to/export  builds that folder; without a
#  folder: app/src/main/assets/www.
# ============================================================
set -e
if [ -n "$1" ]; then GAME="-Pgame=$(cd "$1" && pwd)"; fi
cd "$(dirname "$0")"

if [ -z "$GAME" ] && [ ! -f "app/src/main/assets/www/index.html" ]; then
    echo "[ERROR] No game found!"
    echo "Paste your RPG Maker MV 'Web browsers' export into:"
    echo "  app/src/main/assets/www/"
    echo "so that index.html sits directly in that folder."
    exit 1
fi

mkdir -p dist
if [ -f "keystore.properties" ]; then
    echo "[INFO] keystore.properties found - building a SIGNED RELEASE APK..."
    ./gradlew assembleRelease ${GAME:+"$GAME"}
    cp app/build/outputs/apk/release/app-release.apk dist/game-release.apk
    echo "[OK] dist/game-release.apk is ready."
else
    echo "[INFO] No keystore.properties - building a DEBUG APK (installs fine on the OUYA)..."
    ./gradlew assembleDebug ${GAME:+"$GAME"}
    cp app/build/outputs/apk/debug/app-debug.apk dist/game-debug.apk
    echo "[OK] dist/game-debug.apk is ready."
fi
echo "Sideload with: adb connect <ouya-ip>:5555 && adb install -r dist/game-*.apk"

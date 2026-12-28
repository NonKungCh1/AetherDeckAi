#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

APK_VERSION="$(sed -n 's/.*versionName[[:space:]]*=[[:space:]]*"\([^"]*\)".*/\1/p' app/build.gradle.kts | head -n 1)"
if [[ -z "$APK_VERSION" ]]; then
  echo "Failed to read versionName from app/build.gradle.kts" >&2
  exit 1
fi

APK_NAME="AetherDeckAi-${APK_VERSION}.apk"
mkdir -p release docs/downloads

echo "=== [1/2] Building Android APK (${APK_NAME}) ==="
./gradlew :app:assembleDebug --no-daemon
cp -f app/build/outputs/apk/debug/app-debug.apk "release/${APK_NAME}"
cp -f "release/${APK_NAME}" "docs/downloads/${APK_NAME}"
APK_SHA="$(sha256sum "release/${APK_NAME}" | awk '{print $1}')"

echo "=== [2/2] Building Windows Desktop EXE ==="
node desktop/build-exe.mjs

EXE_PATH="$(ls -t release/AetherDeckAi-Desktop-*.exe | head -n 1)"
EXE_SHA="$(sha256sum "$EXE_PATH" | awk '{print $1}')"
EXE_ZIP_PATH="$(ls -t docs/downloads/AetherDeckAi-Desktop-*-win-x64.zip | head -n 1)"
EXE_ZIP_SHA="$(sha256sum "$EXE_ZIP_PATH" | awk '{print $1}')"

echo ""
echo "=== ALL BUILDS COMPLETE ==="
echo "APK     : release/${APK_NAME}"
echo "APK SHA : ${APK_SHA}"
echo "EXE     : ${EXE_PATH}"
echo "EXE SHA : ${EXE_SHA}"
echo "EXE ZIP : ${EXE_ZIP_PATH}"
echo "ZIP SHA : ${EXE_ZIP_SHA}"

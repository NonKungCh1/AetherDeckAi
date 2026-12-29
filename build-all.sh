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

echo "=== [2/2] Packaging Desktop Source & Electron EXE ==="
rm -f docs/downloads/AetherDeckAi-Desktop-1.0.2-bata.zip
zip -r docs/downloads/AetherDeckAi-Desktop-1.0.2-bata.zip desktop -x "*/node_modules/*" "*/.cache/*"

if [[ -d "desktop/node_modules/electron-builder" ]]; then
  if [[ "$(uname -s)" == MINGW* || "$(uname -s)" == MSYS* || "$(uname -s)" == CYGWIN* ]] || command -v wine >/dev/null 2>&1; then
    node desktop/build-exe.mjs
  else
    echo "NOTE: Linux host has no Wine installed; push to GitHub Actions (windows-latest) to compile single-file Electron .exe."
  fi
else
  echo "NOTE: Run 'cd desktop && npm install' first (or push to GitHub Actions windows-latest) to build Electron .exe."
fi

echo ""
echo "=== BUILD SUMMARY ==="
echo "APK     : release/${APK_NAME}"
echo "APK SHA : ${APK_SHA}"
echo "SRC ZIP : docs/downloads/AetherDeckAi-Desktop-1.0.2-bata.zip"
if ls release/AetherDeckAi-Desktop-*.exe >/dev/null 2>&1; then
  EXE_PATH="$(ls -t release/AetherDeckAi-Desktop-*.exe | head -n 1)"
  EXE_SHA="$(sha256sum "$EXE_PATH" | awk '{print $1}')"
  echo "EXE     : ${EXE_PATH}"
  echo "EXE SHA : ${EXE_SHA}"
fi

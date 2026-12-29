@echo off
chcp 65001 >nul
title Build AetherDeckAi Desktop 6-Page Setup Installer
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Node.js is not installed. Please install Node.js 20+ from https://nodejs.org/
  pause
  exit /b 1
)

if not exist "node_modules\electron-builder" (
  echo [1/2] Installing Electron and electron-builder dependencies...
  call npm install --no-audit --no-fund
  if errorlevel 1 (
    echo [ERROR] npm install failed. Check your internet connection and try again.
    pause
    exit /b 1
  )
)

set CSC_IDENTITY_AUTO_DISCOVERY=false
set EXTRA_BUILDER_ARGS=

net session >nul 2>&1
if errorlevel 1 (
  echo [INFO] Standard user mode detected - skipping winCodeSign archive so macOS symlinks will not fail.
  echo [INFO] ^(The app window and taskbar icon inside AetherDeckAi still work normally.^)
  set EXTRA_BUILDER_ARGS=-c.win.signAndEditExecutable=false
)

echo [2/2] Building 6-page Setup Installer: AetherDeckAi-Desktop-Setup-1.0.2-bata.exe ...
call npx electron-builder --win nsis --x64 --publish never %EXTRA_BUILDER_ARGS%
if errorlevel 1 (
  echo [ERROR] Setup Installer build failed. See the error output above.
  pause
  exit /b 1
)

echo.
echo [DONE] Your 6-page Setup Installer is ready at:
echo %~dp0..\release\AetherDeckAi-Desktop-Setup-1.0.2-bata.exe
echo.
echo Run AetherDeckAi-Desktop-Setup-1.0.2-bata.exe to see all 6 pages:
echo   1. Select Language (Thai / English)
echo   2. Choose Install Folder
echo   3. Permission / Consent Checkbox
echo   4. Desktop ^& Start Menu Shortcuts
echo   5. Install Progress
echo   6. Finish
echo.
if exist "%~dp0..\release" explorer "%~dp0..\release"
pause

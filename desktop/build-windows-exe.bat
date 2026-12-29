@echo off
chcp 65001 >nul
title Build AetherDeckAi Desktop EXE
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

echo [2/2] Building AetherDeckAi-Desktop-1.0.0-bata.exe ...
set CSC_IDENTITY_AUTO_DISCOVERY=false
call npm run build:exe
if errorlevel 1 (
  echo [ERROR] Build failed. See the error output above.
  pause
  exit /b 1
)

echo.
echo [DONE] Your EXE file is ready at:
echo %~dp0..\release\AetherDeckAi-Desktop-1.0.0-bata.exe
echo.
if exist "%~dp0..\release" explorer "%~dp0..\release"
pause

@echo off
chcp 65001 >nul
title AetherDeckAi Desktop Launcher
set ELECTRON_RUN_AS_NODE=
cd /d "%~dp0"

echo %~dp0 | findstr /I /L /C:"\Temp" /C:"AppData\Local\Temp" >nul
if not errorlevel 1 (
  echo [WARN] Please extract the ZIP file to a normal folder first ^(e.g. D:\AetherDeckAi-Desktop^).
  pause
  exit /b 1
)

where node >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Node.js is not installed. Please install Node.js 20+ from https://nodejs.org/
  pause
  exit /b 1
)

if not exist "node_modules\electron" (
  echo Installing Electron desktop dependencies...
  call npm install --no-audit --no-fund
  if errorlevel 1 (
    echo [ERROR] npm install failed.
    pause
    exit /b 1
  )
)

echo Starting AetherDeckAi Desktop...
call "node_modules\.bin\electron.cmd" .
if errorlevel 1 (
  echo [ERROR] AetherDeckAi Desktop exited with an error. Check %USERPROFILE%\.aetherdeck\startup.log
  pause
)

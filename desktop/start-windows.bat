@echo off
title AetherDeckAi Desktop Launcher
cd /d "%~dp0"
if not exist "node_modules\electron" (
  echo Installing Electron desktop dependencies...
  call npm install --no-audit --no-fund
)
call npx electron .

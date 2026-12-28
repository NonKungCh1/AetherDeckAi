@echo off
title AetherDeckAi Desktop Companion 1.0.0-bata
echo Starting AetherDeckAi Desktop Companion 1.0.0-bata...
start "" http://127.0.0.1:4789
node "%~dp0server.mjs"
pause

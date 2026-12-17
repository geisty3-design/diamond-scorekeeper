@echo off
title Build Diamond Scorekeeper Android APK
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0android\build-apk.ps1"
pause

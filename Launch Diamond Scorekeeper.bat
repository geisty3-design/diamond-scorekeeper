@echo off
title Diamond Scorekeeper — Local Server
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-server.ps1" -Port 8085 -OpenBrowser

@echo off
setlocal
title Install Diamond Scorekeeper to Pixel Watch 4 (Wi-Fi ADB)

set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
set "APK=%~dp0DiamondScorekeeper-pixelwatch4.apk"

if not exist "%ADB%" (
  echo [ERROR] Android SDK adb.exe not found at "%ADB%".
  pause
  exit /b 1
)

if not exist "%APK%" (
  echo [ERROR] Watch APK not found at "%APK%".
  pause
  exit /b 1
)

echo ====================================================================
echo   DIAMOND SCOREKEEPER — PIXEL WATCH 4 WIRELESS INSTALLER
echo ====================================================================
echo.
echo 1. On your Pixel Watch 4, open Settings -^> System -^> About -^> Versions
echo    and tap "Build number" 7 times (if Developer options isn't enabled yet).
echo 2. Go to Settings -^> Developer options -^> turn ON "ADB debugging"
echo    and turn ON "Wireless debugging" (make sure Watch is on your home Wi-Fi).
echo.
set /p NEED_PAIR="First time pairing this PC to your Pixel Watch 4? (y/n): "
if /i "%NEED_PAIR%"=="y" (
  echo.
  echo Tap "Pair new device" inside Wireless debugging on your watch.
  set /p PAIR_ADDR="Enter Watch Pairing IP:Port (e.g. 192.168.1.55:38123): "
  set /p PAIR_CODE="Enter 6-digit Wi-Fi Pairing Code: "
  "%ADB%" pair %PAIR_ADDR% %PAIR_CODE%
)

echo.
echo Look at the main "Wireless debugging" screen on your Pixel Watch 4.
set /p CONN_ADDR="Enter Watch IP address & port (e.g. 192.168.1.55:41567): "

"%ADB%" connect %CONN_ADDR%
echo.
echo Installing signed DiamondScorekeeper-pixelwatch4.apk onto Pixel Watch 4...
"%ADB%" -s %CONN_ADDR% install -r -i com.chadgeist.diamondscorekeeper "%APK%"

if %ERRORLEVEL% EQU 0 (
  echo Unlocking built-in on-wrist OTA Auto-Updater permission...
  "%ADB%" -s %CONN_ADDR% shell appops set com.chadgeist.diamondscorekeeper REQUEST_INSTALL_PACKAGES allow
  echo.
  echo ====================================================================
  echo  SUCCESS! Diamond Watch + Built-In OTA Auto-Updater installed!
  echo  - Future updates can now install directly on your wrist via Wi-Fi
  echo    OR stream automatically over Bluetooth from your Pixel 10 Pro XL!
  echo  - Open "Diamond Watch" from your watch app list, OR
  echo  - Long-press/swipe your watch face to add the "Diamond Live Score" Tile!
  echo ====================================================================
) else (
  echo.
  echo [ERROR] Watch APK install failed. Double-check the IP:Port on Wireless debugging.
)

pause

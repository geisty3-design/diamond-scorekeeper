$ErrorActionPreference = 'Stop'

$AndroidRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectRoot = Split-Path -Parent $AndroidRoot
$ApkPath     = Join-Path $ProjectRoot 'DiamondScorekeeper-pixel10.apk'
$AdbPath     = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"

if (-not (Test-Path $ApkPath)) {
  Write-Host 'APK not found — building it now...' -ForegroundColor Yellow
  & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $AndroidRoot 'build-apk.ps1')
}

if (-not (Test-Path $AdbPath)) {
  throw "adb.exe not found at $AdbPath"
}

Write-Host 'Checking for connected Pixel / Android devices...' -ForegroundColor Cyan
$DevicesOut = & $AdbPath devices
Write-Host ($DevicesOut -join "`n")

$Connected = $DevicesOut | Select-Object -Skip 1 | Where-Object { $_ -match '\s+device$' }
if (-not $Connected) {
  Write-Host ''
  Write-Host 'No authorized Android device detected over ADB yet.' -ForegroundColor Yellow
  Write-Host 'To install via USB on your Pixel 10 Pro XL:' -ForegroundColor White
  Write-Host '  1. Settings -> About phone -> Tap "Build number" 7 times to enable Developer options.'
  Write-Host '  2. Settings -> System -> Developer options -> Turn ON "USB debugging".'
  Write-Host '  3. Plug your Pixel into this PC and tap "Allow" on the phone prompt, then run this again!'
  Write-Host ''
  Write-Host "Or simply send '$ApkPath' to your Pixel via Quick Share or Google Drive and tap to install." -ForegroundColor Green
  exit 1
}

Write-Host 'Installing Diamond Scorekeeper onto your Pixel...' -ForegroundColor Green
& $AdbPath install -r $ApkPath
if ($LASTEXITCODE -ne 0) { throw 'adb install failed' }

Write-Host 'Launching Diamond Scorekeeper on your Pixel...' -ForegroundColor Cyan
& $AdbPath shell am start -n 'com.chadgeist.diamondscorekeeper/.MainActivity'
Write-Host 'Done! Diamond Scorekeeper is installed and open on your phone.' -ForegroundColor Green

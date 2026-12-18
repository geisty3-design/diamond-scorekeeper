$ErrorActionPreference = 'Stop'

$AndroidRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectRoot = Split-Path -Parent $AndroidRoot
$OutputApk   = Join-Path $ProjectRoot 'DiamondScorekeeper-pixel10.apk'

$JdkHome = 'C:\Program Files\Android\Android Studio\jbr'
if (Test-Path (Join-Path $JdkHome 'bin\java.exe')) {
  $env:JAVA_HOME = $JdkHome
  $env:PATH = "$JdkHome\bin;$env:PATH"
}

$SdkRoot = "$env:LOCALAPPDATA\Android\Sdk"
if (Test-Path $SdkRoot) {
  $env:ANDROID_HOME = $SdkRoot
  $env:ANDROID_SDK_ROOT = $SdkRoot
}

Push-Location $AndroidRoot
try {
  $GradleCmd = if (Test-Path (Join-Path $AndroidRoot 'gradlew.bat')) {
    Join-Path $AndroidRoot 'gradlew.bat'
  } elseif (Get-Command gradle -ErrorAction SilentlyContinue) {
    'gradle'
  } else {
    throw 'Gradle not found on PATH. Open android/ in Android Studio or push a v* tag to build via GitHub Actions.'
  }

  Write-Host 'Building 100% Native Kotlin + Jetpack Compose + Room SQLite Release APK...' -ForegroundColor Cyan
  & $GradleCmd testDebugUnitTest assembleRelease -x lintVitalRelease --no-daemon
  if ($LASTEXITCODE -ne 0) { throw 'Gradle assembleRelease failed.' }

  $BuiltApk = Join-Path $AndroidRoot 'app\build\outputs\apk\release\app-release.apk'
  Copy-Item $BuiltApk $OutputApk -Force
  $SizeMB = [math]::Round((Get-Item $OutputApk).Length / 1MB, 2)
  Write-Host "=====================================================" -ForegroundColor Green
  Write-Host " SUCCESS! Built signed native Kotlin APK ($SizeMB MB):" -ForegroundColor Green
  Write-Host " $OutputApk" -ForegroundColor White
  Write-Host "=====================================================" -ForegroundColor Green
} finally {
  Pop-Location
}

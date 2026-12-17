$ErrorActionPreference = 'Stop'

$AndroidRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectRoot = Split-Path -Parent $AndroidRoot
$AppMain     = Join-Path $AndroidRoot 'app\src\main'
$AssetsWww   = Join-Path $AppMain 'assets\www'
$BuildDir    = Join-Path $AndroidRoot 'build-cli'
$KeystoreDir = Join-Path $AndroidRoot 'keystore'
$OutputApk   = Join-Path $ProjectRoot 'DiamondScorekeeper-pixel10.apk'

# Locate JDK (Android Studio JBR or JAVA_HOME)
$JdkHome = 'C:\Program Files\Android\Android Studio\jbr'
if (-not (Test-Path (Join-Path $JdkHome 'bin\javac.exe'))) {
  if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    $JdkHome = $env:JAVA_HOME
  } else {
    throw 'Could not locate JDK (javac.exe). Install Android Studio or set JAVA_HOME.'
  }
}
$env:JAVA_HOME = $JdkHome
$env:PATH = "$JdkHome\bin;$env:PATH"

# Locate Android SDK
$SdkRoot = "$env:LOCALAPPDATA\Android\Sdk"
if (-not (Test-Path $SdkRoot)) {
  throw "Android SDK not found at $SdkRoot"
}

$PlatformDir = Get-ChildItem (Join-Path $SdkRoot 'platforms') -Directory | Sort-Object Name -Descending | Select-Object -First 1
$BuildToolsDir = Get-ChildItem (Join-Path $SdkRoot 'build-tools') -Directory | Where-Object { Test-Path (Join-Path $_.FullName 'aapt2.exe') } | Sort-Object Name -Descending | Select-Object -First 1

if (-not $PlatformDir -or -not $BuildToolsDir) {
  throw 'Android SDK platform or build-tools missing.'
}

$AndroidJar = Join-Path $PlatformDir.FullName 'android.jar'
$Aapt2      = Join-Path $BuildToolsDir.FullName 'aapt2.exe'
$D8         = Join-Path $BuildToolsDir.FullName 'd8.bat'
$ZipAlign   = Join-Path $BuildToolsDir.FullName 'zipalign.exe'
$ApkSigner  = Join-Path $BuildToolsDir.FullName 'apksigner.bat'
$Javac      = Join-Path $JdkHome 'bin\javac.exe'
$JarTool    = Join-Path $JdkHome 'bin\jar.exe'
$KeyTool    = Join-Path $JdkHome 'bin\keytool.exe'

Write-Host "Using JDK:         $JdkHome" -ForegroundColor Cyan
Write-Host "Using Platform:    $($PlatformDir.Name)" -ForegroundColor Cyan
Write-Host "Using Build-Tools: $($BuildToolsDir.Name)" -ForegroundColor Cyan

# 1. Sync latest web app files into assets/www
if (Test-Path $AssetsWww) { Remove-Item $AssetsWww -Recurse -Force }
New-Item -ItemType Directory -Path $AssetsWww -Force | Out-Null

Copy-Item (Join-Path $ProjectRoot 'index.html') $AssetsWww -Force
Copy-Item (Join-Path $ProjectRoot 'manifest.webmanifest') $AssetsWww -Force
Copy-Item (Join-Path $ProjectRoot 'icons') (Join-Path $AssetsWww 'icons') -Recurse -Force
Copy-Item (Join-Path $ProjectRoot 'css') (Join-Path $AssetsWww 'css') -Recurse -Force
Copy-Item (Join-Path $ProjectRoot 'js') (Join-Path $AssetsWww 'js') -Recurse -Force

# 2. Clean & prepare build scratch folders
if (Test-Path $BuildDir) { Remove-Item $BuildDir -Recurse -Force }
$CompiledRes = Join-Path $BuildDir 'compiled-res'
$GenJavaDir  = Join-Path $BuildDir 'gen-java'
$ClassesDir  = Join-Path $BuildDir 'classes'
$DexDir      = Join-Path $BuildDir 'dex'
New-Item -ItemType Directory -Path $CompiledRes, $GenJavaDir, $ClassesDir, $DexDir, $KeystoreDir -Force | Out-Null

# 3. Compile & Link resources + assets with aapt2
Write-Host '[1/5] Compiling Android resources & bundling offline web assets...' -ForegroundColor Yellow
& $Aapt2 compile --dir (Join-Path $AppMain 'res') -o (Join-Path $CompiledRes 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

$BaseApk = Join-Path $BuildDir 'base-unaligned.apk'
& $Aapt2 link `
  -I $AndroidJar `
  --manifest (Join-Path $AppMain 'AndroidManifest.xml') `
  -A (Join-Path $AppMain 'assets') `
  --java $GenJavaDir `
  --auto-add-overlay `
  -o $BaseApk `
  (Join-Path $CompiledRes 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

# 4. Compile Java sources against android.jar
Write-Host '[2/5] Compiling MainActivity & native bridges (Java 17 bytecode)...' -ForegroundColor Yellow
$JavaFiles = @()
$JavaFiles += Get-ChildItem -Path (Join-Path $AppMain 'java') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }
$JavaFiles += Get-ChildItem -Path $GenJavaDir -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }

& $Javac --release 17 -encoding UTF-8 -cp $AndroidJar -d $ClassesDir $JavaFiles
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

$ClassesJar = Join-Path $BuildDir 'classes.jar'
& $JarTool cf $ClassesJar -C $ClassesDir .
if ($LASTEXITCODE -ne 0) { throw 'jar packaging failed' }

# 5. Convert bytecode to DEX using d8
Write-Host '[3/5] Running D8 DEX compiler...' -ForegroundColor Yellow
& $D8 --lib $AndroidJar --min-api 26 --output $DexDir $ClassesJar
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

# Inject classes.dex into BaseApk and normalize any Windows backslash asset paths to POSIX '/' for Android AssetManager
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$Zip = [System.IO.Compression.ZipFile]::Open($BaseApk, [System.IO.Compression.ZipArchiveMode]::Update)
try {
  $BackslashEntries = @($Zip.Entries | Where-Object { $_.FullName.Contains('\') })
  foreach ($Entry in $BackslashEntries) {
    $PosixName = $Entry.FullName.Replace('\', '/')
    $Ms = New-Object System.IO.MemoryStream
    $InStream = $Entry.Open()
    $InStream.CopyTo($Ms)
    $InStream.Close()
    $Bytes = $Ms.ToArray()
    $Ms.Dispose()
    $Entry.Delete()

    $NewEntry = $Zip.CreateEntry($PosixName, [System.IO.Compression.CompressionLevel]::Optimal)
    $OutStream = $NewEntry.Open()
    $OutStream.Write($Bytes, 0, $Bytes.Length)
    $OutStream.Close()
  }

  $Existing = $Zip.GetEntry('classes.dex')
  if ($Existing) { $Existing.Delete() }
  [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
    $Zip,
    (Join-Path $DexDir 'classes.dex'),
    'classes.dex',
    [System.IO.Compression.CompressionLevel]::Optimal
  ) | Out-Null
} finally {
  $Zip.Dispose()
}

# 6. Zipalign (4-byte + page alignment for Android 16 / Pixel 10 Pro XL)
Write-Host '[4/5] Running zipalign...' -ForegroundColor Yellow
$AlignedApk = Join-Path $BuildDir 'aligned.apk'
& $ZipAlign -f -p 4 $BaseApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

# 7. Create persistent signing key (if needed) & Sign APK (v2 + v3 signature scheme)
$KeystorePath = Join-Path $KeystoreDir 'diamond-scorekeeper.jks'
$KeyPass = 'diamond2026'
$KeyAlias = 'diamondkey'

if (-not (Test-Path $KeystorePath)) {
  Write-Host 'Creating persistent signing keystore (so future APK updates keep your saved data)...' -ForegroundColor Cyan
  & $KeyTool -genkeypair -v `
    -keystore $KeystorePath `
    -alias $KeyAlias `
    -keyalg RSA `
    -keysize 2048 `
    -validity 10000 `
    -storepass $KeyPass `
    -keypass $KeyPass `
    -dname 'CN=Diamond Scorekeeper, OU=Field Ops, O=Chad Geist, L=PA, ST=PA, C=US'
  if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}

Write-Host '[5/5] Signing APK (v2/v3 scheme for Android 16 / Pixel 10 Pro XL)...' -ForegroundColor Yellow
& $ApkSigner sign `
  --ks $KeystorePath `
  --ks-key-alias $KeyAlias `
  --ks-pass "pass:$KeyPass" `
  --key-pass "pass:$KeyPass" `
  --out $OutputApk `
  $AlignedApk
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

$SizeKB = [math]::Round((Get-Item $OutputApk).Length / 1KB, 1)
Write-Host "=====================================================" -ForegroundColor Green
Write-Host " SUCCESS! Built signed APK ($SizeKB KB):" -ForegroundColor Green
Write-Host " $OutputApk" -ForegroundColor White
Write-Host "=====================================================" -ForegroundColor Green

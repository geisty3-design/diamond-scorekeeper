param(
  [int]$Port = 8085,
  [switch]$OpenBrowser
)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path

$MimeTypes = @{
  '.html'        = 'text/html; charset=utf-8'
  '.css'         = 'text/css; charset=utf-8'
  '.js'          = 'application/javascript; charset=utf-8'
  '.mjs'         = 'application/javascript; charset=utf-8'
  '.json'        = 'application/json; charset=utf-8'
  '.webmanifest' = 'application/manifest+json; charset=utf-8'
  '.svg'         = 'image/svg+xml'
  '.png'         = 'image/png'
  '.ico'         = 'image/x-icon'
  '.apk'         = 'application/vnd.android.package-archive'
}

$Listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $Port)
$Listener.Start()

$Url = "http://localhost:$Port/"
Write-Host "=====================================================" -ForegroundColor Cyan
Write-Host " Diamond Scorekeeper running at $Url" -ForegroundColor Green
Write-Host " 100% Offline PWA • Press Ctrl+C to stop server" -ForegroundColor Yellow
Write-Host "=====================================================" -ForegroundColor Cyan

if ($OpenBrowser) {
  Start-Process $Url
}

try {
  while ($true) {
    $Client = $Listener.AcceptTcpClient()
    try {
      $Stream = $Client.GetStream()
      $Stream.ReadTimeout = 5000
      $Reader = New-Object System.IO.StreamReader($Stream, [System.Text.Encoding]::ASCII, $false, 1024, $true)
      $RequestLine = $Reader.ReadLine()
      if ([string]::IsNullOrWhiteSpace($RequestLine)) {
        $Client.Close()
        continue
      }

      # Consume headers
      while ($true) {
        $HeaderLine = $Reader.ReadLine()
        if ([string]::IsNullOrEmpty($HeaderLine)) { break }
      }

      $Parts = $RequestLine.Split(' ')
      $RawPath = if ($Parts.Length -ge 2) { $Parts[1] } else { '/' }
      $CleanPath = ($RawPath -split '\?')[0]
      $CleanPath = [System.Uri]::UnescapeDataString($CleanPath)
      if ($CleanPath -eq '/' -or [string]::IsNullOrEmpty($CleanPath)) {
        $CleanPath = '/index.html'
      }

      $Relative = $CleanPath.TrimStart('/').Replace('/', '\')
      $FullPath = [System.IO.Path]::GetFullPath((Join-Path $Root $Relative))

      if (-not $FullPath.StartsWith($Root, [System.StringComparison]::OrdinalIgnoreCase) -or -not (Test-Path $FullPath -PathType Leaf)) {
        $Body = [System.Text.Encoding]::UTF8.GetBytes('404 Not Found')
        $Header = "HTTP/1.1 404 Not Found`r`nContent-Type: text/plain`r`nContent-Length: $($Body.Length)`r`nConnection: close`r`n`r`n"
        $HeaderBytes = [System.Text.Encoding]::ASCII.GetBytes($Header)
        $Stream.Write($HeaderBytes, 0, $HeaderBytes.Length)
        $Stream.Write($Body, 0, $Body.Length)
      } else {
        $Ext = [System.IO.Path]::GetExtension($FullPath).ToLowerInvariant()
        $ContentType = if ($MimeTypes.ContainsKey($Ext)) { $MimeTypes[$Ext] } else { 'application/octet-stream' }
        $Body = [System.IO.File]::ReadAllBytes($FullPath)
        $Header = "HTTP/1.1 200 OK`r`nContent-Type: $ContentType`r`nContent-Length: $($Body.Length)`r`nCache-Control: no-cache`r`nConnection: close`r`n`r`n"
        $HeaderBytes = [System.Text.Encoding]::ASCII.GetBytes($Header)
        $Stream.Write($HeaderBytes, 0, $HeaderBytes.Length)
        $Stream.Write($Body, 0, $Body.Length)
      }
      $Stream.Flush()
    } catch {
      # Ignore client disconnect
    } finally {
      $Client.Close()
    }
  }
} finally {
  $Listener.Stop()
}

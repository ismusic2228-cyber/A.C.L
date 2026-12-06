param(
    [int]$Port = 8765,
    [switch]$BumpVersion,
    [switch]$BuildApk,
    [string]$Changelog = "Обновление A.C.L по Wi-Fi",
    [int]$OverrideVersionCode = 0
)

$ErrorActionPreference = "Stop"
$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$GradleFile = Join-Path $ProjectDir "app\build.gradle.kts"
$ApkPath = Join-Path $ProjectDir "app\build\outputs\apk\debug\A.C.L.apk"
if (-not (Test-Path $ApkPath)) {
    $fallbackApk = Join-Path $ProjectDir "app\build\outputs\apk\debug\app-debug.apk"
    if (Test-Path $fallbackApk) { $ApkPath = $fallbackApk }
}
$OtaDir = Join-Path $ProjectDir "ota"
$VersionJsonPath = Join-Path $OtaDir "version.json"
$ServedApkPath = Join-Path $OtaDir "acl-latest.apk"

function Get-LanIpAddress {
    $candidates = [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
        Where-Object {
            $_.OperationalStatus -eq [System.Net.NetworkInformation.OperationalStatus]::Up -and
            $_.NetworkInterfaceType -ne [System.Net.NetworkInformation.NetworkInterfaceType]::Loopback
        } |
        ForEach-Object { $_.GetIPProperties().UnicastAddresses } |
        Where-Object {
            $_.Address.AddressFamily -eq [System.Net.Sockets.AddressFamily]::InterNetwork -and
            $_.Address.ToString() -notmatch "^169\.254\." -and
            $_.Address.ToString() -ne "127.0.0.1"
        } |
        Select-Object -ExpandProperty Address

    $preferLan = $candidates | Where-Object { $_.ToString() -match "^192\.168\.|^10\.|^172\.(1[6-9]|2[0-9]|3[01])\." } | Select-Object -First 1
    if ($preferLan) { return $preferLan.ToString() }
    $first = $candidates | Select-Object -First 1
    if ($first) { return $first.ToString() }
    return "127.0.0.1"
}

$gradleText = Get-Content $GradleFile -Raw
$codeMatch = [regex]::Match($gradleText, 'versionCode\s*=\s*(\d+)')
$nameMatch = [regex]::Match($gradleText, 'versionName\s*=\s*"([^"]+)"')
if (-not $codeMatch.Success -or -not $nameMatch.Success) {
    throw "Could not parse versionCode / versionName from $GradleFile"
}

$versionCode = [int]$codeMatch.Groups[1].Value
$versionName = $nameMatch.Groups[1].Value

if ($BumpVersion) {
    $versionCode += 1
    $parts = $versionName.Split('.')
    if ($parts.Length -eq 3 -and [int]::TryParse($parts[2], [ref]$null)) {
        $parts[2] = ([int]$parts[2] + 1).ToString()
        $versionName = $parts -join '.'
    } else {
        $versionName = "1.0.$versionCode"
    }
    $gradleText = [regex]::Replace($gradleText, 'versionCode\s*=\s*\d+', "versionCode = $versionCode")
    $gradleText = [regex]::Replace($gradleText, 'versionName\s*=\s*"[^"]+"', "versionName = `"$versionName`"")
    [System.IO.File]::WriteAllText($GradleFile, $gradleText, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Bumped version in app/build.gradle.kts -> v$versionName (#$versionCode)" -ForegroundColor Cyan
}

if ($BuildApk -or -not (Test-Path $ApkPath)) {
    Write-Host "Building debug APK..." -ForegroundColor Yellow
    $env:JAVA_HOME = "C:\dev-tools\jdk-21"
    $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
    Push-Location $ProjectDir
    try {
        & "C:\dev-tools\gradle-8.9\bin\gradle.bat" assembleDebug --offline --no-daemon
        if ($LASTEXITCODE -ne 0) { throw "Gradle build failed" }
    } finally {
        Pop-Location
    }
}

if ($OverrideVersionCode -gt 0) {
    $versionCode = $OverrideVersionCode
}

New-Item -ItemType Directory -Force -Path $OtaDir | Out-Null
Copy-Item $ApkPath $ServedApkPath -Force

$lanIp = Get-LanIpAddress
$manifestObj = [ordered]@{
    versionCode = $versionCode
    versionName = $versionName
    apkUrl = "http://${lanIp}:${Port}/acl-latest.apk"
    changelog = $Changelog
}
$manifestJson = $manifestObj | ConvertTo-Json -Depth 3
[System.IO.File]::WriteAllText($VersionJsonPath, $manifestJson, [System.Text.UTF8Encoding]::new($false))

Write-Host ""
Write-Host "=== A.C.L OTA Server Ready ===" -ForegroundColor Green
Write-Host "Version : v$versionName (code $versionCode)"
Write-Host "URL     : http://${lanIp}:${Port}/version.json"
Write-Host "APK     : http://${lanIp}:${Port}/acl-latest.apk"
Write-Host "Press Ctrl+C to stop."
Write-Host ""

$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Any, $Port)
$listener.Start()

try {
    while ($true) {
        $client = $listener.AcceptTcpClient()
        try {
            $stream = $client.GetStream()
            $stream.ReadTimeout = 5000
            $reader = [System.IO.StreamReader]::new($stream, [System.Text.Encoding]::ASCII, $false, 1024, $true)
            $requestLine = $reader.ReadLine()
            if ([string]::IsNullOrWhiteSpace($requestLine)) { continue }

            while ($true) {
                $headerLine = $reader.ReadLine()
                if ([string]::IsNullOrEmpty($headerLine)) { break }
            }

            $tokens = $requestLine.Split(' ')
            $method = $tokens[0]
            $rawPath = if ($tokens.Length -gt 1) { $tokens[1].Split('?')[0] } else { "/" }
            Write-Host "[$(Get-Date -Format 'HH:mm:ss')] $method $rawPath"

            if ($rawPath -eq "/version.json") {
                $bodyBytes = [System.Text.Encoding]::UTF8.GetBytes($manifestJson)
                $headers = "HTTP/1.1 200 OK`r`nContent-Type: application/json; charset=utf-8`r`nContent-Length: $($bodyBytes.Length)`r`nConnection: close`r`n`r`n"
                $headerBytes = [System.Text.Encoding]::ASCII.GetBytes($headers)
                $stream.Write($headerBytes, 0, $headerBytes.Length)
                if ($method -ne "HEAD") {
                    $stream.Write($bodyBytes, 0, $bodyBytes.Length)
                }
            } elseif ($rawPath -eq "/acl-latest.apk" -and (Test-Path $ServedApkPath)) {
                $fileInfo = Get-Item $ServedApkPath
                $headers = "HTTP/1.1 200 OK`r`nContent-Type: application/vnd.android.package-archive`r`nContent-Disposition: attachment; filename=`"acl-latest.apk`"`r`nContent-Length: $($fileInfo.Length)`r`nConnection: close`r`n`r`n"
                $headerBytes = [System.Text.Encoding]::ASCII.GetBytes($headers)
                $stream.Write($headerBytes, 0, $headerBytes.Length)
                if ($method -ne "HEAD") {
                    $fs = [System.IO.File]::OpenRead($ServedApkPath)
                    try {
                        $fs.CopyTo($stream)
                    } finally {
                        $fs.Dispose()
                    }
                }
            } else {
                $notFound = [System.Text.Encoding]::UTF8.GetBytes("Not Found")
                $headers = "HTTP/1.1 404 Not Found`r`nContent-Type: text/plain`r`nContent-Length: $($notFound.Length)`r`nConnection: close`r`n`r`n"
                $headerBytes = [System.Text.Encoding]::ASCII.GetBytes($headers)
                $stream.Write($headerBytes, 0, $headerBytes.Length)
                $stream.Write($notFound, 0, $notFound.Length)
            }
            $stream.Flush()
        } catch {
            Write-Host "Request error: $($_.Exception.Message)" -ForegroundColor DarkYellow
        } finally {
            $client.Close()
        }
    }
} finally {
    $listener.Stop()
}

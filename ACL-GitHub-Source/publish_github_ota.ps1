param(
    [string]$Repo = "",
    [string]$Token = "",
    [string]$Changelog = "Обновление A.C.L (Android Command Lab)",
    [switch]$NoBump,
    [switch]$CreateRepo
)

$ErrorActionPreference = "Stop"
$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ConfigPath = Join-Path $ProjectDir ".ota-github.json"
$GradlePropsPath = Join-Path $ProjectDir "gradle.properties"
$GradleFile = Join-Path $ProjectDir "app\build.gradle.kts"
$ApkPath = Join-Path $ProjectDir "app\build\outputs\apk\debug\A.C.L.apk"
if (-not (Test-Path $ApkPath)) {
    $fallbackApk = Join-Path $ProjectDir "app\build\outputs\apk\debug\app-debug.apk"
    if (Test-Path $fallbackApk) { $ApkPath = $fallbackApk }
}

# Load saved config (.ota-github.json) if present
if (Test-Path $ConfigPath) {
    $saved = Get-Content $ConfigPath -Raw | ConvertFrom-Json
    if ([string]::IsNullOrWhiteSpace($Repo) -and $saved.repo) { $Repo = $saved.repo }
    if ([string]::IsNullOrWhiteSpace($Token) -and $saved.token) { $Token = $saved.token }
}

if ([string]::IsNullOrWhiteSpace($Token)) { $Token = $env:GITHUB_TOKEN }
if ([string]::IsNullOrWhiteSpace($Repo)) {
    throw "Specify -Repo 'owner/repo' (saved to .ota-github.json after first run)"
}
if ([string]::IsNullOrWhiteSpace($Token)) {
    throw "Specify -Token 'ghp_...' or set `$env:GITHUB_TOKEN"
}

$Repo = $Repo.Trim().Trim('/') -replace '^https?://github\.com/', '' -replace '\.git$', ''
if ($Repo -notmatch '^[^/]+/[^/]+$') {
    throw "Invalid -Repo '$Repo'. Expected format: owner/repo"
}

# Persist config locally for 1-command future releases
@{ repo = $Repo; token = $Token } | ConvertTo-Json | Set-Content -Path $ConfigPath -Encoding UTF8

# Bake official GitHub repo into gradle.properties so all APKs know their update channel automatically
if (Test-Path $GradlePropsPath) {
    $propsText = Get-Content $GradlePropsPath -Raw
    if ($propsText -match '(?m)^ota\.repo=.*$') {
        $propsText = [regex]::Replace($propsText, '(?m)^ota\.repo=.*$', "ota.repo=$Repo")
    } else {
        $propsText = $propsText.TrimEnd() + "`r`nota.repo=$Repo`r`n"
    }
    [System.IO.File]::WriteAllText($GradlePropsPath, $propsText, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Configured gradle.properties -> ota.repo=$Repo" -ForegroundColor Cyan
}

# 1. Read and optionally bump versionCode & versionName
$gradleText = Get-Content $GradleFile -Raw
$codeMatch = [regex]::Match($gradleText, 'versionCode\s*=\s*(\d+)')
$nameMatch = [regex]::Match($gradleText, 'versionName\s*=\s*"([^"]+)"')
if (-not $codeMatch.Success -or -not $nameMatch.Success) {
    throw "Failed to parse versionCode / versionName in $GradleFile"
}
$versionCode = [int]$codeMatch.Groups[1].Value
$versionName = $nameMatch.Groups[1].Value

if (-not $NoBump) {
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
    Write-Host "Version bumped -> v$versionName (versionCode=$versionCode)" -ForegroundColor Cyan
}

# 2. Build APK cleanly
Write-Host "Building app-debug.apk..." -ForegroundColor Yellow
$env:JAVA_HOME = "C:\dev-tools\jdk-21"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
Push-Location $ProjectDir
try {
    & "C:\dev-tools\gradle-8.9\bin\gradle.bat" assembleDebug --offline --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed" }
} finally {
    Pop-Location
}

if (-not (Test-Path $ApkPath)) {
    throw "APK not found at $ApkPath"
}

$headers = @{
    Authorization = "Bearer $Token"
    Accept        = "application/vnd.github+json"
    "User-Agent"  = "ACL-GitHub-OTA-Publisher"
    "X-GitHub-Api-Version" = "2022-11-28"
}

# 3. Verify repo exists (or auto-create if -CreateRepo)
$repoNameOnly = $Repo.Split('/')[1]
try {
    $null = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo" -Headers $headers -Method Get
} catch {
    $status = $_.Exception.Response.StatusCode.value__
    if ($status -eq 404 -and $CreateRepo) {
        Write-Host "Creating public repository $Repo on GitHub..." -ForegroundColor Cyan
        $createBody = @{
            name = $repoNameOnly
            description = "A.C.L (Android Command Lab) OTA Releases"
            private = $false
            auto_init = $true
        } | ConvertTo-Json
        $null = Invoke-RestMethod -Uri "https://api.github.com/user/repos" -Headers $headers -Method Post -Body $createBody -ContentType "application/json; charset=utf-8"
        Start-Sleep -Seconds 2
    } else {
        throw "Repository '$Repo' not reachable (HTTP $status). Re-run with -CreateRepo to create it."
    }
}

# 4. Create GitHub Release
$tag = "v$versionName-b$versionCode"
$releaseBody = @{
    tag_name = $tag
    name = "A.C.L v$versionName (#$versionCode)"
    body = "$Changelog`n`nversionCode=$versionCode"
    draft = $false
    prerelease = $false
} | ConvertTo-Json

Write-Host "Creating GitHub Release '$tag'..." -ForegroundColor Yellow
$release = Invoke-RestMethod `
    -Uri "https://api.github.com/repos/$Repo/releases" `
    -Headers $headers `
    -Method Post `
    -Body ([System.Text.Encoding]::UTF8.GetBytes($releaseBody)) `
    -ContentType "application/json; charset=utf-8"

$releaseId = $release.id
$apkAssetName = "A.C.L.apk"
Write-Host "Uploading $apkAssetName ($([math]::Round((Get-Item $ApkPath).Length / 1MB, 2)) MB)..." -ForegroundColor Yellow

$apkBytes = [System.IO.File]::ReadAllBytes($ApkPath)
$apkAsset = Invoke-RestMethod `
    -Uri "https://uploads.github.com/repos/$Repo/releases/$releaseId/assets?name=$apkAssetName" `
    -Headers $headers `
    -Method Post `
    -Body $apkBytes `
    -ContentType "application/vnd.android.package-archive"

$versionMeta = @{
    versionCode = $versionCode
    versionName = $versionName
    apkUrl = $apkAsset.browser_download_url
    changelog = $Changelog
} | ConvertTo-Json
$null = Invoke-RestMethod `
    -Uri "https://uploads.github.com/repos/$Repo/releases/$releaseId/assets?name=version.json" `
    -Headers $headers `
    -Method Post `
    -Body ([System.Text.Encoding]::UTF8.GetBytes($versionMeta)) `
    -ContentType "application/json; charset=utf-8"

Write-Host ""
Write-Host "=== Cloud OTA Published! ===" -ForegroundColor Green
Write-Host "Repository : $Repo"
Write-Host "Release    : $($release.html_url)"
Write-Host "APK Asset  : $($apkAsset.browser_download_url)"
Write-Host "In A.C.L   : Enter '$Repo' in OTA Updates and tap Check Now!"

# Builds WAV0 for Android.
#
#   Quick test on the connected phone (debug build, installs as "WAV0 Debug" beside the real app):
#     powershell -ExecutionPolicy Bypass -File scripts\wav0_release.ps1 -Test
#
#   Signed release (dist\WAV0.apk), optionally published as a GitHub release for the in-app updater:
#     powershell -ExecutionPolicy Bypass -File scripts\wav0_release.ps1
#     powershell -ExecutionPolicy Bypass -File scripts\wav0_release.ps1 -Publish -Notes "Cambios..."
#
# Requires JDK 25, the Android SDK and, to publish, the GitHub CLI (gh).
param(
    [switch]$Test,
    [switch]$Publish,
    [string]$Notes = '',
    [string]$SigningProperties = 'C:\dev\wav0-signing\signing.properties',
    [string]$Repository = 'rainierjeperez/wav0'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Invoke-Checked([string]$Description, [scriptblock]$Command) {
    Write-Host "==> $Description" -ForegroundColor Cyan
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "$Description failed with exit code $LASTEXITCODE" }
}

if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $jdk) { throw 'JAVA_HOME is not set and no Temurin 25 JDK was found.' }
    $env:JAVA_HOME = $jdk.FullName
}

if ($Test) {
    $adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
    Invoke-Checked 'Android debug APK' { & .\gradlew.bat :androidApp:assembleStandardDebug }
    $apk = 'androidApp\build\outputs\apk\standard\debug\androidApp-standard-debug.apk'
    Invoke-Checked 'Install on phone' { & $adb install -r $apk }
    & $adb shell monkey -p com.wav0.music.debug -c android.intent.category.LAUNCHER 1 | Out-Null
    Write-Host 'WAV0 Debug installed and opened on the phone.' -ForegroundColor Green
    return
}

$version = (Select-String -Path gradle.properties -Pattern '^appVersion=(.+)$').Matches[0].Groups[1].Value.Trim()
if ($version -notmatch '^\d+\.\d+\.\d+$') { throw "appVersion must be MAJOR.MINOR.PATCH for a release, found '$version'." }
$tag = "v$version"
$dist = Join-Path $root 'dist'
New-Item -ItemType Directory -Force $dist | Out-Null
Write-Host "WAV0 $version" -ForegroundColor Green

if (-not (Test-Path $SigningProperties)) { throw "Signing properties not found at $SigningProperties" }
foreach ($line in Get-Content $SigningProperties) {
    if ($line -match '^\s*([A-Z_]+)=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] }
}
Invoke-Checked 'Android release APK' { & .\gradlew.bat :androidApp:assembleStandardRelease }
$built = 'androidApp\build\outputs\apk\standard\release\androidApp-standard-release.apk'
if (-not (Test-Path $built)) { throw "The signed APK was not produced at $built" }
$apk = Join-Path $dist 'WAV0.apk'
Copy-Item $built $apk -Force
Write-Host "Built: $apk" -ForegroundColor Green

if ($Publish) {
    if (-not $Notes) { $Notes = "WAV0 $version" }
    Invoke-Checked "GitHub release $tag" {
        gh release create $tag $apk --repo $Repository --title "WAV0 $version" --notes $Notes --target main
    }
}

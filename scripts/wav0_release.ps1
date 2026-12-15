# Builds a WAV0 release on Windows: signed Android APK, portable Windows ZIP and the
# Windows installer/updater bound to that version. With -Publish it also creates the
# GitHub release that the in-app updaters read.
#
#   powershell -ExecutionPolicy Bypass -File scripts\wav0_release.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\wav0_release.ps1 -Publish -Notes "Cambios..."
#
# Requires JDK 25, the Android SDK, the .NET 10 SDK, Go and the GitHub CLI (gh).
param(
    [switch]$Publish,
    [string]$Notes = '',
    [string]$SigningProperties = 'C:\dev\wav0-signing\signing.properties',
    [string]$Repository = 'rainierjeperez/wav0',
    [switch]$SkipAndroid,
    [switch]$SkipDesktop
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

foreach ($toolDirectory in @('C:\Program Files\Go\bin', 'C:\Program Files\dotnet')) {
    if ((Test-Path $toolDirectory) -and ($env:PATH -notlike "*$toolDirectory*")) { $env:PATH = "$toolDirectory;$env:PATH" }
}

$version = (Select-String -Path gradle.properties -Pattern '^appVersion=(.+)$').Matches[0].Groups[1].Value.Trim()
if ($version -notmatch '^\d+\.\d+\.\d+$') { throw "appVersion must be MAJOR.MINOR.PATCH for a release, found '$version'." }
$tag = "v$version"
$dist = Join-Path $root 'dist'
New-Item -ItemType Directory -Force $dist | Out-Null
$assets = @()
Write-Host "WAV0 $version" -ForegroundColor Green

if (-not $SkipAndroid) {
    if (-not (Test-Path $SigningProperties)) { throw "Signing properties not found at $SigningProperties" }
    foreach ($line in Get-Content $SigningProperties) {
        if ($line -match '^\s*([A-Z_]+)=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] }
    }
    Invoke-Checked 'Android release APK' { & .\gradlew.bat :androidApp:assembleStandardRelease }
    $apk = 'androidApp\build\outputs\apk\standard\release\androidApp-standard-release.apk'
    if (-not (Test-Path $apk)) { throw "The signed APK was not produced at $apk" }
    Copy-Item $apk (Join-Path $dist 'WAV0.apk') -Force
    $assets += (Join-Path $dist 'WAV0.apk')
}

if (-not $SkipDesktop) {
    $helperOutput = 'desktopApp\src\desktopMain\resources\windows'
    Invoke-Checked 'Windows login helper' {
        dotnet publish metro-wv2-helper\metro-wv2-helper.csproj --configuration Release --runtime win-x64 --self-contained true `
            --output $helperOutput -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true `
            -p:DebugType=None -p:DebugSymbols=false -p:PublishReadyToRun=true
    }

    $zip = Join-Path $dist 'WAV0-Desktop-windows.zip'
    Remove-Item $zip -ErrorAction SilentlyContinue
    Invoke-Checked 'Windows portable ZIP' {
        & .\gradlew.bat :desktopApp:assembleWindowsRelease '-Pmetrolist.debug=false' --no-configuration-cache
    }
    if (-not (Test-Path $zip)) { throw "The Windows ZIP was not produced at $zip" }
    $assets += $zip

    $installer = Join-Path $dist "wav0-installer-windows-x64-$version.exe"
    $config = 'windows-manager\internal\buildconfig\config.go'
    $originalConfig = [System.IO.File]::ReadAllText((Join-Path $root $config))
    $boundConfig = @"
package buildconfig

// Bound by scripts/wav0_release.ps1 for this release.
const (
	TargetVersion    = "$version"
	ReleaseTag       = "$tag"
	DesktopAssetName = "WAV0-Desktop-windows.zip"
	RepositoryOwner  = "$($Repository.Split('/')[0])"
	RepositoryName   = "$($Repository.Split('/')[1])"
)
"@
    Push-Location windows-manager
    try {
        [System.IO.File]::WriteAllText((Join-Path $root $config), $boundConfig.Replace("`r`n", "`n"))
        Invoke-Checked 'Validate Windows ZIP' { go run ./cmd/validate-payload $zip $version }
        Invoke-Checked 'Embed installer manifest and icon' {
            go run github.com/akavel/rsrc@v0.10.2 -arch amd64 -manifest WAV0Manager.exe.manifest `
                -ico ..\desktopApp\src\desktopMain\resources\logo.ico -o rsrc_windows_amd64.syso
        }
        $env:CGO_ENABLED = '0'
        $env:GOOS = 'windows'
        $env:GOARCH = 'amd64'
        Invoke-Checked 'Windows installer' { go build -trimpath -ldflags '-s -w -H=windowsgui' -o $installer . }
    } finally {
        [System.IO.File]::WriteAllText((Join-Path $root $config), $originalConfig)
        Remove-Item rsrc_windows_amd64.syso -ErrorAction SilentlyContinue
        Pop-Location
    }
    $assets += $installer
}

Write-Host ''
Write-Host 'Built:' -ForegroundColor Green
$assets | ForEach-Object { Write-Host "  $_" }

if ($Publish) {
    if (-not $Notes) { $Notes = "WAV0 $version" }
    Invoke-Checked "GitHub release $tag" {
        gh release create $tag @assets --repo $Repository --title "WAV0 $version" --notes $Notes --target main
    }
}

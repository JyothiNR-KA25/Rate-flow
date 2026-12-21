$ErrorActionPreference = "Stop"

$sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot
$projectCache = Join-Path $PSScriptRoot "..\build\package-cache-$([guid]::NewGuid().ToString('N'))"

& "$PSScriptRoot\..\gradlew.bat" assembleDebug packageMsi packageExe --project-cache-dir $projectCache --no-watch-fs --no-parallel --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$distributionDirectory = Join-Path $PSScriptRoot "..\dist"
New-Item -ItemType Directory -Force -Path $distributionDirectory | Out-Null
$currentApkName = "RateFlow-0.2.0-debug.apk"
Get-ChildItem -LiteralPath $distributionDirectory -Filter "RateFlow-*-debug.apk" -File -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -ne $currentApkName } |
    Remove-Item -Force
Copy-Item -LiteralPath (Join-Path $PSScriptRoot "..\composeApp\build\outputs\apk\debug\composeApp-debug.apk") -Destination (Join-Path $distributionDirectory $currentApkName) -Force

Write-Output "Android APK: dist\RateFlow-0.2.0-debug.apk"
Write-Output "Windows MSI: composeApp\build\compose\binaries\main\msi\RateFlow-0.2.0.msi"
Write-Output "Windows EXE: composeApp\build\compose\binaries\main\exe\RateFlow-0.2.0.exe"
$ErrorActionPreference = "Stop"

$sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot

& "$PSScriptRoot\..\gradlew.bat" assembleDebug packageMsi packageExe --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$distributionDirectory = Join-Path $PSScriptRoot "..\dist"
New-Item -ItemType Directory -Force -Path $distributionDirectory | Out-Null
Copy-Item -LiteralPath (Join-Path $PSScriptRoot "..\composeApp\build\outputs\apk\debug\composeApp-debug.apk") -Destination (Join-Path $distributionDirectory "RateFlow-0.1.3-debug.apk") -Force

Write-Output "Android APK: dist\RateFlow-0.1.3-debug.apk"
Write-Output "Windows MSI: composeApp\build\compose\binaries\main\msi\RateFlow-0.1.3.msi"
Write-Output "Windows EXE: composeApp\build\compose\binaries\main\exe\RateFlow-0.1.3.exe"
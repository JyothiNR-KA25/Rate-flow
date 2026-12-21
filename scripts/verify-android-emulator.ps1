param(
    [string]$Serial = "emulator-5554"
)

$ErrorActionPreference = "Stop"

if (-not $Serial.StartsWith("emulator-")) {
    throw "This script is restricted to a local Android emulator serial."
}

$sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$adb = Join-Path $sdkRoot "platform-tools\adb.exe"
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot
$env:ANDROID_SERIAL = $Serial
$projectCache = Join-Path $PSScriptRoot "..\build\emulator-test-cache-$([guid]::NewGuid().ToString('N'))"

$connected = & $adb -s $Serial get-state
if ($LASTEXITCODE -ne 0 -or $connected.Trim() -ne "device") {
    throw "Android emulator $Serial is not ready."
}

& "$PSScriptRoot\..\gradlew.bat" connectedDebugAndroidTest --project-cache-dir $projectCache --no-watch-fs --no-parallel --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}
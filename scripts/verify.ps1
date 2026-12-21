$ErrorActionPreference = "Stop"

$sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot
$projectCache = Join-Path $PSScriptRoot "..\build\verification-cache-$([guid]::NewGuid().ToString('N'))"

& "$PSScriptRoot\..\gradlew.bat" desktopTest testDebugUnitTest compileDebugKotlinAndroid --project-cache-dir $projectCache --no-watch-fs --no-parallel --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}
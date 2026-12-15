$ErrorActionPreference = "Stop"

$sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot

& "$PSScriptRoot\..\gradlew.bat" desktopTest testDebugUnitTest compileDebugKotlinAndroid --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}
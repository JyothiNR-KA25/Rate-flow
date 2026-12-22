# RateFlow

RateFlow is a private, local-first Kotlin Multiplatform application for deterministic rate-message processing and human approval. Android can observe notifications from explicitly selected WhatsApp conversations. Windows provides local management, configuration, testing, and approval workflows.

RateFlow never forwards the original notification text, never presses WhatsApp Send, and never uses a backend, cloud synchronization, telemetry, AI service, accessibility automation, root access, or unofficial WhatsApp API.

## Current safety mode

Production processing is enabled by default for client operation, and the setting remains locked on in the current build.

RateFlow requires explicit approval before WhatsApp handoff, blocks original-message forwarding, and now requires exactly one active destination conversation for processing and handoff.

RateFlow also enforces a single-device and single-WhatsApp-profile binding for notification processing. The first observed Android device ID and WhatsApp package profile are stored locally; mismatches are blocked and surfaced in Settings.

Version 0.3.0 adds a production-quality responsive UI system: compact mobile navigation, wrapping controls, list/detail editors, categorized Settings, scroll-safe dialogs, concise operational copy, safe system-bar insets, and restrained application colors. Every primary screen, editor, dialog, and populated approval state was visually verified at 360 × 760 dp. Version 0.2.1 added flexible label-anchored extraction across whitespace, line breaks, punctuation, separators, and emoji.

## Technology stack

- Kotlin 2.1.20 and Kotlin Multiplatform
- Compose Multiplatform 1.8.2 and Material 3
- Android Gradle Plugin 8.8.2 and Gradle 8.10.2
- Coroutines, Flow, StateFlow, and lifecycle-aware Compose collection
- SQLDelight 2.1.0 with Android SQLite and desktop JDBC SQLite
- Android `NotificationListenerService` and supported `ACTION_SEND` intent handoff
- Kotlin test framework

## Architecture

The shared module separates presentation, application state, deterministic domain services, repositories, SQLDelight persistence, and platform capability interfaces. Android and Windows use independent local databases. See [ARCHITECTURE.md](ARCHITECTURE.md).

## Prerequisites

- Windows 10 or later, 64-bit
- Eclipse Temurin OpenJDK 21 (JDK 17 or later is supported by the selected toolchain)
- Android SDK command-line tools
- Android SDK Platform 35, Build Tools 35.0.0, and platform-tools
- An authorized Android device for on-device notification tests

The project uses its checked-in Gradle wrapper; a system Gradle installation is not required.

## Initial Android SDK setup

Run these commands in a new PowerShell terminal. Android SDK license acceptance is free.

```powershell
$sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot
& "$sdkRoot\cmdline-tools\latest\bin\sdkmanager.bat" --licenses
& "$sdkRoot\cmdline-tools\latest\bin\sdkmanager.bat" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

Read each license and accept it only if you agree.

## Verify the project

```powershell
.\scripts\verify.ps1
```

Equivalent Gradle command:

```powershell
.\gradlew.bat desktopTest testDebugUnitTest compileDebugKotlinAndroid --no-daemon
```

With the local `RateFlow_API_35` emulator running, execute the Android startup regression tests:

```powershell
.\scripts\verify-android-emulator.ps1
```

## Run Windows desktop

```powershell
.\gradlew.bat run
```

Desktop data is stored in `%APPDATA%\RateFlow\rateflow.db`.

## Build the Android APK

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

Versioned debug APK:

`dist\RateFlow-0.3.0-debug.apk`

Install it on an authorized USB-connected device:

1. Enable Developer options and USB debugging on the Android device.
2. Connect the device by USB.
3. Accept the device's USB debugging authorization prompt.
4. Verify the device and install the APK:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices -l
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r ".\dist\RateFlow-0.3.0-debug.apk"
```

5. Open RateFlow and follow onboarding.
6. Tap **Grant notification access**, enable RateFlow in Android settings, return to RateFlow, and refresh status.
7. Let an authorized WhatsApp notification identify a conversation. New identities are ignored by default.
8. Enable only the verified conversation in **Conversations**.

Notification access exposes only metadata/content available in current notifications. It does not provide complete WhatsApp history or contact/group lists.

## Android release signing

No release credentials are stored or invented. To sign a release, set all four variables in your own secure terminal before running `assembleRelease`:

```powershell
$env:RATEFLOW_RELEASE_STORE_FILE = "C:\secure\rateflow-release.jks"
$env:RATEFLOW_RELEASE_STORE_PASSWORD = "<your store password>"
$env:RATEFLOW_RELEASE_KEY_ALIAS = "<your key alias>"
$env:RATEFLOW_RELEASE_KEY_PASSWORD = "<your key password>"
.\gradlew.bat assembleRelease
```

Never commit signing files or passwords. The build rejects partial signing configuration.

## Package Windows

```powershell
.\scripts\package.ps1
```

Artifacts:

- `composeApp\build\compose\binaries\main\msi\RateFlow-0.3.0.msi`
- `composeApp\build\compose\binaries\main\exe\RateFlow-0.3.0.exe`

Compose downloads its pinned WiX 3.11 packaging tool when needed.

## Configurable application name

The temporary visible name is configured in Android `strings.xml`, desktop window configuration, and the Compose desktop package configuration. Update those values together when the final client name is approved; package/application identifiers should be changed only as a deliberate migration.

## Known limitations

- Android notifications can be truncated, hidden, grouped, or ambiguous; RateFlow stops conservatively.
- Title-only conversation identity can collide. RateFlow prefers Android shortcut metadata and requires manual verification.
- Windows cannot read Android notifications or use Android WhatsApp intents.
- There is no desktop/mobile synchronization.
- A WhatsApp handoff means only that generated text was prepared; it does not prove a message was sent.
- Restored sources, destinations, and automation rules remain disabled until reverified on the target device.
- Final 0.3.0 notification/handoff regression and release-signed installation still require an authorized physical Android device and private signing credentials.

See [the requirements](whatsapp_message_automation_requirements_updated%20%283%29.md), [REQUIREMENTS_TRACEABILITY.md](REQUIREMENTS_TRACEABILITY.md), [BUSINESS_RULES_PENDING.md](BUSINESS_RULES_PENDING.md), [PROJECT_STATUS.md](PROJECT_STATUS.md), and [TEST_REPORT.md](TEST_REPORT.md) for current integration status.
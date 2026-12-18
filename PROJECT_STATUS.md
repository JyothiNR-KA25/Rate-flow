# RateFlow Project Status

Last updated: 2026-12-13

## Current phase

Phase 12 - Initial development packaging complete; physical-device integration pending

## Verified environment

- Workspace: empty at project start
- Operating system: Windows 11 Pro, 64-bit
- Java: Eclipse Temurin OpenJDK 21.0.12.1 LTS
- `JAVA_HOME`: configured for the installed JDK 21
- Git: installed
- Visual Studio Code CLI: installed
- Maven Central connectivity: available
- Android SDK command-line tools: installed at version 12.0
- Android SDK Platform 35, Build Tools 35.0.0, and ADB 37.0.3: installed
- Android 15 Pixel 5 emulator: installed as `RateFlow_API_35`
- System Gradle and Kotlin compiler: not installed; the project will use the Gradle wrapper
- Connected Android devices and configured emulators: none detected
- Kotlin and Gradle VS Code extensions: installed

## Completed tasks

- Generated and verified the Gradle 8.10.2 wrapper.
- Configured Kotlin Multiplatform, Compose Multiplatform, Material 3, SQLDelight, coroutines, StateFlow, and serialization.
- Implemented fixed-point decimal arithmetic, deterministic parsing, validation, calculation, templates, duplicate detection, workflow orchestration, and approval safety rules.
- Added the complete local SQLDelight schema and Windows SQLite persistence.
- Implemented all required shared screens with responsive desktop/mobile navigation and real local application state.
- Implemented Android application wiring, notification listener, conversation discovery, permission status, and guarded WhatsApp intent handoff.
- Implemented Windows platform capability restrictions and persistent desktop runtime.
- Added tested age-based retention and opt-in raw-notification storage settings.
- Generated and verified Android APK, Windows MSI, and Windows EXE artifacts.
- Added optional environment-only Android release signing configuration.
- Reproduced the physical-device startup blink on the local Android emulator.
- Fixed Android ICU rejection of the template-variable regular expression.
- Added and passed Android startup/ICU instrumentation regression tests.
- Passed an emulator UI smoke test through onboarding, dashboard, Test console, and approval-queue generation.
- Added strict numeric-token extraction for WhatsApp notifications that flatten lines or add punctuation between fields.
- Added explicit single-device and single-WhatsApp-profile binding enforcement for notification processing.

## Concise implementation plan

1. Install a user-local Android SDK and verify Java/SDK compatibility.
2. Initialize a Kotlin Multiplatform project with Android and Windows desktop targets.
3. Implement shared domain, workflow, persistence, and deterministic production business logic.
4. Build the responsive Compose Material 3 UI and platform-specific navigation.
5. Add Android notification access and guarded WhatsApp intent integration.
6. Add focused unit and integration tests, then verify both target builds.
7. Generate an Android debug APK and a Windows distributable where the host toolchain permits.
8. Complete architecture, pending-rules, test, setup, and limitation documentation.

## Build and test status

- Baseline tests: not available because the workspace was empty
- Android debug build and packaging: passed
- Desktop compile, launch, DPI-aware visual review, and resize test: passed
- Automated desktop/common tests: 21 passed, 0 failed
- Android JVM tests: 16 passed, 0 failed
- Android emulator instrumentation tests: 4 passed, 0 failed
- Android emulator UI smoke flow: passed with no fatal runtime logs
- Android emulator/device test: blocked until an emulator or authorized device is available
- Real WhatsApp notification test: not executed; requires an authorized physical device and user consent

## Current blockers

- Device authorization and notification-listener access will require manual user action for real-device testing.
- Client-approved rule/template content still requires business sign-off before release, even though production processing is now enforced in-app.
- Release signing credentials have not been provided; only debug APK generation can be automated safely.

## Generated artifacts

- Android debug APK: `dist/RateFlow-0.1.3-debug.apk`
- Windows MSI: `composeApp/build/compose/binaries/main/msi/RateFlow-0.1.3.msi`
- Windows EXE: `composeApp/build/compose/binaries/main/exe/RateFlow-0.1.3.exe`

## Decisions

- Keep the existing Java 21 installation unless an actual compatibility failure requires a side-by-side JDK 17.
- Keep Android and Windows data local and independent; no synchronization or backend will be introduced.
- Keep production processing enforced in-app and require one active destination conversation before processing/handoff.
- Prefer fixed-point decimal arithmetic over floating point.
- Discover Android conversations from available notification metadata but keep new identities disabled by default.
- Use only a user-driven official WhatsApp `ACTION_SEND` handoff with no recipient automation.
- Read release signing credentials only from complete environment configuration.
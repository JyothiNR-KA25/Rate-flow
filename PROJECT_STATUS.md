# RateFlow Project Status

Last updated: 2026-12-24

## Current phase

Phase 12 - Requirements implementation complete; final 0.3.7 physical destination-review/light-theme/reset validation pending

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
- Android 15 emulator `RateFlow_API_35`: installed and verified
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
- Passed emulator UI smoke tests through onboarding, dashboard, source enrollment, configuration, history, and approval workflows.
- Added strict numeric-token extraction for WhatsApp notifications that flatten lines or add punctuation between fields.
- Added explicit single-device and single-WhatsApp-profile binding enforcement for notification processing.
- Implemented persisted automation rules with source, keyword, restricted-regex, priority, conflict, extraction, calculation, template, and destination bindings.
- Implemented audited manual FTS/G/S correction, generated-message editing, destination changes, and automatic approval invalidation.
- Added Android Keystore AES-GCM protection with automatic plaintext-to-encrypted migration for sensitive stored values.
- Added passphrase-encrypted configuration backup/restore with safe device-binding exclusion and disabled-on-restore routing.
- Added configurable currency/unit stripping, numeric bounds, rounding mode, and grouped number formatting.
- Added WorkManager periodic retention cleanup and executable v1-to-current SQLDelight migration coverage.
- Added shared responsive breakpoints, compact spacing, wrapping controls, scroll-safe dialogs, and mobile list/detail workflows.
- Simplified operational copy and categorized Settings into General, Processing, Privacy, and Data views.
- Visually verified onboarding, every primary screen, all editors, representative dialogs, and populated approval actions at 360 × 760 dp.
- Removed out-of-scope Test, manual source placeholder, theme, restore-default, locked production, template duplication, and test-only controls.
- Added upgrade cleanup for legacy manual-test conversations and their processing records.
- Added premium semantic colors, neutral Material surfaces, friendly statuses, and correction confirmation.
- Added legacy flagged-configuration deactivation and backup rejection safeguards.
- Fixed Android backup-result timing and added persistent, readable backup feedback in Settings.
- Added a store regression test for wrong-passphrase restore feedback.
- Fixed local-data deletion so required BUY/SELL rules and templates are restored immediately while user sources and destinations remain deleted.
- Added store regression coverage for post-deletion defaults and user-configuration removal.
- Made the shared white/light palette the default on Android and Windows instead of inheriting operating-system dark mode.
- Disabled Android automatic force-dark rendering and kept light system-bar icon contrast explicit.
- Allowed multiple destinations to remain active while unresolved messages enter the Approval Queue for manual destination selection.
- Blocked approval and WhatsApp handoff until exactly one active destination is selected, with focused workflow/store regression coverage.
- Presented valid destination selection as routine review and reserved error styling/manual-review labels for actual processing issues.
- Expanded deterministic option coverage across all calculation inputs, transaction-identification methods, rounding modes, template variables, regex restrictions, routing states, backup failures, retention boundaries, and all public store actions.
- Added ten Compose UI instrumentation tests covering onboarding and controls on every required screen.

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
- Automated desktop/common tests: 77 passed, 0 failed
- Android JVM tests: 38 passed, 0 failed
- Android emulator instrumentation tests: 16 passed, 0 failed
- Complete automated regression matrix: 131 passed, 0 failed, 0 errors, 0 skipped
- Android emulator UI smoke flow: passed with no fatal RateFlow runtime logs
- Android 15 emulator instrumentation and UI smoke tests: passed
- Android 360 × 760 dp visual review: 25 representative states passed with no clipping or overlap
- Physical-device notification, parsing, approval, handoff, correction, rejection, rules, templates, and backup export: passed on 0.3.2

## Current blockers

- Final 0.3.7 destination-review, light-theme, clear-data/default-restoration, and backup regression requires user action on the authorized device.
- Release signing credentials have not been provided; the verified artifact is debug-signed.

## Generated artifacts

- Android debug APK: `dist/RateFlow-0.3.7-debug.apk`
- Windows MSI: `composeApp/build/compose/binaries/main/msi/RateFlow-0.3.7.msi`
- Windows EXE: `composeApp/build/compose/binaries/main/exe/RateFlow-0.3.7.exe`

## Decisions

- Keep the existing Java 21 installation unless an actual compatibility failure requires a side-by-side JDK 17.
- Keep Android and Windows data local and independent; no synchronization or backend will be introduced.
- Require one resolved active destination before approval/handoff; allow unresolved selection during review when multiple destinations are active.
- Prefer fixed-point decimal arithmetic over floating point.
- Discover Android conversations from available notification metadata but keep new identities disabled by default.
- Use only a user-driven official WhatsApp `ACTION_SEND` handoff with no recipient automation.
- Read release signing credentials only from complete environment configuration.
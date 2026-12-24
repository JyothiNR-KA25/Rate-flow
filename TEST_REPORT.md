# RateFlow Test Report

Test date: 2026-12-24

## Automated tests executed

### Windows desktop target

Command:

```powershell
.\gradlew.bat desktopTest --no-daemon --console=plain
```

Result: **77 passed, 0 failed, 0 errors, 0 skipped**.

- Business logic, all rounding modes, templates, and formatting: 18
- Approval state machine and sending safety: 5
- Automation rule matching and regex restrictions: 6
- Authorization binding: 4
- Notification normalization/filtering/fingerprint policy: 4
- End-to-end processing workflow option matrix: 19
- SQLDelight persistence, encryption boundary, retention, cleanup, and migration: 8
- Encrypted backup/restore and corrupt-input rejection: 3
- Wrong-passphrase store feedback: 1
- Local-data reset and required-default restoration: 1
- Unresolved-destination approval safety: 1
- Complete RateFlowStore action workflows: 5
- Windows platform capabilities: 1

### Android JVM target

Command:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon --console=plain
```

Result: **38 passed, 0 failed, 0 errors, 0 skipped**.

- Business logic, all rounding modes, templates, and formatting: 18
- Approval state machine and sending safety: 5
- Automation rule matching and regex restrictions: 6
- Authorization binding: 4
- Notification normalization/filtering/fingerprint policy: 4

### Android emulator instrumentation

Command:

```powershell
.\scripts\verify-android-emulator.ps1
```

Environment: Pixel 5 AVD, Android 15 / API 35.

Result: **16 passed, 0 failed, 0 errors, 0 skipped**.

- `MainActivity` reached the resumed lifecycle state.
- The deterministic template pattern compiled and rendered with Android's ICU regex engine.
- Flattened WhatsApp notification content parsed correctly on Android's ICU regex engine.
- Flexible spacing, line breaks, punctuation, and common separators parsed correctly on Android's ICU regex engine.
- The displayed About version matched Android Package Manager's installed version.
- Android Keystore AES-GCM produced ciphertext and restored the original value.
- Ten Compose UI tests rendered and exercised onboarding plus all eight required screens.
- Dashboard actions, source filters/default sides, destination creation, template creation/versioning, and automation-rule editing were exercised.
- Routine destination selection is separated from genuine attention states on the Dashboard and Approval Queue.
- Approval destination gating, rejection dialog, History correction confirmation, backup dialog, and permanent-delete confirmation were exercised.

An ADB/UIAutomator smoke flow also passed:

- Cold application launch
- Onboarding rendering
- Continue to dashboard
- Source discovery and enablement navigation
- BUY processing through client flow
- `QUEUED FOR APPROVAL` result
- Process remained alive with no fatal Android runtime log

## Covered behaviors

- Notification normalization and supported-source detection
- Default-deny conversation allowlisting
- Stable/content-sensitive duplicate fingerprints
- Valid synthetic rate extraction
- Multiline, whitespace-flattened, punctuation-heavy, separator-varied, and emoji-adjacent WhatsApp notification extraction
- Label-anchored rejection of malformed and unrelated numbers
- Configurable field labels, currency/unit stripping, comma formats, input bounds, and FTS/G/S input mapping
- Missing FTS and missing G/S Rate
- Invalid numeric G/S Rate
- Unknown and ambiguous transactions
- Truncated-content warning
- Multiple G/S Rate matches
- BUY and SELL deterministic calculations
- FTS and G/S Rate calculation-input workflows
- Fixed-point precision plus HALF_UP, HALF_EVEN, DOWN, UP, FLOOR, and CEILING rounding
- Every supported BUY/SELL template variable, grouping modes, and unresolved/unknown/empty/inactive template rejection
- Forbidden `original_message` variable
- Approval, rejection, all editable-state invalidations, handoff, confirmation, legacy prepared-state confirmation, and invalid transitions
- Audited generated-message edits, destination changes, and manual extracted-value corrections
- All four BUY/SELL identification methods, manual override, source conflict, and missing-default behavior
- Automation source/any-source, active/inactive, keyword ANY/ALL, exclusions, all restricted-regex forms, priority/conflict, bound/unresolved destination, and min/max routing
- Group and individual source/destination workflows
- Passphrase-encrypted backup/restore plus short-passphrase, wrong-passphrase, malformed, corrupt-ciphertext, cancellation, and success paths
- Persistent user-readable wrong-passphrase restore feedback
- Existing plaintext sensitive-value migration and Android Keystore protection
- Executable SQLDelight v1-to-current snapshot migration
- Unapproved, incomplete, blank, original-message, and destination-missing handoff blocking
- SQLDelight conversation/template persistence and unique notification fingerprints
- Retention deletion including exact cutoff preservation and configured minimum/maximum clamping
- Complete processing pipeline persistence and approval queue creation
- Duplicate workflow stop
- Incomplete workflow stop before calculation
- Multiple active destinations with optional rule binding, manual review selection, active-state revalidation, and approval/handoff blocking
- Unselected WhatsApp conversation rejection
- Windows Android-only capability handling
- All 38 public store actions, including navigation/filtering, source/destination changes, templates/rules, every processing setting, reprocess, backup, reset, and approval lifecycle

## Full option matrix result

The automated matrix executed **130 checks**: 77 desktop, 38 Android JVM, and 15 Android emulator tests. All completed with zero failures, errors, or skips.

The matrix covers all requirements-defined enum choices and configurable branches: BUY/SELL/unknown/ambiguous, FTS/G/S input, keyword/source-default/keyword-then-source/manual identification, ANY/ALL keywords, group/individual conversations, active/inactive rules and destinations, bound/manual destination routing, every available rounding mode, precision and grouping settings, extraction labels/tokens/bounds, template variables, approval states, retention boundaries, authorization mismatches, backup failures, and all eight required screens.

## Build and packaging verification

- Gradle configuration: passed
- Desktop Kotlin compile: passed
- Android debug Kotlin compile: passed
- Android resources, manifest merge, dexing, debug signing, and APK assembly: passed
- Windows desktop launch: passed
- Windows resize: passed at 1100x720 and compact 760x620 logical sizes
- DPI-aware visual review: passed at Windows 125% scaling with no clipping or overlap
- Windows MSI packaging: passed
- Windows EXE packaging: passed
- Android mobile UI: the 25-state 360 × 760 dp responsive review remained green; 0.3.2 Dashboard and Settings were recaptured for semantic colors, neutral surfaces, spacing, and contrast

## Android startup defect resolved

The original `0.1.0` APK installed but closed during application creation. Emulator logcat reproduced:

```text
PatternSyntaxException: \{\{\s*([a-zA-Z0-9_]+)\s*}}
```

Android's ICU regex engine requires the two closing template braces to be escaped. The pattern was corrected, versioned as `0.1.1` (version code 2), and protected by the Android instrumentation test above.

Version `0.1.2` (version code 3) additionally accepts WhatsApp notification text that preserves fields but flattens line breaks into spaces. Field labels still delimit values deterministically, and missing, invalid, ambiguous, or repeated values still stop processing.

Version `0.1.3` (version code 4) extracts only an explicit signed decimal token after each label. This accepts commas, semicolons, pipes, or bullets between notification fields without treating that punctuation as part of the numeric value.

Version `0.2.0` (version code 5) completes configurable automation/routing, approval corrections, encrypted local storage, encrypted backup/restore, migration coverage, and periodic retention cleanup.

Version `0.2.1` (version code 6) accepts flexibly formatted label/value pairs across one or multiple lines while retaining strict non-guessing validation. It also corrects narrow-screen Dashboard status and action layouts.

Version `0.3.0` (version code 7) introduces shared responsive breakpoints, wrapping controls, mobile list/detail editors, categorized Settings, scroll-safe dialogs, concise copy, and safe system-bar insets. Twenty-five representative mobile states were visually inspected at 360 × 760 dp, including populated approval actions.

Version `0.3.1` (version code 8) removes user-visible features outside the controlling requirements and deletes legacy manual-test records during upgrade.

Version `0.3.2` (version code 9) adds the premium semantic palette, friendly workflow labels, reprocess confirmation, deterministic parser naming, and safeguards for legacy flagged configuration/backups.

Version `0.3.3` (version code 10) completes backup-picker result delivery after RateFlow returns to the foreground and keeps export/restore feedback visible in Settings. Wrong-passphrase failures now use a clear, persistent message.

Version `0.3.4` (version code 11) restores the required built-in BUY/SELL rules and templates immediately after local user data is deleted. Sources, destinations, history, approvals, and user configuration remain deleted.

Version `0.3.5` (version code 12) makes the shared white/light palette the default on Android and Windows and disables Android automatic force-dark rendering.

The Android 15 emulator was switched to operating-system night mode; RateFlow still rendered the light canvas, dark text, teal controls, and light system bars. All six instrumentation tests also passed in that mode.

Version `0.3.6` (version code 13) allows calculation and message generation with multiple active destinations, queues the item for manual destination selection, and blocks approval until exactly one active destination is selected.

Version `0.3.7` (version code 14) labels valid unresolved routing as "Destination required" / "Awaiting your review" while retaining "Needs attention" and "Manual review" for genuine processing issues. Destination selection and explicit approval remain mandatory.

## Verified artifacts

### Android debug APK

- Path: `dist\RateFlow-0.3.7-debug.apk`
- Size: 18,497,261 bytes
- Version: `0.3.7` (code 14)
- APK v2 signature: verified
- SHA-256: `CD687E718E273AD29E90A5DC022E6DBA7FC2C66FAD43AEF0073209FC87E74CA6`

### Windows MSI

- Path: `composeApp\build\compose\binaries\main\msi\RateFlow-0.3.7.msi`
- Size: 111,945,560 bytes
- SHA-256: `CBD459C8BF1324E6DBEBEC7A2A538F25A9481D2DE4A49618FD76012517F22A1C`

### Windows EXE

- Path: `composeApp\build\compose\binaries\main\exe\RateFlow-0.3.7.exe`
- Size: 112,629,248 bytes
- SHA-256: `FD88C1639FCE88ADF271BAF546E70F1BBD1BCA74CAC75D88E03DA34E59632028`

## Tests not executed

- Final 0.3.7 destination-review, white/light theme, clear-data/default-restoration, and backup feedback on the physical device
- Real WhatsApp MessagingStyle/grouped/updated notification behavior
- Conversation identity reliability across real WhatsApp notification variants
- WhatsApp installation detection and user-driven handoff on a device
- Manual recipient verification and Send behavior
- Android process/lifecycle stress testing
- Release-signed APK installation; private release credentials were intentionally not provided

## Device status

ADB and the Android 15 `RateFlow_API_35` emulator are installed. Startup, Android ICU flexible-format parsing, Keystore protection, responsive mobile UI, and encrypted-backup picker passed locally. Physical-device notification, calculation, approval, handoff, correction, rejection, rule, template, and backup-export flows passed on 0.3.2; final 0.3.7 destination-review, light-theme, reset, and backup verification remains external.

## Remaining risk

Android notification structure is controlled by WhatsApp and the device/OS version. Real-device fixtures may still require conservative parser or identity adjustments. Release signing and final manual recipient-selection/Send verification require private credentials and an authorized physical device.
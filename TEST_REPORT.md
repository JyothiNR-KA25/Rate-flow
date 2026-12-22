# RateFlow Test Report

Test date: 2026-12-22

## Automated tests executed

### Windows desktop target

Command:

```powershell
.\gradlew.bat desktopTest --no-daemon --console=plain
```

Result: **52 passed, 0 failed, 0 skipped**.

- Business logic and formatting: 16
- Approval and sending safety: 4
- Automation rule matching: 4
- Authorization binding: 3
- Notification normalization/filtering/fingerprint policy: 3
- End-to-end processing workflow: 11
- SQLDelight persistence, encryption boundary, retention, cleanup, and migration: 8
- Encrypted backup/restore: 2
- Windows platform capabilities: 1

### Android JVM target

Command:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon --console=plain
```

Result: **30 passed, 0 failed, 0 skipped**.

- Business logic and formatting: 16
- Approval and sending safety: 4
- Automation rule matching: 4
- Authorization binding: 3
- Notification normalization/filtering/fingerprint policy: 3

### Android emulator instrumentation

Command:

```powershell
.\scripts\verify-android-emulator.ps1
```

Environment: Pixel 5 AVD, Android 15 / API 35.

Result: **6 passed, 0 failed, 0 skipped**.

- `MainActivity` reached the resumed lifecycle state.
- The deterministic template pattern compiled and rendered with Android's ICU regex engine.
- Flattened WhatsApp notification content parsed correctly on Android's ICU regex engine.
- Flexible spacing, line breaks, punctuation, and common separators parsed correctly on Android's ICU regex engine.
- The displayed About version matched Android Package Manager's installed version.
- Android Keystore AES-GCM produced ciphertext and restored the original value.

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
- Fixed-point decimal precision and half-up rounding
- Template replacement and unresolved-variable rejection
- Forbidden `original_message` variable
- Approval, rejection, content-change invalidation, and invalid transitions
- Audited generated-message edits, destination changes, and manual extracted-value corrections
- Automation source/keyword/AND-OR/restricted-regex/priority/conflict routing
- Passphrase-encrypted backup/restore and wrong-passphrase rejection
- Existing plaintext sensitive-value migration and Android Keystore protection
- Executable SQLDelight v1-to-current snapshot migration
- Unapproved, incomplete, blank, original-message, and destination-missing handoff blocking
- SQLDelight conversation/template persistence and unique notification fingerprints
- Retention cutoff deletion
- Complete processing pipeline persistence and approval queue creation
- Duplicate workflow stop
- Incomplete workflow stop before calculation
- Destination resolution validation (single active destination required)
- Unselected WhatsApp conversation rejection
- Windows Android-only capability handling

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

## Verified artifacts

### Android debug APK

- Path: `dist\RateFlow-0.3.2-debug.apk`
- Size: 18,497,014 bytes
- Version: `0.3.2` (code 9)
- SHA-256: `0FE27FC70751776F91DE0D6501369644F182C4E8E9DD612065B7A01B54611F69`

### Windows MSI

- Path: `composeApp\build\compose\binaries\main\msi\RateFlow-0.3.2.msi`
- Size: 111,925,081 bytes
- SHA-256: `D6174B573729423B553F2FA82CDED08C558E1E55519945F850FC8D7372B23CBE`

### Windows EXE

- Path: `composeApp\build\compose\binaries\main\exe\RateFlow-0.3.2.exe`
- Size: 112,608,768 bytes
- SHA-256: `3BE44BC9AB6C81B2B4FF38BA2C4F18E723BA69966DB68836F8BBF2C22A39474A`

## Tests not executed

- Final 0.3.2 notification access grant/revocation/reconnection on a physical device
- Real WhatsApp MessagingStyle/grouped/updated notification behavior
- Conversation identity reliability across real WhatsApp notification variants
- WhatsApp installation detection and user-driven handoff on a device
- Manual recipient verification and Send behavior
- Android process/lifecycle stress testing
- Release-signed APK installation; private release credentials were intentionally not provided

## Device status

ADB and the Android 15 `RateFlow_API_35` emulator are installed. Startup, Android ICU flexible-format parsing, Keystore protection, responsive mobile UI, and encrypted-backup picker passed locally. A physical device connected its RateFlow 0.2.0 listener and persisted a WhatsApp notification; final 0.3.2 approval/handoff regression remains external.

## Remaining risk

Android notification structure is controlled by WhatsApp and the device/OS version. Real-device fixtures may still require conservative parser or identity adjustments. Release signing and final manual recipient-selection/Send verification require private credentials and an authorized physical device.
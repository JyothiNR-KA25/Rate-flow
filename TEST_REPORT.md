# RateFlow Test Report

Test date: 2026-12-21

## Automated tests executed

### Windows desktop target

Command:

```powershell
.\gradlew.bat desktopTest --no-daemon --console=plain
```

Result: **45 passed, 0 failed, 0 skipped**.

- Business logic and formatting: 13
- Approval and sending safety: 4
- Automation rule matching: 4
- Authorization binding: 3
- Notification normalization/filtering/fingerprint policy: 3
- End-to-end processing workflow: 10
- SQLDelight persistence, encryption boundary, retention, and migration: 6
- Encrypted backup/restore: 1
- Windows platform capabilities: 1

### Android JVM target

Command:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon --console=plain
```

Result: **27 passed, 0 failed, 0 skipped**.

- Business logic and formatting: 13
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

Result: **5 passed, 0 failed, 0 skipped**.

- `MainActivity` reached the resumed lifecycle state.
- The deterministic template pattern compiled and rendered with Android's ICU regex engine.
- Flattened WhatsApp notification content parsed correctly on Android's ICU regex engine.
- The displayed About version matched Android Package Manager's installed version.
- Android Keystore AES-GCM produced ciphertext and restored the original value.

An ADB/UIAutomator smoke flow also passed:

- Cold application launch
- Onboarding rendering
- Continue to dashboard
- Test console navigation
- BUY processing through client flow
- `QUEUED FOR APPROVAL` result
- Process remained alive with no fatal Android runtime log

## Covered behaviors

- Notification normalization and supported-source detection
- Default-deny conversation allowlisting
- Stable/content-sensitive duplicate fingerprints
- Valid synthetic rate extraction
- Multiline and whitespace-flattened WhatsApp notification extraction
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
- Android mobile UI: onboarding, Dashboard, Automation Rules, Settings, backup document picker, and resume passed

## Android startup defect resolved

The original `0.1.0` APK installed but closed during application creation. Emulator logcat reproduced:

```text
PatternSyntaxException: \{\{\s*([a-zA-Z0-9_]+)\s*}}
```

Android's ICU regex engine requires the two closing template braces to be escaped. The pattern was corrected, versioned as `0.1.1` (version code 2), and protected by the Android instrumentation test above.

Version `0.1.2` (version code 3) additionally accepts WhatsApp notification text that preserves fields but flattens line breaks into spaces. Field labels still delimit values deterministically, and missing, invalid, ambiguous, or repeated values still stop processing.

Version `0.1.3` (version code 4) extracts only an explicit signed decimal token after each label. This accepts commas, semicolons, pipes, or bullets between notification fields without treating that punctuation as part of the numeric value.

Version `0.2.0` (version code 5) completes configurable automation/routing, approval corrections, encrypted local storage, encrypted backup/restore, migration coverage, and periodic retention cleanup.

## Verified artifacts

### Android debug APK

- Path: `dist\RateFlow-0.2.0-debug.apk`
- Size: 18,562,550 bytes
- Version: `0.2.0` (code 5)
- SHA-256: `50ACA7BAE8A21633989BD082347340C94B9BAED94D66F48A9D19ACBBD664D8C6`

### Windows MSI

- Path: `composeApp\build\compose\binaries\main\msi\RateFlow-0.2.0.msi`
- Size: 112,035,675 bytes
- SHA-256: `F98F2187BA042D3BAA77DAEE242EF5AF3E831C8B517A0ADBCA437C549CD2632E`

### Windows EXE

- Path: `composeApp\build\compose\binaries\main\exe\RateFlow-0.2.0.exe`
- Size: 112,719,360 bytes
- SHA-256: `39191FA38D1112B16E7C38AF633FA0984D71AC24EE60D3AA4DE8692CF9ED7C09`

## Tests not executed

- Final 0.2.0 notification access grant/revocation/reconnection on a physical device
- Real WhatsApp MessagingStyle/grouped/updated notification behavior
- Conversation identity reliability across real WhatsApp notification variants
- WhatsApp installation detection and user-driven handoff on a device
- Manual recipient verification and Send behavior
- Android process/lifecycle stress testing
- Release-signed APK installation; private release credentials were intentionally not provided

## Device status

ADB and the Android 15 `RateFlow_API_35` emulator are installed. Startup, Android ICU behavior, Keystore protection, automation UI, and encrypted-backup picker passed locally. A physical-device WhatsApp notification/approval flow was manually verified on 0.1.3; final 0.2.0 regression remains external.

## Remaining risk

Android notification structure is controlled by WhatsApp and the device/OS version. Real-device fixtures may still require conservative parser or identity adjustments. Release signing and final manual recipient-selection/Send verification require private credentials and an authorized physical device.
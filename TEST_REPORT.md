# RateFlow Test Report

Test date: 2026-12-13

## Automated tests executed

### Windows desktop target

Command:

```powershell
.\gradlew.bat desktopTest --no-daemon --console=plain
```

Result: **21 passed, 0 failed, 0 skipped**.

- Business logic: 10
- Approval and sending safety: 3
- Notification normalization/filtering/fingerprint policy: 3
- End-to-end processing workflow: 2
- SQLDelight persistence and retention: 2
- Windows platform capabilities: 1

### Android JVM target

Command:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon --console=plain
```

Result: **16 passed, 0 failed, 0 skipped**.

- Business logic: 10
- Approval and sending safety: 3
- Notification normalization/filtering/fingerprint policy: 3

### Android emulator instrumentation

Command:

```powershell
.\scripts\verify-android-emulator.ps1
```

Environment: Pixel 5 AVD, Android 15 / API 35.

Result: **4 passed, 0 failed, 0 skipped**.

- `MainActivity` reached the resumed lifecycle state.
- The deterministic template pattern compiled and rendered with Android's ICU regex engine.
- Flattened WhatsApp notification content parsed correctly on Android's ICU regex engine.
- The displayed About version matched Android Package Manager's installed version.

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

## Android startup defect resolved

The original `0.1.0` APK installed but closed during application creation. Emulator logcat reproduced:

```text
PatternSyntaxException: \{\{\s*([a-zA-Z0-9_]+)\s*}}
```

Android's ICU regex engine requires the two closing template braces to be escaped. The pattern was corrected, versioned as `0.1.1` (version code 2), and protected by the Android instrumentation test above.

Version `0.1.2` (version code 3) additionally accepts WhatsApp notification text that preserves fields but flattens line breaks into spaces. Field labels still delimit values deterministically, and missing, invalid, ambiguous, or repeated values still stop processing.

Version `0.1.3` (version code 4) extracts only an explicit signed decimal token after each label. This accepts commas, semicolons, pipes, or bullets between notification fields without treating that punctuation as part of the numeric value.

## Verified artifacts

### Android debug APK

- Path: `dist\RateFlow-0.1.3-debug.apk`
- Size: 17,677,201 bytes
- Version: `0.1.3` (code 4)
- SHA-256: `CEC602F0D284400632DC1E4803BC5EE654B43090AC69D35FC16AE52949B43224`

### Windows MSI

- Path: `composeApp\build\compose\binaries\main\msi\RateFlow-0.1.3.msi`
- Size: 111,392,603 bytes
- SHA-256: `805AE2887309B010853BE846A683A3C49592A823658D0C729D3D6FDEB5D786C7`

### Windows EXE

- Path: `composeApp\build\compose\binaries\main\exe\RateFlow-0.1.3.exe`
- Size: 112,076,288 bytes
- SHA-256: `02FB7C28C22B81B5EE7E3130A03793B86542B696ADC3E698D4CD6FB83B77741E`

## Tests not executed

- Notification access grant/revocation/reconnection on a device
- Real WhatsApp MessagingStyle/grouped/updated notification behavior
- Conversation identity reliability across real WhatsApp notification variants
- WhatsApp installation detection and user-driven handoff on a device
- Manual recipient verification and Send behavior
- Android process/lifecycle stress testing
- Release-signed APK installation; release credentials were intentionally not provided

## Device status

ADB and the Android 15 `RateFlow_API_35` emulator are installed. Startup, Android ICU behavior, and the demonstration UI flow passed locally. No physical-device notification or WhatsApp result is claimed.

## Remaining risk

Android notification structure is controlled by WhatsApp and the device/OS version. Real-device fixtures may require conservative parser or identity adjustments. Production rules cannot be tested until client-approved examples and expected outputs are provided.
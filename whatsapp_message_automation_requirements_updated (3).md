# WhatsApp Rate Message Automation App — Requirements

## 1. Project overview

Build a private Android application (installable APK, not distributed through Google Play) for one Android device and one existing WhatsApp account.

The app monitors notifications from user-selected WhatsApp groups and individual conversations, extracts rate information, calculates an adjusted rate, creates a **new message** using a user-configurable template, and places that generated message in an approval queue.

**The app must never forward, copy-send, or automatically resend the original incoming WhatsApp message.** Only the newly generated message may be prepared for sending, and the user must verify the recipient and press Send in WhatsApp.

The application is rule-based. It must not use AI or require a backend/cloud service.

## 2. Core business logic: rate extraction and calculation

### 2.1 Incoming message processing

For each eligible incoming WhatsApp notification:

1. Identify the source conversation, where notification information permits.
2. Read the available notification text only.
3. Determine whether the message contains the configured rate data, including the FTS value and relevant G/S Rate information.
4. Extract the numeric FTS value using configurable labels and parsing rules.
5. Determine the transaction side: BUY or SELL.
6. Validate the extracted value and transaction side.
7. Calculate the adjusted rate using the formulas below.
8. Generate a fresh message from the user's selected template.
9. Place the generated message in the approval queue.

The app must not assume that the notification contains the complete WhatsApp message. If required data is absent, truncated, ambiguous, or invalid, it must mark the item incomplete and must not generate or send a guessed rate.

### 2.2 Calculation rules

Use the extracted FTS value as the calculation input:

| Transaction side | Formula | Meaning |
|---|---:|---|
| BUY | `FTS × 0.99` | Subtract 1% from FTS |
| SELL | `FTS × 1.01` | Add 1% to FTS |

Examples, assuming FTS = 10,000:

- BUY adjusted rate = 10,000 × 0.99 = **9,900**
- SELL adjusted rate = 10,000 × 1.01 = **10,100**

Use decimal-safe arithmetic (for example, `BigDecimal` in Kotlin), not binary floating-point arithmetic. Make rounding/decimal-place behavior configurable. Show the calculation and final formatted value in the approval preview.

### 2.3 Configurable field extraction

Provide settings for:

- FTS field label(s), such as `FTS`, and accepted variations.
- G/S Rate label(s), if it is a separate field from FTS.
- Numeric formats, including comma separators and decimal points.
- Optional currency/unit text to strip or retain.
- Required fields and validation rules.
- Decimal precision and rounding mode.

Do not assume that “G/S Rate” and “FTS” are the same field. Allow the user to map which extracted field is the calculation input. If the incoming message format contains both, let the user configure which value is used and show the extracted fields in the approval preview.

### 2.4 BUY/SELL identification

Support configurable ways to identify BUY versus SELL:

- Detect an explicit BUY or SELL keyword in the incoming message.
- Assign a default side based on the configured source conversation (for example, one group is BUY and another is SELL).
- If neither method gives an unambiguous result, require the user to select BUY or SELL in the approval screen before finalizing the calculation and generated message.

If the message keyword and source-conversation setting disagree, flag the item for manual review by default rather than silently choosing one.

### 2.5 Generated message only

Create a new message body from the configured template. Do not include the original message by default and do not use WhatsApp's Forward action.

Example input notification:

```text
G/S Rate: 10000
FTS: 10000
Type: BUY
```

Example generated output (illustrative template):

```text
G/S RATE UPDATE
FTS: 10,000
BUY RATE: 9,900
```

For SELL, an illustrative output could be:

```text
G/S RATE UPDATE
FTS: 10,000
SELL RATE: 10,100
```

These are examples only. The user controls the actual wording, labels, ordering, and formatting through templates.

## 3. Main user workflow

1. A selected WhatsApp conversation receives a message.
2. Android posts a notification and the app's notification listener receives eligible notification content.
3. The app matches the notification to a configured source conversation, where possible.
4. The app applies source filters and automation rules.
5. The app extracts the configured G/S Rate and FTS fields.
6. The app determines BUY or SELL using the configured method.
7. The app validates the data and calculates the adjusted rate.
8. The app renders a **new message** using the selected template.
9. The app displays the extracted values, calculation, and generated message in an approval preview.
10. The user approves or rejects the generated message.
11. If approved, the app opens WhatsApp using a supported user-confirmed sharing/sending flow and prepares only the generated message for the selected destination.
12. The user verifies the destination and message in WhatsApp and presses Send.
13. The app records the action and status accurately.

Approval inside this app is mandatory. Opening WhatsApp is not the same as sending. The app must not claim that a message was submitted or delivered unless it has reliable supported confirmation.

## 4. Functional requirements

### 4.1 Source conversations

Allow the user to configure WhatsApp groups and individual conversations, observed conversation names, available identifiers, active status, optional default BUY/SELL side, included/excluded keywords, and source priority.

Android notifications may not expose a stable WhatsApp conversation identifier in every situation. Explain this limitation and provide safe matching options. Do not claim reliable identification when only an ambiguous display name or notification text is available.

### 4.2 Destination conversations

Allow one or more destination conversations (groups or individuals), user-defined labels, active/inactive status, and optional mapping from source/rule/template to destination.

Before sending, the user must verify the actual recipient in WhatsApp. Never silently send to a recipient based only on a potentially ambiguous display name.

### 4.3 Templates

Provide a template editor with template name, editable body, preview with sample data, test rendering, required-placeholder validation, and configurable number formatting.

Suggested placeholders:

- `{FTS}`
- `{GS_RATE}`
- `{TRANSACTION_TYPE}`
- `{ADJUSTED_RATE}`
- `{BUY_RATE}`
- `{SELL_RATE}`
- `{SOURCE_NAME}`
- `{DATE}`
- `{TIME}`

Populate placeholders only from successfully extracted or explicitly configured values. Never invent missing values. If a required placeholder cannot be populated, mark the item incomplete and prevent approval until resolved.

### 4.4 Automation rules

Rules should support source conversation selection, included/excluded keywords, AND/OR conditions, validated regular expressions with safe limits, FTS/G/S Rate extraction configuration, BUY/SELL identification method, calculation rule, template, destination, priority, and conflict handling.

If multiple rules match and produce conflicting results, flag the item for manual review. Do not silently choose an arbitrary result.

### 4.5 Approval queue

Each queued item should show source conversation and received time, available incoming notification text (clearly marked as source content), extracted FTS and G/S Rate values, detected or selected BUY/SELL side, calculation formula and result, generated message body, selected destination, and validation warnings.

Actions should include approve, reject, edit generated message (if enabled), select BUY/SELL if unresolved, correct extracted values manually with an audit record, and reprocess where appropriate.

Approval applies to the exact generated message and destination shown in the preview. If either changes afterward, require approval again.

### 4.6 History and audit log

Record notification receipt, source/rule matching, extracted fields, validation outcome, BUY/SELL determination and its source, calculation inputs/formula/precision/rounding/output, generated message, user edits, approval/rejection, WhatsApp handoff, user-confirmed submission only if reliably known, and failures/cancellations.

Suggested statuses:

- `RECEIVED`
- `SOURCE_MATCHED`
- `RULE_MATCHED`
- `PROCESSED`
- `INCOMPLETE`
- `NEEDS_MANUAL_REVIEW`
- `PENDING_APPROVAL`
- `APPROVED`
- `REJECTED`
- `OPENED_IN_WHATSAPP`
- `SUBMITTED_BY_USER` (only when reliably confirmed)
- `FAILED`
- `CANCELLED`

Do not use `DELIVERED` unless a supported, reliable delivery confirmation is actually available. Do not infer delivery from WhatsApp opening or user submission.

### 4.7 Settings

Include notification-access status and setup instructions, source/destination management, template/rule management, FTS/G/S Rate extraction settings, BUY/SELL identification settings, calculation precision and rounding, mandatory approval (not disableable), local data retention/deletion, backup/restore, and diagnostics/version information.

## 5. Screens

1. **Dashboard** — monitoring status, pending approvals, recent activity.
2. **Source Conversations** — configure selected groups and individual chats.
3. **Destination Conversations** — configure output recipients.
4. **Templates** — create and edit generated message formats.
5. **Automation Rules** — configure extraction, BUY/SELL identification, calculation, and routing.
6. **Approval Queue** — inspect calculations and approve/reject generated messages.
7. **History** — view processing and user action audit trail.
8. **Settings** — permissions, parsing/calculation preferences, security, backup/restore.

## 6. Technical architecture

Recommended stack:

- Kotlin, Jetpack Compose, Material 3.
- MVVM with repository pattern.
- Kotlin Coroutines and Flow.
- Room (SQLite) for local persistence.
- WorkManager for suitable deferrable/background work.
- Android `NotificationListenerService` for eligible notification capture.
- Android Keystore for protecting locally stored encryption keys.
- Local encryption for sensitive stored content.
- Signed APK for private installation.

No server, cloud database, or AI service is required.

## 7. Android and WhatsApp constraints

- Process only notification content made available by Android after the user grants notification access.
- Notification content may be missing, grouped, truncated, delayed, or hidden by device/WhatsApp notification settings.
- Do not promise access to all WhatsApp messages or full conversation history.
- Do not access WhatsApp private databases or app files.
- Do not bypass WhatsApp encryption or security controls.
- Do not use unauthorized Accessibility automation or hidden UI control to send messages.
- Do not silently send messages.
- Use a supported Android/WhatsApp sharing or send-intent flow where available, with the user completing and verifying the send in WhatsApp.
- If a supported flow cannot reliably preselect the recipient, require the user to select and verify the recipient manually.
- Never forward the original incoming message. Only the newly generated template-based message may be prepared for sending.

## 8. Privacy and security

Keep data on-device by default; request only necessary permissions; explain notification access; protect locally stored content and configuration; provide data deletion; do not transmit message content to external servers; exclude message content from diagnostics unless the user explicitly opts in; and audit manual corrections and approvals.

## 9. Error handling and validation

Stop and request review if FTS is missing/unparseable, a required G/S Rate is missing, BUY/SELL is ambiguous or conflicting, matching rules conflict, a number is invalid/out of configured bounds, notification text appears truncated, a required template placeholder is unavailable, destination selection is ambiguous, or WhatsApp handoff fails.

Never generate a plausible-looking rate by guessing missing information.

## 10. MVP scope

Suggested first release:

- One Android device and one WhatsApp account.
- One or two selected source conversations.
- One or two destination conversations.
- FTS and optional G/S Rate extraction from notification text.
- BUY/SELL identification by explicit message keyword, with manual selection fallback.
- BUY = FTS × 0.99.
- SELL = FTS × 1.01.
- Configurable decimal precision and rounding.
- Two editable message templates.
- Basic keyword/source rules.
- Mandatory approval queue.
- User-verified WhatsApp handoff.
- Local history.

## 11. Development phases

**Phase 1 — Notification capture:** Android project and Compose navigation; notification-listener onboarding; eligible WhatsApp notification capture; source matching and local storage.

**Phase 2 — Extraction and calculations:** configurable FTS/G/S Rate parsing; BUY/SELL identification; decimal-safe calculations and formatting; validation and manual review.

**Phase 3 — Templates and rules:** template editor and placeholder renderer; rule matching, priority, and conflict handling; generated-message preview.

**Phase 4 — Approval and WhatsApp handoff:** mandatory approval queue; prepare only the generated message using supported flows; require recipient verification and manual Send; record statuses accurately.

**Phase 5 — History, security, and release:** audit history, local protection, backup/restore, deletion; physical-device testing; signed private APK.

## 12. Acceptance criteria

1. Captures only eligible WhatsApp notification content after notification access is granted.
2. Matches configured source conversations to the extent supported by notification metadata.
3. Extracts configured FTS and any separately configured G/S Rate value.
4. Calculates BUY as FTS × 0.99 and SELL as FTS × 1.01 using decimal-safe arithmetic.
5. Displays extracted input, formula, rounding, and adjusted result.
6. Generates a new message using the selected template.
7. Never forwards or automatically resends the original incoming message.
8. Does not guess missing or ambiguous values.
9. Requires user approval before WhatsApp handoff.
10. Requires the user to verify the destination and press Send in WhatsApp.
11. Records history accurately and does not claim delivery without reliable confirmation.
12. Requires no backend, cloud service, or AI for core operation.

## 13. Configuration note

The app supports three BUY/SELL identification methods: explicit message keyword, source-conversation default, and manual selection. The preferred method and precedence can be finalized in app settings. Until the transaction side is unambiguous, the item remains in manual review and cannot be sent.

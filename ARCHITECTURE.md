# RateFlow Architecture

## System boundaries

RateFlow is one Kotlin Multiplatform application with shared business logic and Compose UI. Android and Windows each use an independent local SQLite database. No network, backend, synchronization, remote access, AI, telemetry, or analytics component exists.

```mermaid
flowchart LR
    UI[Compose presentation] --> Store[StateFlow application store]
    Store --> Workflow[Processing workflow]
    Workflow --> Parser[Parser and transaction identifier]
    Workflow --> Validator[Validation engine]
    Workflow --> Calculator[Calculation strategy]
    Workflow --> Template[Template engine]
    Workflow --> Rules[Automation rule matcher]
    Workflow --> Policy[Approval and sending policies]
    Workflow --> Repo[Repository interface]
    Repo --> SQL[SQLDelight database]
    Repo --> Protection[Keystore value protection]
    Store --> Backup[Passphrase-encrypted backup manager]
    Store --> Platform[Platform capability interface]
    Platform --> Android[Android listener and intents]
    Platform --> Windows[Windows unsupported-capability adapter]
```

## Layer responsibilities

### Presentation

- Immutable `RateFlowUiState`
- StateFlow-based `RateFlowStore`
- Responsive shared Compose screens and navigation
- Desktop sidebar/master-detail and mobile bottom navigation/list-detail patterns
- Shared compact/medium/navigation/split-pane breakpoints and adaptive page spacing
- Wrapping choice/action groups replace nested horizontal scrolling on phones
- Scroll-safe dialogs, safe system-bar insets, and focused mobile editor routes
- Shared emerald, navy, gold, burgundy, and neutral surface roles provide consistent accessible semantics with a white/light default independent of operating-system dark mode
- No direct SQL, notification, or intent calls

### Application and workflow

- Coordinates source verification, allowlisting, normalization, duplicate checks, automation-rule selection, parsing, validation, calculation, generation, persistence, and queue creation
- Stops on unsupported, ambiguous, duplicate, incomplete, or unconfigured input
- Enforces configured validation, approval, and handoff safety before WhatsApp preparation
- Supports priority/conflict-aware source, keyword, restricted-regex, extraction, calculation, template, and destination routing

### Domain

- `FixedDecimal` fixed-point arithmetic with configurable decimal precision and rounding
- Replaceable parser, transaction identifier, validator, calculator, and template interfaces
- Label-anchored extraction tolerates line breaks, whitespace, punctuation, common separators, and emoji without scanning unrelated numbers
- Explicit approval state machine
- Sending eligibility policy blocks unapproved records, invalid records, blanks, and canonicalized original-message copies
- No Android, desktop, Compose, or database dependencies

### Data

- Repository interface isolates SQLDelight
- Transactions persist the complete processing record consistently
- Encrypted source notification content is retained by default for approval/audit and follows retention settings
- Notification fingerprints have a unique constraint
- Retention cleanup deletes old notification roots and cascades dependent records
- Android repository values are protected with AES-GCM using a non-exportable Android Keystore key
- Existing plaintext rows are transactionally upgraded to protected values on startup
- Configuration backup is serialized and encrypted with PBKDF2-derived AES-GCM keys from a user passphrase

### Platform

- Android owns notification permission/status, listener connection state, MessagingStyle extraction, Android SQLite driver, and WhatsApp intents
- Windows owns JDBC SQLite and reports notification/WhatsApp operations as unsupported

## Processing workflow

```mermaid
flowchart TD
    A[Eligible WhatsApp notification] --> B{Supported source?}
    B -- No --> X[Ignored with reason]
    B -- Yes --> C{Explicitly monitored conversation?}
    C -- No --> X
    C -- Yes --> D[Normalize available content]
    D --> E{Duplicate fingerprint?}
    E -- Yes --> Y[Stop as duplicate]
    E -- No --> F[Extract deterministic fields]
    F --> F2[Match priority automation rule]
    F2 --> G[Identify BUY, SELL, UNKNOWN, or AMBIGUOUS]
    G --> H{Validation passes?}
    H -- No --> I[Persist incomplete/error status]
    H -- Yes --> J[Apply versioned fixed-point strategy]
    J --> K[Render a new message from structured values]
    K --> L[Persist exact rule/template versions]
    L --> M[Pending approval]
    M --> N{User decision}
    N -- Reject --> O[Rejected]
    N -- Approve --> P[Approved]
    P --> Q{Production and Android eligible?}
    Q -- No --> R[Handoff blocked]
    Q -- Yes --> S[Prepare generated text in WhatsApp]
    S --> T[User verifies recipient and presses Send]
```

## Approval state machine

```mermaid
stateDiagram-v2
    [*] --> PENDING_APPROVAL
    PENDING_APPROVAL --> APPROVED: approve
    PENDING_APPROVAL --> REJECTED: reject
    PENDING_APPROVAL --> NEEDS_MANUAL_REVIEW: unresolved/conflicting data
    NEEDS_MANUAL_REVIEW --> APPROVED: approve after review
    NEEDS_MANUAL_REVIEW --> REJECTED: reject after review
    APPROVED --> REJECTED: reject
    APPROVED --> PENDING_APPROVAL: content changed
    REJECTED --> PENDING_APPROVAL: content changed
    APPROVED --> OPENED_IN_WHATSAPP: eligible Android handoff
    OPENED_IN_WHATSAPP --> USER_CONFIRMED_SENT: explicit user confirmation
```

Restricted configurations cannot generate eligible production records. Invalid transitions retain the current state and return a reason. Generated-message or destination edits invalidate approval and increment the approval content version.

## Android notification handling

- Listens only to `com.whatsapp` and `com.whatsapp.w4b`
- Ignores group-summary notifications
- Uses AndroidX MessagingStyle when available, then safe notification extras
- Prefers `shortcutId` for identity; falls back to a normalized title key
- Adds newly observed identities disabled by default
- Reads current notification text only; no WhatsApp database/history access
- Reuses the notification key plus normalized content for updated-notification idempotency
- Processes only while the local monitoring preference is enabled
- Enforces one locally authorized device ID and one authorized WhatsApp package profile (`com.whatsapp` or `com.whatsapp.w4b`)

## WhatsApp handoff

The Android adapter uses `Intent.ACTION_SEND`, targets an installed official WhatsApp package, and supplies only the generated message. It does not select a recipient, simulate input, press Send, or mark the record sent. Successful launch transitions to `OPENED_IN_WHATSAPP`; sent confirmation is user-entered.

## Database design

Schema version 3 includes:

- `application_setting`
- `monitored_conversation`
- `incoming_notification`
- `parsed_rate`
- `validation_result`
- `calculation_rule`
- `calculation_result`
- `message_template`
- `destination_conversation`
- `automation_rule`
- `generated_message`
- `approval_record`
- `processing_event`
- `error_record`

Primary keys, foreign keys, unique fingerprints, checks, and status/time indexes are defined in SQLDelight. Committed `1.db`, `1.sqm`, and `2.sqm` assets are covered by an executable JDBC migration test.

## Dependency injection

`RateFlowComponent` constructs the shared workflow and store from repository, ID generator, platform services, and lifecycle scope. Platform runtimes provide concrete dependencies without a reflection-based DI framework.

## Security and privacy decisions

- Android backup disabled
- No Internet permission
- Application-private local databases
- Sensitive Android values use Keystore-backed AES-GCM encryption
- Source-content retention is user-controllable and age-limited
- Periodic WorkManager cleanup applies retention even when the UI is not reopened
- Backup files use passphrase-derived AES-GCM encryption; device authorization is excluded
- No message contents written to production logs
- No hardcoded credentials or release signing secrets
- Release signing reads four environment variables only
- No original-message template variable or forwarding operation
- No automatic approval, bulk send, background send, accessibility service, root, or unofficial API
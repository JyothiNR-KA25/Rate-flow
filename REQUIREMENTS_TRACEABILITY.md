# Requirements Traceability

Controlling requirements: `whatsapp_message_automation_requirements_updated (3).md`

Status date: 2026-12-23

| Requirement area | Status | Implementation evidence |
|---|---|---|
| Eligible WhatsApp notification capture | Implemented | Android notification listener, package allowlist, permission onboarding |
| Source conversation management | Implemented | Default-deny discovery, enable/disable, source default side, authorization binding |
| Destination conversation management | Implemented | Labels, type, active state, optional automation binding, and mandatory approval-time resolution when multiple destinations are active |
| FTS and G/S extraction | Implemented | Configurable labels, comma/decimal parsing, currency/unit stripping, strict missing/invalid/multiple detection |
| BUY/SELL identification | Implemented | Keyword, source default, keyword-then-source, manual required, conflict review |
| BUY/SELL formulas | Implemented | FTS ×0.99 / ×1.01 using decimal-safe arithmetic |
| Precision, rounding, formatting, bounds | Implemented | Per-rule precision/rounding, grouping preference, automation min/max |
| Automation rules | Implemented | Source, include/exclude, ANY/ALL, restricted regex, priority/conflict, extraction, calculation, template, destination |
| Generated message only | Implemented | Structured placeholders, unresolved-variable blocking, canonical original-message forwarding guard |
| Templates | Implemented | Create/edit/version/activate, live preview, required placeholders |
| Mandatory approval | Implemented | State machine and handoff eligibility policy; no disable switch |
| Approval corrections | Implemented | Generated text and destination edits invalidate approval; manual extracted-value correction and reprocess are audited |
| WhatsApp handoff | Implemented | Official ACTION_SEND only; no accessibility, background send, automatic recipient, or automatic Send |
| History and audit | Implemented | Processing stages, validation, rule/calculation/template details, edits, decisions, handoff, user confirmation, errors |
| Local persistence and migrations | Implemented | SQLDelight schema v3, v1 snapshot, 1.sqm/2.sqm, executable v1-to-current migration test |
| Local protection | Implemented | Android Keystore AES-GCM sensitive-value protection plus plaintext migration |
| Backup/restore | Implemented | Passphrase/PBKDF2/AES-GCM configuration backup; device bindings excluded; routing restored disabled |
| Retention/deletion | Implemented | Configurable retention, startup cleanup, WorkManager periodic cleanup, complete local deletion |
| No backend/cloud/AI/telemetry | Implemented | No Internet permission or remote services |
| Android/Windows screens | Implemented | Eight required screens: Dashboard, Sources, Destinations, Templates, Automation Rules, Approval, History, Settings; Settings includes calculation precision and rounding |
| Automated verification | Implemented | 130 passing checks across desktop, Android JVM, Android instrumentation, every option branch, migration, encryption, backup, store workflows, and controls on all required screens |
| Mobile visual responsiveness | Implemented | Shared breakpoints/wrapping/list-detail layouts; 25 states reviewed at 360 × 760 dp |
| Final physical-device 0.3.6 destination-review/light-theme/reset regression | External action pending | Requires the authorized Android device and exported backup |
| Release-signed APK | External credential pending | Build supports environment-only release credentials; private key not provided |

## Acceptance Criteria

All twelve software acceptance criteria are implemented in code. The 0.3.6 UI is restricted to requirements-defined workflows and supporting safety/diagnostic controls, with legacy configuration prevented from entering production processing. Production release remains contingent on final client configuration, physical-device regression, and private release signing credentials.

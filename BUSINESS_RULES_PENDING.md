# Business Rules and Release Decisions

The updated requirements approve the following production defaults:

- Calculation input: FTS by default, with configurable G/S Rate mapping.
- BUY formula: `FTS × 0.99`.
- SELL formula: `FTS × 1.01`.
- Decimal-safe arithmetic with configurable precision and rounding.
- Explicit BUY/SELL keyword, source default, keyword-then-source, or mandatory manual selection.
- Mandatory approval before a user-driven WhatsApp handoff.
- Recipient verification and manual Send inside WhatsApp.

## Implemented Configuration

- Configurable FTS and G/S Rate labels.
- Comma/decimal numeric parsing.
- Configurable currency/unit tokens to strip.
- Configurable calculation input field.
- Optional minimum/maximum accepted input.
- Configurable decimal precision, rounding mode, and grouped output formatting.
- Source-specific default BUY/SELL side.
- Automation rule source, included/excluded keyword, ANY/ALL, restricted-regex, priority, conflict, calculation, template, and destination bindings.
- Editable/versioned BUY and SELL templates.
- Audited manual extracted-value correction and reprocessing.
- Audited generated-message and destination changes with mandatory re-approval.

## Remaining Client Decisions

These are configuration/release decisions, not missing application engines:

- Final real-world FTS and G/S Rate label variations.
- Sanitized examples of all expected WhatsApp notification formats and edge cases.
- Final accepted minimum/maximum values for each source.
- Final precision and rounding mode per calculation rule.
- Final BUY and SELL template wording, punctuation, and date/time format.
- Final source-to-destination mappings and priorities.
- Final retention duration and whether source-content retention may be disabled.
- Final application name, package identifier, vendor, and release version policy.
- Release signing key ownership, storage, rotation, and recovery process.

## Production Release Checklist

- Load client-approved source, automation, calculation, template, and destination configuration.
- Verify every enabled automation rule has one unambiguous routing result.
- Execute sanitized fixture tests for valid, invalid, truncated, ambiguous, and conflicting notifications.
- Complete final RateFlow 0.3.7 physical-device destination-review, light-theme, reset/default-restoration, and backup regression.
- Verify recipient selection and manual Send using authorized WhatsApp conversations.
- Create and securely archive the private release signing key.
- Build, sign, install, and verify the release APK.
- Record privacy/security approval for encrypted local storage, retention, backup, and deletion behavior.

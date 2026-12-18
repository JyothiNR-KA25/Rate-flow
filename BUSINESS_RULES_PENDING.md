# Business Rules Pending

Production processing should stay disabled until every applicable item below is approved and configured. If enabled for testing, any demonstration rule/template configuration still blocks production handoff.

## Required client definitions

- Meaning and valid format of FTS
- Meaning and valid format of G/S Rate
- Authorized real incoming WhatsApp message examples, including edge cases
- Exact BUY identification rules
- Exact SELL identification rules
- Behavior when neither or both transaction types match
- Exact rate extraction labels, separators, ordering, and allowed repetitions
- Required versus optional fields
- Valid numerical ranges and sign rules
- Incomplete, suspicious, hidden, and truncated-message rules
- BUY calculation formula and parameters
- SELL calculation formula and parameters
- Decimal precision and rounding mode
- Effective dates and versioning rules for formulas
- Approved outgoing BUY template text
- Approved outgoing SELL template text
- Required template variables and formatting rules
- Recipient selection/mapping rules and whether mapping is technically supportable through official user-driven Android flows
- Retention period and whether raw-notification troubleshooting retention is authorized
- Final application name, package identifier, vendor, and versioning policy

## Questions for the team lead

1. What do FTS and G/S Rate mean in this business process?
2. Can you provide sanitized examples of valid, invalid, ambiguous, and truncated messages?
3. Are labels case-sensitive, and can values include commas, currency symbols, signs, or units?
4. Can one notification contain multiple rates or transactions? If so, how are they separated?
5. What are the exact BUY and SELL formulas?
6. Which source value is adjusted, and which other fields influence the result?
7. What precision is accepted on input and required on output?
8. What rounding rule is contractually required?
9. What validation ranges and cross-field checks apply?
10. What exact outgoing wording, punctuation, date, and time formats are approved?
11. Can templates vary by conversation, customer, or rule version?
12. How should source conversations map to intended recipients while preserving manual recipient verification?
13. Who may activate production configuration, and what approval/audit evidence is required?
14. How long should structured records, errors, and optional raw content remain locally?

## Temporary demonstration implementation

The following behavior is for test data only:

- Input format:

```text
FTS: 2650
G/S Rate: 85.50
BUY
```

- Transaction identification recognizes explicit standalone `BUY` and `SELL` keywords.
- BUY calculation: G/S Rate `+ 10`.
- SELL calculation: G/S Rate `- 10`.
- Rounding: fixed-point half-up to two decimals.
- Example generated content:

```text
Today's updated BUY rate is 95.50.

Thank you.
```

These are not client-approved assumptions. Every generated record is marked demonstration-only and cannot be handed to WhatsApp.

## Modules to replace or configure

- `DemonstrationRateParser`
- `ExplicitKeywordTransactionIdentifier`
- `DemonstrationValidator`
- `DemonstrationCalculationEngine`
- Seeded demonstration calculation rules
- Seeded BUY/SELL demonstration templates
- Production activation policy
- Any approved recipient mapping adapter

## Production activation checklist

- Business definitions approved in writing
- Sanitized fixtures added as tests
- Versioned parser and transaction rules implemented
- Validation ranges and error wording approved
- Fixed-point formulas and rounding verified against expected examples
- Templates and all variable requirements approved
- Production rule/template records marked non-demonstration
- Security and privacy review complete
- Authorized physical-device notification tests passed
- Manual WhatsApp recipient verification and Send flow passed
- Release signing and distribution process approved
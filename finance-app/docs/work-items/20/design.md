# Design

**Issue:** #20  
**Title:** Complete portfolio import feature

## Overview

Import portfolio data from an IBKR Flex Query result by reusing the existing accounts import design for column mapping and anonymization.

## Flow

1. User provides an IBKR Flex Query result file (same entry point style as accounts).
2. System presents a column-mapping step identical in design to the accounts import.
3. System applies anonymization using the same approach as accounts.
4. Mapped and anonymized data is imported as portfolio data.

## Design decisions

### Column mapping
- Reuse the accounts column-mapping UI and logic pattern.
- Map Flex Query columns to the expected portfolio fields.
- Same interaction model: user selects source column → target field.
- No new mapping mechanism.

### Anonymization
- Reuse the accounts anonymization design.
- Apply the same rules and treatment to sensitive fields in the portfolio data.
- No new anonymization mechanism.

### Consistency
- The overall import experience (file input → map → anonymize → import) must match the accounts flow so users do not need to learn a second pattern.

## Data notes

- Source is an IBKR Flex Query result.
- Target is the existing portfolio data model.
- Mapping and anonymization are display/transform steps only; no change to the accounts import itself.

## Out of scope

- Changes to the accounts import.
- Portfolio view / display work.
- New mapping or anonymization systems.

## Agentic instructions

- Treat this `design.md` as the live design document.
- Read only the live documents (`requirements.md`, `design.md`) and any linked ADRs.
- Status and open items go in `handoff.md` only.
- Do not duplicate content from the review documents.
- Implementation must stay minimal and reuse the accounts patterns exactly.

## Related ADRs

- None (reuse of existing accounts design).

## Open items

- None

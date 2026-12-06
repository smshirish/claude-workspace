# Design

**Issue:** #20  
**Title:** Complete portfolio import feature

## Overview

Import portfolio data from an IBKR Flex Query result by reusing the existing Accounts offline converter pattern (`mapping.json` + normalized CSV upload). No new in-app mapping UI.

## Flow

1. User prepares an IBKR Flex Query result file.
2. An offline converter (same pattern as Accounts) uses a `mapping.json` configuration to transform the Flex Query into a normalized CSV.
3. The normalized CSV is uploaded through the app (same upload entry point style as Accounts).
4. Anonymization is applied using the same stable-identifier approach as Accounts.
5. The result is imported as a portfolio snapshot via the existing IBKR parser and snapshot repository.

## Design decisions

### Column mapping — reuse offline converter pattern
- Do **not** introduce an in-app column-mapping UI.
- Reuse the Accounts approach: an offline converter driven by `mapping.json` produces a normalized CSV.
- The mapping configuration defines how Flex Query columns map to the expected portfolio fields.
- The user uploads the already-normalized CSV.

### Anonymization — reuse Accounts pattern
- Reuse the Accounts anonymizer.
- Accounts replaces `accountNumber` with stable `ANON-*` identifiers and stores the reverse mapping.
- For portfolio, apply the same stable-identifier treatment to the account identifier field(s) present in the Flex Query data.
- Anonymization happens before persistence. The reverse mapping is stored the same way as Accounts so display can resolve identifiers when needed.
- Sensitive field: the account identifier (consistent with Accounts). No additional sensitive fields are introduced unless they already exist in the Accounts pattern.

### Flex Query sections and parser
- The existing IBKR parser consumes separate `Open Positions` and `Trades` sections with their expected headers and required columns.
- The offline converter + `mapping.json` must produce output that satisfies those expected headers and required columns for each section.
- Required vs optional fields, date handling, and validation follow the existing parser’s rules.
- The mapped/normalized result is passed to the existing parser and snapshot repository. No new parser is introduced.

### Failure behavior
- Missing mappings, missing sections/columns, invalid rows, or anonymization-map errors must fail the import.
- Invalid input must not partially replace a stored snapshot.
- Observable failure (error message / no snapshot update) is required so the user can correct the source or mapping and retry.

## Data notes

- Source: IBKR Flex Query result.
- Intermediate: normalized CSV produced by the offline converter.
- Target: existing portfolio snapshot model via the existing parser and repository.
- No change to the Accounts import itself.

## Out of scope

- New in-app column-mapping UI.
- Changes to the Accounts import.
- Portfolio view / display work.
- New anonymization or parsing systems.

## Agentic instructions

- Treat this `design.md` as the live design document.
- Read only the live documents (`requirements.md`, `design.md`) and any linked ADRs.
- Status and open items go in `handoff.md` only.
- Do not duplicate content from the review documents.
- Implementation must stay minimal and reuse the Accounts offline converter + anonymization patterns exactly.

## Related ADRs

- None (direct reuse of existing Accounts design).

## Open items

- None

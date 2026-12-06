# Requirements

**Issue:** #19  
**Title:** Complete portfolio import feature

## Summary

Import portfolio data from an IBKR Flex Query result. The import must follow the same design pattern as the accounts import for column mapping and anonymization.

## Questions asked

- What is the source? → IBKR Flex Query result.
- What patterns must be reused? → Column mapping and anonymization, same as accounts.
- Design first? → Yes. Implementation after design is approved.

## Requirements

1. **Import from IBKR Flex Query**  
   A user must be able to provide an IBKR Flex Query result and import the portfolio data.

2. **Column mapping**  
   Column mapping must follow the same design pattern as the accounts import.  
   The user must be able to map Flex Query columns to the expected portfolio fields in the same way accounts columns are mapped.

3. **Anonymization**  
   Anonymization must follow the same design pattern as the accounts import.  
   Sensitive fields must be anonymized using the same approach used for accounts.

4. **Consistency with accounts**  
   The overall import flow (upload/provide file → map columns → anonymize → import) must feel the same as the accounts import.

## Acceptance criteria

- [ ] User can provide an IBKR Flex Query result.
- [ ] Column mapping works the same way as accounts.
- [ ] Anonymization works the same way as accounts.
- [ ] Portfolio data is imported successfully after mapping and anonymization.
- [ ] The flow is consistent with the accounts import pattern.

## Out of scope

- Changes to the accounts import itself.
- New anonymization or mapping mechanisms beyond what accounts already use.
- Portfolio view / display changes (separate work).

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

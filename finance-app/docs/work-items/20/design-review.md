# Design Review

**Issue:** #20  
**Date:** 2026-12-06  
**Status:** Open — needs revision

This file is a record of the review. The live design is `design.md`.

## Alignment with requirements

The design repeats the requested flow, but does not yet define enough detail to show how it will satisfy the requirements. In particular, "same as Accounts" is ambiguous because the Accounts mapping and anonymization flow is not an in-app mapping UI.

## Simplicity

The intent to reuse existing mechanisms is appropriate. However, the proposed user-selected source-column-to-target-field interaction implies a new UI/workflow rather than reuse of the current Accounts process. Clarify the intended reuse before choosing an implementation.

## Correctness / completeness

1. **Mapping approach is inconsistent with the existing Accounts flow.** Accounts uses an offline converter driven by `mapping.json` to produce the normalized CSV, then uploads that file through the app. It does not present a column-mapping screen. Decide whether Portfolio import should reuse that converter/configuration pattern or intentionally add a new in-app mapping UI.

2. **Anonymization is underspecified.** The current Accounts anonymizer replaces `accountNumber` with stable `ANON-*` identifiers and stores the reverse mapping. The design refers generally to sensitive portfolio fields without identifying them or defining whether identifiers are anonymized before persistence, resolved for display, or kept in a private mapping. Specify which Flex Query fields are sensitive and how stable anonymization applies consistently across positions and trades.

3. **Flex Query mapping and parser boundaries are undefined.** The existing IBKR parser consumes separate `Open Positions` and `Trades` sections with distinct headers and required columns. Define mapping behavior per section, required versus optional fields, date handling, validation, and how the mapped result reaches the existing parser and snapshot repository.

4. **Failure and verification behavior is not actionable.** The requirements and design do not define expected behavior for missing mappings, missing sections/columns, invalid rows, or anonymization-map errors. Add observable acceptance criteria and tests for these cases, including assurance that invalid input does not partially replace a stored snapshot.

## Accepted changes applied to design.md

- None. The design needs revision before implementation.

## Verdict

[ ] Approved  
[ ] Approved with changes (listed above and applied)  
[x] Needs revision

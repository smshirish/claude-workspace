# Design Review

**Issue:** #20  
**Date:** 2026-12-06  
**Status:** Follow-up review — needs revision

This file is a record of the review. The live design is `design.md`.

The initial design review was marked Accepted after the design revision. A follow-up check against the actual converter, parser, and portfolio model found that the revised design still assumes integration behavior those components do not currently provide.

## Alignment with requirements

The design names the Accounts offline converter and anonymizer, but does not yet explain how those single-table/account-specific tools can process the multi-section IBKR statement or preserve an account identifier in the portfolio data. The requirements remain too broad to verify that behavior.

## Simplicity

Reusing the existing approach is preferable to adding a new in-app mapping UI. However, the existing converter is account-specific; adapting it for two differently structured IBKR sections is not necessarily a simple reuse. The design should state the smallest necessary extension or a separate section-aware conversion step.

## Correctness / completeness

1. **The existing converter does not support the described Flex Query shape.** `CsvConverter` maps a single header row to a single output header and processes every subsequent row uniformly. `Main` also applies account-specific `accountType` handling, requires `asOfDate`, names its output `account_anony_<date>.csv`, and invokes an anonymizer that only targets `accountNumber`. The IBKR parser expects separate `Open Positions` and `Trades` sections, each with its own `Header` and `Data` rows. The design must define how section-aware mapping produces the exact input accepted by that parser, including report-date extraction and output files. Naming the existing converter alone does not close this integration gap.

2. **The proposed anonymized identifier has no place in the portfolio model.** `IbkrPosition` and `IbkrTrade` currently contain no account identifier field. Clarify whether the identifier is intentionally discarded, or must be added to the imported snapshot, anonymized before persistence, and resolved for display. If retained, define which Flex Query field(s) map to it and how the stable reverse mapping is shared across both sections and imports.

3. **Failure and verification details are still incomplete.** The design says invalid input must not partially replace a snapshot, but gives no test approach for the new conversion path, cross-section validation, anonymization-map failures, or persistence behavior. Define tests that exercise representative Flex Query input through conversion and import, and assert that rejected input leaves the existing snapshot unchanged.

## Required design updates

- Specify the supported input and output contracts for each IBKR section and how conversion feeds the existing parser.
- Resolve whether account identifiers are retained in the model or discarded, and define the corresponding anonymization/display behavior.
- Add a test approach that covers successful end-to-end conversion/import and the failure cases above.

## Verdict

[ ] Approved
[ ] Approved with changes (listed above and applied)  
[x] Needs revision

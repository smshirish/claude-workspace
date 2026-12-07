# Design Review

**Issue:** #22  
**Status:** Closed — accepted changes applied to design.md

## Alignment with requirements

All 22 requirements are addressed:
- Req 1–4: `ACCOUNTS` data type and two plugins integrated into the existing framework; unrecognised files list supported formats.
- Req 5–8: Bank sheet parsing drops summary rows, validates account types, enforces single as-of date.
- Req 9–13: Anonymisation maps account numbers to `ANON-NNNN`, mapping persisted on confirm only; Finance App format not anonymised.
- Req 14: Finance App CSV uses existing validators.
- Req 15–17: Validation errors reported with row/column; preview shows real numbers; confirm disabled with errors.
- Req 18–19: Confirm replaces snapshot for the same date; re-import leaves mapping unchanged.
- Req 20–21: Upload form removed, Import link added to Accounts page; Portfolio/Trades unchanged.
- Req 22: Template elements use required `data-testid` attributes.

## Simplicity

The design reuses the existing #20 framework (`ImportPluginRegistry`, `ImportApplicationService`, `ImportController`, `PendingImport`, `ImportTarget`) without rework. New components are minimal and focused: two plugins, one import target, one repository implementation, one anonymiser service. The confirmation flow is clear: load mapping → assign ANON ids → write mapping → write snapshot, with compensation on failure.

Dead code left in place (`ImportAccountsUseCase`, `ImportResult`, `AccountFileParser`, etc.) is documented for later cleanup.

## Correctness / completeness

**Detection:** Two disjoint header sets ensure at most one Accounts plugin matches; Portfolio/Trades files uploaded as Accounts give the expected unrecognised-format error listing "Bank accounts sheet" and "Finance App accounts CSV".

**Parsing:** 
- Raw sheet: summary rows (first column empty) are dropped; date parsing handles `dd-MMM-yy` case-insensitively. Single date enforcement is applied to successfully parsed dates; malformed dates are reported as errors first.
- Finance App CSV: delegates to existing `AccountCsvRowValidator` and `AccountCsvSchemaValidator`; extra trailing columns allowed per req 14.

**Anonymisation:** Follows the same rules as `tools/csv-converter`: existing `ANON-NNNN` entries are reused; new numbers get sequential ids; duplicates in a file share one id; existing entries are never removed. Invalid keys (`FOO-1`, `ANON-x`) cause an exception. If the mapping file did not exist, a new one is started. Mapping written before snapshot ensures a snapshot never references a missing ANON id; compensation restores prior entries if snapshot write fails.

**File reload:** `JsonFileAccountIdResolver` reloads on file change (detected via `lastModified` + `size`); imports always see new entries due to growing file size, so change detection is reliable for this use case.

**Error handling:** All error cases from the requirements are covered: bad date formats, bad numbers, missing required values, unknown account types, future dates, header-only files, two distinct dates, unreadable/invalid mapping file, missing mapping file path, and mismatched file type.

**Preview:** Shows real/as-given numbers; mapping file is not accessed during preview.

**Confirm:** Redirects to `/accounts?asOfDate=…&importSuccess=true&importCount=…` on success; on `AccountImportException`, the Import page re-renders with `confirmError` and the pending import stays in the session for retry.

**Accounts page:** Upload form and endpoint removed; Import link added (empty state and near title); sorting, filtering, totals, snapshot selector unchanged.

## Test approach coverage

Each acceptance criterion maps to test coverage:

| AC | Test | Notes |
|---|---|---|
| 1 | `BankAccountsSheetPluginTest` (unit) + `AccountImportIntegrationTest` | Sample file format detection, as-of date, row count, no errors |
| 2 | `BankAccountsSheetPluginTest` | Summary rows dropped; BOM and trailing empty column handled |
| 3 | `AccountImportIntegrationTest` + `AccountsImportTargetTest` | Preview shows real numbers; mapping unchanged after preview |
| 4 | `AccountImportIntegrationTest` + E2E scenario 1–2 | Confirm saves ANON snapshot; Accounts page shows real numbers; mapping created with 19 entries |
| 5 | E2E scenario 3 + `AccountsImportTargetTest` | Re-import leaves mapping and account count unchanged |
| 6 | E2E scenario 4 | New number gets next free ANON id; existing ids kept |
| 7 | `FinanceAppAccountsCsvPluginTest` + E2E scenario 5 | Finance App format detection; numbers stored as given; mapping not created |
| 8 | `BankAccountsSheetPluginTest`, `FinanceAppAccountsCsvPluginTest`, E2E scenario 6 | All invalid cases: bad number, bad date, two dates, bad account type, header only, future date |
| 9 | `BankAccountsSheetPluginTest`, E2E scenario 7 | Blank and missing `accountType` both default to `SAVINGS` |
| 10 | `JsonFileAnonymisationMappingRepositoryTest`, `AccountsImportTargetTest`, E2E scenario 8 | Unreadable mapping file, invalid key, missing file, missing path all handled correctly |
| 11 | `BankAccountsSheetPluginTest`, `AccountImportIntegrationTest`, E2E scenario 9 | Portfolio/Trades file uploaded as Accounts shows unrecognised format error |
| 12 | `AccountControllerTest`, E2E scenario 10 | Accounts page has Import link, no upload form; sort/filter/total/snapshot-selector work |
| 13 | E2E setup rules | Mapping file at temporary path; small fixtures under `e2e/data/` |
| 14 | Integration and E2E rules | Portfolio and Trades tests unchanged |

The test approach is comprehensive, covers all edge cases, and verifies data consistency (snapshot holds only ANON ids; mapping file holds all entries).

## Accepted changes applied to design.md

- Added link to ADR-0003 in "Related ADRs" section.

## Verdict

- [x] Approved with changes (listed above and applied)

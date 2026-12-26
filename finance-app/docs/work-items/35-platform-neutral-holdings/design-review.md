# Design Review

**Issue:** #35  
**Status:** Closed — accepted changes applied to design.md

## Alignment with requirements

All seven requirements are addressed:

- **R1 (platform required):** Validated in `Holding` compact constructor; `HoldingsImport` checks every holding's platform matches the import's platform.
- **R2 (platform in imports list):** `HoldingsImportRecord` includes platform; `findAllImports()` reads filenames only (preserves ADR-0008's principle).
- **R3 (neutral model):** Types `Holding`, `HoldingsImport`, `HoldingsImportRecord` are platform-agnostic; IBKR-specific code stays in import formats and `IbkrSnapshot`.
- **R4 (IBKR imports have platform IBKR):** Both Flex Query and Activity Statement parsed into `IbkrSnapshot`; `PortfolioImportTarget` creates `HoldingsImport` with `IbkrSnapshot.PLATFORM = "IBKR"`.
- **R5 (pre-existing files load as IBKR unchanged):** File names preserved (`ibkr-positions-<id>.csv`); files only read, never rewritten; backward compatibility automatic.
- **R6 (platform column shows platform):** Template changed from hardcoded `<td>IBKR</td>` to `<td th:text="${row.platform()}"></td>`; `HoldingRow` carries platform.
- **R7 (no other visible change):** All existing tests renamed/adjusted for new types but expected values unchanged; portfolio behavior identical with IBKR data only.

## Simplicity

The design is straightforward:

- Renaming (`IbkrPosition` → `Holding`) is clear and justified.
- Platform as first field in `Holding` and `HoldingsImport` is a sensible structural choice.
- File naming scheme (`<platform lowercase>-positions-<id>.csv`) naturally extends ADR-0008.
- Data flow is simple: parse IBKR format → create `HoldingsImport` with platform → save with platform-keyed filename → list by scanning filenames → show in table.

No over-engineering or unnecessary abstraction. Each change serves a clear purpose.

## Correctness / completeness

All acceptance criteria have test coverage:

| Criterion | Test coverage |
|-----------|---|
| Holding without platform or blank rejected (R1) | `HoldingTest` validates null, empty, blank |
| Listing imports gives platform (R2) | `CsvFileHoldingsRepositoryTest.findAllImports` returns platform |
| Flex Query and Activity Statement import with platform IBKR (R4) | Plugin tests + E2E specs for both formats |
| Pre-existing files load as IBKR with existing id; bytes unchanged (R5) | `CsvFileHoldingsRepositoryTest` with bare-date and stamped fixtures |
| Platform column shows holding's platform; other platform shows that name (R6) | `PortfolioColumnsWebTest` with UBS and IBKR stubs |
| Existing tests pass unchanged (R7) | All existing specs and MockMvc tests use new types with same expectations |

The test approach section clearly names each test and specifies what it verifies. E2E coverage includes new spec `platform-neutral-holdings.spec.ts` for the neutral-platform aspect plus three existing specs running unchanged.

The only flagged open item is the platform naming constraint `[A-Z0-9]+`, which is appropriately escalated in risks: B-43 (neutral CSV import) must handle platform normalization or rejection.

## Accepted changes applied to design.md

- Extracted platform-keyed file naming decision into ADR-0009 and updated "Related ADRs" section to link it.
- Removed "candidate for design review" note from that section.

## Verdict

- [x] Approved with changes (listed above and applied)

**Summary:** Design addresses all requirements, test approach covers all acceptance criteria, backward compatibility is preserved. Platform-keyed file naming decision documented in ADR-0009. Ready for unit test stage.

# Design Review

**Issue:** #20  
**Status:** Closed — approved as-is

## Alignment with requirements

The design fully aligns with all 18 requirements:

- **Navigation & data-type selector (R1–2):** `nav-import-link` in nav.html, `import-datatype-select` with `ImportDataType` enum supporting future types.
- **File upload (R3):** Single-file CSV control with drag-and-drop, `import-file-input` and `import-dropzone` testids.
- **Format detection (R4–5):** Two plugins (Flex Query, Activity Statement) in registry; unrecognized formats throw `UnrecognisedFormatException` with format list.
- **Flex Query parsing (R6–8):** `IbkrFlexQueryPlugin` reads only `DATA,POST` rows, converts `dd/MM/yyyy` ReportDate to ISO 8601, maps 10 columns correctly.
- **Activity Statement parsing (R9):** `IbkrActivityStatementPlugin` reads `"Open Positions","Data"` rows, keeps Report Date as-is, parses optional Trades section.
- **Preview (R10–11):** `ImportPreview` record displays format, as-of date, row count, table with `import-row--error` highlighting and annotated errors; Confirm button disabled when errors present.
- **Validation (R12–13):** `CsvImportSupport` validates required columns, empty cells, numeric fields, and date format; `ParseResult` collects all errors simultaneously.
- **Confirm and save (R14–15):** Uses existing `IbkrSnapshotRepository.save` to replace by as-of date; redirects to `/portfolio` after save.
- **Remove per-page upload (R16):** Identified lines to remove from portfolio.html and PortfolioController.
- **Plugin architecture (R17–18):** Clean `ImportFormatPlugin<D>` port; `ImportPluginRegistry` as single registration point; controller imports only use-case ports.

## Simplicity

The design is straightforward:

- **State flow:** Simple session-based state machine (preview → confirm → save) with no complex branching.
- **Plugin interface:** Minimal, focused interface (detect, parse, map, metadata) with clear separation of concerns.
- **Reuse:** Leverages existing snapshot save mechanism and CSV parsing utilities; avoids duplicating logic.
- **Error handling:** Centralized validation in `CsvImportSupport`; single exception type for format detection failure.

One deliberate tradeoff: Activity Statement trades are still parsed and saved even though not shown in the preview. This keeps the Realised P&L section functional without requiring a separate save path. The design acknowledges this is acceptable.

## Correctness / completeness

The design is correct and complete:

- **Date handling:** Flex Query dates converted from `dd/MM/yyyy` to ISO 8601 (`LocalDate`) correctly; Activity Statement dates already ISO 8601.
- **Error reporting:** All 10 mapped columns are required (R12); errors include row number (1-based), column name, and descriptive message.
- **Missing-column errors:** Reported on row 1 (header line), not on first data row; matches fixture test expectations.
- **Session storage:** `PendingImport` marked `Serializable` for HTTP session; session timeout between preview and confirm safely redirects to `/import`.
- **Snapshot replacement:** Existing `IbkrSnapshotRepository.save` already replaces by date; re-importing same as-of date overwrites previous snapshot.
- **Removal cleanup:** Design lists classes to delete; notes that `CsvSchemaException` etc. should only be deleted if no other code references them (e.g., Accounts upload may still use them).

## Test approach coverage

The design's test approach comprehensively covers all 12 acceptance criteria across three layers:

| Acceptance Criterion | Unit Test | MockMvc | E2E |
|---|---|---|---|
| Flex happy path (upload, format, date, row count, Confirm enabled) | `IbkrFlexQueryPluginTest` parses sample file | — | Line 202–205 |
| Flex confirm & redirect | `ImportApplicationServiceTest.confirm` | `ImportControllerTest` confirm flow | Line 205 |
| Flex re-import replaces snapshot | — | — | Line 206 |
| Activity Statement happy path | `IbkrActivityStatementPluginTest` parses fixture | — | Line 207–210 |
| Activity Statement confirm & redirect | — | — | Line 210 |
| Bad number error highlighting | Plugin tests for bad_number | — | Line 211–214 |
| Missing column error | Plugin tests for missing_column | — | Line 215–216 |
| Unrecognized format error | `ImportPluginRegistryTest`, `ImportApplicationServiceTest` | — | Line 216–218 |
| Error recovery (clear errors on new upload) | — | — | Line 219–220 |
| Navigation link present and functional | — | — | Line 201 |
| Portfolio upload widget removed | — | `PortfolioControllerTest` (404/405) | Line 221 |
| Plugin architecture isolated | `ImportPluginRegistryTest`, `ImportApplicationServiceTest` | — | — |

All acceptance criteria have adequate test coverage.

## Accepted changes applied to design.md

None. The design is approved as-is.

## ADRs

No new ADRs required. The design reuses existing snapshot-replacement behavior (R14), and all architectural decisions (session-based pending state, plugin registry, trades in Activity Statement) are well-documented in the design or requirements. The existing ADR-0001 reference for table styling is sufficient.

## Verdict

[x] Approved  
[ ] Approved with changes (listed above and applied)  
[ ] Needs revision

The design is well-structured, complete, and correctly implements all requirements. The plugin architecture is clean and extensible for future import formats. Test coverage is comprehensive across unit, integration, and E2E layers. The decision to keep Activity Statement trades in the parsed data (even though not previewed) is a sensible tradeoff documented in Risks.

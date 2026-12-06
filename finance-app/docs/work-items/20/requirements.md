# Requirements

**Issue:** #20  
**Title:** GUI Import — Portfolio (B-21)

## Summary

A new Import page in the web GUI lets authenticated users upload a Portfolio data file, automatically detect its format, preview the mapped rows (with inline validation errors), and confirm to save a snapshot keyed by the as-of date. Two format plugins ship in this release: IBKR Flex Query CSV and the existing IBKR Activity Statement CSV. The existing per-page CSV upload on the Portfolio page is removed; all CSV import routes through the Import page. The plugin interface is generic so that additional data types (Accounts) and formats can be added later without reworking the import workflow.

## Questions asked

- What is the as-of date source for the Flex Query format? → `ReportDate` column of the first `DATA,POST` row; format DD/MM/YYYY.
- Does the preview show raw file columns or mapped domain columns? → Mapped domain columns (Symbol, Description, Asset Class, Currency, Quantity, Cost Basis, Mark Price, Position Value, Unrealized P&L, Report Date).
- Should any row error block the whole import, or just bad rows? → Any problem row blocks the entire import; nothing is saved until a clean file is uploaded.
- What replaces the per-page upload UI on the Portfolio page? → Nothing; the page just loses the upload widget. Import is accessed via the nav.

## Requirements

### Navigation and page

1. A new "Import" link appears in the main navigation for authenticated users, navigating to `/import`.
2. The Import page presents a data-type selector. The only selectable option in this release is "Portfolio". The architecture must support additional data types (e.g., Accounts) without reworking the page or workflow.

### File upload

3. The Import page provides a file-upload control (file-picker and drag-and-drop) that accepts a single CSV file. No format selection is shown; detection is automatic.

### Format detection

4. On upload the application inspects the file content and identifies the format via a registered plugin. Two plugins ship in this release:
   - **IBKR Flex Query CSV**: detected when the first data row begins with `HEADER,POST` (columns 1 and 2 are the row-type and section-code markers).
   - **IBKR Activity Statement CSV**: detected when the first row contains `"Open Positions","Header"` (quoted section/marker structure used by the existing upload).
5. If the file matches no registered plugin, the page shows a clear error message that lists the supported format names and does not proceed to preview.

### Parsing and mapping — IBKR Flex Query CSV

6. The plugin reads only `DATA,POST` rows; `HEADER` rows and all non-POST sections (e.g., `RATE`) are ignored.
7. The as-of date is taken from the `ReportDate` field of the first `DATA,POST` row. The file date format is DD/MM/YYYY; the application converts it to ISO 8601 (YYYY-MM-DD) for storage and display.
8. The following columns are mapped to domain fields:

   | File column | Domain field |
   |---|---|
   | Symbol | Symbol |
   | Description | Description |
   | AssetClass | Asset Class |
   | CurrencyPrimary | Currency |
   | Quantity | Quantity |
   | CostBasisMoney | Cost Basis |
   | MarkPrice | Mark Price |
   | PositionValue | Position Value |
   | FifoPnlUnrealized | Unrealized P&L |
   | ReportDate | Report Date |

### Parsing and mapping — IBKR Activity Statement CSV

9. The plugin reads only `"Open Positions","Data"` rows (existing behaviour). The as-of date is taken from the `Report Date` column (already ISO 8601). Column mapping is unchanged from the existing Portfolio upload.

### Preview

10. After a successful upload and parse (no blocking errors), the page displays:
    - Detected format name.
    - As-of date (YYYY-MM-DD).
    - Row count.
    - A table of all mapped portfolio rows.
    - A Confirm button.
11. If the file has validation errors (see R12), the preview table is shown with problem rows highlighted and each error annotated with its row number, column name, and a description of the problem. The Confirm button is disabled until a file with no errors is uploaded.

### Validation

12. Each of the following conditions on any `DATA` row is a validation error that blocks confirmation:
    - A required column is missing or empty.
    - A numeric field (Quantity, Cost Basis, Mark Price, Position Value, Unrealized P&L) contains a non-numeric value.
    - The date field (ReportDate / Report Date) cannot be parsed in the expected format.
13. All errors across all rows are reported simultaneously; the user does not fix errors one at a time.

### Confirm and save

14. Clicking Confirm on a valid preview saves the imported rows as a Portfolio snapshot keyed by the as-of date. If a snapshot already exists for that date it is replaced (same behaviour as the Accounts snapshot-by-date feature).
15. After a successful save the user is redirected to the Portfolio page, which reflects the newly imported data.

### Remove existing per-page upload

16. The CSV upload widget on the Portfolio page is removed. No other per-page upload UI is introduced.

### Plugin architecture

17. Each format plugin exposes three operations: format detection (content → boolean), parsing (raw file → list of typed rows + as-of date + errors), and mapping (typed rows → domain model). The workflow layer depends only on a plugin interface, not on any specific format.
18. The plugin registry is the single place where format plugins are registered; adding a new plugin requires no changes to the workflow controller or preview/confirm logic.

## Acceptance criteria

**Happy path — IBKR Flex Query CSV**

- [ ] Uploading `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv` on the Import page (data type: Portfolio) shows a preview with format "IBKR Flex Query", as-of date 2026-12-04, 18 rows, no errors, and an enabled Confirm button.
- [ ] Clicking Confirm saves the snapshot; the Portfolio page displays the 18 imported positions.
- [ ] Re-importing the same file (same as-of date) and confirming replaces the snapshot; row count remains 18.

**Happy path — IBKR Activity Statement CSV**

- [ ] Uploading `e2e/data/portfolio_ibkr_valid_2026-11-30.csv` shows a preview with format "IBKR Activity Statement", as-of date 2026-11-30, 5 rows, no errors, and an enabled Confirm button.
- [ ] Clicking Confirm saves the snapshot; the Portfolio page displays the 5 imported positions.

**Error cases**

- [ ] Uploading `e2e/data/portfolio_ibkr_invalid_bad_number.csv` shows the preview with the bad row(s) highlighted, each error showing row number, column name, and problem; Confirm is disabled.
- [ ] Uploading `e2e/data/portfolio_ibkr_invalid_missing_column.csv` shows a missing-column error with row and column detail; Confirm is disabled.
- [ ] An unrecognised file format shows an error message listing "IBKR Flex Query" and "IBKR Activity Statement" as supported formats; no preview is shown.
- [ ] After uploading a file with errors, uploading a valid file clears all errors and shows a valid, confirmable preview.

**Navigation and removal**

- [ ] An "Import" link is present in the main navigation and navigates to `/import`.
- [ ] The Portfolio page no longer contains a CSV upload widget.

**Plugin architecture**

- [ ] The format-detection, parsing, and mapping logic for each format is isolated in its own plugin class; the workflow controller imports only the plugin interface.

## Out of scope

- Accounts import (a later extension; the architecture must remain generic for it).
- IBKR `.xlsx` format (a later plugin).
- PDF input.
- Other brokers or data sources.
- A user-defined column-mapping UI.
- Import history, audit log, or undo.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/20/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

The existing Portfolio CSV upload is implemented under the Portfolio page; find and remove it as part of this feature. The two sample files referenced in the acceptance criteria are already committed to the repository.

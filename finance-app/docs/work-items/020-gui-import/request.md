# Work Item: 020 - GUI Import — Portfolio (B-21)

**Status:** `In Progress`  
**Created:** 2026-12-06  
**Issue:** #20  
**Title:** GUI Import — Portfolio (B-21)

## 1. Objective

A new Import page in the web GUI lets authenticated users upload a Portfolio data file, automatically detect its format, preview the mapped rows (with inline validation errors), and confirm to save a snapshot keyed by the as-of date. Two format plugins ship in this release: IBKR Flex Query CSV and the existing IBKR Activity Statement CSV. The existing per-page CSV upload on the Portfolio page is removed; all CSV import routes through the Import page. The plugin interface is generic so that additional data types (Accounts) and formats can be added later without reworking the import workflow.

## 2. Context & Background

### Questions asked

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

## 3. Acceptance Criteria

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

## 4. Constraints & Out of Scope

- Accounts import (a later extension; the architecture must remain generic for it).
- IBKR `.xlsx` format (a later plugin).
- PDF input.
- Other brokers or data sources.
- A user-defined column-mapping UI.
- Import history, audit log, or undo.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/20/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

The existing Portfolio CSV upload is implemented under the Portfolio page; find and remove it as part of this feature. The two sample files referenced in the acceptance criteria are already committed to the repository.

## Original request

*Feature Request: 20-gui-import (B-21, issue #20)*

### What it does

A generic import workflow on a new Import page in the web GUI. It cleans, transforms and imports data without manual editing, replacing the offline tools/csv-converter and pdf_to_excel.py steps. Formats are plugins, so new data types and formats can be added later. The first version covers Portfolio only; Accounts follows later. (Backlog B-21, idea I-11, goals G-A1 and G-A2.)

### User trigger

A new "Import" item in the nav. The user picks the data type (Portfolio), uploads a file, checks the preview, then confirms. The existing per-page CSV upload UI is removed; CSV upload lives on the Import page only.

### Happy path

- The app detects the format from the file content. Two format plugins ship:
  - IBKR Flex Query CSV, as in `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv`.
  - The existing IBKR CSV format, as in `e2e/data/portfolio_ibkr_*.csv`.
- IBKR Flex Query CSV layout: first column is HEADER/DATA, second column is a section code.
  - Section POST is the open positions (18 rows in the sample). Columns: Symbol, Description, AssetClass, CurrencyPrimary, Quantity, CostBasisMoney, MarkPrice, PositionValue, FifoPnlUnrealized, ReportDate.
  - Section RATE is FX rates (11,310 rows in the sample).
  - Dates are DD/MM/YYYY (for example 04/12/2026). ReportDate gives the as-of date.
- The app handles date formats and section/header handling itself, so the user does no manual editing.
- The preview shows the mapped rows in a table, with the detected format, the as-of date and row counts.
- On confirm, the data is stored as a snapshot keyed by its as-of date. Re-importing the same date replaces that snapshot (same behaviour as Accounts feature 2.7).
- The import mechanism is generic: each format is a plugin (format detection, parsing and mapping), and the workflow supports different data types and mapping formats, so Accounts and others can be added later without reworking the workflow.

### Failure / edge cases

- Any problem row (bad date, bad number, missing column) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, and nothing is saved until a fixed file is uploaded.
- An unrecognised format gives a clear error that lists the supported formats. Nothing is imported.

### Out of scope

- Accounts import (a later extension; the design must stay generic for it)
- IBKR .xlsx format (a later plugin)
- PDF input (pdf_to_excel.py)
- Other brokers
- A user-defined column-mapping UI
- Import history or undo

### Dependencies

- Portfolio MVP (#13) and its existing IBKR CSV upload, which this feature moves to the Import page.
- Accounts snapshot-by-date behaviour (feature 2.7) is a reference only.

# Feature Request: 20-gui-import (B-21, issue #20)

## What it does
A generic import workflow on a new Import page in the web GUI. It cleans, transforms and imports data without manual editing, replacing the offline tools/csv-converter and pdf_to_excel.py steps. Formats are plugins, so new data types and formats can be added later. The first version covers Portfolio only; Accounts follows later. (Backlog B-21, idea I-11, goals G-A1 and G-A2.)

## User trigger
A new "Import" item in the nav. The user picks the data type (Portfolio), uploads a file, checks the preview, then confirms. The existing per-page CSV upload UI is removed; CSV upload lives on the Import page only.

## Happy path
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

## Failure / edge cases
- Any problem row (bad date, bad number, missing column) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, and nothing is saved until a fixed file is uploaded.
- An unrecognised format gives a clear error that lists the supported formats. Nothing is imported.

## Out of scope
- Accounts import (a later extension; the design must stay generic for it)
- IBKR .xlsx format (a later plugin)
- PDF input (pdf_to_excel.py)
- Other brokers
- A user-defined column-mapping UI
- Import history or undo

## Dependencies
- Portfolio MVP (#13) and its existing IBKR CSV upload, which this feature moves to the Import page.
- Accounts snapshot-by-date behaviour (feature 2.7) is a reference only.

# Feature Request: 21-trade-import (B-21 follow-up, issue #21)

## What it does
Adds **Trades** as a second data type on the existing Import page (built in #20 for Portfolio). It cleans, transforms and imports an IBKR Flex Query trades file without manual editing. Reuse the #20 design (`docs/work-items/20/design.md`) and its generic plugin architecture: add a new format plugin, a new `ImportDataType` value and a new import target. Do not rework the import workflow, controller or preview/confirm flow.

## User trigger
On the Import page the user picks the data type **Trades**, uploads a file, checks the preview, then confirms. Same page, same steps as the Portfolio import.

## Happy path
- The app detects the format from the file content. One format plugin ships for Trades:
  - **IBKR Flex Query Trades CSV**, as in `e2e/sample_data/sanitised_sample_TradesFlexMyFInAppv1.csv`.
- Trades file layout (no HEADER/DATA prefix columns, unlike the portfolio Flex file):
  - Line 1 is the trades header: `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary`. Detection keys on this header.
  - Trade rows follow (639 in the sample), until a second header line `Date/Time,FromCurrency,ToCurrency,Rate,,,,`.
  - That second section is FX rates (11,310 rows in the sample). It is ignored.
  - DateTime is `DD/MM/YYYY HH:mm` (for example `09/08/2026 19:59`).
  - Numbers can be negative and have many decimals (for example `-16.329664`). Quantity is negative for sells.
- Column mapping to the existing `IbkrTrade` domain record:

  | File column | Domain field |
  |---|---|
  | Symbol | Symbol |
  | DateTime | Date/Time |
  | Quantity | Quantity |
  | TradePrice | Trade Price |
  | Proceeds | Proceeds |
  | IBCommission | Commission |
  | FifoPnlRealized | Realised P&L |
  | CurrencyPrimary | Currency |

- The as-of date is the latest trade DateTime in the file, as a date (2026-12-04 for the sample). The preview also shows the date range (earliest to latest trade date).
- The preview shows the mapped rows in a table, with the detected format, the as-of date, the date range and the row count.
- On confirm, trades are stored as their **own dataset**, independent of Portfolio snapshots. Each Trades import **replaces the whole stored trade list** (the file is a full extract).
- The Realised P&L table on the Portfolio page reads from this Trades dataset (with the existing CHF conversion). After confirm the user is redirected to the Portfolio page, which shows the imported trades.

## Failure / edge cases
- Same rules as #20: any problem row (bad date/time, bad number, missing or empty required column) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, and nothing is saved until a fixed file is uploaded. All errors are reported at once.
- A file with the header but no trade rows is an error ("no trades found"). Nothing is imported.
- An unrecognised format gives a clear error that lists the supported formats for the selected data type. Nothing is imported.
- Uploading a Portfolio file with data type Trades (or the reverse) is an unrecognised format for that data type.

## Acceptance criteria (for the spec agent to refine)
- Uploading the sample trades file with data type Trades shows format "IBKR Flex Query Trades", as-of date 2026-12-04, date range 2026-01-05 to 2026-12-04, 639 rows, no errors, enabled Confirm.
- Confirm saves; the Portfolio page Realised P&L table shows 639 trades.
- Re-importing the same file replaces the trades; count stays 639.
- Invalid fixtures (bad number, bad date/time, missing column) show row/column errors and disable Confirm. Test agents create small fixtures under `e2e/data/` (for example `trades_flex_invalid_bad_number.csv`); do not use the full sample for error cases.
- Portfolio import (#20) keeps working unchanged.

## Out of scope
- Importing the FX rate section (RATE / Date/Time,FromCurrency,ToCurrency,Rate) — a later item.
- Merging or de-duplicating trades across imports; per-date trade snapshots.
- Other brokers, .xlsx, PDF, user-defined column mapping, import history or undo.
- Changing the Portfolio import or its formats. Trades parsed by the IBKR Activity Statement Portfolio plugin are not part of this item; flag in handoff whether they should also feed the Trades dataset.

## Dependencies
- #20 GUI Import (Portfolio): Import page, plugin interface, registry, preview/confirm flow. Reuse it.
- Existing `IbkrTrade` record and the Realised P&L section on the Portfolio page.

## Update 2026-12-06 (user)
- The trades file now has a `TradeID` column (last column, unique per trade). Header: `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID`. Store it on each trade.
- Activity Statement Portfolio imports also save their trades to the Trades dataset, unless they duplicate trades already stored. Activity Statement trades have no TradeID.

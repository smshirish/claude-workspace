# Work Item: 021 - Trade Import (IBKR Flex Query Trades)

**Status:** `Done`  
**Created:** 2026-12-06  
**Issue:** #21  
**Title:** Trade Import (IBKR Flex Query Trades)

## 1. Objective

Adds **Trades** as a second data type on the Import page built in #20. A new format plugin, "IBKR Flex Query Trades", detects, parses and validates an IBKR Flex Query trades CSV. The preview shows mapped rows, as-of date, date range and row count. On confirm, the trades replace the whole stored trade list, kept apart from Portfolio snapshots. Trades carry a unique TradeID. Activity Statement Portfolio imports also add their trades to this list, skipping duplicates. The Realised P&L table on the Portfolio page reads from this dataset. The #20 workflow, controller and preview/confirm flow are reused, not reworked.

## 2. Context & Background

### Questions asked

- Where does format detection key? → The first line is exactly the trades header `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID`.
- What happens to the FX rates section? → Ignored (starts at the line `Date/Time,FromCurrency,ToCurrency,Rate` (followed by empty columns)).
- Merge or replace on re-import? → Replace the whole stored trade list.
- Do row errors block the import? → Yes, as in #20: any problem row blocks it, all errors reported at once.
- Should Activity Statement trades also feed the Trades dataset? → Yes (user, 2026-12-06): a Portfolio import in the IBKR Activity Statement format also adds its trades to the Trades dataset, skipping duplicates.
- How are trades identified? → The Flex trades file has a `TradeID` column (unique per trade, user-added 2026-12-06). Activity Statement trades have no TradeID.

## Requirements

### Data type and detection

1. The Import page data-type selector offers "Trades" in addition to "Portfolio". Selecting it uses only Trades plugins.
2. A new `ImportDataType` value `TRADES` and a new import target (save trades as their own dataset) are added. The #20 plugin interface, registry, controller and preview/confirm flow are reused without rework.
3. One Trades plugin ships: **IBKR Flex Query Trades**. It is detected when line 1 is exactly the header `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID`.
4. A file that matches no plugin for the selected data type gives an error listing the supported formats for that data type (here "IBKR Flex Query Trades"). Nothing is imported. A Portfolio file uploaded as Trades, or a trades file uploaded as Portfolio, is unrecognised.

### Parsing and mapping

5. Trade rows are the lines after the header up to the second header line `Date/Time,FromCurrency,ToCurrency,Rate` (followed by empty columns) (or end of file). That second section (FX rates) and everything after it is ignored. There are no HEADER/DATA prefix columns.
6. Columns map to the `IbkrTrade` record:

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
   | TradeID | Trade ID |

6a. `IbkrTrade` gains a `tradeId` field (String). It is required for Flex trades and empty (null) for trades from the Activity Statement format. Existing callers and stored trade files without the field keep working (missing = null).

7. DateTime format is `DD/MM/YYYY HH:mm` (e.g. `09/08/2026 19:59`). Numbers may be negative and have many decimals (e.g. `-16.329664`); Quantity is negative for sells. Values are parsed without loss of precision.
8. The as-of date is the latest trade DateTime in the file, as a date (2026-12-04 for the sample). The date range is the earliest to the latest trade date.

### Validation

9. Any problem row blocks the import: unparseable date/time, unparseable number, a missing or empty required column (TradeID is required), or a TradeID that appears more than once in the file. Each error reports row (file line) and column. All errors are reported at once. Nothing is saved until a fixed file is uploaded.
10. A file with the header but no trade rows gives the error "no trades found". Nothing is imported.

### Preview and confirm

11. The preview shows the detected format name, as-of date, date range, row count, and a table of the mapped rows. Problem rows are highlighted. Confirm is disabled while there are errors.
12. On confirm, the trades replace the entire stored trade list. Importing trades does not change Portfolio snapshots. (The Flex file is a full extract, so replacing is correct; it also replaces any trades earlier added by an Activity Statement import.)
13. After confirm the user is redirected to the Portfolio page. Its Realised P&L table reads from the Trades dataset, keeping the existing CHF conversion, and shows the imported trades.
14. Portfolio import (#20) and its formats behave unchanged, except R16.

### Activity Statement trades

16. When a Portfolio import in the **IBKR Activity Statement** format is confirmed, its `"Trades","Data"` rows are also added to the Trades dataset, after the snapshot is saved. Trades already in the dataset are not added again.
17. Duplicate rule (Activity Statement trades have no TradeID): a trade is a duplicate of a stored trade when Symbol, Date/Time (compared to the minute), Quantity and Trade Price are equal (numbers compared by value, e.g. `5` = `5.00`). Matching counts: if the file has n identical trades and the dataset already has m, add max(0, n − m). This keeps genuine partial fills that share all four values.
18. Added Activity Statement trades have an empty Trade ID. Existing stored trades are never changed or removed by a Portfolio import. A Portfolio import in the IBKR Flex Query (positions) format does not touch trades.
19. The Portfolio import preview is unchanged; after confirm, the redirect target is unchanged.
15. Any new Thymeleaf elements follow the `data-testid` conventions in `.claude/rules/thymeleaf-templates.md`.

## 3. Acceptance Criteria

- [ ] Uploading `e2e/sample_data/sanitised_sample_TradesFlexMyFInAppv1.csv` with data type Trades shows format "IBKR Flex Query Trades", as-of date 2026-12-04, date range 2026-01-05 to 2026-12-04, 639 rows, no errors, enabled Confirm.
- [ ] The FX rates section of the sample is ignored (count is 639, not 639 plus the 11,310 FX rows).
- [ ] After Confirm the user lands on the Portfolio page and the Realised P&L table shows 639 trades.
- [ ] Re-importing the same file replaces the trades; the count stays 639.
- [ ] Importing a trades file does not alter stored Portfolio snapshots.
- [ ] A fixture with a bad number shows an error with row and column; Confirm disabled; nothing saved.
- [ ] A fixture with a bad date/time shows an error with row and column; Confirm disabled; nothing saved.
- [ ] A fixture with a missing or empty required column shows an error with row and column; Confirm disabled; nothing saved.
- [ ] A fixture with multiple problem rows reports all errors at once.
- [ ] A header-only file shows "no trades found"; nothing imported.
- [ ] A Portfolio file with type Trades (and a trades file with type Portfolio) shows the unrecognised-format error listing the supported formats for the selected type.
- [ ] The preview table includes a Trade ID column; each stored trade keeps its Trade ID.
- [ ] A fixture with a duplicate TradeID or an empty TradeID shows an error with row and column; Confirm disabled.
- [ ] Confirming `e2e/data/portfolio_ibkr_valid_2026-11-30.csv` (Activity Statement) with no stored trades adds its trades to the Trades dataset; Realised P&L shows them.
- [ ] Confirming the same Activity Statement file again adds no trades (count unchanged).
- [ ] Unit test: an Activity Statement trade equal on Symbol, Date/Time (minute), Quantity and Trade Price to a stored Flex trade is not added; a non-matching one is added; n identical file trades vs m stored adds max(0, n − m).
- [ ] Importing a Flex positions Portfolio file does not alter stored trades.
- [ ] Existing Portfolio import tests (#20) pass, apart from changes needed for R16.
- [ ] Error-case fixtures are small files under `e2e/data/` (e.g. `trades_flex_invalid_bad_number.csv`), not the full sample.

## 4. Constraints & Out of Scope

- Importing the FX rate section (a later item).
- Merging Flex trade imports (a Flex import replaces the list); per-date trade snapshots.
- Other brokers, .xlsx, PDF, user-defined column mapping, import history or undo.
- Changing the Portfolio import or its formats, other than R16–R18.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

## Original request

*Feature Request: 21-trade-import (B-21 follow-up, issue #21)*

### What it does

Adds **Trades** as a second data type on the existing Import page (built in #20 for Portfolio). It cleans, transforms and imports an IBKR Flex Query trades file without manual editing. Reuse the #20 design (`docs/work-items/20/design.md`) and its generic plugin architecture: add a new format plugin, a new `ImportDataType` value and a new import target. Do not rework the import workflow, controller or preview/confirm flow.

### User trigger

On the Import page the user picks the data type **Trades**, uploads a file, checks the preview, then confirms. Same page, same steps as the Portfolio import.

### Happy path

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

### Failure / edge cases

- Same rules as #20: any problem row (bad date/time, bad number, missing or empty required column) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, and nothing is saved until a fixed file is uploaded. All errors are reported at once.
- A file with the header but no trade rows is an error ("no trades found"). Nothing is imported.
- An unrecognised format gives a clear error that lists the supported formats for the selected data type. Nothing is imported.
- Uploading a Portfolio file with data type Trades (or the reverse) is an unrecognised format for that data type.

### Acceptance criteria (for the spec agent to refine)

- Uploading the sample trades file with data type Trades shows format "IBKR Flex Query Trades", as-of date 2026-12-04, date range 2026-01-05 to 2026-12-04, 639 rows, no errors, enabled Confirm.
- Confirm saves; the Portfolio page Realised P&L table shows 639 trades.
- Re-importing the same file replaces the trades; count stays 639.
- Invalid fixtures (bad number, bad date/time, missing column) show row/column errors and disable Confirm. Test agents create small fixtures under `e2e/data/` (for example `trades_flex_invalid_bad_number.csv`); do not use the full sample for error cases.
- Portfolio import (#20) keeps working unchanged.

### Out of scope

- Importing the FX rate section (RATE / Date/Time,FromCurrency,ToCurrency,Rate) — a later item.
- Merging or de-duplicating trades across imports; per-date trade snapshots.
- Other brokers, .xlsx, PDF, user-defined column mapping, import history or undo.
- Changing the Portfolio import or its formats. Trades parsed by the IBKR Activity Statement Portfolio plugin are not part of this item; flag in handoff whether they should also feed the Trades dataset.

### Dependencies

- #20 GUI Import (Portfolio): Import page, plugin interface, registry, preview/confirm flow. Reuse it.
- Existing `IbkrTrade` record and the Realised P&L section on the Portfolio page.

### Update 2026-12-06 (user)

- The trades file now has a `TradeID` column (last column, unique per trade). Header: `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID`. Store it on each trade.
- Activity Statement Portfolio imports also save their trades to the Trades dataset, unless they duplicate trades already stored. Activity Statement trades have no TradeID.

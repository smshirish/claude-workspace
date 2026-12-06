# Requirements

**Issue:** #21  
**Title:** Trade Import (IBKR Flex Query Trades)

## Summary

Adds **Trades** as a second data type on the Import page built in #20. A new format plugin, "IBKR Flex Query Trades", detects, parses and validates an IBKR Flex Query trades CSV. The preview shows mapped rows, as-of date, date range and row count. On confirm, the trades replace the whole stored trade list, which is a dataset independent of Portfolio snapshots. The Realised P&L table on the Portfolio page reads from this dataset. The #20 workflow, controller and preview/confirm flow are reused, not reworked.

## Questions asked

- Where does format detection key? → The first line is exactly the trades header `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary`.
- What happens to the FX rates section? → Ignored (starts at the line `Date/Time,FromCurrency,ToCurrency,Rate,,,,`).
- Merge or replace on re-import? → Replace the whole stored trade list.
- Do row errors block the import? → Yes, as in #20: any problem row blocks it, all errors reported at once.
- Should Activity Statement trades also feed the Trades dataset? → Out of scope; flagged as an open item in handoff.

## Requirements

### Data type and detection

1. The Import page data-type selector offers "Trades" in addition to "Portfolio". Selecting it uses only Trades plugins.
2. A new `ImportDataType` value `TRADES` and a new import target (save trades as their own dataset) are added. The #20 plugin interface, registry, controller and preview/confirm flow are reused without rework.
3. One Trades plugin ships: **IBKR Flex Query Trades**. It is detected when line 1 is exactly the header `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary`.
4. A file that matches no plugin for the selected data type gives an error listing the supported formats for that data type (here "IBKR Flex Query Trades"). Nothing is imported. A Portfolio file uploaded as Trades, or a trades file uploaded as Portfolio, is unrecognised.

### Parsing and mapping

5. Trade rows are the lines after the header up to the second header line `Date/Time,FromCurrency,ToCurrency,Rate,,,,` (or end of file). That second section (FX rates) and everything after it is ignored. There are no HEADER/DATA prefix columns.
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

7. DateTime format is `DD/MM/YYYY HH:mm` (e.g. `09/08/2026 19:59`). Numbers may be negative and have many decimals (e.g. `-16.329664`); Quantity is negative for sells. Values are parsed without loss of precision.
8. The as-of date is the latest trade DateTime in the file, as a date (2026-12-04 for the sample). The date range is the earliest to the latest trade date.

### Validation

9. Any problem row blocks the import: unparseable date/time, unparseable number, or a missing or empty required column. Each error reports row (file line) and column. All errors are reported at once. Nothing is saved until a fixed file is uploaded.
10. A file with the header but no trade rows gives the error "no trades found". Nothing is imported.

### Preview and confirm

11. The preview shows the detected format name, as-of date, date range, row count, and a table of the mapped rows. Problem rows are highlighted. Confirm is disabled while there are errors.
12. On confirm, the trades replace the entire stored trade list. The trade dataset is independent of Portfolio snapshots (importing trades does not change snapshots, and importing a portfolio does not change trades). No merge or de-duplication.
13. After confirm the user is redirected to the Portfolio page. Its Realised P&L table reads from the Trades dataset, keeping the existing CHF conversion, and shows the imported trades.
14. Portfolio import (#20) and its formats behave unchanged. The Portfolio page's Realised P&L no longer depends on trades stored in Portfolio snapshots.
15. Any new Thymeleaf elements follow the `data-testid` conventions in `.claude/rules/thymeleaf-templates.md`.

## Acceptance criteria

- [ ] Uploading `e2e/sample_data/sanitised_sample_TradesFlexMyFInAppv1.csv` with data type Trades shows format "IBKR Flex Query Trades", as-of date 2026-12-04, date range 2026-01-05 to 2026-12-04, 639 rows, no errors, enabled Confirm.
- [ ] The FX rates section of the sample is ignored (count is 639, not 639 plus the 11,310 FX rows).
- [ ] After Confirm the user lands on the Portfolio page and the Realised P&L table shows 639 trades.
- [ ] Re-importing the same file replaces the trades; the count stays 639.
- [ ] Importing a trades file does not alter stored Portfolio snapshots; importing a Portfolio file does not alter stored trades.
- [ ] A fixture with a bad number shows an error with row and column; Confirm disabled; nothing saved.
- [ ] A fixture with a bad date/time shows an error with row and column; Confirm disabled; nothing saved.
- [ ] A fixture with a missing or empty required column shows an error with row and column; Confirm disabled; nothing saved.
- [ ] A fixture with multiple problem rows reports all errors at once.
- [ ] A header-only file shows "no trades found"; nothing imported.
- [ ] A Portfolio file with type Trades (and a trades file with type Portfolio) shows the unrecognised-format error listing the supported formats for the selected type.
- [ ] Existing Portfolio import tests (#20) pass unchanged.
- [ ] Error-case fixtures are small files under `e2e/data/` (e.g. `trades_flex_invalid_bad_number.csv`), not the full sample.

## Out of scope

- Importing the FX rate section (a later item).
- Merging or de-duplicating trades across imports; per-date trade snapshots.
- Other brokers, .xlsx, PDF, user-defined column mapping, import history or undo.
- Changing the Portfolio import or its formats. Activity Statement trades do not feed the Trades dataset (see handoff open item).

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

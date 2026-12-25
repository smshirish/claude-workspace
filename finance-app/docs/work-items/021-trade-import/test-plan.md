# Test Plan: 021 - Trade Import (IBKR Flex Query Trades)

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

### Unit (JUnit 5, no Spring)

`IbkrFlexTradesPluginTest`, using inline CSV strings:
- `detects` is true for the exact header (with BOM, and with CRLF). It is false for a Flex Query Portfolio file, an Activity Statement file, a header with an extra or reordered column, and an empty string.
- A valid file with 3 rows followed by the FX section (`Date/Time,FromCurrency,ToCurrency,Rate,,,,` plus rate rows) gives 3 rows, the as-of date is the max date, the range is min to max, and there are no errors. The FX rows are not counted.
- Values with many decimals and negative signs (`-16.329664`, a negative Quantity) are mapped to `IbkrTrade` with `BigDecimal` equal by `compareTo` and an identical `toPlainString()`.
- A bad number in Proceeds gives an error with the file line number and column `"Proceeds"`. The payload (`extra`) is null.
- A bad date/time (`31/02/2026 10:00` and `2026-01-05 10:00`) gives an error on `"Date/Time"` with the line number.
- An empty Symbol, or a short row missing the last cells, gives a `"Value is required"` error for each missing column.
- Several bad rows give all of their errors in one result.
- A header-only file and a header followed directly by the FX section give the `"No trades found"` error.
- Blank lines between trades are skipped, and line numbers still match the file.
- `map` returns the trades in file order, each with its Trade ID.
- An empty Trade ID gives `"Value is required"` on `"Trade ID"`; a repeated Trade ID gives the duplicate error on the later row.

`TradeMergeTest`:
- Empty stored list: all incoming added, in order.
- An incoming trade equal to a stored one on symbol, date/time to the minute (`10:30:00` vs `10:30`), quantity and price by value (`5` vs `5.00`) is skipped, even if proceeds, commission or tradeId differ.
- A trade differing in any one key field is added.
- 3 identical incoming vs 1 stored adds 2; 1 incoming vs 2 stored adds 0.
- Stored trades are returned unchanged and first.

`PortfolioImportTargetTest` (mocked repositories):
- A snapshot with trades: snapshot saved, then `replaceAll` called with `addMissing(findAll(), trades)`.
- A snapshot with no trades: snapshot saved, `TradeRepository` never called.

`CsvFileTradeRepositoryTest` (`@TempDir`):
- `findAll` on a missing file returns an empty list.
- Round trip: `replaceAll` then `findAll` gives equal trades with precision kept, including a null and a non-null `tradeId`.
- A file with the old 8-column header reads with null `tradeId`.
- A second `replaceAll` with fewer trades replaces the list and does not append to it.
- No `.tmp` file is left behind.

`TradesImportTargetTest`: `save` delegates to `replaceAll` with the same list (mocked repository), and `dataType()` is `TRADES`.

`ImportApplicationServiceTest`, with new cases only (existing cases unchanged):
- A preview with type `TRADES` uses only TRADES plugins. A Portfolio-detecting plugin is not used even if its `detects` is true.
- An unrecognised TRADES file throws `UnrecognisedFormatException` listing only TRADES format names.
- The preview carries the `dateRange` from `ParseResult`.
- Confirm routes a TRADES pending import to the TRADES target and never calls the PORTFOLIO target. The reverse also holds.

`PortfolioApplicationServiceTest` (new, with mocked ports):
- Realised P&L rows come from `TradeRepository.findAll()`, with CHF conversion and the fallback flag.
- Trades in the latest snapshot are ignored.
- An empty trade repository with a present snapshot gives empty P&L rows and a zero subtotal, and the holdings are unchanged.

### MockMvc (`ImportControllerTest`, new cases)

- `POST /import/preview` with `dataType=TRADES` and a valid trades CSV: the model `preview` has format name `"IBKR Flex Query Trades"`, the date range and row count. The view `import` renders `import-date-range`.
- `dataType=TRADES` with a Portfolio Flex Query CSV: the `formatError` mentions "IBKR Flex Query Trades".
- `GET /import`: the `dataTypes` model contains `TRADES`, and the select renders an option with label "Trades".
- `POST /import/confirm` with a TRADES pending import in the session redirects to `/portfolio` and calls `ConfirmImportUseCase.confirm`.

### E2E (`e2e/tests/trade-import.spec.ts`, Node Playwright)

New fixtures under `e2e/data/`, each a few rows long:
- `trades_flex_valid_small.csv`: 3 trades plus a short FX section.
- `trades_flex_invalid_bad_number.csv`
- `trades_flex_invalid_bad_datetime.csv`
- `trades_flex_invalid_missing_value.csv`: an empty Symbol, and a short row.
- `trades_flex_invalid_multiple.csv`: bad number, bad date and empty value on different rows.
- `trades_flex_header_only.csv`
- `trades_flex_invalid_trade_id.csv`: one empty Trade ID and one repeated Trade ID.

All trades fixtures use the 9-column header, including `TradeID`.

Before each test, delete `<ibkr-data-dir>/trades.csv` the same way the existing specs clean `ibkr-*` files.

Scenarios:
1. Upload the sample `e2e/sample_data/sanitised_sample_TradesFlexMyFInAppv1.csv` as Trades. Expect `import-format-name` = "IBKR Flex Query Trades", `import-asof-date` = 2026-12-04, `import-date-range` = "2026-01-05 to 2026-12-04", `import-row-count` = 639, no `import-error-list`, and `import-confirm-button` enabled.
2. Confirm the sample. The URL is `/portfolio`, and the `portfolio-pnl-row` + `portfolio-row-fx-fallback` count is 639.
3. Re-import the same file and confirm. The count is still 639.
4. Independence:
   - Import the Portfolio fixture, record the holdings row count, import trades, and check that the holdings count is unchanged.
   - Import trades, then import the Flex positions Portfolio fixture (`e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv`), and check that the P&L count is unchanged.
5. For each invalid fixture (bad number, bad date/time, missing value), expect `import-error-<row>-<column>` visible, the row has `import-row--error`, and Confirm is disabled. Then `/portfolio` shows `portfolio-pnl-empty` (nothing was saved).
6. The multiple-error fixture shows all of its expected `import-error-*` items at once.
7. The header-only file shows "No trades found", and Confirm is disabled.
7a. The Trade ID fixture shows `import-error-<row>-Trade ID` for the empty and the repeated ID; Confirm is disabled. The preview table has a "Trade ID" column.
7b. With no stored trades, confirm `e2e/data/portfolio_ibkr_valid_2026-11-30.csv` as Portfolio: `/portfolio` P&L shows that file's trades. Confirm it again: the P&L count is unchanged.
7c. Import `trades_flex_valid_small.csv`, then confirm an Activity Statement fixture whose one trade matches a small-fixture trade (same symbol, minute, quantity, price) and one does not: the P&L count grows by 1.
8. A Portfolio fixture uploaded as Trades shows `import-format-error` containing "IBKR Flex Query Trades". The trades sample uploaded as Portfolio shows `import-format-error` listing the Portfolio formats.
9. The existing `import.spec.ts` runs unchanged and passes.

**Existing spec update needed.** `portfolio.spec.ts` gets its Realised P&L rows from an Activity Statement import; with step 4 that keeps working, but its cleanup must also delete `trades.csv` so counts do not leak between tests. The 9-column assertion stays the same.

**Screenshots** (`tools/screenshots/capture.mjs`, `captureFeature…` for this feature):
1. The Import page with the data-type selector set to "Trades".
2. The Trades preview of the valid sample: format, as-of date, date range, 639 rows, Confirm enabled.
3. The Trades preview with errors (multiple-error fixture): error list, highlighted rows, Confirm disabled.
4. The "No trades found" state.
5. The unrecognised-format error for a Portfolio file uploaded as Trades.
6. The Portfolio page after confirm, with the Realised P&L table filled from the Trades dataset.

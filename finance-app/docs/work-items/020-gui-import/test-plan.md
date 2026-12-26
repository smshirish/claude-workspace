# Test Plan: 020 - GUI Import — Portfolio (B-21)

**Status:** `Reviewed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

### Unit tests (JUnit 5 and Mockito, no Spring)

**`IbkrFlexQueryPluginTest`**
- `detects` returns true for content that starts with `HEADER,POST,...`, false for Activity Statement content, and false for empty content.
- Parsing the sample file `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv`, loaded from a test resource copy or a relative path, gives 18 rows, asOf 2026-12-04, no errors, and skips the `RATE` rows.
- The first row's values are mapped to the correct domain columns, for example `CurrencyPrimary` to Currency and `FifoPnlUnrealized` to Unrealized P&L.
- A non-numeric Quantity gives an error with that row number and column `Quantity`.
- An empty Symbol gives a "Value is required" error.
- A bad `ReportDate` such as `2026-12-04` gives a date error.
- A `HEADER,POST` row without `MarkPrice` gives a "Required column missing" error on row 1.
- Errors on several rows are all reported at once (R13).
- `map` gives an `IbkrSnapshot` with 18 positions, `BigDecimal` values and empty trades.

**`IbkrActivityStatementPluginTest`**
- `detects` returns true for a first line of `"Open Positions","Header"`, and false for Flex content.
- Parsing the valid 2026-11-30 fixture gives 5 rows, asOf 2026-11-30 and no errors. `map` includes 4 trades.
- The bad_number fixture gives a `Quantity` error with the right row number.
- The missing_column fixture gives `Unrealized P&L` "Required column missing".
- A file without a Trades section is valid.

**`ImportPluginRegistryTest`**
- Each format is detected by the right plugin.
- Unknown content gives an empty result.
- `formatNames(PORTFOLIO)` returns both names in registration order.

**`ImportApplicationServiceTest`** (with mocked plugin and target)
- `preview` with an unknown format throws `UnrecognisedFormatException`, which lists the supported names.
- A clean parse calls `map` and returns a payload.
- A parse with errors does not call `map`, and the payload is null.
- `confirm` calls `target.save`.
- `confirm` with errors throws and does not call `save`.

**Existing tests to change**
- `PortfolioApplicationServiceTest`: remove the import tests.
- `OpenCsvIbkrFlexQueryParserTest`: replaced by the Activity Statement plugin test.

### MockMvc (`@WebMvcTest(ImportController)` with mocked use cases)

**`ImportControllerTest`**
- `GET /import` while authenticated returns 200 and the view `import`, with Portfolio in `dataTypes`.
- `GET /import` while unauthenticated redirects to login.
- `POST /import/preview` with a valid result stores `pendingImport` in the session and puts `preview` in the model.
- `POST /import/preview` with an unrecognised format sets `formatError`, puts no `preview` in the model, and leaves no `pendingImport` in the session.
- `POST /import/preview` without CSRF returns 403.
- `POST /import/confirm` with a valid pending import calls `confirm`, redirects to `/portfolio`, and clears the session attribute.
- `POST /import/confirm` with a pending import that has errors, or with none, redirects to `/import` and does not call `confirm`.

**`PortfolioControllerTest`**
- Remove the upload tests.
- Add a test that `POST /portfolio/upload` is no longer mapped: it returns 404 or 405.

### E2E (`e2e/tests/import.spec.ts`, Node Playwright; selectors are the testids above)

1. **Nav:** `nav-import-link` is visible and navigates to `/import`. `import-datatype-select` offers only "Portfolio".
2. **Flex happy path:**
   - Upload `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv`.
   - The preview shows format "IBKR Flex Query", as-of date 2026-12-04, row count 18, no `import-error-list`, and an enabled Confirm.
   - Click Confirm. The URL is `/portfolio`, and the holdings table has 18 `portfolio-holding-row` rows.
3. **Flex re-import:** import the same file again and confirm. The holdings rows are still 18.
4. **Activity Statement happy path:**
   - Upload `e2e/data/portfolio_ibkr_valid_2026-11-30.csv`.
   - The preview shows format "IBKR Activity Statement", as-of date 2026-11-30, 5 rows, and an enabled Confirm.
   - Click Confirm. The Portfolio page shows the 5 positions.
5. **Bad number:** upload `portfolio_ibkr_invalid_bad_number.csv`.
   - The row with the error has class `import-row--error`.
   - The error item contains the row number, `Quantity` and `Not a number`.
   - Confirm is disabled.
6. **Missing column:** upload `portfolio_ibkr_invalid_missing_column.csv`. An error on row 1 with column `Unrealized P&L` is shown, and Confirm is disabled.
7. **Unrecognised format:** upload `portfolio_ibkr_invalid_missing_open_positions.csv`, whose first line is Trades.
   - `import-format-error` contains "IBKR Flex Query" and "IBKR Activity Statement".
   - `import-preview` is absent.
8. **Recovery:** upload the bad-number file, then the valid file. No error items remain, and Confirm is enabled.
9. **Removal:** `/portfolio` has no `portfolio-upload-input` or `portfolio-upload-section`.

**Existing E2E that must move**

- `e2e/tests/portfolio.spec.ts`:
  - Its upload helper (lines 46–47) must seed data through `/import` (upload, then confirm) instead.
  - Its upload-specific tests are deleted. They are now covered by the scenarios above.

### Screenshots

Add `captureFeatureH(page)` to `tools/screenshots/capture.mjs`, with output folder `H_gui_import`:

| Shot | UI state |
|---|---|
| `01_import_empty` | `/import` before any upload |
| `02_preview_flex_valid` | Flex preview with an enabled Confirm |
| `03_preview_activity_valid` | Activity Statement preview |
| `04_preview_row_errors` | Bad-number file: highlighted row, error list, disabled Confirm |
| `05_preview_missing_column` | Missing-column error |
| `06_unrecognised_format` | Format error message |
| `07_portfolio_after_import` | `/portfolio` after confirming the Flex import, with no upload widget |
| `08_nav_import_link` | Nav with the Import link active |

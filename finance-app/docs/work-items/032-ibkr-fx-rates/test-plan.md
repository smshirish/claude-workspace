# Test Plan: 032 - Portfolio import: FX rates from the IBKR Flex Query rate section (B-26)

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

### Unit (JUnit 5, no Spring)

`IbkrFlexQueryPlugin` / `IbkrRateSection` (pairs USD/CHF, EUR/CHF via a stub `FxPairConfigRepository`):
- `USD/CHF` rows on three dates in non-chronological order → one `IbkrFxRate` with the latest date and its rate.
- Two rows with the same latest date → the later row in the file.
- Rows for `MXN/CHF` with an invalid date and `-1` rate → ignored, no errors.
- `CHF/USD` row only → no `USD/CHF` rate.
- No `RATE` section → no rates, no errors, positions parsed as today.
- `RATE` header missing `Rate` (and, parameterised, each of the four columns) → error naming the column.
- `DATA,RATE` without header → error.
- Configured pair with date `2026-12-04`, rate `abc`, rate `0`, rate `-0.5` → one error each, `map` not reached (payload null via `ImportApplicationService`).
- Extra trailing empty columns accepted.
- No pairs configured, valid header → no rates, no errors; broken header → error.
- `InvalidFxPairConfigException` from the repository → `FxRates.yaml` error.
- Sample file `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv` → no errors; `USD/CHF` = `0.85257` on 2026-12-04, `EUR/CHF` = `0.92312` on 2026-12-04.

`IbkrFxRateMerge`:
- Stored USD+EUR, incoming USD (later) → USD updated, EUR kept.
- Incoming older-dated USD → stored kept.
- Incoming same-dated USD with a different rate → replaced.
- Empty stored → incoming as is.

`FxRates`:
- IBKR `USD/CHF` and json `USD` → IBKR value, `date` set, not fallback.
- Only json → json value, `date` null, not fallback.
- Neither → `1`, fallback, `date` null.
- IBKR `USD/EUR` → ignored for conversion.

`PortfolioApplicationService` (mocked ports):
- Account, holding and trade in USD with IBKR and json rates → all CHF values, subtotals and grand total use the IBKR rate; holding and P&L rows carry the rate and its date.
- Currency only in json → json rate, `fxRateDate` null, not fallback.
- Currency in neither → rate 1, fallback, `fxRateDate` null.

`PortfolioImportTarget`:
- Payload with rates → snapshot saved and `replaceAll` called with the merged list.
- Payload without rates → `replaceAll` not called.

`YamlFxPairConfigRepository` (`@TempDir`):
- Valid file → pairs in order; missing file / empty file → empty list; `USD-CHF`, `usd/chf`, invalid YAML → `InvalidFxPairConfigException`.

`CsvFileIbkrFxRateRepository` (`@TempDir`):
- `replaceAll` then `findAll` on a **new instance** with the same path → same rates (restart, Req 7); missing file → empty list.

### Integration / MockMvc

- `PortfolioController` view test: model rows with and without `fxRateDate` → the FX Rate cell shows `0.8526` with `data-testid="portfolio-fx-rate-date"` text `04.12.2026` only for the IBKR row.
- Import controller: upload an IBKR file with a configured-pair rate of `0` → preview renders the error and no confirm button; existing upload tests still pass with the new plugin constructor.

### E2E (Playwright, `e2e/tests/ibkr-fx-rates.spec.ts`)

Setup: before the tests, write `~/.finance-app/data/FxRates.yaml` with `USD/CHF` and `EUR/CHF` (the backend reads it on each import, no restart needed) and remove `ibkr-fx-rates.csv` so the run starts from no stored rates. Small fixture files go in `e2e/sample_data/` (POST header + one USD position + `RATE` section).

1. Import the sample file → preview shows no errors → confirm → Portfolio: USD holding row shows FX Rate `0.8526` and date `04.12.2026`; holding CHF value = value × 0.85257 rounded.
2. Import a fixture with `USD/CHF` rate `0` → error shown on the Import page, no confirm; Portfolio values unchanged from scenario 1.
3. Import a fixture with no `RATE` section → succeeds; USD row still shows `0.8526` / `04.12.2026`.
4. Import a fixture with an older-dated `USD/CHF` rate → USD row still shows `04.12.2026`.
5. A row in a currency only in `fx-rates.json` shows its rate and no `portfolio-fx-rate-date`; a currency in neither stays `portfolio-row-fx-fallback`.

Restart persistence is covered by the repository unit test, not E2E.

### Screenshots (`tools/screenshots/capture.mjs`, `captureFeatureP`, `P_ibkr_fx_rates`)

- `01_portfolio_ibkr_rate_dates` — Portfolio holdings and Realised P&L with IBKR rates and dates.
- `02_import_rate_error` — Import preview rejecting a file with an invalid configured-pair rate.

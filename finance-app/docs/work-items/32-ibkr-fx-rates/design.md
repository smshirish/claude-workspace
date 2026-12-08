# Design

**Issue:** #32

## Overview

Extend the existing IBKR positions import (`IbkrFlexQueryPlugin`, format `IBKR Flex Query`) to also parse the `RATE` section. Parsing validates the rows of configured pairs (from `FxRates.yaml`) and keeps the latest row per pair. Rate errors go into the same `ParseResult.errors()` as position errors, so the existing preview flow shows them on the Import page and blocks confirm (nothing is saved). On confirm, `PortfolioImportTarget` saves the positions as today and merges the rates into a new CSV store. `PortfolioApplicationService` overlays the stored IBKR rates onto the `fx-rates.json` rates; `FxRates.rate()` returns the rate's date along with the value, and the Portfolio view shows that date in the FX Rate column.

No new endpoint, page or import format. No new library: `FxRates.yaml` is read with SnakeYAML, which Spring Boot already ships.

## Components

### Domain (`domain/model`, `domain/port/out`)

| Type | Change |
|---|---|
| `record IbkrFxRate(String fromCurrency, String toCurrency, LocalDate date, BigDecimal rate) implements Serializable` | **New.** `String pair()` returns `FROM/TO`. |
| `record CurrencyPair(String from, String to)` | **New.** `static CurrencyPair parse(String)` accepts exactly `^[A-Z]{3}/[A-Z]{3}$`, else `IllegalArgumentException`; `toString()` = `FROM/TO`. |
| `final class IbkrFxRateMerge` | **New**, pure (like `TradeMerge`). `static List<IbkrFxRate> merge(List<IbkrFxRate> stored, List<IbkrFxRate> incoming)`: per pair, the incoming rate replaces the stored one when its date is the same or later (Req 9); stored pairs absent from incoming are kept (Req 8); new pairs are added. |
| `IbkrSnapshot` | **Add** `List<IbkrFxRate> fxRates()` (4-arg constructor). The existing 3-arg constructor stays and passes `List.of()`. |
| `FxRates` | `RateResult` becomes `(BigDecimal value, boolean isFallback, LocalDate date)`; keep a 2-arg constructor with `date = null`. **Add** `FxRates withIbkrRates(List<IbkrFxRate> rates)`: returns a new `FxRates` where, for each rate with `toCurrency = CHF`, `rate(fromCurrency)` returns `(rate, false, date)`. Other currencies resolve as today (json rate, `date = null`; else `1`, fallback, `date = null`) — Req 10. |
| `PortfolioView.IbkrHoldingRow`, `PortfolioView.RealisedPnlRow` | **Add** last component `LocalDate fxRateDate` (null unless an IBKR rate was used). `AccountRow` unchanged (Out of scope: no FX column there). |
| `interface FxPairConfigRepository` (port out) | **New.** `List<CurrencyPair> load()`; throws `InvalidFxPairConfigException` when the file is malformed. |
| `InvalidFxPairConfigException` (`domain/exception`) | **New**, unchecked, message names the bad entry. |
| `interface IbkrFxRateRepository` (port out) | **New.** `List<IbkrFxRate> findAll()`, `void replaceAll(List<IbkrFxRate>)`. |

### Application (`application/service`)

- `PortfolioApplicationService`: new constructor parameter `IbkrFxRateRepository`. `getPortfolio()` uses `fxRateConfigRepository.load().withIbkrRates(ibkrFxRateRepository.findAll())` for all three tables; row CHF values, subtotals and the grand total are computed from that one `FxRates` exactly as today (Req 10, 11). Holding and P&L rows get `rate.value()` (Req 12) and `rate.date()` (Req 13).

### Infrastructure

- `IbkrFlexQueryPlugin` (`adapter/out/importing`): new constructor `IbkrFlexQueryPlugin(FxPairConfigRepository)`; the no-arg constructor stays and means "no configured pairs". `detects()` unchanged. `parse()` additionally collects `HEADER,RATE` / `DATA,RATE` lines and calls a package-private helper `IbkrRateSection.parse(header, dataLines, pairs, errors)` → `List<IbkrFxRate>` (latest per configured pair). The plugin passes the shared error list and the rate list (as `extra`) into `CsvImportSupport.positions(...)`. `map()` builds `IbkrSnapshot(asOfDate, positions, List.of(), rates)`.
- `IbkrRateSection` (**new**, package-private, same package): rules in "Data flow" below.
- `YamlFxPairConfigRepository` (`adapter/out/persistence`, **new**): reads the file on every `load()` (so edits apply to the next import without a restart). Format:
  ```yaml
  pairs:
    - USD/CHF
    - EUR/CHF
  ```
  Missing file, empty file or no `pairs` key → empty list. Invalid YAML, `pairs` not a list, or an entry that `CurrencyPair.parse` rejects → `InvalidFxPairConfigException`. Duplicates are collapsed.
- `CsvFileIbkrFxRateRepository` (`adapter/out/persistence`, **new**): file `<ibkr-data-dir>/ibkr-fx-rates.csv`, header `pair,date,rate`, ISO date, rate as plain `BigDecimal` string. Missing file → empty list. `replaceAll` writes a temp file in the same directory and moves it over the target (atomic replace). Survives restart (Req 7).
- `PortfolioImportTarget`: new constructor parameter `IbkrFxRateRepository`. `save()` saves the snapshot and trades as today, then, when `payload.fxRates()` is non-empty, `fxRateRepository.replaceAll(IbkrFxRateMerge.merge(fxRateRepository.findAll(), payload.fxRates()))`.
- Config:
  - `application.yml`: `finance.storage.fx-pairs-file: ${user.home}/.finance-app/data/FxRates.yaml` (next to `fx-rates.json`; resolves handoff open item 1).
  - `PortfolioBeanConfig`: beans `FxPairConfigRepository` and `IbkrFxRateRepository` (`<ibkr-data-dir>/ibkr-fx-rates.csv`); pass the latter to `PortfolioApplicationService`.
  - `ImportBeanConfig`: `new IbkrFlexQueryPlugin(fxPairConfigRepository)`; pass `IbkrFxRateRepository` to `PortfolioImportTarget`.
- Web (`portfolio.html`, holdings and Realised P&L tables): the FX Rate `td` keeps `@fmt.fxRate(row.fxRate())` and, when `row.fxRateDate() != null`, appends `<span class="fx-rate-date" data-testid="portfolio-fx-rate-date" th:text="${@fmt.date(row.fxRateDate())}">` (ADR-0007 date format `dd.MM.yyyy`), rendered as e.g. `0.8526 04.12.2026`. Small CSS rule in `style.css`: `.fx-rate-date` muted, smaller, on its own line. No change to the fallback markup.

## Data flow / behaviour

### Preview (Import page → `ImportApplicationService.preview`)

1. Plugin loads the configured pairs. If `InvalidFxPairConfigException` → one `ImportError(0, "FxRates.yaml", <message>)`; the import is rejected (handoff open item 2).
2. No `HEADER,RATE` line and no `DATA,RATE` line → no rates, no error (Req 6).
3. `DATA,RATE` lines without a `HEADER,RATE` line → `ImportError(<line>, "RATE", "RATE data without header")`.
4. The `HEADER,RATE` line lacks any of `Date/Time`, `FromCurrency`, `ToCurrency`, `Rate` → one `ImportError(<header line>, <column>, "Missing column")` per missing column (Req 5). Checked even when no pairs are configured. Columns are found by name; extra trailing empty columns are ignored (Req 3).
5. For each `DATA,RATE` row: look up `(FromCurrency, ToCurrency)` exactly (trimmed, case as in file). Not a configured pair → skip without any validation (Req 2). Configured pair → parse `Date/Time` with `dd/MM/yyyy` (strict) and `Rate` as `BigDecimal`; failures → `ImportError(<line>, "Date/Time" | "Rate", ...)`; `Rate ≤ 0` → `ImportError(<line>, "Rate", "Rate must be > 0")` (Req 5).
6. Per configured pair, keep the row with the greatest date; on equal dates the later row in the file wins (Req 4). No inversion or cross rates (Req 2).
7. If any error exists (positions or rates), `ImportApplicationService` already sets no payload and the confirm is blocked — nothing is saved (Req 5).

Row numbers are 1-based file line numbers, as for position errors.

### Confirm

`PortfolioImportTarget.save()` → snapshot + trades (unchanged) → rate merge and `replaceAll` (Req 7–9). An import with no rate rows for a pair leaves that pair untouched (Req 8).

### Portfolio view

`getPortfolio()` → `FxRates` = json rates overlaid with stored IBKR `X/CHF` rates → each row and total as today. Stored rates are used whether or not their pair is still in `FxRates.yaml` (the yaml only controls what an import takes; resolves handoff open item 4). Pairs with a target other than `CHF` may be configured and stored but are never used for conversion; no warning (open item 7).

## Test approach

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

## Risks / open questions

- Confirm writes positions and then rates in two files; an I/O failure between them leaves positions saved without the rates. Accepted (same pattern as positions + trades today); validation errors cannot cause it, they are caught at preview.
- The `RATE` section in the sample has ~11k rows; parsing is linear and skips unconfigured pairs early. Not a concern.
- E2E tests share the real data directory; they reset `ibkr-fx-rates.csv` and own `FxRates.yaml` during the run.
- `Date/Time` with a time component is rejected for configured pairs (handoff open item 6); unchanged from requirements.
- Handoff open items 3 and 5 are already answered by Req 9 and Out of scope; the design follows them.

## Related ADRs

- [ADR-0003: Anonymisation on confirm](../../adr/0003-anonymisation-on-confirm.md) — persistence happens on confirm only; rates follow it.
- [ADR-0006: Tests declare missing types](../../adr/0006-tests-declare-missing-types.md) — new types above are created via `missing-types.md`.
- [ADR-0007: Screen formatting rules](../../adr/0007-screen-formatting.md) — rate 4 decimals, date `dd.MM.yyyy`.

## Agentic instructions

Guidelines for how agents should use the documents in this work item.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Read for original intent. Do not modify. |
| `requirements.md` | Single source of truth for what to build. |
| `requirements-review.md` | Historical record only. Do not read unless linked from handoff. |
| `design.md` | Single source of truth for how to build. |
| `design-review.md` | Historical record only. Do not read unless linked from handoff. |
| `pipeline/work-items/<id>/handoff.md` | Status and open items. Update after each stage. |
| `pipeline/work-items/<id>/cost.md` | Record approximate token usage for the stage. |
| `docs/adr/` | Read related ADRs before deciding. |

### Stage rules

- Agents must not edit live documents after they are approved, unless the human explicitly reopens them.
- Agent artifacts in `pipeline/work-items/<id>/` (`handoff.md`, `cost.md`, `result.json`, etc.) may be written freely.
- If an agent needs a clarification that changes requirements or design, stop and record the question in `handoff.md`.
- Do not duplicate content between a live document and its review record.

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not push or merge branches.

# Plan: 032 - Portfolio import: FX rates from the IBKR Flex Query rate section (B-26)

**Status:** `Done`  
**Linked Request:** [request.md](request.md)  
**Test plan:** [test-plan.md](test-plan.md)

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
- Web (`portfolio.html`, holdings and Realised P&L tables): the FX Rate `td` keeps `@fmt.fxRate(row.fxRate())` and, when `row.fxRateDate() != null`, appends `<span class="fx-rate-date" data-testid="portfolio-fx-rate-date" th:text="${@fmt.date(row.fxRateDate())}">` (ADR-007 date format `dd.MM.yyyy`), rendered as e.g. `0.8526 04.12.2026`. Small CSS rule in `style.css`: `.fx-rate-date` muted, smaller, on its own line. No change to the fallback markup.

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

## Risks / open questions

- Confirm writes positions and then rates in two files; an I/O failure between them leaves positions saved without the rates. Accepted (same pattern as positions + trades today); validation errors cannot cause it, they are caught at preview.
- The `RATE` section in the sample has ~11k rows; parsing is linear and skips unconfigured pairs early. Not a concern.
- E2E tests share the real data directory; they reset `ibkr-fx-rates.csv` and own `FxRates.yaml` during the run.
- `Date/Time` with a time component is rejected for configured pairs (handoff open item 6); unchanged from requirements.
- Handoff open items 3 and 5 are already answered by Req 9 and Out of scope; the design follows them.

## Related ADRs

- [ADR-003: Anonymisation on confirm](../../adrs/003-anonymisation-on-confirm.md) — persistence happens on confirm only; rates follow it.
- [ADR-006: Tests declare missing types](../../adrs/006-tests-declare-missing-types.md) — new types above are created via `missing-types.md`.
- [ADR-007: Screen formatting rules](../../adrs/007-screen-formatting.md) — rate 4 decimals, date `dd.MM.yyyy`.

## Agentic instructions

Guidelines for how agents should use the documents in this work item.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` (Original request) | Read for original intent. Do not modify. |
| `request.md` | Single source of truth for what to build. |
| `reviews/request-review.md` | Historical record only. Do not read unless linked from handoff. |
| `plan.md` | Single source of truth for how to build. |
| `reviews/plan-review.md` | Historical record only. Do not read unless linked from handoff. |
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

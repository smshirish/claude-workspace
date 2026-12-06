# Design

**Issue:** #13

## Overview

The Portfolio feature adds a new `/portfolio` route that aggregates the latest account snapshots (via the existing `SnapshotAwareAccountRepository`) with a new IBKR snapshot store. FX conversion is applied at view-build time using a JSON config file. The feature follows the same hexagonal architecture as the existing Accounts feature: domain models, ports, application service, and infrastructure adapters (CSV persistence, web controller, Thymeleaf template).

## Components

### Domain models (`domain/model/`)

| Class | Description |
|-------|-------------|
| `IbkrPosition` | Record: symbol, description, assetClass, currency, quantity, costBasis, markPrice, positionValue, unrealisedPnl, reportDate (`LocalDate`) |
| `IbkrTrade` | Record: symbol, dateTime (`LocalDateTime`), quantity, tradePrice, proceeds, commission, realisedPnl, currency |
| `IbkrSnapshot` | Value object: reportDate, `List<IbkrPosition>`, `List<IbkrTrade>` |
| `FxRates` | Value object: wraps `Map<String, BigDecimal>` (currency code → CHF rate). `rate(String currency)` returns configured rate or `BigDecimal.ONE` with a `isFallback` flag |
| `PortfolioView` | View model aggregated by the application service: accountRows, ibkrHoldingRows, realisedPnlRows, section subtotals, grand total |

### Domain exceptions (`domain/exception/`)

| Class | Re-use / New |
|-------|-------------|
| `IbkrImportException` | New; mirrors `AccountImportException` |
| `CsvSchemaException` | Reuse existing |
| `CsvRowValidationException` | Reuse existing |

### Ports in (`domain/port/in/`)

| Interface | Methods |
|-----------|---------|
| `GetPortfolioUseCase` | `PortfolioView getPortfolio()` |
| `ImportIbkrSnapshotUseCase` | `ImportResult importSnapshot(ImportIbkrCommand command)` where command wraps `InputStream` + filename |

### Ports out (`domain/port/out/`)

| Interface | Methods |
|-----------|---------|
| `IbkrSnapshotRepository` | `void save(IbkrSnapshot snapshot)`, `Optional<IbkrSnapshot> findLatest()`, `List<LocalDate> findAllReportDates()` |
| `IbkrFlexQueryParser` | `IbkrSnapshot parse(InputStream csv, String filename)` — throws `CsvSchemaException` / `CsvRowValidationException` |
| `FxRateConfigRepository` | `FxRates load()` |

### Application service (`application/service/`)

| Class | Responsibility |
|-------|---------------|
| `PortfolioApplicationService` | Implements `GetPortfolioUseCase` and `ImportIbkrSnapshotUseCase`. Loads latest account snapshots (one per account via `SnapshotAwareAccountRepository.findLatest()`), loads latest IBKR snapshot, loads FX rates, builds `PortfolioView`. |

Note: `SnapshotAwareAccountRepository` does not currently have a `findLatest()` method; a new method `List<BankAccount> findLatestPerAccount()` should be added to the port (returns the highest-asOfDate snapshot for each distinct account number).

### Infrastructure adapters

#### Persistence (`infrastructure/adapter/out/persistence/`)

| Class | Responsibility |
|-------|---------------|
| `CsvFileIbkrSnapshotRepository` | Implements `IbkrSnapshotRepository`. Stores positions at `~/.finance-app/data/ibkr-positions-YYYY-MM-DD.csv` and trades at `~/.finance-app/data/ibkr-trades-YYYY-MM-DD.csv`. Finds latest by scanning for the highest date in filenames. |
| `JsonFxRateConfigRepository` | Implements `FxRateConfigRepository`. Reads `~/.finance-app/data/fx-rates.json`. Returns empty `FxRates` (all fallback) if file absent. |
| `OpenCsvIbkrFlexQueryParser` | Implements `IbkrFlexQueryParser`. Parses the multi-section IBKR Activity Flex Query CSV using OpenCSV. See Data Flow for section parsing strategy. |

#### Web (`infrastructure/adapter/in/web/`)

| Class | Responsibility |
|-------|---------------|
| `PortfolioController` | `GET /portfolio` builds `PortfolioView` and passes it to `portfolio.html`. `POST /portfolio/upload` delegates to `ImportIbkrSnapshotUseCase`; on success redirects to `GET /portfolio`; on validation error re-renders the page with errors. |

#### Config (`infrastructure/config/`)

| Class | Responsibility |
|-------|---------------|
| `PortfolioBeanConfig` | Wires `PortfolioApplicationService`, `CsvFileIbkrSnapshotRepository`, `JsonFxRateConfigRepository`, `OpenCsvIbkrFlexQueryParser`, `PortfolioController`. Reads IBKR data directory path from `application.yml`. |

### Thymeleaf template (`templates/`)

| File | Description |
|------|-------------|
| `portfolio.html` | Portfolio page. Uses `th:replace="~{fragments/nav :: nav('portfolio')}"`. Three `<section>` elements (Accounts, IBKR Holdings, Realised PnL). Each section has a table, a subtotal row, and a conditional empty-state `<p>`. Grand total at the bottom. All `<tr>` and interactive elements carry `data-testid` attributes per the Thymeleaf rules. Rows with a fallback FX rate carry `data-testid="portfolio-row-fx-fallback"` and a CSS class `fx-fallback` for visual marking. |

## Data flow / behaviour

### IBKR Flex Query CSV structure

IBKR Activity Statement CSVs produced by Flex Query use a multi-section format. Each row begins with a section identifier in the first column:

```
"Open Positions","Header","ClientAccountID","AccountAlias","Model",...
"Open Positions","Data","U123456","","","...",
...
"Trades","Header","ClientAccountID","AccountAlias",...
"Trades","Data","U123456","","...",
```

`OpenCsvIbkrFlexQueryParser` reads all rows, splits by first-column value ("Open Positions" / "Trades"), finds the "Header" row for each section to build a column index, then maps "Data" rows to `IbkrPosition` / `IbkrTrade` records. If either section is absent or its header row is missing required columns, a `CsvSchemaException` is thrown.

**Required columns — Open Positions:** Symbol, Description, Asset Class, Currency, Quantity, Cost Basis, Mark Price, Position Value, FIFO Unrealized P&L, Report Date.

**Required columns — Trades:** Symbol, Date/Time, Quantity, T. Price, Proceeds, Comm/Fee, FIFO Realized P&L, Currency.

> **Open item**: exact column names are subject to confirmation from a sample IBKR export (see handoff). The parser should be written against named columns, not positional, so a schema mismatch surfaces a clear error rather than silently mapping wrong values.

### GET /portfolio flow

1. `PortfolioController` calls `GetPortfolioUseCase.getPortfolio()`.
2. Service loads latest IBKR snapshot (`IbkrSnapshotRepository.findLatest()`).
3. Service loads latest account snapshot per account (`SnapshotAwareAccountRepository.findLatestPerAccount()`).
4. Service loads FX rates (`FxRateConfigRepository.load()`).
5. Service builds `PortfolioView`: for each row computes CHF amount = nativeAmount × rate; if rate is fallback, sets `fxFallback = true` on the row DTO.
6. Controller passes `PortfolioView` to `portfolio.html`.

### POST /portfolio/upload flow

1. Controller receives `MultipartFile`, calls `ImportIbkrSnapshotUseCase.importSnapshot(command)`.
2. Service delegates to `IbkrFlexQueryParser.parse(inputStream, filename)`.
3. Parser validates schema and rows; throws on error.
4. Service calls `IbkrSnapshotRepository.save(snapshot)` — overwrites existing file for same report date.
5. Controller: on success → `redirect:/portfolio`; on `CsvSchemaException` / `CsvRowValidationException` / `IbkrImportException` → re-renders `portfolio.html` with `errors` model attribute (same pattern as `AccountController`).

### FX rate config file

Location: `~/.finance-app/data/fx-rates.json`  
Format:
```json
{
  "USD": 0.90,
  "EUR": 1.05,
  "GBP": 1.20
}
```
If the file is absent, `FxRates` returns `BigDecimal.ONE` for every currency and marks all rows as fallback.

### IBKR snapshot storage

Positions file: `~/.finance-app/data/ibkr-positions-YYYY-MM-DD.csv`  
Trades file:    `~/.finance-app/data/ibkr-trades-YYYY-MM-DD.csv`  

`findLatest()` scans for files matching the name pattern and returns the snapshot with the lexicographically greatest date string. This aligns with the accounts pattern of using `LocalDate`-based file naming.

## Test approach

### Unit tests

| Class under test | Scenario |
|-----------------|---------|
| `OpenCsvIbkrFlexQueryParser` | Valid two-section CSV → correct `IbkrSnapshot` |
| `OpenCsvIbkrFlexQueryParser` | Missing Open Positions section → `CsvSchemaException` |
| `OpenCsvIbkrFlexQueryParser` | Missing Trades section → `CsvSchemaException` |
| `OpenCsvIbkrFlexQueryParser` | Open Positions missing required column → `CsvSchemaException` |
| `OpenCsvIbkrFlexQueryParser` | Trade row with unparseable number → `CsvRowValidationException` |
| `FxRates` | Known currency → configured rate returned |
| `FxRates` | Unknown currency → `BigDecimal.ONE` returned, `isFallback` = true |
| `PortfolioApplicationService` | No accounts, no IBKR snapshot → `PortfolioView` with all empty sections |
| `PortfolioApplicationService` | Accounts with FX rates → CHF values computed correctly |
| `PortfolioApplicationService` | IBKR position with missing FX rate → fallback rate used, row marked |
| `JsonFxRateConfigRepository` | File present → rates loaded |
| `JsonFxRateConfigRepository` | File absent → empty `FxRates` returned (no exception) |
| `CsvFileIbkrSnapshotRepository` | Save then findLatest → returns saved snapshot |
| `CsvFileIbkrSnapshotRepository` | Two snapshots → findLatest returns latest by report date |
| `CsvFileIbkrSnapshotRepository` | Re-save same date → overwrites |

### MockMvc / integration tests

| Scenario |
|---------|
| `GET /portfolio` — unauthenticated → redirect to login |
| `GET /portfolio` — authenticated, no data → 200, all sections show empty state |
| `GET /portfolio` — authenticated, accounts and IBKR data present → 200, sections populated |
| `POST /portfolio/upload` — valid CSV → redirect to `GET /portfolio` |
| `POST /portfolio/upload` — invalid schema → 200, error list in model |
| `POST /portfolio/upload` — row validation error → 200, error list in model |

### E2E scenarios

| # | Scenario | UI states to screenshot |
|---|---------|------------------------|
| E1 | Empty portfolio (no accounts, no IBKR upload) | Portfolio page with all empty-state messages |
| E2 | Accounts-only portfolio (accounts snapshotted, no IBKR upload) | Portfolio page: Accounts section populated, IBKR sections empty |
| E3 | Full portfolio (accounts + IBKR upload) | Portfolio page with all three sections populated, grand total visible |
| E4 | FX fallback row | At least one row visually marked as using fallback rate |
| E5 | Invalid IBKR CSV upload | Upload form with validation error list |
| E6 | Re-upload same Report Date | Portfolio shows updated snapshot (not duplicated) |

#### §6 Screenshot capture

For `tools/screenshots/capture.mjs`, add `capturePortfolio(page)` with shots:
1. Empty portfolio page
2. Portfolio with accounts section populated
3. Full portfolio (all sections)
4. Upload error state

## Risks / open questions

1. **IBKR CSV column names** (open): exact column headers must be confirmed from a sample export before `OpenCsvIbkrFlexQueryParser` can be finalised. The design uses named-column lookup to minimise risk.
2. **`findLatestPerAccount` on `SnapshotAwareAccountRepository`**: the existing port does not expose this method. The dev agent must add it to the port interface and implement it in `CsvFileAccountRepository`. This is a small extension of an existing port.
3. **Large IBKR file performance**: multi-section parsing requires a full pass. For MVP, this is acceptable; streaming can be added later if needed.
4. **FX rate freshness**: rates are static and manually maintained. Users must keep the config file current.

## Related ADRs

- None yet. If the IBKR CSV parsing strategy (named-column, multi-section split) or the IBKR snapshot file-naming convention become load-bearing decisions confirmed through design review, they should be extracted as ADRs.

## Agentic instructions

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Read for original intent. Do not modify. |
| `requirements.md` | Single source of truth for what to build. |
| `requirements-review.md` | Historical record only. Do not read unless linked from handoff. |
| `design.md` | Single source of truth for how to build. |
| `design-review.md` | Historical record only. Do not read unless linked from handoff. |
| `handoff.md` | Status and open items. Update after each stage. |
| `cost.md` | Record approximate token usage for the stage. |
| `docs/adr/` | Read related ADRs before deciding. |

### Stage rules

- Agents must not edit live documents after they are approved, unless the human explicitly reopens them.
- Agent artifacts (`handoff.md`, `cost.md`, `result.json`, etc.) may be written freely.
- If an agent needs a clarification that changes requirements or design, stop and record the question in `handoff.md`.
- Do not duplicate content between a live document and its review record.

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not push or merge branches.

# Test Plan: 013 - Portfolio — MVP consolidated portfolio view

**Status:** `Reviewed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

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

# Design

**Issue:** #20

## Overview

Add an `/import` page that takes a data type and a CSV file and runs it through a small plugin pipeline: **detect → parse → validate → preview → confirm → save**. Each format is one plugin class behind an `ImportFormatPlugin` port. A registry holds the plugins and is built in one Spring config method. Two Portfolio plugins ship: IBKR Flex Query and IBKR Activity Statement. The Activity Statement plugin takes over the logic of today's `OpenCsvIbkrFlexQueryParser`, which despite its name parses the Activity Statement format.

The parsed but unsaved import is kept in the HTTP session between the preview and Confirm steps. Nothing is written to disk until Confirm. Saving uses the existing `IbkrSnapshotRepository.save`, which already replaces a snapshot that has the same report date (R14). The upload path on the Portfolio page is deleted (R16).

## Components

All paths are relative to `src/main/java/com/finance/app/`.

### Domain: `domain/model/importing/`

| Type | Kind | Purpose |
|---|---|---|
| `ImportDataType` | enum | `PORTFOLIO("Portfolio", List.of("Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","Unrealized P&L","Report Date"))`. Holds the display label and the ordered domain columns used for preview and validation. A future `ACCOUNTS` value is added here (R2). |
| `ImportRow` | record | `(int rowNumber, Map<String,String> values)`. `rowNumber` is the 1-based line in the file. `values` uses domain column names as keys and is a `LinkedHashMap` in `ImportDataType` column order. These are the "typed rows" of R17. |
| `ImportError` | record | `(int rowNumber, String column, String message)` |
| `ParseResult` | record | `(LocalDate asOfDate, List<ImportRow> rows, List<ImportError> errors)`. `asOfDate` may be `null` when it cannot be parsed, in which case a matching error is present. `hasErrors()` |
| `ImportPreview` | record | `(ImportDataType dataType, String formatName, LocalDate asOfDate, List<String> columns, List<ImportRow> rows, List<ImportError> errors)`. `rowCount()`, `hasErrors()`, `errorRowNumbers()` (a `Set<Integer>` used to highlight rows). |
| `PendingImport` | record (`Serializable`) | `(ImportPreview preview, Object domainPayload)`. This is what the session holds. `domainPayload` is `null` when there are errors. |
| `UnrecognisedFormatException` | exception (`domain/exception/`) | `(List<String> supportedFormats)`. Its message is `Unrecognised file format. Supported formats: IBKR Flex Query, IBKR Activity Statement.` |

### Ports

- `domain/port/out/ImportFormatPlugin<D>` covers the three operations in R17, plus metadata:
  ```java
  ImportDataType dataType();
  String formatName();                 // "IBKR Flex Query" / "IBKR Activity Statement"
  boolean detects(String content);     // inspects the first non-blank line only
  ParseResult parse(String content);   // never throws for data problems; collects all errors (R13)
  D map(ParseResult parsed);           // only called when !parsed.hasErrors()
  ```
- `domain/port/out/ImportTarget<D>` provides `ImportDataType dataType()` and `void save(D payload)`. There is one target per data type, and it keeps saving out of the plugins.
- `domain/port/in/PreviewImportUseCase` provides `PendingImport preview(ImportDataType type, String content)`, which throws `UnrecognisedFormatException`.
- `domain/port/in/ConfirmImportUseCase` provides `void confirm(PendingImport pending)`, which throws `IllegalStateException` if the pending import has errors.

### Application: `application/service/`

- **`ImportPluginRegistry`**
  - Constructor: `(List<ImportFormatPlugin<?>> plugins)`.
  - `Optional<ImportFormatPlugin<?>> detect(ImportDataType, String content)` returns the first plugin for that type whose `detects` returns true.
  - `List<String> formatNames(ImportDataType)`.
  - Has no framework dependencies.
- **`ImportApplicationService`** implements both use cases.
  - Constructor: `(ImportPluginRegistry, List<ImportTarget<?>>)`.
  - `preview` calls detect, then parse. If the parse result has no errors it also calls `map` and wraps the result in a `PendingImport`.
  - `confirm` finds the target for the data type and calls `save(domainPayload)`.
  - It depends only on the two port interfaces (R17, R18, and the plugin AC).

### Infrastructure: `infrastructure/adapter/out/importing/`

- **`IbkrFlexQueryPlugin`**, an `ImportFormatPlugin<IbkrSnapshot>`
  - **Detection:** the first line, parsed with OpenCSV, has column 0 = `HEADER` and column 1 = `POST`.
  - **Header and rows:** column indexes come from the `HEADER,POST` row. Only `DATA,POST` rows are read. `HEADER`/`DATA` rows of other sections, such as `RATE`, are skipped (R6).
  - **Column mapping:** follows R8.
  - **Dates:** `ReportDate` uses the pattern `dd/MM/yyyy`. The as-of date comes from the first `DATA,POST` row (R7).
  - **`map`:** returns `new IbkrSnapshot(asOfDate, positions, List.of())`. This format has no trades.
- **`IbkrActivityStatementPlugin`**, an `ImportFormatPlugin<IbkrSnapshot>`
  - **Detection:** the first line has column 0 = `Open Positions` and column 1 = `Header`.
  - **Positions:** uses the `"Open Positions","Data"` rows. Column names are the existing ones (`Symbol, Description, Asset Class, Currency, Quantity, Cost Basis, Mark Price, Position Value, FIFO Unrealized P&L, Report Date`). `Report Date` uses the pattern `yyyy-MM-dd`.
  - **Trades:** `"Trades"` rows are parsed as they are today, so the Portfolio page's Realised P&L section keeps working. They are **optional**: a missing Trades section is not an error, and trades are not shown in the preview. Trade cell errors use the same `ImportError` and also block Confirm.
  - **Origin:** the logic moves here from `OpenCsvIbkrFlexQueryParser`.
- **Shared validation** goes in the package-private helper `CsvImportSupport`, used by both plugins:
  - A required header column that is missing produces one error: `(header line number, <domain column>, "Required column missing")`.
  - An empty cell produces `(line, column, "Value is required")`.
  - A non-numeric value in Quantity, Cost Basis, Mark Price, Position Value or Unrealized P&L produces `(line, column, "Not a number: '<value>'")`.
  - A date that cannot be parsed produces `(line, "Report Date", "Invalid date '<value>', expected DD/MM/YYYY")`. The Activity Statement plugin says `YYYY-MM-DD` instead.
  - All 10 mapped columns are required (R12). The two sample files have no empty mapped cells.
- **`PortfolioImportTarget`**, an `ImportTarget<IbkrSnapshot>`, delegates to the existing `IbkrSnapshotRepository.save`.

### Infrastructure: web

- **`infrastructure/adapter/in/web/ImportController`**, mapped at `@RequestMapping("/import")`.

  | Endpoint | Behaviour |
  |---|---|
  | `GET /import` | Renders `import`. The model holds `dataTypes = ImportDataType.values()`, plus a `preview` taken from the session if one is present. |
  | `POST /import/preview` (multipart: `dataType`, `file`) | Reads the file as UTF-8 and strips any BOM. It calls `PreviewImportUseCase` and stores the result in the session attribute `pendingImport`, replacing any earlier one. It renders `import` with `preview` in the model. On `UnrecognisedFormatException` or an empty file it removes `pendingImport`, sets `formatError`, and shows no preview (R5). |
  | `POST /import/confirm` | Reads `pendingImport` from the session. If it is missing or has errors, it redirects to `/import`. Otherwise it calls `ConfirmImportUseCase`, removes the session attribute, and redirects to `/portfolio` (R15). |

  The controller imports only the use-case ports and the domain records. It never imports a plugin class.
- **`infrastructure/config/ImportBeanConfig`** is the **single registration point** (R18):
  ```java
  @Bean ImportPluginRegistry importPluginRegistry() {
      return new ImportPluginRegistry(List.of(new IbkrFlexQueryPlugin(), new IbkrActivityStatementPlugin()));
  }
  ```
  It also defines the `PortfolioImportTarget` and `ImportApplicationService` beans.

### Templates and CSS

- **`templates/import.html`** (new)
  - Includes `nav('import')`.
  - **Upload form:** `<form method="post" enctype="multipart/form-data" th:action="@{/import/preview}">` with a `_csrf` hidden input. It contains:
    - a `<select name="dataType">` with Portfolio as the only option, testid `import-datatype-select`
    - a drop zone, testid `import-dropzone`, wrapping `<input type="file" name="file" accept=".csv">`, testid `import-file-input`
    - an Upload button, testid `import-upload-button`
  - **Drag-and-drop:** about 10 lines of inline JS. On `drop`, it assigns `input.files = e.dataTransfer.files`.
  - **Format error:** `import-format-error`.
  - **Preview block:** `import-preview` contains:
    - format name, testid `import-format-name`
    - as-of date, testid `import-asof-date`
    - row count, testid `import-row-count`
    - an error list `import-error-list`, where each item has testid `'import-error-' + rowNumber + '-' + column` and the text `Row N, <column>: <message>`
    - a table `.table-card` / `.data-table`, testid `import-preview-table`, following ADR-0001. Its rows have `th:attr="data-testid='import-row-' + ${row.rowNumber}"`, and error rows get class `import-row--error`.
  - **Confirm form:** posts to `/import/confirm` with `_csrf`. The button has testid `import-confirm-button` and `th:disabled="${preview.hasErrors()}"`.
- **`templates/fragments/nav.html`:** add an Import link with testid `nav-import-link`, pointing to `/import`, active when `activePage == 'import'` (R1).
- **`static/css/style.css`:**
  - `.import-dropzone`: a dashed border, plus a highlight while a file is dragged over it.
  - `.import-row--error td`: a light red background.

### Removals (R16)

- **`portfolio.html`:** remove the upload section (lines 31–38) and the three error boxes (lines 17–28).
- **`PortfolioController`:** remove `POST /portfolio/upload` and its exception handling.
- **`ImportIbkrSnapshotUseCase`:** delete, and remove it from `PortfolioApplicationService` and `PortfolioBeanConfig`.
- **`IbkrFlexQueryParser` and `OpenCsvIbkrFlexQueryParser`:** delete, since their logic now lives in `IbkrActivityStatementPlugin`.
- **`CsvSchemaException`, `CsvRowValidationException` and `IbkrImportException`:** delete only if nothing else references them. The Accounts upload may still use them.

## Data flow / behaviour

```
GET /import ──► import.html (select=Portfolio, file input)
POST /import/preview(dataType, file)
   └─ content = UTF-8 text
   └─ PreviewImportUseCase.preview(type, content)
        ├─ registry.detect(type, content) ── none ─► UnrecognisedFormatException ─► formatError, no preview
        ├─ plugin.parse(content) → ParseResult(asOf, rows, errors[all rows])
        └─ errors? PendingImport(preview, null) : PendingImport(preview, plugin.map(parsed))
   └─ session.pendingImport = result (replaces any earlier one → old errors cleared)
   └─ import.html shows preview; Confirm disabled iff errors
POST /import/confirm
   └─ pending = session.pendingImport; missing/errors ─► redirect /import
   └─ ImportTarget(PORTFOLIO).save(IbkrSnapshot) → IbkrSnapshotRepository.save (overwrites same date)
   └─ session.remove; redirect /portfolio
```

- **Row numbers** are 1-based physical CSV lines, with the header counted as line 1.
- **Errors without a cell:** a missing header column is reported on the header line, under the domain column name. The `missing_column` fixture therefore gives `Row 1, Unrealized P&L: Required column missing`. Data rows are still listed in the preview so the user can see the file.
- **Row count** is the number of position rows. Activity Statement trades are not counted.

## Test approach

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

## Risks / open questions

- **Session state:** the pending import, at most a few hundred rows, lives in the HTTP session. A session timeout between preview and Confirm makes Confirm redirect back to `/import`, and the user uploads again. This is acceptable for a single-user local app.
- **Trades on re-import:** the Flex format has no trades. Importing a Flex file with the same as-of date as an earlier Activity Statement import overwrites that date's trades file with an empty one, because the whole snapshot is replaced (R14). This is accepted as part of the "replace" semantics.
- **Activity Statement trades:** R9 says only Open Positions rows are read. This design still parses the optional Trades rows so the Realised P&L section does not regress. See the handoff open item.
- **Upload size:** Spring's default limit of 1 MB per file is left unchanged. The Flex sample is about 0.5 MB, mostly `RATE` rows. Larger real exports would fail with Spring's size error, and the limit can be raised in `application.yml` later.
- **Screenshots:** the existing `capturePortfolio` (F), at `capture.mjs` lines 260–261 and 276–277, uses the removed `portfolio-upload-*` widget. The E2E rules forbid changing existing capture functions. See the handoff open item.
- **Test copies of main types:** `src/test/java` contains copies of several main types, such as `IbkrFlexQueryParser`, `OpenCsvIbkrFlexQueryParser` and `ImportIbkrSnapshotUseCase`. The test agent must delete or update the copies whose main classes are removed, or compilation will break.

## Related ADRs

- [ADR-0001: Shared table and total-row style](../../adr/0001-shared-table-style.md) — the preview table uses `.table-card` and `.data-table`.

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

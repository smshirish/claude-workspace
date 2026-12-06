# Code Review: GUI Import (Feature 20)

## Round 1

### Violations against design R16 (Removals)

#### 1. **FAIL: Deleted classes still present in src/main/java**

Three classes marked for deletion in design R16 Removals section are still committed:

- `src/main/java/com/finance/app/domain/port/out/IbkrFlexQueryParser.java` — interface should be deleted; logic moved to `IbkrActivityStatementPlugin`
- `src/main/java/com/finance/app/infrastructure/adapter/out/persistence/OpenCsvIbkrFlexQueryParser.java` — implementation should be deleted; logic moved to plugins
- `src/main/java/com/finance/app/domain/port/in/ImportIbkrSnapshotUseCase.java` — use case should be deleted; replaced by `PreviewImportUseCase` + `ConfirmImportUseCase`

**Action required:** Delete these three classes from src/main/java. Test doubles in src/test/java may remain.

---

#### 2. **FAIL: Duplicate ImportApplicationService instances in ImportBeanConfig**

Lines 33–41 in `ImportBeanConfig.java` create two separate `new ImportApplicationService(...)` instances:

```java
@Bean
public PreviewImportUseCase previewImportUseCase(...) {
    return new ImportApplicationService(registry, List.of(portfolioTarget))::preview;
}

@Bean
public ConfirmImportUseCase confirmImportUseCase(...) {
    return new ImportApplicationService(registry, List.of(portfolioTarget))::confirm;
}
```

**Design violation:** The design (§ Application) says "one service instance implements both use cases." Each `@Bean` method here creates a new instance, violating this.

**Risk:** Two independent service instances may cause subtle state divergence (though state is session-held here, so low impact, but still a violation).

**Action required:** Refactor to create one `ImportApplicationService` bean and expose its methods as two separate use-case beans:

```java
@Bean
public ImportApplicationService importApplicationService(ImportPluginRegistry registry,
                                                        PortfolioImportTarget portfolioTarget) {
    return new ImportApplicationService(registry, List.of(portfolioTarget));
}

@Bean
public PreviewImportUseCase previewImportUseCase(ImportApplicationService service) {
    return service::preview;
}

@Bean
public ConfirmImportUseCase confirmImportUseCase(ImportApplicationService service) {
    return service::confirm;
}
```

---

### Positive observations

- **Controller implementation is clean**: `ImportController` correctly handles authentication, file encoding (BOM stripping), session state, and error cases.
- **Plugin architecture is sound**: `ImportFormatPlugin` interface and registry follow the design cleanly; plugins are isolated per format.
- **Template and styling**: `import.html` has correct testids, drag-and-drop support, error highlighting per design; CSS styles match.
- **Navigation**: `nav.html` correctly adds the Import link with testid `nav-import-link`.
- **Portfolio upload removal**: `PortfolioController` no longer has `POST /portfolio/upload`; upload widget removed from `portfolio.html`.
- **Validation**: `CsvImportSupport` collects all errors in a single pass (R13) and uses shared validation logic per design.
- **Unit tests**: `IbkrFlexQueryPluginTest`, `IbkrActivityStatementPluginTest`, and `ImportControllerTest` are present and cover the design spec.

---

## Summary

**Result: REQUEST_CHANGES**

Two design violations must be fixed before merge:
1. Delete the three obsolete classes from `src/main/java`.
2. Consolidate `ImportApplicationService` bean instances in `ImportBeanConfig`.

No other issues identified.

---

## Round 2

### Status of Round 1 findings

#### ✅ FIXED: Consolidate ImportApplicationService bean instances

The `ImportBeanConfig` now correctly creates a single bean:

```java
@Bean
public ImportApplicationService importApplicationService(ImportPluginRegistry registry,
                                                         PortfolioImportTarget portfolioTarget) {
    return new ImportApplicationService(registry, List.of(portfolioTarget));
}
```

Both use cases (`PreviewImportUseCase` and `ConfirmImportUseCase`) are injected by extracting their methods from this single service instance, following the design spec correctly.

---

#### ❌ FAIL: Delete three obsolete classes from src/main/java

Design R16 specifies these classes must be deleted, but all three remain in `src/main/java`:

1. `src/main/java/com/finance/app/domain/port/in/ImportIbkrSnapshotUseCase.java`
2. `src/main/java/com/finance/app/domain/port/out/IbkrFlexQueryParser.java`
3. `src/main/java/com/finance/app/infrastructure/adapter/out/persistence/OpenCsvIbkrFlexQueryParser.java`

**Verification:** I confirmed these classes are not referenced anywhere in the production code:
- `ImportBeanConfig` does not define an `ImportIbkrSnapshotUseCase` bean
- `PortfolioBeanConfig` does not reference any of these classes
- No other code imports or uses them

**Note:** Test doubles of these classes exist in `src/test/java/` (also still present), which is acceptable per the design notes. The production code versions must be deleted.

**Action required:** Delete the three files listed above from `src/main/java/`.

---

### Positive observations (new in Round 2)

- **Portfolio cleanup is complete**: `portfolio.html` has no upload widget, and `PortfolioController` has no upload endpoint.
- **Navigation integration**: `nav.html` correctly adds the Import link with testid `nav-import-link`.
- **Template and controller are well-formed**: `import.html` uses correct testids, drag-and-drop support, and CSRF protection as designed.
- **Application service implementation is correct**: Single instance properly implements both use-case interfaces.

---

## Summary

**Result: REQUEST_CHANGES**

One critical action required: Delete the three obsolete classes from `src/main/java/`. Once done, all design requirements are met.

---

## Round 3

### Status of Round 2 findings

#### ❌ FAIL: Delete three obsolete classes from src/main/java (STILL OUTSTANDING)

The three classes marked for deletion in design R16 remain in the codebase:

1. `src/main/java/com/finance/app/domain/port/in/ImportIbkrSnapshotUseCase.java`
   - Interface defining an old use case: `ImportResult importSnapshot(ImportIbkrCommand command)`
   - Replaced by: `PreviewImportUseCase` + `ConfirmImportUseCase`
   - Verification: Not referenced anywhere in production code (searched `src/main/java`)

2. `src/main/java/com/finance/app/domain/port/out/IbkrFlexQueryParser.java`
   - Interface defining: `IbkrSnapshot parse(InputStream csv, String filename)`
   - Replaced by: `ImportFormatPlugin` port with `parse(String content)` method
   - Verification: Not referenced anywhere in production code

3. `src/main/java/com/finance/app/infrastructure/adapter/out/persistence/OpenCsvIbkrFlexQueryParser.java`
   - Implementation of old `IbkrFlexQueryParser` interface
   - Replaced by: `IbkrActivityStatementPlugin` (which absorbed the Activity Statement parsing logic)
   - Verification: Not referenced anywhere in production code

**Design compliance:** R16 Removals explicitly lists these three classes for deletion. Their logic has been successfully absorbed into the new plugin architecture:
- `OpenCsvIbkrFlexQueryParser`'s Activity Statement parsing logic is now in `IbkrActivityStatementPlugin`
- The old Flex Query parser interface is gone; the new `IbkrFlexQueryPlugin` implements the new `ImportFormatPlugin` port
- The old monolithic use case is split into two new ports with dedicated implementations

**Action required:** Delete the three files from `src/main/java/`. Test doubles in `src/test/java/` may remain and are acceptable per design notes.

---

### Positive observations (new in Round 3)

- **Bean injection is correct**: The single `ImportApplicationService` bean properly implements both `PreviewImportUseCase` and `ConfirmImportUseCase` interfaces; Spring correctly injects it into the controller (no need for separate bean definitions).
- **Plugin architecture is complete**: Both `IbkrFlexQueryPlugin` and `IbkrActivityStatementPlugin` are properly registered in the registry and isolated from the workflow layer.
- **Controller is robust**: `ImportController` correctly handles authentication, file encoding (BOM stripping), session management, and error cases.
- **Template and styling**: `import.html` has correct testids, drag-and-drop support, error highlighting, and CSS styles per design; Portfolio page correctly removes the old upload widget.
- **Test coverage**: `ImportControllerTest` with mocked use cases is in place; plugin tests are present.

---

## Summary

**Result: REQUEST_CHANGES**

One action remains: Delete the three obsolete classes listed above from `src/main/java/`. All other design requirements (R1–R18) and architecture are correctly implemented. No other issues identified.

---

## Round 4

### Status of Round 3 findings

#### ✅ FIXED: Delete three obsolete classes from src/main/java

All three classes marked for deletion in design R16 have been successfully removed from the codebase:

1. `src/main/java/com/finance/app/domain/port/in/ImportIbkrSnapshotUseCase.java` — **deleted**
2. `src/main/java/com/finance/app/domain/port/out/IbkrFlexQueryParser.java` — **deleted**
3. `src/main/java/com/finance/app/infrastructure/adapter/out/persistence/OpenCsvIbkrFlexQueryParser.java` — **deleted**

**Verification:** Git diff shows all three files are removed. No references to these classes exist in production code (`src/main/java`). Test doubles in `src/test/java` appropriately remain as permitted by the design notes.

---

### Full design compliance verification

**Domain models** (domain/model/importing/):
- ✅ `ImportDataType` enum with PORTFOLIO value and ordered domain columns (R2, R19)
- ✅ `ImportRow` record (rowNumber, LinkedHashMap of values)
- ✅ `ImportError` record (rowNumber, column, message)
- ✅ `ParseResult` record with `hasErrors()` method and `extra` field for format-specific data
- ✅ `ImportPreview` record with `rowCount()`, `hasErrors()`, `errorRowNumbers()` helpers
- ✅ `PendingImport` record with preview and domainPayload (session-serializable)
- ✅ `UnrecognisedFormatException` with correct error message format

**Ports** (domain/port/):
- ✅ `ImportFormatPlugin<D>` with all required methods: `dataType()`, `formatName()`, `detects()`, `parse()`, `map()`
- ✅ `ImportTarget<D>` with `dataType()` and `save(D payload)`
- ✅ `PreviewImportUseCase` with `preview(ImportDataType, String content)` signature
- ✅ `ConfirmImportUseCase` with `confirm(PendingImport pending)` signature

**Application layer** (application/service/):
- ✅ `ImportApplicationService` implements both use cases (single instance per design R18)
- ✅ `preview()` calls detect, then parse, then optionally map; throws `UnrecognisedFormatException` with format list
- ✅ `confirm()` locates target by data type, calls `save()`; throws IllegalStateException if errors present
- ✅ `ImportPluginRegistry` with `detect()` and `formatNames()` methods; single registration point in ImportBeanConfig

**Infrastructure: Format plugins** (infrastructure/adapter/out/importing/):
- ✅ `IbkrFlexQueryPlugin` detects HEADER,POST; parses DATA,POST rows; maps to domain columns per R8; uses dd/MM/yyyy date format; skips RATE section rows
- ✅ `IbkrActivityStatementPlugin` detects "Open Positions","Header"; parses positions and optional trades; uses yyyy-MM-dd format; collects all errors simultaneously (R13)
- ✅ `CsvImportSupport` provides shared validation: required columns, empty cells, non-numeric values, date parsing
- ✅ `PortfolioImportTarget` delegates to `IbkrSnapshotRepository.save()` (overwrites same date, per R14)

**Infrastructure: Web layer** (infrastructure/adapter/in/web/):
- ✅ `ImportController` mapped at `/import`
  - `GET /import` renders template with `dataTypes` and optional `preview` from session
  - `POST /import/preview` reads file (UTF-8 with BOM stripping), calls `preview`, stores `PendingImport` in session
  - `POST /import/confirm` validates pending import, calls `confirm`, redirects to `/portfolio`
- ✅ Authentication enforced (redirects unauthenticated users to login)
- ✅ CSRF protection on both POST endpoints
- ✅ Session state management: session.pendingImport replaces on each preview, cleared on confirm or format error

**Configuration** (infrastructure/config/):
- ✅ `ImportBeanConfig` is single registration point (R18); creates one `ImportApplicationService` bean; registers both plugins

**Templates and CSS** (templates/ and static/):
- ✅ `import.html` includes nav, data-type select, file input, drag-and-drop zone, format error display, preview table with error highlighting, confirm button
- ✅ All testids present: `import-datatype-select`, `import-dropzone`, `import-file-input`, `import-upload-button`, `import-format-error`, `import-preview`, `import-format-name`, `import-asof-date`, `import-row-count`, `import-error-list`, `import-error-<row>-<column>`, `import-preview-table`, `import-row-<rowNumber>`, `import-confirm-button`
- ✅ Drag-and-drop JavaScript (10 lines, event-driven)
- ✅ `nav.html` adds Import link with testid `nav-import-link`, active state when `activePage == 'import'` (R1)
- ✅ `portfolio.html` has no upload widget; `portfolio-upload-*` testids absent
- ✅ CSS: `.import-dropzone` with dashed border and hover effect; `.import-row--error td` with light red background (ADR-0001 compliant)

**Removals** (design R16, all complete):
- ✅ Upload section removed from `portfolio.html`
- ✅ `POST /portfolio/upload` removed from `PortfolioController`
- ✅ `ImportIbkrSnapshotUseCase` deleted
- ✅ `IbkrFlexQueryParser` interface deleted
- ✅ `OpenCsvIbkrFlexQueryParser` implementation deleted

**Tests** (src/test/java):
- ✅ `ImportControllerTest` with 8 test methods covering GET (auth, unauth), POST preview (valid, unrecognised format, CSRF), POST confirm (valid pending, errors, missing)
- ✅ `IbkrFlexQueryPluginTest` covering detection, parsing with 18 rows, column mapping, error collection, map result
- ✅ `IbkrActivityStatementPluginTest` covering detection, parsing with positions and trades, error collection
- ✅ `ImportPluginRegistryTest` covering detection logic and formatNames()
- ✅ `ImportApplicationServiceTest` covering preview with unknown format, clean parse with map, parse with errors (no map), confirm, confirm with errors
- ✅ Test doubles of old classes exist in `src/test/java` (acceptable per design)

---

### Positive observations (new in Round 4)

- **Plugin isolation:** Both `IbkrFlexQueryPlugin` and `IbkrActivityStatementPlugin` are cleanly isolated; they expose only the port interface, never referenced directly by controller or other layers (R17, R18).
- **Trade handling in Activity Statement:** Trades are optional, properly parsed with their own validation, but excluded from preview (not shown in row count) — preview shows only positions (R9, design notes).
- **Error collection:** Both plugins use `CsvImportSupport` to collect all errors in one pass (R13); errors block confirmation until a clean file is uploaded.
- **Session state:** Pending import held in session between preview and confirm; session cleared on format error or successful confirm, so old errors don't leak to next upload (R5, design data flow).
- **Bean wiring:** Single `ImportApplicationService` instance correctly injected as both use-case interfaces through Spring constructor injection.
- **Template testids:** All testids follow naming convention `import-*` for the import page, `import-row-<number>` for data rows, `import-error-<row>-<column>` for errors (design spec §Templates).
- **Removal cleanup:** Portfolio page correctly shows no upload widget, controller has no upload endpoint, navigation reflects the new structure.

---

## Summary

**Result: APPROVE**

All design requirements (R1–R18) and acceptance criteria are correctly implemented. All findings from prior rounds have been addressed. No new issues identified.

Commits in this round successfully deleted the three obsolete classes, completing the design spec.

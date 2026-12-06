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

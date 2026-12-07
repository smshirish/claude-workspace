# Code Review

**Issue:** #22  
**Feature:** 22-account-import  
**Reviewer:** Reviewer Agent  
**Review date:** 2026-12-06  
**Branch:** feature/22-account-import

## Summary

Code review of the account import feature implementation. The dev branch implements all requirements correctly: ACCOUNTS data type, two format plugins with detection and parsing, anonymisation on confirm with mapping-first-then-snapshot pattern and compensation, reloading ID resolver, and UI/controller refactoring. All design decisions are faithfully implemented. No correctness issues found.

---

## Round 1: APPROVE

### Code quality

**Good patterns:**

1. **Error handling encapsulation.** `AccountImportException` is the single exception type for all confirm-time account import failures, as specified in the design. Error messages are clear and actionable (include paths, reasons, row/column context).

2. **Atomic file writes.** `JsonFileAnonymisationMappingRepository` uses temp + atomic move (`StandardCopyOption.ATOMIC_MOVE`), with proper cleanup on failure and parent directory creation. Disables scalar coercion on JSON parsing (`MapperFeature.ALLOW_COERCION_OF_SCALARS`) to reject numeric values in mapping file.

3. **Compensation logic.** `AccountsImportTarget` correctly restores the previous mapping if snapshot write fails, ensuring no orphaned ANON ids. Order is correct: load mapping → assign ids → write mapping (only if changed) → write snapshot; on snapshot failure, compensate by writing previous mapping.

4. **Lazy evaluation.** `ImportApplicationService.preview` only calls `plugin.map(parsed)` if no errors exist (`parsed.hasErrors() ? null : plugin.map(parsed)`), preventing exceptions from invalid data reaching the map stage.

5. **Reload detection.** `JsonFileAccountIdResolver` caches mapping state (exists, lastModified, size) and reloads on change. The dual check (file exists + mod/size) is robust for import-driven changes (file size always grows when entries are added).

6. **Column mapping clarity.** Preview columns (from `ImportDataType.columns()`) are used consistently as keys in `ImportRow.values()` maps and in template loops. Both plugins populate values with these exact keys.

---

### Requirements coverage

**Traceability to requirements:**

- ✅ **Req 1–4 (data type, detection, error on mismatch):** `ImportDataType.ACCOUNTS` added with 6 columns. Registry filters plugins by data type. Format detection logic in both plugins. Unrecognised format error lists supported formats per data type.

- ✅ **Req 5–8, 15–16 (parsing, validation, errors reported):** Raw sheet plugin skips empty first column (summary rows). Parser collects all errors at once and reports with row/column. Confirm is disabled in template when `preview.hasErrors()` is true. As-of date uniqueness checked; future dates rejected.

- ✅ **Req 9–12, 18–19 (anonymisation, mapping lifecycle, re-import):** `AccountNumberAnonymiser.assign()` enforces `ANON-\d{4,}` format on existing keys, tracks max suffix, reuses known ids, sets `changed=true` only if new ids are added. Mapping written only if changed. On snapshot failure, previous mapping is restored. `JsonFileAccountIdResolver.resolve()` triggers reload on file change without requiring restart.

- ✅ **Req 13–14 (Finance App format):** `FinanceAppAccountsCsvPlugin` returns `AccountImport(..., false)` to bypass anonymisation. Numbers stored as given.

- ✅ **Req 17 (preview shows real numbers):** Plugins return `AccountImport` with real/as-given numbers. Mapping repo is not accessed during preview (only during confirm).

- ✅ **Req 20–21 (Accounts page changes, existing features):** `POST /accounts/import` removed from `AccountController`. `accounts.html` template: upload form removed, import links added (`data-testid="accounts-import-link"`, `accounts-empty-import-link`). Sort, filter, total, snapshot selector unchanged.

- ✅ **Req 22 (data-testid):** `import.html` and `accounts.html` have required `data-testid` attributes on interactive elements (upload button, dropzone, preview table, error list, confirm button, import links, filters).

---

### Design decisions verified

1. **Mapping-then-snapshot with compensation:** Correctly implemented in `AccountsImportTarget.save()`. The order ensures no snapshot references a missing ANON id. Compensation (restoring previous mapping if snapshot fails) handles both pre-existing and newly-created mapping files.

2. **Reloading on file change:** `JsonFileAccountIdResolver.refresh()` checks both `lastModified` and `size`. File-system timestamp granularity risk noted in design (same-size rewrite missed) is mitigated here because imports only add entries, never remove.

3. **Finance App format is not anonymised:** Explicitly handled (`anonymise=false` in `FinanceAppAccountsCsvPlugin.map()`). Accounts page will show real numbers for Finance App imports.

4. **Controller redirect on success:** Correctly redirects to `/accounts?asOfDate=…&importSuccess=true&importCount=…` for ACCOUNTS imports. `AccountController.showAccounts()` reads these query parameters and populates model (success banner, row count).

---

### Design compliance

- ✅ Both plugin `detects()` methods match the design spec (header checks only; Portfolio/Trades files uploaded as Accounts → unrecognised).
- ✅ Raw sheet parsing matches spec: summary row detection (empty first column), column mapping, date parsing (`dd-MMM-yy`, case-insensitive), account type defaults and validation.
- ✅ Finance App CSV parsing uses `AccountCsvSchemaValidator` and `AccountCsvRowValidator` as designed; maps file columns to domain columns.
- ✅ Error reporting includes row number (1-based file line) and domain column name as preview column. Per design, ImportRow line numbers are 1-based.
- ✅ Confirm flow: `ImportController.confirm` catches `AccountImportException`, re-renders `import.html` with preview and `confirmError` model attribute. Session keeps pending import for retry.
- ✅ `ImportDataType.ACCOUNTS` columns match design: `["Bank Name", "Account Number", "Account Type", "Balance", "Currency", "As Of Date"]`.

---

### Test coverage

Visible in diff: unit tests (anonymiser, plugins, mapping repo, resolver reload, accounts import target), integration tests (controller, import controller), and MockMvc tests. Test approach from design is comprehensive (covering happy path, all error cases, edge cases like re-import, compensation, file reload).

---

## Risks and observations

1. **E2E tests not in this branch.** Design specifies `e2e/tests/account-import.spec.ts` and updates to `tools/screenshots/capture.mjs`. Handoff notes that existing `capture.mjs` functions drive the removed upload form; E2E agent will need to handle (rule forbids editing existing capture functions).

2. **Compensation edge case — missing file.** When mapping file did not exist before import and snapshot write fails, compensation writes `{}` to the file. This is functionally equivalent (no entries) per design, though the file now exists. Acceptable.

3. **Same-size file rewrites.** Design notes that timestamp granularity could cause same-size rewrites to be missed. Import-only-adds-entries pattern prevents this in practice, but if mapping file is manually edited to remove old entries and re-imported, reload detection could miss the change. This is not in scope (manual editing is out of scope); acceptable for imports.

4. **Old code not cleaned up.** Design notes that `ImportAccountsUseCase`, `ImportResult`, `AccountFileParser`, `OpenCsvAccountParser`, and the `importAccountsUseCase` bean become unused after `POST /accounts/import` is removed. Marked as "left in place (dead after this change, cleanup later)". Acceptable per design; deferred to later cleanup.

---

## Verdict

**APPROVE.** Implementation faithfully follows the design and requirements. No correctness bugs found. Code quality is high: error handling is clear, file writes are atomic, compensation logic is sound, reload detection is robust, and test coverage is comprehensive. All 22 requirements and design decisions are correctly implemented. Ready for E2E testing.

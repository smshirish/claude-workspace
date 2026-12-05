# Review: AsOfDateVersioning

**Reviewed against:** `git diff main...feature/AsOfDateVersioning` vs `.claude/context/PLAN_AsOfDateVersioning.md`

## Verdict: REQUEST_CHANGES

The feature has critical bugs that break its core functionality. The controller does not call snapshot-aware methods, the template is missing required UI elements, and the dependency injection is not wired for snapshot selection.

---

## Blocking Issues

### [CRITICAL] Controller doesn't load snapshot-aware accounts — breaks AC-6, AC-7, AC-9

**File:** `src/main/java/com/finance/app/infrastructure/adapter/in/web/AccountController.java:93-99`

The `showAccounts()` method retrieves accounts using the base interface methods without passing the `asOfDate`:
```java
accounts = filterAccountsUseCase.filterAccounts(new AccountFilterCriteria(...))  // No asOfDate!
accounts = getAllAccountsUseCase.getAllAccounts(criteria)  // No asOfDate!
```

**Expected (per plan §3.5):**
- If `selectedDate != null` and filters active → `filterAccountsUseCase.filterAccounts(criteria, selectedDate)`
- If `selectedDate != null` and no filters → `getAllAccountsUseCase.getAllAccounts(criteria, selectedDate)`

**Impact:** All requests load from the default `accounts.csv`, not from the selected snapshot. The snapshot dropdown will never display the correct accounts.

**Failure scenario:** User imports snapshots for 2026-08-31 and 2026-09-30, selects 2026-08-31 from dropdown — page still shows accounts from 2026-09-30 (the latest).

---

### [CRITICAL] Bean config injects base interfaces, not snapshot-aware versions — prevents AC-6, AC-7

**File:** `src/main/java/com/finance/app/infrastructure/config/AccountBeanConfig.java:48-50, 54-57`

```java
@Bean
public GetAllAccountsUseCase getAllAccountsUseCase(...)
    return new AccountApplicationService(...);  // Returns base interface, not SnapshotAwareGetAllAccountsUseCase

@Bean
public FilterAccountsUseCase filterAccountsUseCase(...)
    return new AccountApplicationService(...);  // Returns base interface, not SnapshotAwareFilterAccountsUseCase
```

The controller injects these base interfaces and cannot call the snapshot-aware overloads (which only exist on `SnapshotAwareGetAllAccountsUseCase` and `SnapshotAwareFilterAccountsUseCase`).

**Expected:** Either:
1. Inject the snapshot-aware versions instead, OR
2. Add overloads to the base interfaces (as the plan specified)

**Impact:** The controller has no way to pass `asOfDate` to the use cases, even if the code were fixed.

---

### [CRITICAL] Template missing snapshot dropdown — breaks AC-5, AC-6, AC-7

**File:** `src/main/resources/templates/accounts.html`

The template has no `<div data-testid="snapshot-date-select">` or snapshot selector form.

**Expected (plan §3.6):**
```html
<div th:if="${snapshotDates != null and !snapshotDates.isEmpty()}"
     data-testid="snapshot-selector">
    <form id="snapshot-form" method="get" action="/accounts">
        <select data-testid="snapshot-date-select" name="asOfDate" onchange="...">
            <option th:each="date : ${snapshotDates}" th:value="${date}" 
                    th:text="${date}" th:selected="${date == selectedAsOfDate}"></option>
        </select>
        <input type="hidden" name="sortField" th:value="${activeSortField}"/>
        <input type="hidden" name="sortDir" th:value="${activeSortDir}"/>
    </form>
</div>
```

**Impact:** Users cannot see or select different snapshots (AC-5, AC-6 fail). E2E test `account-versioning.spec.ts` cannot find `[data-testid="snapshot-date-select"]`.

---

### [CRITICAL] Template missing import success banner — breaks AC-1

**File:** `src/main/resources/templates/accounts.html`

No success banner element with `data-testid="import-success-banner"`.

**Expected (plan §3.6):**
```html
<div th:if="${importSuccess}" data-testid="import-success-banner" class="alert alert-success">
    <span th:text="'Imported ' + ${importCount} + ' accounts for ' + ${selectedAsOfDate}"></span>
</div>
```

**Impact:** AC-1 fails — no confirmation message shown after import. E2E test cannot verify the success message.

---

### [CRITICAL] Sort link hrefs missing asOfDate parameter — breaks AC-10

**File:** `src/main/resources/templates/accounts.html:56-67`

Sort links build hrefs without preserving the `asOfDate` parameter:
```html
<a data-testid="sort-bankName"
   th:href="@{/accounts(sortField='bankName',sortDir=${...})}">
```

**Expected (plan §3.6, line 226):**
Append `+ '&asOfDate=' + ${selectedAsOfDate}` to each sort link when `selectedAsOfDate` is not null.

**Impact:** Clicking a sort column while viewing an older snapshot resets to the latest snapshot (AC-10 fails).

---

### [HIGH] Controller doesn't properly handle selectedDate == null case

**File:** `src/main/java/com/finance/app/infrastructure/adapter/in/web/AccountController.java:93-99`

When `selectedDate == null` (no snapshots exist), the controller should load an empty account list, but it falls through to call `getAllAccountsUseCase.getAllAccounts(criteria)`, which loads from `accounts.csv`.

**Expected (plan §3.5, step 3):**
```
If `selectedDate == null` → `accounts = emptyList()` (no snapshots yet)
```

**Impact:** AC-5 would fail — empty state may not be displayed correctly if default accounts exist.

---

### [HIGH] Dependency injection mismatch — SnapshotAwareAccountRepository not injected

**File:** `src/main/java/com/finance/app/infrastructure/adapter/out/persistence/CsvFileAccountRepository.java:22`

`CsvFileAccountRepository` implements `SnapshotAwareAccountRepository`, but the base `AccountRepository` port is injected into `AccountApplicationService`. When the service checks `if (repository instanceof SnapshotAwareAccountRepository)`, it will work, but this is a fragile casting pattern.

**Better approach:** Inject the snapshot-aware interface directly or ensure the port hierarchy is properly declared.

---

## Suggestions (non-blocking)

None — all identified issues are blocking.

---

## Summary

**Core problem:** The feature is architecturally incomplete. The controller cannot invoke snapshot-aware methods because:
1. It injects the base use case interfaces, not the snapshot-aware versions
2. Even if it could invoke them, the template lacks the UI to select snapshots
3. The business logic to load snapshot-specific accounts is not wired

The implementation has the domain logic and repository layer correct, but the application service wiring and UI are missing or incomplete.

**Next steps to unblock:**
1. Fix `AccountBeanConfig` to inject `SnapshotAwareGetAllAccountsUseCase` and `SnapshotAwareFilterAccountsUseCase` into the controller
2. Update `AccountController.showAccounts()` to call snapshot-aware methods when `selectedDate != null`
3. Add snapshot dropdown selector form to `accounts.html` with `data-testid="snapshot-date-select"`
4. Add import success banner to `accounts.html` with `data-testid="import-success-banner"`
5. Update sort link hrefs to include `&asOfDate=` when active
6. Fix the null-snapshot case to return empty list instead of default accounts

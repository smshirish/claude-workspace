# Code Review

## Round 1

**Reviewer:** Code Review Agent  
**Verdict:** ✅ **APPROVE**

### Summary

Implementation of ImportedAtSnapshots is comprehensive and correct. All requirements met, all acceptance criteria satisfied. The code follows the design document precisely, handles edge cases (legacy files, invalid imports, concurrent imports), and integrates cleanly with existing architecture.

### Verification Against Requirements

#### Domain Model & Ports ✓
- `ImportRecord(id, date, importedAt)` created as pure data record
- `ImportSelection` with `order()`, `defaultOf()`, and `resolve()` correctly implements R13 ordering and R10 fallback logic
- `IbkrTrade` gains `importedAt` field with both 8-arg and 9-arg constructors preserved, `withImportedAt()` accessor added
- `BankAccount.withImportedAt()` accessor added
- Port interfaces correctly extended:
  - `GetPortfolioUseCase`: added `getPortfolio(String importId)` and `getPortfolioImports()`
  - `SnapshotAwareAccountRepository`: `saveSnapshot(…, importedAt)` overload and new query methods
  - `SnapshotAwareGetAllAccountsUseCase`: added import-aware methods
  - New `GetAccountImportsUseCase` interface

#### Application Services ✓
- `PortfolioApplicationService`: delegates `getPortfolio(null)` to `getPortfolio(String)`, which uses `findLatest()` or `findByImportId()` with fallback; always uses current FX rates (R11)
- `AccountApplicationService`: implements both old date-based and new import-based methods; `accountsOfImport()` correctly handles null importId by falling back to `findAll()`

#### Repositories ✓
- `CsvFileIbkrSnapshotRepository`:
  - `save(snapshot, importedAt)` calls `ImportFileNames.newId()` to generate timestamped id
  - `findLatest()` uses `ImportSelection.defaultOf()` (R6)
  - `findAllImports()` returns `ImportSelection.order(records)` (R13)
  - `findByImportId()` safely validates id against file listing before building path (prevents traversal, R10)
- `CsvFileAccountRepository`:
  - Mirrors snapshot repository pattern
  - Handles legacy accounts rows: extracts `importedAt` from row data if stamp absent (R9)
  - `findByImportId()` only resolves known ids
- `CsvFileTradeRepository`:
  - Header has 10 columns: `symbol,…,currency,tradeId,importedAt`
  - Writes `importedAt` as ISO or empty; reads legacy 8-column files and empty values as null (R1, R9)
  - Used only for merged trades store, not per-import (R3)
- `ImportFileNames`:
  - Parses `<prefix><date>[_<stamp>[-n]].csv` format
  - Generates collision-free ids with `-2`, `-3` suffix (R2 edge case)
  - Legacy files have bare date as id; stamp extracted for new imports

#### Import Targets ✓
- All three targets get `Clock` bean, use `LocalDateTime.now(clock).truncatedTo(MILLIS)`
- `AccountsImportTarget`: stamps accounts in both paths (plain + anonymised), calls `saveSnapshot(…, now)` (R1)
- `PortfolioImportTarget`: stamps trades before merge (R1, R3); current FX rates remain merged (R3)
- `TradesImportTarget`: stamps all trades, single `replaceAll()` (R1, R3)

#### Controllers ✓
- `PortfolioController`:
  - Gets imports and resolves selection with `ImportSelection.resolve(imports, importId, null)`
  - `holdingsStale` logic: `(selected == null || selection.isDefault()) && portfolio.holdingsAsOf() stale` (R12 ✓)
  - Passes `importIdParam` as list (empty or singleton) to conditionally add URL parameter
  - Hidden inputs carry sort/filter state (R8)
- `AccountController`:
  - Gets imports, resolves with `ImportSelection.resolve(imports, importId, asOfDate)` (backward-compatible, R10)
  - Passes through sort/filter params as hidden inputs (R8)
  - `clearFilterUrl` includes `importId` if selected (R8)
  - Calls correct use-case methods: `getAllAccountsForImport()` or `filterAccountsForImport()`

#### Templates ✓
- **portfolio.html**:
  - Selector only renders if `portfolioImports` non-empty (R4)
  - Each option: `Imported <date-time> · report <date>` (R4)
  - `data-testid="portfolio-import-option-" + id` (valid for E2E)
  - `data-testid="portfolio-imported-at"` displays selectedImport's time (R7)
  - Selector form carries sort/filter hidden inputs (R8)
  - Sort links and clear link use `${importIdParam}` list for conditional param (R8)
  - Stale warning hidden when earlier import chosen (R12)
- **accounts.html**:
  - Selector label changed to "Import", name to `importId`, options show imported-at and as-of (R5)
  - `data-testid="snapshot-import-option-" + id` (preserved naming for E2E)
  - `data-testid="accounts-imported-at"` displays time (R7)
  - Selector form carries filter + sort hidden inputs (R8)
  - Clear filter URL and sort links include `importId` (R8)

#### Edge Cases & Security ✓
- Invalid/malformed importId: `ImportSelection.resolve()` returns default (R10)
- Legacy files without importedAt: displays "unknown" in UI (R9)
- Concurrent imports: collision-free naming with `-2` suffix (R2)
- Path traversal prevention: `findByImportId()` validates against file listing before resolving path
- Empty imports list: controllers handle gracefully, selectors don't render

#### Design Compliance ✓
All 13 requirements addressed:
- R1: Recorded ✓ | R2: Kept ✓ | R3: Merged ✓ | R4–5: Selectors ✓ | R6: Default ✓ | R7: Display ✓
- R8: State kept ✓ | R9: Legacy ✓ | R10: Fallback ✓ | R11: Side data ✓ | R12: Stale logic ✓ | R13: Ordering ✓

#### Related ADRs ✓
Referenced correctly:
- ADR-0002 (trades merged, replace semantics)
- ADR-0003 (anonymisation path unchanged)
- ADR-0006 (missing types declared)
- ADR-0007 (formatting via @fmt)
- ADR-0008 (timestamped file naming)

### Observations
- Conservative stale-warning condition (`selected == null ||`) is unreachable in practice (no holdings if no import selected) but correct and harmless
- Use of `${importIdParam}` list in portfolio.html URLs is elegant way to conditionally add parameters

### No Issues Found

All code is production-ready.

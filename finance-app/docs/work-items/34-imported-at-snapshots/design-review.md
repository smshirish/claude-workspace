# Design Review

**Issue:** #34  
**Status:** Closed — approved with changes applied

## Alignment with requirements

All 13 numbered requirements are addressed:
- **R1–R3** (imported-at recorded, imports kept, trades merged): `ImportRecord` with `importedAt`, Clock bean at confirm time, separate files per import, trades single file with `importedAt` column.
- **R4–R7** (selectors, display, default): `findAllImports()` methods, selectors in templates, model attributes for display, `defaultOf` picks latest date then newest import.
- **R8** (state retention): Hidden form fields carry sort, filter, and import id across page changes.
- **R9** (legacy): Legacy files read as imports with id = bare date, `importedAt` from row max or null, no migration.
- **R10** (invalid ids): `ImportSelection.resolve()` returns default for unknown/malformed ids.
- **R11–R12** (portfolio side data, stale warning): Realised P&L and accounts unchanged per import; stale warning conditioned on `sel.isDefault()`.
- **R13** (ordering): `order()` by importedAt descending, unknowns after, ties by id descending.

## Simplicity

Design is straightforward:
- `ImportRecord` is a pure data record; `ImportSelection` is pure logic with no Spring dependencies.
- File naming scheme is unambiguous (date + millisecond-precision timestamp).
- Controllers add natural new methods (`getPortfolioImports()`, `getAccountImports()`) and model attributes.
- Templates reuse existing patterns: form with hidden fields, `<select>` with options, conditional display.
- No new tables, migrations, or external dependencies.

## Correctness / completeness

- **File naming collision:** Correctly handles millisecond collisions by appending `-2`, `-3`.
- **Legacy `importedAt` extraction:** Matches R9: max row value for accounts, null for portfolio.
- **Data-testid safety:** Ids use only `[0-9A-Za-z_-]`, valid as attribute values.
- **Backward compatibility:** `?asOfDate=` links still work via fallback in `resolve()`.
- **Stale warning:** Correctly prevents false "stale" claims when earlier import is chosen deliberately.
- **Trade stamping:** Incoming trades get current timestamp; existing trades retain theirs (preserves history).
- **Clock injection:** Centralized, testable, timezone consistent with existing app behavior.
- **Test coverage:** All 13 acceptance criteria covered by unit, MockMvc, and E2E tests. Each test references specific requirements. Screenshots planned for UI states.

## Accepted changes applied to design.md

- Extracted file-naming decision to [ADR-0008: Per-import snapshot files with timestamped identifiers](../../adr/0008-per-import-snapshot-files.md) and linked it under "Related ADRs".

## Verdict

[x] Approved with changes (listed above and applied)

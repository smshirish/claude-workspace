# ADR-0008: Per-import snapshot files with timestamped identifiers

**Status:** Accepted  
**Date:** 2026-12-25  
**Related work item:** #34

## Context

The app imports accounts and portfolio data from external files (CSV). Today, each import overwrites the previous one with the same as-of or report date.

Feature #34 adds support for keeping multiple imports of the same date and switching between them. This requires:
- Unique file identifiers to distinguish imports
- A way to refer to them consistently (in URLs, selectors, storage)
- Backward compatibility with legacy files from before this feature

**Options considered:**
1. Sequential filenames (e.g. `accounts_<date>_1.csv`, `accounts_<date>_2.csv`). Problem: not sortable by time; two imports of the same date at different times are not ordered by recency without reading file metadata.
2. Store snapshots in a database. Problem: out of scope (app uses CSV files only).
3. Use the import timestamp in the filename: `accounts_<date>_<yyyyMMdd'T'HHmmssSSS>.csv`. Legacy files are id'd by bare date. Chosen.

## Decision

Snapshot files are named `<entity>_<date>_<stamp>.csv`, where `stamp` is the import timestamp (`importedAt`) in ISO format (`yyyyMMdd'T'HHmmssSSS`). The import record id is the filename part after the entity prefix, without `.csv` extension (e.g., `2026-12-04_20261225T143012345`).

- **Legacy files:** Pre-feature files (`accounts_<date>.csv`, `ibkr-positions-<date>.csv`, `ibkr-trades-<date>.csv`) are read as imports with id = bare date (e.g., `2026-12-04`).
- **Collision handling:** If a file already exists (same millisecond), append `-2`, `-3`, etc. (rare in practice).
- **Id uniqueness:** Ids are only ever looked up in the file listing (never constructed from user input), so no path traversal is possible.
- **Future imports:** New import types follow the same pattern for consistency.

## Consequences

- **Positive:**
  - Import timestamp is atomic with the file (readable from filename).
  - Lexicographic sort of ids approximates recency for new files.
  - No database or migration needed for legacy files.
  - Ids are fixed after creation; no risk of drift.

- **Negative / trade-offs:**
  - Filenames are longer and less human-readable.
  - Storage uses more disk space (kept files instead of overwriting).
  - File modification time is never used (reliable across OS).
  - Legacy files have ambiguous imported-at (extracted from rows, may be unknown).

- **Neutral:**
  - Timestamp uses server's default zone, same as existing rows.

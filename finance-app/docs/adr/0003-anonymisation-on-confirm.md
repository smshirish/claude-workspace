# ADR-0003: In-app anonymisation on confirm — mapping written before snapshot, with compensation

**Status:** Accepted  
**Date:** 2026-12-06  
**Related work item:** #22

## Context

Feature #22 moves account anonymisation from an offline tool (`tools/csv-converter`) into the app. Raw bank account sheets contain real account numbers that must be replaced with `ANON-NNNN` ids before storage. The mapping (real → ANON) must persist so the Accounts page can show real numbers to the user without an app restart.

The key challenge: ensuring data integrity when two files must be written — the mapping and the snapshot — if either write fails, neither should persist.

## Decision

We will:
1. Load the existing mapping file (or start empty if missing).
2. Assign ANON ids to new account numbers (reusing existing ids, incrementing from the max).
3. **Write the mapping file first** (atomic temp + move).
4. Build the anonymised account list and write the snapshot.
5. **On snapshot write failure, compensate by restoring the previous mapping** (the original file contents, or `{}` if the file did not exist).

This order ensures a snapshot never references an ANON id missing from the mapping. `JsonFileAccountIdResolver` reloads the mapping on file change (detected via `lastModified` + `size`) so the Accounts page sees new real numbers immediately after confirm, without an app restart.

## Consequences

- **Positive:** Mapping and snapshot are always consistent; no orphaned ANON ids in snapshots. File change detection is fast and reliable for this use case (imports add entries, so file size grows). Real numbers are visible on the Accounts page immediately after confirm.
- **Negative / trade-offs:** Compensation requires holding the previous mapping in memory; if compensation fails, we lose atomicity (snapshot saved but mapping rolled back). Same-size file rewrites within the filesystem's timestamp granularity could miss changes (but imports only add entries, so not a risk here).
- **Neutral:** Requires the mapping file path to be configured; raw-sheet imports fail with a clear error if not set. Finance App format files are not anonymised (they carry user-provided account numbers), so they do not use this logic.

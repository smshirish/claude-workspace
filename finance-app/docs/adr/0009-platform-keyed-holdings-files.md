# ADR-0009: Platform-keyed holdings file naming

**Status:** Accepted  
**Date:** 2026-12-26  
**Related work item:** #35

## Context

Feature #35 adds support for holdings from multiple platforms (IBKR, UBS, etc.), each with its own holdings file. The app previously stored only IBKR holdings in `ibkr-positions-<id>.csv`. Moving to multiple platforms requires:

- A way to distinguish holdings files by platform
- Backward compatibility with existing `ibkr-positions-*.csv` files
- A predictable, reversible mapping between platform name and filename

**Options considered:**

1. Keep all holdings in a single file with a platform column. Problem: doesn't scale; listing imports requires reading file contents (ADR-0008 avoids this by reading filenames only).
2. Use platform names directly in filenames (e.g., `ibkr-positions-<id>.csv`, `ubs-positions-<id>.csv`). Problem: platform names might contain characters that break filenames.
3. Restrict platform names to alphanumerics and use lowercase in filenames, re-uppercasing on read. Chosen.

## Decision

Holdings files are named `<platform_key>-positions-<id>.csv`, where:
- `platform_key` is the platform name in lowercase (e.g., `ibkr`, `ubs`)
- Platform names are restricted to `[A-Z0-9]+` (uppercase alphanumerics in code; `IBKR`, `UBS`, etc.)
- On write, the platform name is validated against `[A-Z0-9]+` and lowercased for the filename
- On read, the filename prefix is uppercased to recover the platform name
- The id scheme follows ADR-0008 (bare date or date + timestamp)

**Legacy files:** Pre-feature holdings files (`ibkr-positions-<date>.csv`, `ibkr-positions-<date>_<stamp>.csv`) are recognized as `IBKR` platform by their `ibkr` prefix, maintaining backward compatibility.

## Consequences

- **Positive:**
  - Platform name is atomic with the file (readable from filename).
  - Import listing reads filenames only; no I/O on file contents.
  - No migration or rewriting of existing `ibkr-positions-*` files.
  - Future platforms (B-45, B-47) follow the same scheme.

- **Negative / trade-offs:**
  - Platform names are restricted to `[A-Z0-9]+` (no hyphens, spaces, or underscores).
  - Validation happens at write time; invalid names are rejected after parsing completes.
  - Platform name must be known at save time; cannot change after creation.

- **Neutral:**
  - Lowercase conversion is a one-way mapping (e.g., `ubs`, `UBS` both become `ubs` in filename, then `UBS` on read). No ambiguity because names are restricted.

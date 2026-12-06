# Design Review

**Issue:** #20  
**Date:** 2026-12-06  
**Status:** Accepted

This file is a record of the review. The live design is `design.md`.

## Alignment with requirements

The revised design reuses the Accounts offline converter (`mapping.json` + normalized CSV upload) and the Accounts anonymization pattern. It satisfies the requirements without introducing a new in-app mapping UI.

## Simplicity

The design stays minimal by reusing existing Accounts mechanisms exactly.

## Correctness / completeness

All previously open items have been addressed in `design.md`:

1. Mapping approach now matches Accounts (offline converter + `mapping.json`).
2. Anonymization is specified (stable `ANON-*` for account identifier, before persistence, reverse mapping stored).
3. Flex Query sections and parser boundaries are defined (output must match existing parser headers and required columns).
4. Failure behavior is defined (fail the import; do not partially replace a stored snapshot).

## Accepted changes applied to design.md

- Reuse offline converter + `mapping.json` pattern.
- Reuse Accounts anonymization for account identifier.
- Define parser boundaries and failure behavior.

## Verdict

[x] Approved  
[ ] Approved with changes (listed above and applied)  
[ ] Needs revision

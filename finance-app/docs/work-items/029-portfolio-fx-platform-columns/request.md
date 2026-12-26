# Work Item: 029 - Portfolio view: FX rate column per row and Platform column last (B-27)

**Status:** `Done`  
**Created:** 2026-12-08  
**Issue:** #29  
**Title:** Portfolio view: FX rate column per row and Platform column last (B-27)

## 1. Objective

Portfolio view: FX rate column per row and Platform column last (B-27).

## 2. Context & Background

Backlog B-27 (feature, G-A2), details in `docs/ideas.md` I-13: show the FX rate used for conversion to CHF in each row of the positions table and of the Realised P&L table, in the same style in both; add a Platform column (e.g. IBKR) to the positions table, as its last column.

## 3. Acceptance Criteria

- The Portfolio positions table (`portfolio-holdings-table`) has an "FX Rate" column showing, in each row, the rate used to convert that row's currency to CHF.
- The positions table has a "Platform" column as its last column; each row shows "IBKR" (all positions come from the IBKR snapshot).
- The Realised P&L table (`portfolio-pnl-table`) has an "FX Rate" column showing, in each row, the rate used to convert to CHF, in the same style as the positions table.
- The positions table otherwise keeps its existing columns in their existing order.

## 4. Constraints & Out of Scope

Not recorded (`fix` workflow).

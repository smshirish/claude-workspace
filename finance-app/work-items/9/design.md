# Design

**Issue:** #9  
**Title:** Update portfolio view

## Overview

Add FX rate and platform visibility to the portfolio positions table, add an FX rate column to Realized P&L, introduce grand-total and per-platform subtotal rows, and improve Account Table column spacing and default widths. Positions table aesthetics stay unchanged.

## Changes

### 1. Positions table

- Add an **FX rate** column.  
  Show the rate used for that row in both the accounts-related area and the positions area (per the clarified requirement).
- Add a **Platform** column as the **last column** in the table.  
  Values: existing platform identifiers (e.g. IBKR).
- Keep all existing columns and styling of the Positions table unchanged.

### 2. Realized P&L

- Add an **FX rate** column.  
  Display the rate **per row**, using the same visual style as the positions table FX rate column.

### 3. Grand totals and subtotals

- Add a **grand total row** at the bottom of the relevant table(s).
- Add **per-platform subtotal rows** (grouped or clearly labeled by platform).
- Ensure both P&L columns show the summed values in the total/subtotal rows.
- All amounts are summed in the base currency (CHF).

### 4. Account Table aesthetics

- Increase default column widths and improve spacing.  
- Base the defaults on the length of typical sample data so values are readable without excessive wrapping or crowding.
- Do not alter the Positions table layout.

## Data / calculation notes

- FX rate and platform values come from existing data (no new data sources).
- Subtotals and grand totals are calculated from the rows already displayed.
- No change to underlying P&L calculation logic beyond what is needed for display.

## Out of scope

- Visual redesign of the Positions table.
- New platforms or new FX rate sources.
- Backend persistence changes.

## Agentic instructions

- Treat this `design.md` as the live design document.
- Read only the live documents (`requirements.md`, `design.md`) and any linked ADRs.
- Status and open items go in `handoff.md` only.
- Do not duplicate content from the review documents.
- Implementation should stay minimal and match the requirements exactly.

## Open items

- None

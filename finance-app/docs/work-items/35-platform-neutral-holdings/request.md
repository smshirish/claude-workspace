# Request

**Issue:** #35  
**Title:** Platform-neutral holdings model (B-42)

## Original idea

User request (2026-12-26): "build portfolio view showing Holdings from several platforms (e.g. IBKR, UBS) in one view, in CHF", and "a platform neutral portfolio view csv that can be filled in from any platform so that any new platform only needs an adaptor for this view csv".

## Why

Positions, portfolio imports and their storage exist only as IBKR types, and the Platform column is the fixed text "IBKR". Holdings from a second platform have nowhere to go.

## Rough scope

- First item of the iteration B-42 … B-46; decisions are in [I-19](../../ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26).
- This item: each position and import carries its platform; stored IBKR imports still load.
- No visible change for a user who has only IBKR data.

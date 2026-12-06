# ADR-0002: Trades dataset independent from Portfolio snapshots

**Status:** Accepted  
**Date:** 2026-12-06  
**Related work item:** #21

## Context

Currently, the app imports Portfolio data (positions and trades) from IBKR Activity Statement files, storing them in timestamped snapshot files (`ibkr-positions-<date>.csv`, `ibkr-trades-<date>.csv`). The latest snapshot is used to calculate Realised P&L.

A new feature (#21) adds Trades as a separate import data type, with IBKR Flex Query Trades as the first format. This format exports a complete trade history (thousands of rows) and needs to be distinguished from Portfolio snapshots, which are point-in-time positions.

**Options considered:**
1. Store Trades in timestamped `ibkr-trades-<date>.csv` files alongside Portfolio snapshots, selecting the latest for P&L. Problem: Activity Statement Portfolio imports would still create `ibkr-trades-<date>.csv` files. Two formats writing the same filename creates confusion and risk of data loss on re-import.
2. Merge Activity Statement trades with Flex Query trades into a single dataset. Problem: Activity Statement exports point-in-time trades per snapshot; Flex Query exports a complete history. No clear merge strategy; out of scope for #21.
3. Create a separate, single `trades.csv` file for the canonical trade history, independent of Portfolio snapshots. Activity Statement trades continue to be stored in snapshots but are not shown. Chosen.

## Decision

Trades imported via the Trades data type are stored in a single file `trades.csv`, separate from and independent of Portfolio snapshots. 

- **Source of Realised P&L:** After this change, the Realised P&L table reads from `trades.csv` only. If no Trades import has occurred, Realised P&L is empty.
- **Portfolio import behaviour:** Activity Statement Portfolio imports continue to store trades in `ibkr-trades-<date>.csv` within the snapshot files. These trades are no longer read or displayed.
- **Independence:** Importing a Trades file does not affect stored Portfolio snapshots. Importing a Portfolio file does not affect stored trades.
- **Dataset semantics:** `trades.csv` holds the complete, authoritative trade history. It is replaced entirely on re-import of a Trades file. There is no merge or de-duplication across imports.

## Consequences

- **Positive:**
  - Clear separation of concerns: Trades is a first-class data type, not embedded in snapshots.
  - Activity Statement and Flex Query Trades can coexist without collision or confusion.
  - Future Trades formats (other brokers, .xlsx, etc.) have a natural home.
  - Realised P&L becomes deterministic and testable: it depends only on explicit Trades imports, not on which Portfolio snapshot happens to be newest.

- **Negative / trade-offs:**
  - Activity Statement Portfolio imports no longer contribute to Realised P&L. Trades from Activity Statements must be re-imported as a separate Trades import to show in P&L. This may surprise users who previously saw Activity Statement trades.
  - Legacy `ibkr-trades-<date>.csv` files from before this change are left unread on disk. No migration. For a local single-user app, this is acceptable; a future admin feature could clean them up.
  - If a user imports only Portfolio but wants Realised P&L, they must separately import Trades. Workflow is two-step instead of one.
  - Session size: 639 trades plus preview rows are held in HTTP session until confirm. Similar to Portfolio preview; acceptable for now. Future E2E versions with many trades may need pagination.

- **Neutral:**
  - Realised P&L CHF conversion and fallback flag remain unchanged from the Portfolio snapshot logic. A future change to that logic is independent of this decision.
  - The timestamp (time of latest trade) is not stored; only the date. No timezone conversion is applied. This matches the existing snapshot behavior.

## Future work flagged

- Activity Statement trades could feed the Trades dataset in a future feature. This would require a UI step to import Activity Statement and choose whether to save trades to the Trades dataset.
- A per-trade-date snapshot mechanism (tracking Realised P&L over time) is out of scope and would require a new ADR if pursued.

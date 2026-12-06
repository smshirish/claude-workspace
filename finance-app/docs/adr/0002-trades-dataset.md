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
3. Create a separate, single `trades.csv` file for the canonical trade history, independent of Portfolio snapshots. Flex trades replace it; Activity Statement Portfolio imports add their trades to it, skipping duplicates. Chosen.

## Decision

Trades imported via the Trades data type are stored in a single file `trades.csv`, separate from and independent of Portfolio snapshots. 

- **Source of Realised P&L:** After this change, the Realised P&L table reads from `trades.csv` only. If no Trades import has occurred, Realised P&L is empty.
- **Portfolio import behaviour:** Activity Statement Portfolio imports still store trades in `ibkr-trades-<date>.csv`, and also add them to `trades.csv`. Flex trades carry a unique `TradeID`; Activity Statement trades do not, so a duplicate is matched on symbol, date/time to the minute, quantity and price, counting repeats (n in file vs m stored adds max(0, n − m)). Decided by the user 2026-12-06.
- **Independence:** Importing a Trades file does not affect stored Portfolio snapshots. Importing a Portfolio file does not affect stored trades.
- **Dataset semantics:** `trades.csv` holds the complete, authoritative trade history. It is replaced entirely on re-import of a Trades file. There is no merge or de-duplication across imports.

## Consequences

- **Positive:**
  - Clear separation of concerns: Trades is a first-class data type, not embedded in snapshots.
  - Activity Statement and Flex Query Trades can coexist without collision or confusion.
  - Future Trades formats (other brokers, .xlsx, etc.) have a natural home.
  - Realised P&L becomes deterministic and testable: it depends only on explicit Trades imports, not on which Portfolio snapshot happens to be newest.

- **Negative / trade-offs:**
  - Snapshot trade files from before #21 are not migrated; re-importing the Activity Statement file brings them into `trades.csv`. Key-based matching cannot tell apart two real trades with identical key values beyond the count rule.
  - Legacy `ibkr-trades-<date>.csv` files from before this change are left unread on disk. No migration. For a local single-user app, this is acceptable; a future admin feature could clean them up.
  - If a user imports only Portfolio but wants Realised P&L, they must separately import Trades. Workflow is two-step instead of one.
  - Session size: 639 trades plus preview rows are held in HTTP session until confirm. Similar to Portfolio preview; acceptable for now. Future E2E versions with many trades may need pagination.

- **Neutral:**
  - Realised P&L CHF conversion and fallback flag remain unchanged from the Portfolio snapshot logic. A future change to that logic is independent of this decision.
  - The timestamp (time of latest trade) is not stored; only the date. No timezone conversion is applied. This matches the existing snapshot behavior.

## Future work flagged

- If Activity Statement exports gain a trade ID, switch its duplicate matching to the ID.
- A per-trade-date snapshot mechanism (tracking Realised P&L over time) is out of scope and would require a new ADR if pursued.

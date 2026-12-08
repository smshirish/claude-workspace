# Handoff

**Issue:** #29  
**Feature:** PortfolioFxPlatformColumns

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-08 12:09 — unit_test PASS: T.COL1-T.COL5 in PortfolioColumnsWebTest compile and fail as expected (columns missing); no missing production types
- 2026-12-08 12:13 — dev PASS (attempt 1): Added FX Rate column to holdings and realised P&L tables and Platform (IBKR) as last holdings column; mvn test 291 passed, 0 failed
- 2026-12-08 12:24 — e2e PASS: portfolio specs 26/26 passed; full suite 121/123, 2 failures in account specs outside #29; screenshot capture added but not run (blocked by hook)
- 2026-12-08 12:24 — backlog B-27 → done; features: done
- 2026-12-08 12:24 — pipeline done on feature/29-portfolio-fx-platform-columns — merging into claude-101

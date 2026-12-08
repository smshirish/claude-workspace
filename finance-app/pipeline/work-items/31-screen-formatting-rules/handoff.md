# Handoff

**Issue:** #31  
**Feature:** ScreenFormattingRules

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-08 12:35 — unit_test PASS: T.FMT1-6, T.ALN1-5, T.HDR1 written (right-align class 'num'), T.COL5 updated to formatted values; test-compile OK, no missing types, new tests fail as expected
- 2026-12-08 12:38 — dev PASS (attempt 1): ADR-0007 formatting applied via ScreenFormat helper, 'num' alignment and h1.page-title on all pages; mvn test 305/305 pass
- 2026-12-08 12:46 — e2e PASS: #31 specs 6/6; full suite 130/131 after fixing 2 outdated assertions (rerun of affected files 22/22); 1 unresolved: account-import 1-2, ENOENT on relative MAPPING_FILE path
- 2026-12-08 12:46 — backlog B-20 → done; features: n/a (tech-debt)
- 2026-12-08 12:46 — pipeline done on feature/31-screen-formatting-rules — merging into claude-101

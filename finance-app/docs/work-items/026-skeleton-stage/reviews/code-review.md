# Code Review

**Issue:** #26  
**Status:** Approved with fixes. The fixes are applied.

## Scope

Commits 034a477..3e3fa76 on `feature/26-skeleton-stage`, plus the review fixes:
- `orchestrate.sh`
- `test-orchestrate.sh`
- `missing_types.py`
- the rules and the docs

## Findings

1. **Fixed:** in the reviewer loop, the dev turn removed `missing-types.md` unconditionally, but that turn's result is not checked. A dev turn that failed would drop the list, and the gap would go unseen. The list is now removed only once `mvn test-compile` passes.
2. **Fixed:** no test covered the list check in a review round. Case 39 was added. It covers:
   - a bad list in a review round, which fails with "review round 1";
   - a dev turn that leaves the tests not compiling, which keeps the list at HEAD.
3. **Low, pre-existing pattern, not fixed:** a failed list check in a loop is recorded against stage `dev`. If the user then commits a fix by hand and re-runs, FR-2 treats that commit as a manual dev fix, so the `mvn test` failure message is misleading. The remedy is to re-run with `--stage dev`.
4. **Accepted by design (FR-6):** when the list is empty, the loops do not check compile errors. This is the behaviour from before #26.
5. **Nit:** the checker matches existing members by name only, not by owner type. The risk is contained, because skeleton's test-compile must pass.

## Verification

All suites pass. test-orchestrate runs 120 checks, including the new case 39.

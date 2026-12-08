# Requirements Review (Simplicity Rebuttal)

**Issue:** #26  
**Status:** Closed — accepted changes applied to requirements.md

## Findings

### Keep
- FR-3/FR-5 orchestrator checks with `mvn`: they turn "fails for the expected reason", today the agent's own judgement, into a pass/fail check (G-C1).
- FR-3a sanity check (user decision): without it a typo in a test could be listed as a "missing method" and the skeleton stage would add a stub that should never exist.
- Skip without an agent call when nothing is missing: most small fixes need no new types, so `skeleton` costs nothing there.
- One role (dev-agent) for the stage instead of a new skeleton agent: no new settings file, walls or rules file. FR-5's diff check gives the narrower scope instead.
- "mvn test must fail" checks the exit code only, not which tests fail: the suite on `claude-101` is green, so a failure comes from the new tests.

### Simplify / Remove (accepted — now in requirements.md)
- FR-3a "every entry is really missing" no longer asks the orchestrator to find declared members in Java source. A listed new type must have no source file and a listed existing type must have one; then every listed type and existing-type member must be named by a compile error. Something that already exists causes no error, so it is caught the same way.

### Gaps closed (accepted — now in requirements.md)
- The unit_test prompt still says "fail for the expected reason, not a compile error". FR-2 now changes the prompt: errors for listed symbols are expected, anything else is the agent's to fix.
- `missing-types.md` was never cleared. After skeleton, its entries exist, so a later loop's FR-3a check would fail on them. FR-5 now has the orchestrator remove the file in the commit that closes the gap.
- The test-defect and code-review loops let unit-test-agent add entries with no check. FR-6 now runs FR-3a there too before dev, without the "must fail" rule.
- javac stops after 100 errors by default and could hide unexplained errors. FR-3a now requires that every error is seen.

### Open questions / Clarifications
- None.

## Verdict

[ ] Approved as-is  
[x] Approved with simplifications (listed above and applied)

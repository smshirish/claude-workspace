# Design Review

**Issue:** #26  
**Status:** Closed — accepted changes applied to design.md

## Alignment with requirements

Every FR maps to a component:
- FR-1: workflow lists. Resuming needs no code (`load_state` keeps `completed`).
- FR-2: §1 format, §4 unit_test prompt, §5 walls, §6 testing.md.
- FR-3 / FR-3a: §2 checker, §3 pom, §4 unit_test checks.
- FR-4 / FR-5: §4 `stage_skeleton` and `additions_only`.
- FR-6: §4 loops.
- FR-7: §6–7 and the Test approach.

Every acceptance criterion maps to a test case: checker checks 1–11, test-orchestrate cases 27–38, test-walls flips.

## Simplicity

- Kept: one Python checker with two subcommands, rather than parsing in bash. FR-3a needs a real parser, and `backlog.py` sets the style.
- Kept: the skip path commits nothing new, except removing an empty list.
- Kept: no retry loop for the skeleton stage. `--from skeleton` covers a failed Haiku run.
- Kept: matching errors by name, not by the `location:` type. It catches the typo cases the requirements name, without resolving receiver types.

## Correctness / completeness — accepted changes (applied)

These were checked against a real `mvn -q -B test-compile` on a scratch copy of the project.

1. **Duplicate errors:** Maven prints every compile error twice: once in the `COMPILATION ERROR :` block, with unprefixed `symbol:`/`location:` lines, and again after `Failed to execute goal`, with `[ERROR]   ` prefixes. The parser now strips that prefix and de-duplicates by `file:line:col`. A checker test covers it.
2. **Static use of a new type:** javac reports `X.of(…)` on a missing `X` as `symbol: variable X`, not `class X`. Coverage of a new type now accepts either. A checker test covers it.
3. **Message text:** javac says "cannot be applied to given types;", not "…arguments". The table now uses the exact text.
4. **Paths in `additions_only`:** git paths are relative to the repository root (`finance-app/src/…`), so `^src/main/java/` never matched. The check now uses `git diff --relative`, which also removes `PI_REL`. Changes outside the app directory are left to the existing `stage-check.sh` backstop. `--diff-algorithm=histogram` is now in the code, not only in Risks.
5. **Parse error in skeleton:** the design said so in prose after the code block. It is now in `stage_skeleton` itself.
6. **AC "dev keeps its model":** case 29 also asserts the dev call's model.
7. **`-Xmaxerrs`:** verified with `<compilerArgs>` in the pom: 122 errors were reported, over the default cap of 100. No change was needed.

## ADRs

- Extracted [ADR-006](../../../adrs/006-tests-declare-missing-types.md): unit-test-agent writes tests only and declares missing types; a checked skeleton stage creates them. It reverses #20's create-only exception and affects every pipeline item. Linked from design.md.
- ADR-005 needs only its stage lists updated (implementation, FR-7).

## Verdict

Approved with the changes above.

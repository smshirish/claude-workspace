# Design: Pipeline skeleton stage between unit_test and dev

**Issue:** #26 · **Requirements:** [requirements.md](requirements.md)

## Overview

- `orchestrate.sh` gets an optional `skeleton` stage after `unit_test` in both workflows. It runs only when unit_test listed missing types; otherwise the pipeline goes from `unit_test` straight to `dev`, as before: no stage run, no commit, `completed` stays `unit_test`. Stored states resume with no extra code: `load_state` keeps `completed`, and the next stage is looked up in the new list.
- unit-test-agent writes tests plus `$PI/missing-types.md`, in a fixed Markdown format. It loses its create-only exception in `src/main/java`.
- A new Python checker, `tools/ai/missing_types.py`, parses the file and matches it against javac's errors (FR-3a). The orchestrator calls it after unit_test and after each loop turn of unit-test-agent.
- The skeleton stage runs dev-agent on Haiku. The orchestrator then checks that the change only adds lines, then runs `mvn test-compile` and `mvn test`, and deletes `missing-types.md` in the stage commit.
- `pom.xml` raises javac's error limit so the checker sees every error.

## Components

### 1. `missing-types.md` format

Path: `$PI/missing-types.md` (`pipeline/work-items/<id>/missing-types.md`).

```markdown
# Missing types

## New types
- record com.finance.app.domain.model.FxRate
  - FxRate(String currency, BigDecimal rate)
  - BigDecimal rate()
- interface com.finance.app.domain.port.out.FxRateRepository
  - Optional<FxRate> find(String currency)

## New members of existing types
- com.finance.app.domain.model.Portfolio
  - Money totalIn(String currency)
  - static final String BASE_CURRENCY
```

Rules:
- The parser reads only the two `##` sections. Other lines (the title, blank lines) are ignored.
- **Type line:** `- <kind> <fqn>` under New types, where kind is `class`, `interface`, `record` or `enum`. Under New members it is `- <fqn>`. The FQN is a dotted Java name ending in a capitalised simple name. Only top-level types are allowed; nested types are out of scope.
- **Member line:** two-space indent, `- `, then a signature. The member name is the identifier before `(`, or the last identifier on a line without `(`, which is a constant or field. A constructor's name is the type's simple name.
- A member line before any type line, an unknown kind, a bad FQN, or text under the wrong heading is a parse error.
- **Empty:** the file is absent, or has no type lines. An "existing" type with no member lines is a parse error, because it says nothing.

### 2. `tools/ai/missing_types.py` (new)

Stdlib only, the same style as `backlog.py`.

- `count <md>` prints the number of type lines: 0 when the file is absent. Exit 0, or 2 on a parse error (message on stderr).
- `check <md> <compile-log> [--src src/main/java]` exits 0 when the list explains the log, 1 with one problem per stdout line, or 2 on a parse error.

How `check` works:

1. **Parse** the file (rules in §1).
2. **Existence:**
   - A new type whose `src/main/java/<fqn as path>.java` exists is reported as `entry <fqn>: listed as new but src/main/java/... exists`.
   - An existing type with no such file is reported as `entry <fqn>: listed as existing but has no source file`.
3. **Read errors** from the Maven log. Each error starts with `[ERROR] <path>.java:[<line>,<col>] <message>`, and javac's `symbol:`/`location:` (or `required:`/`found:`) lines follow it.
   - Maven prints every error twice: in the `COMPILATION ERROR :` block, where the follow-on lines have no prefix, and again after `Failed to execute goal`, where they start with `[ERROR]   `. The parser strips a leading `[ERROR]` from follow-on lines and de-duplicates errors by `file:line:col`.
   - Lines without `.java:[` that are not follow-on lines are Maven summary lines and are ignored.
   - An error in a `src/main/java` file is always unexplained.
   - Format verified with Maven 3 / compiler plugin 3.13.0 on this project (design review).
4. **Explain each error.** The test is the first message line:

   | Message | Explained when |
   |---|---|
   | `cannot find symbol`, with `symbol: class X` | X is the simple name of a listed new type |
   | `cannot find symbol`, with `symbol: method m(…)`, `variable m` or `static m` | m is a listed member name of an existing type, or a listed new type's simple name (a static call on it) |
   | `package p does not exist` | p is the package of a listed new type, or a prefix of one |
   | `constructor X in class … cannot be applied to given types;`, `method m in … cannot be applied to given types;`, `no suitable constructor/method found for m(…)` | X or m is a listed member name of an existing type |
   | anything else | never |

   Each unexplained error is reported as `<file>:<line>: <message>` (the test file relative to the repo, plus javac's first message line).
5. **Coverage:**
   - Every listed new type must be matched by at least one `class X` or `variable X` symbol error (`variable X` is how javac reports a static call such as `X.of(…)` on a missing type).
   - Every listed member of an existing type must be matched by at least one error, by name.
   - Members of new types are not matched (FR-3a).
   - Each unmatched entry is reported as `entry <fqn>[.<member>]: no compile error references it (does it already exist?)`.

Matching uses names, not the type in `location:`. A typo in an existing method's name only goes unnoticed if the typo is itself a listed member name, which is unlikely enough to accept.

### 3. `pom.xml`

Add this to `maven-compiler-plugin`'s `<configuration>`, alongside `testExcludes`:

```xml
<compilerArgs><arg>-Xmaxerrs</arg><arg>10000</arg></compilerArgs>
```

The orchestrator could not pass this on the command line, because the plugin has no user property for it. It does not affect builds that compile.

### 4. `.claude/orchestration/orchestrate.sh`

**Settings**, next to `DESIGN_MODEL`:

```bash
# The skeleton stage runs dev-agent on Haiku: declarations and throwing bodies only (FR-4).
SKELETON_MODEL="claude-haiku-4-5-20251001"
MISSING_TYPES="$PI/missing-types.md"          # set after PI
MT_TOOL="tools/ai/missing_types.py"
COMPILE_LOG="$PIPELINE/.last_test-compile.log"
```

The compile log is top-level pipeline debris, which preflight already ignores.

**Workflows:**

```bash
[full]="spec requirements_review design design_review unit_test skeleton dev reviewer e2e merge"
[fix]="unit_test skeleton dev e2e merge"
```

**Helpers:**

```bash
missing_count() { python3 "$MT_TOOL" count "$MISSING_TYPES" 2>/dev/null || echo parse-error; }
# test-compile into $COMPILE_LOG; 0 = compiles
compile_tests() { mvn -q -B test-compile >"$COMPILE_LOG" 2>&1; }
# FR-3a: fails the stage with the checker's lines unless the list explains $COMPILE_LOG
check_missing_types() {
  local out; out=$(python3 "$MT_TOOL" check "$MISSING_TYPES" "$COMPILE_LOG" 2>&1) && return 0
  fail_stage "$1: $MISSING_TYPES does not match the compile errors (log: $COMPILE_LOG):"$'\n'"$out"
}
# FR-5: the work since $1 only adds files or lines under src/main/java
additions_only() {
  local base="$1" bad
  git add -A
  local d=(git diff --cached --relative --no-renames --diff-algorithm=histogram "$base")
  bad=$( { "${d[@]}" --name-status | awk -v pi="$PI/" '($1 != "A" && $1 != "M") || ($2 !~ "^src/main/java/" && index($2, pi) != 1)'
           "${d[@]}" --numstat -- src/main/java | awk '$2 != 0 {print "changed or deleted lines: " $3}'; } )
  git reset -q
  [[ -z "$bad" ]] || fail_stage "skeleton changed more than additions under src/main/java:"$'\n'"$bad"
}
missing_note() { [[ "$(missing_count)" != 0 ]] && echo "Tests also need the types and members listed in $MISSING_TYPES: create them."; }
```

- `--relative` gives paths relative to the app directory (`finance-app/`), so they compare directly with `src/main/java/` and `$PI/`. It also hides changes outside the app directory; for dev-agent those are already caught by the `stage-check.sh` backstop in `run_agent`.
- Changes under `$PI` are the stage's own artifacts (COST, result.json and handoff) and are allowed.
- A file that ends without a newline, then gains lines, shows as one deleted line. Agents create files with a trailing newline, so we accept this case (see Risks).

**`stage_unit_test`**, with the new prompt:

```text
Follow .claude/rules/testing.md. Read $SPEC_DOCS: $TEST_BASIS.
Write unit/MockMvc tests for feature $FEATURE, expected to fail (no production code exists yet). Write only under src/test/java.
If the tests use production types, or members of existing types, that do not exist yet, list them in $MISSING_TYPES in the format of .claude/rules/testing.md; a later stage creates them. Do not create them.
Run mvn test-compile: every compile error must be one of the listed missing symbols; fix any other.
Write $RESULT_FILE as {"stage":"unit_test",...}.
```

The checks after PASS:

```bash
n=$(missing_count); [[ "$n" == parse-error ]] && check_missing_types unit_test   # prints the parse error
if compile_tests; then
  (( n == 0 )) || check_missing_types unit_test     # reports every entry as unmatched
  mvn -q test >/dev/null 2>&1 && fail_stage "unit_test: mvn test passes — the new tests must fail before dev"
else
  (( n > 0 )) || fail_stage "unit_test: tests do not compile and $MISSING_TYPES is empty (log: $COMPILE_LOG)"
  check_missing_types unit_test                     # a compile failure already means mvn test fails
fi
handoff_log ...; commit_stage "test: add failing tests for $FEATURE"   # includes missing-types.md
```

When the tests do not compile, `mvn test` would fail anyway, so it is not run.

**`stage_skeleton`** (new):

```bash
stage_skeleton() {
  write_state "skeleton"
  [[ "$(missing_count)" == parse-error ]] && fail_stage "skeleton: $MISSING_TYPES does not parse — run: python3 $MT_TOOL count $MISSING_TYPES"
  local base; base=$(git rev-parse HEAD)
  run_agent "dev-agent" "<prompt below>" 1 "$SKELETON_MODEL"
  [[ "$(result_field result)" == PASS ]] || fail_stage "skeleton stage failed: $(result_field summary)"
  additions_only "$base"
  compile_tests || fail_stage "skeleton: mvn test-compile fails (log: $COMPILE_LOG)"
  mvn -q test >/dev/null 2>&1 && fail_stage "skeleton: mvn test passes — skeletons must not implement behaviour"
  rm -f "$MISSING_TYPES"
  handoff_log "skeleton PASS: $(result_field summary)"
  commit_stage "skeleton: compile skeletons for $FEATURE"
  mark_complete "skeleton"
}
```

**Optional skeleton.** The stage runs only when needed:

```bash
# A parse error counts as needed, so stage_skeleton reports it. $1 = git ref (default: working tree).
skeleton_needed() { ... [[ "$(missing_count)" != 0 ]]; }   # with $1: count from git show "$1:./$MISSING_TYPES"

# main loop
if [[ "${STAGES[$i]}" == skeleton ]] && ! skeleton_needed; then
  log "skeleton not needed: unit_test listed no missing types"
  [[ -n "$ONLY" ]] && exit 0
  continue
fi

# prerequisite check: skeleton counts as done when unit_test is complete and listed nothing
if [[ "${STAGES[$need]:-}" == skeleton ]] && (( have == need - 1 )) && ! skeleton_needed "$BRANCH"; then have=$need; fi
```

So `--stage unit_test` then `--stage dev` works as before when nothing is missing, and is refused (exit 3, "needs 'skeleton'") when the list is not empty. The prerequisite check reads the list from `$BRANCH` because it runs before the checkout.

The skeleton prompt:

```text
Follow .claude/rules/dev.md. Create compile skeletons only, from $MISSING_TYPES:
- each type under "New types", in src/main/java at its package path, with exactly the listed members;
- each member under "New members of existing types", added to that existing file; add lines only, change or delete none;
- for a new method on an existing interface, a throwing implementation in each implementing class in src/main/java.
Every method and constructor body is only: throw new UnsupportedOperationException("not implemented");
(records: the canonical constructor needs no body). Constants get a placeholder value. No logic, no
Spring wiring beyond annotations named in $SPEC_FILES. Run mvn test-compile; it must pass.
Write $RESULT_FILE as {"stage":"skeleton","result":"PASS|FAIL","summary":"<one line: types and members created>"}.
```

**Loops (FR-6):**

- `fix_test_defect`, and the unit-test-agent turn in `stage_reviewer`:
  - After the agent's PASS, before `commit_stage`, run: `[[ "$(missing_count)" == 0 ]] || { compile_tests; check_missing_types "test-defect round $round"; }`. The reviewer loop uses the label `review round $round`.
  - `compile_tests` may pass here (stale entries), and then the checker reports them as unmatched.
  - There is no must-fail rule here.
  - The loop prompts add one line: "If the tests need missing production types or members, list them in $MISSING_TYPES (format: .claude/rules/testing.md); do not create them." The existing "do not modify src/main/java" stays.
- The dev prompts in `stage_dev` and in the `stage_reviewer` dev turn add `$(missing_note)`.
- After a dev turn, `rm -f "$MISSING_TYPES"` before its `commit_stage`:
  - in `stage_dev` on PASS;
  - in `stage_reviewer` after the dev turn.

  A failed dev attempt keeps the file, so the retry is still told about it.

### 5. Walls: remove the create-only exception

- `.claude/orchestration/hooks/policy.sh`: delete the `CREATE_ONLY` array and its comment.
- `.claude/orchestration/hooks/role-guard.sh` lines 44–48: delete the create-only allow. unit-test-agent's `src/main/java/*` writes then fall through to the normal deny.
- `.claude/orchestration/hooks/stage-check.sh` lines 28–32: delete the create-only skip. A new `src/main/java` file from unit-test-agent becomes a violation again.
- `.claude/orchestration/settings/unit-test-agent.settings.json`: put `"Write(src/main/**)"` back next to `"Edit(src/main/**)"` in `permissions.deny`, as it was before cf2f872.

### 6. Rules

- `.claude/rules/testing.md`:
  - Line 1: "Write to src/test/java, plus `pipeline/work-items/<id>/missing-types.md`."
  - Line 2: "NEVER write to src/main/java (enforced)."
  - The skeleton bullet is replaced by:
    - "If a test needs a production type or member that does not exist, do not create it: list it in missing-types.md in this format: (the §1 example and rules, short)."
    - "Run mvn test-compile: only errors for listed symbols may remain."
- `.claude/rules/dev.md`: add "In the skeleton stage, create exactly what missing-types.md lists, with throwing bodies, and only add lines to existing files. In later stages, missing-types.md lists types the new tests need: create them."

### 7. Documentation

- `docs/agentic-workflow.md`:
  - Add skeleton to the stage list and diagram.
  - Describe `missing-types.md` and the orchestrator checks.
- `CLAUDE.md`:
  - Pipeline heading: `Test -> Skeleton -> Dev`.
  - The roles line: unit-test writes tests and missing-types.md; the skeleton stage runs dev-agent on Haiku.
  - The fix workflow list.
- ADR-0005: update the stage lists (the ADR already names `skeleton` as the example).

## Data flow / behaviour

```text
unit_test:  agent writes tests (+ missing-types.md) ─► orchestrator: parse → test-compile
              compiles:      list must be empty (else entries unmatched), mvn test must fail
              doesn't:       list non-empty and explains every error; every entry matched; existence ok
            ─► commit tests + missing-types.md
skeleton:   empty list ─► not run (log only; no commit, not marked complete) ─► dev
            else dev-agent (Haiku) ─► additions-only diff ─► test-compile passes ─► mvn test fails
            ─► rm missing-types.md, commit "skeleton: compile skeletons for <Feature>"
dev:        unchanged; prompt names missing-types.md if a defect round refilled it; rm on PASS
loops:      unit-test-agent turn ─► if list non-empty: test-compile + check (no must-fail) ─► dev
```

Resuming: a state stopped at `completed: unit_test`, written before this change, resumes at `skeleton`. It has no `missing-types.md`, so the loop skips the stage and runs dev.

`--from skeleton` and `--stage skeleton` need no code beyond the workflow list.

## Test approach

### `tools/ai/tests/test-missing-types.sh` (new, zero-cost)

Fixtures are pairs of a hand-written `.md` file and a Maven log, made from real `mvn -q -B test-compile` output once and then trimmed. The logs keep Maven's duplicated second block, so de-duplication is tested. Checks:

1. A valid list (new record, new interface, an existing class's new method, a new package) explains the matching log: exit 0.
2. The same list with a syntax error added to the log: exit 1, and the output names `file:line` and the message.
3. A typo in an existing method's name (`cannot find symbol: method getNme()`, not listed): exit 1, error named.
4. `incompatible types`: exit 1.
5. A listed existing-type member that no error names: exit 1, `entry …: no compile error references it`.
6. A "new" type whose source file exists, using a temporary `--src` tree: exit 1. An "existing" type with no file: exit 1.
7. `cannot be applied` and `no suitable method` errors are explained by a listed overload.
8. Parse errors: a member line before any type line, an unknown kind, and an existing type with no members: exit 2. `count` exits 2.
9. A static call on a missing new type (`symbol: variable X`) explains and covers that type. Each error appears once in the output although Maven logs it twice.
10. `count` on an absent file, and on a file with only headings, prints 0.
11. A log with 150 errors is fully read (no cap in the parser; the pom carries `-Xmaxerrs`).

### `.claude/orchestration/tests/test-orchestrate.sh`

**Fake mvn** is extended:
- The goal is found from the arguments (`test-compile` or `test`).
- The result comes from the first matching line of `$MVN_PLAN` (`<goal> <rc> [<log fixture>]`), which is consumed, as the fake claude does with `$PLAN`.
- The fixture is printed to stdout.
- Defaults: `test-compile` exits 0. `test` exits 1, the normal state before dev. The manual dev-fix case sets `test 0`.

**Fake claude:**
- On `unit_test`, it copies `$FAKE_MISSING` (if set) to `$pi/missing-types.md`.
- On `skeleton`, it runs `$FAKE_SKELETON` (if set), a shell snippet that edits files.

New cases:

| # | Covers | Setup → expectation |
|---|---|---|
| 27 | FR-1 order | full run with a list: the calls and commits contain skeleton between unit_test and dev |
| 28 | FR-4 not needed | no `FAKE_MISSING`: stages `unit_test dev e2e`, no `skeleton:` commit, "skeleton not needed" logged; `--stage skeleton` exits 0 with no call and does not run dev |
| 29 | FR-4/5 pass | `FAKE_MISSING`, compile fixture explained, `FAKE_SKELETON` adds a file: the skeleton call uses Haiku and the dev call keeps Sonnet, commit `skeleton: compile skeletons for …`, `missing-types.md` absent at HEAD |
| 30 | FR-3 | `mvn test` passes after unit_test: exit 1, "must fail before dev" |
| 31 | FR-3 | tests do not compile, no list: exit 1 |
| 32 | FR-3a | compile fixture with an unlisted syntax error: exit 1, message names the file:line |
| 33 | FR-5 | `FAKE_SKELETON` changes an existing line: exit 1, "changed or deleted lines" |
| 34 | FR-5 | `FAKE_SKELETON` adds `src/main/resources/x.txt`: exit 1, names the path |
| 35 | FR-5 | skeleton `test-compile` fails, and in a separate run `mvn test` passes: exit 1 each |
| 36 | FR-1 resume | state `{completed: unit_test}` with the old stage list: skips skeleton, runs dev; `--stage dev` after a unit_test that listed types: exit 3 |
| 37 | FR-6 | dev TEST_DEFECT, defect round writes a list the log does not explain: exit 1 before the next dev call |
| 38 | FR-6 | defect round writes a valid list: the next dev prompt names `missing-types.md`; after dev PASS the file is gone |

Existing cases:
- Expected stage lists and commit counts gain skeleton. The skip adds no commit.
- The golden prompts for unit_test, the loops and dev are refreshed.

### `.claude/orchestration/tests/test-walls.sh`

- Line 39 ("create new prod skeleton", allow) becomes deny.
- Line 127 (backstop "new prod skeleton", clean) becomes a violation.
- A new check: unit-test-agent writing `pipeline/work-items/<id>/missing-types.md` is allowed.

### Unchanged suites

`tools/ai/tests/test-status-wiring.sh` and `.claude/hooks/tests/test-runlog.sh` must still pass.

## Risks / open questions

- **javac phases:**
  - Syntax errors stop javac before symbol resolution. The checker then sees only the syntax errors and reports them as unexplained. This is correct: the agent must fix them.
  - The reverse case: a correct list with a cascading error that javac words differently would fail the stage. The message names the error, so a human can widen the table in §2.
- **Additions-only and diff heuristics:** git can show an insertion before a closing `}` as `-}` `+…` `+}` when the context is ambiguous. That would wrongly fail the stage. Mitigation: `additions_only` uses `--diff-algorithm=histogram`, plus a test-orchestrate case that adds a method before a class's last brace. If this still fails in practice, compare line multisets instead of numstat.
- **Haiku quality:** a skeleton that does not compile fails the stage. No retry loop is added, to keep the scope small; `--from skeleton` reruns it.
- **pom change:** `-Xmaxerrs` applies to every build. It is harmless, but `pom.xml` changes in a pipeline item.

## Related ADRs

- [ADR-0006](../../adr/0006-tests-declare-missing-types.md): unit-test-agent writes tests only; production stubs come from a declared list that the orchestrator checks against javac.
- [ADR-0005](../../adr/0005-pipeline-workflows.md): workflows are stage lists. Skeleton is added to the lists.
- [ADR-0004](../../adr/0004-command-output-log-and-excerpt.md): command logs. The orchestrator's own `mvn` calls write `$COMPILE_LOG` directly, not through the hook.

## Agentic instructions

- Worked interactively: everything under `.claude/` is outside headless agents' walls.
- Order:
  1. checker and its test;
  2. pom;
  3. walls revert and test-walls;
  4. orchestrate.sh and test-orchestrate;
  5. rules and docs.
- Run all four suites before the code review.

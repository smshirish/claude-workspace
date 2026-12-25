# Test Plan: 026 - Pipeline skeleton stage between unit_test and dev

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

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

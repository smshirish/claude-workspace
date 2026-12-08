# Design: Minimal pipeline workflows for small changes

**Issue:** #25 · **Requirements:** [requirements.md](requirements.md)

## Overview

- `orchestrate.sh` gets a workflow table and a `--workflow` flag.
- `STAGES` is no longer a constant. It is set from the selected workflow before any other logic runs, so stage selection, the prerequisite check and resuming work unchanged on whichever list is active.
- The places that assume `full` today are generalised:
  - the literal `spec` start;
  - the document-based resume;
  - the `reviewer` target after a manual dev fix;
  - the prompts that name `requirements.md`, `design.md` and the design's "Test approach".
- A new zero-cost suite, `test-orchestrate.sh`, drives the real script with a fake `claude`.

## Components

### 1. `.claude/orchestration/orchestrate.sh`

**Workflow table**, replacing the `STAGES=(…)` constant:
```bash
declare -A WORKFLOWS=(
  [full]="spec requirements_review design design_review unit_test dev reviewer e2e merge"
  [fix]="unit_test dev e2e merge"
)
```

**Arguments:**
- `--workflow <name>` sets `WF_ARG`.
- An unknown name exits 64 with `unknown workflow '<x>' (valid: full fix)`.
- The usage line and the header comment gain `[--workflow full|fix]` and a "Workflows" block.

**Workflow resolution** runs right after the path variables and before `load_state`, so a usage error has no side effects:
1. `WF_STORED`:
   - the `workflow` field of the state file, when the state's `feature` is this feature;
   - `full` when that field is missing (legacy state, FR-3);
   - empty when there is no state file, or the state belongs to another feature.
2. `WORKFLOW=${WF_ARG:-${WF_STORED:-full}}`.
3. Mismatch check: if `WF_ARG` and `WF_STORED` are both set and differ, and the stored status is not `done`, and there is no `--force`, exit 3 with `this run uses workflow '<stored>'; --workflow <arg> conflicts — re-run without --workflow, or with --force`. Exit 3 is the existing "checkpoint/state refused" code.
4. `read -ra STAGES <<< "${WORKFLOWS[$WORKFLOW]}"`.
5. Validate `--from` and `--stage`. This check moves down from its place in argument parsing. An unknown stage exits 64 with `unknown stage '<s>' for workflow <w> (valid: <its stages>)`.

**State:**
- `write_state` adds `workflow:$WORKFLOW` to the JSON. The state comment is updated.
- `load_state`'s legacy fallback (`STAGES[i-1]`) runs on the active list, which is always `full` for a legacy file.

**Spec references**, set once after resolution:

| Variable | `full` (today's text) | `fix` |
|---|---|---|
| `SPEC_DOCS` | `$REQ_FILE and $DESIGN_FILE (plus any ADRs …)` | `$REQUEST_DOC` |
| `TEST_BASIS` (unit_test) | `the acceptance criteria and the design's "Test approach" section` | `its "Acceptance criteria" section` |
| `E2E_BASIS` (e2e) | `the acceptance criteria and the E2E scenarios and screenshot states in the design's "Test approach" section` | `its "Acceptance criteria" section; capture screenshots only for criteria that describe a UI state` |
| `SPEC_FILES` (dev `TEST_DEFECT` contract) | `$REQ_FILE or $DESIGN_FILE` | `$REQUEST_DOC` |

- `stage_unit_test`, `stage_e2e`, `fix_test_defect` and `DEV_RESULT_CONTRACT` use these variables.
- `DEV_RESULT_CONTRACT` is defined after resolution, since it expands `SPEC_FILES`.
- In `full`, each prompt produces exactly today's string. `test-orchestrate.sh` compares the full-mode prompts with golden copies taken from the current script before the change.

**Pre-flight** (`preflight "$START"`):
- The request-file check applies when `START == STAGES[0]`, not when it equals the literal `spec`.
- In `fix` only, at any start, `resolve_request` runs and `has_criteria "$REQUEST_FILE"` must succeed.
  - The prompts name `$REQUEST_DOC`.
  - A request that exists only as `pipeline/REQUEST_<F>.md` is accepted only when `START == STAGES[0]`, where `start_publish` copies it.
  - At a later start, a missing `request.md` fails pre-flight with `request.md missing (the start stage copies it)`. It passes when there is a `## Acceptance criteria` heading followed, before the next `## ` heading, by at least one line starting with `- `.
  ```bash
  awk '/^## Acceptance criteria/{f=1;next} /^## /{f=0} f&&/^- /{n++} END{exit !n}'
  ```
  The error names the file and the missing section. Exit 4 as usual, with no agent and no commit.

**Start** (`start_publish`):
- The start block runs when `START == STAGES[0]`, with `CUR_STAGE="${STAGES[0]}"`. It copies the request, logs, sets the status and makes the start commit.
- The handoff line becomes `work item started on $BRANCH (workflow $WORKFLOW)`.
- `stage_spec` keeps its own copy step. This is harmless and covers `--stage spec` after a manual start.

**Stage selection (main):**
- The document-based resume (`design.md` → `design`, `requirements.md` → `spec`) applies only when `WORKFLOW == full`.
- A fresh run starts at `STAGES[0]`.
- After a manual dev fix, the next stage is `STAGES[stage_index dev + 1]`: `reviewer` in `full`, `e2e` in `fix`. `MANUAL_DEV_FIX` and the prerequisite check are unchanged.
- The `starting at stage` log line adds `(workflow $WORKFLOW)`.

Not changed: the stage functions' bodies (apart from the prompt variables), budget, models, walls, `commit_stage`, `stage_merge` and `merge_branch.sh`.

### 2. `.claude/orchestration/tests/test-orchestrate.sh` (new)

Layout: `.claude/orchestration/tests/` holds the suite, and `tests/fixtures/` holds its fixtures, for example `prompts-full.txt`. The script finds the orchestrator through `$(dirname "$0")/..`.

**Setup**, the same approach as `tools/ai/test-status-wiring.sh`:
- A scratch clone of the repo and a scratch bare `origin`, with `claude-101` pushed.
- Working-tree copies of the files under test: `orchestrate.sh`, `hooks/stage-check.sh`, `tools/ai/{backlog.py,features_status.py,merge_branch.sh}`.
- Backlog rows for test items #91 (feature) and #92 (process), with request files.

**Fresh state per scenario:**
- `reset_item` resets the clone to the base commit, deletes the feature branches locally and on the scratch origin, and removes `pipeline/work-items/9x/`.
- Each scenario then starts from a known point.

**Fake `claude`** on `PATH`:
- It takes the stage from the prompt's result contract (`"stage":"<s>"`).
- It writes the result to `pipeline/work-items/$RUNLOG_WORK_ITEM/result.json`. `run_agent` already exports `RUNLOG_WORK_ITEM`, so no prompt text has to be parsed for the path.
- It appends one JSON line `{role, stage, prompt}` to `$CALLS`. Role is `ROLE_GUARD_ROLE`, the environment variable `run_agent` already sets.
- It creates the document each stage must leave behind, inside that role's walls:

  | Stage | File created |
  |---|---|
  | `spec` | `requirements.md` |
  | `requirements_review` | `requirements-review.md` |
  | `design` | `design.md` |
  | `design_review` | `design-review.md` |
  | `reviewer` | `code-review.md` (appends a round) |

- Its result is the next entry of `$PLAN` whose stage matches (lines like `dev FAIL`, `dev TEST_DEFECT T.m — bad`, `e2e FAIL`). Without a matching entry it returns `PASS`. Consumed lines are removed.
- It prints `{"total_cost_usd":0}`.

**Fake `mvn`:** exits with `$MVN_RC` (default 0), for the manual dev-fix check.

**Helpers:**
- `run` captures the exit code and output.
- `stages_called` prints the stage column of `$CALLS`.
- `check`, `ok` and `fail` print one line per case. The suite ends with `PASS: n` or `FAIL: n of m` and exits non-zero on any failure.

**Cases** (each maps to an acceptance criterion or an FR-9 item):

| # | Scenario | Expect |
|---|---|---|
| 1 | `full`, fresh, all PASS | stages called = the 9 `full` stages minus merge, in order; merge commit on scratch `claude-101`; state `done`, `workflow: full` |
| 2 | `full` prompts | unit_test, dev and e2e prompts equal the golden strings (taken from the pre-change script, item and feature name substituted) |
| 3 | `fix`, fresh, all PASS | stages called = `unit_test dev e2e`; merged; no `requirements.md`/`design.md` created; state `workflow: fix` |
| 4 | `fix` prompts | name `request.md`; do not contain `requirements.md`, `design.md` or `Test approach` |
| 5 | `fix` start | start commit before the first unit_test call has request, handoff, backlog (in-progress); branch on scratch origin; handoff has `(workflow fix)` |
| 6 | `--workflow foo` | exit 64, output lists `full fix`, no state written |
| 7 | `--workflow fix --stage design` | exit 64, lists `unit_test dev e2e merge` |
| 8 | `fix`, request without criteria; with no request; with only the template placeholder `- [ ] ...` | exit 4, no call, HEAD unchanged |
| 9 | `fix` with `pipeline/REQUEST_<F>.md` only | copied to `request.md`, run proceeds |
| 10 | `fix`, plan `dev FAIL`×3 | exit 2 (escalated) at dev; rerun without `--workflow`, all PASS → resumes at `dev`, workflow `fix` |
| 11 | after 10's escalation: `--workflow full` | exit 3, names both workflows; with `--force` it proceeds |
| 12 | `fix`, dev escalated, human commit on branch, rerun | `mvn` fake called, next agent stage is `e2e` |
| 13 | `full`, dev escalated, human commit, rerun | next agent stage is `reviewer` |
| 14 | legacy state (no `workflow`, `completed: dev`) | read as `full`, resumes at `reviewer` |
| 15 | `full`, `--from design` with nothing done | exit 3 (prerequisite) |
| 16 | `fix`, `--stage dev` after unit_test | only `dev` called, exit 0 |
| 17 | `full`, no state, `requirements.md` committed | resumes at `requirements_review`; in `fix` the same file is ignored |
| 18 | `fix`, plan `dev TEST_DEFECT …` once | a unit-test-agent call with role `unit-test-agent` in stage `unit_test` follows, then dev again; prompt names `request.md` |
| 19 | `fix`, plan `e2e FAIL` | exit 2, state `escalated` at e2e, no merge |
| 20 | `full`, plan `reviewer FAIL` then PASS | one fix round (unit-test, dev), then e2e |
| 21 | dirty tree at start | exit 4 |
| 22 | `fix`, `--stage unit_test` twice | one `docs: start` commit, one "work item started" handoff line |

**Runtime and scope:**
- Target under 60 s: every agent call is a stub, and git works on a local clone.
- Cases 1 and 3 overlap with `test-status-wiring.sh`'s merge checks. That suite stays as it is; it tests the status tools in more depth.

### 3. Documentation

- `docs/agentic-workflow.md`:
  - a "Workflows" subsection: `full` vs `fix`, when to use `fix` (small bug fix, no design decision), the command, the acceptance-criteria requirement;
  - a "Testing the orchestrator" line: run `.claude/orchestration/tests/test-orchestrate.sh` after any change to `orchestrate.sh` (zero cost).
- `finance-app/CLAUDE.md`, Agentic Pipeline section: one bullet for `--workflow fix`.
- `templates/request.md`: an optional `## Acceptance criteria` section, required for `--workflow fix`.

## Data flow / behaviour

```
args → paths → resolve workflow (arg | stored | full) → STAGES → validate --from/--stage
     → load_state → pick START (doc resume only in full; manual dev fix → stage after dev)
     → prerequisite check → preflight (request at STAGES[0]; criteria in fix)
     → branch → start_publish (at STAGES[0]) → stage loop over STAGES
```

## Test approach

- **Automated:** `test-orchestrate.sh`, cases 1–21 above, plus the existing `test-walls.sh` and `tools/ai/test-status-wiring.sh` unchanged.

  | Acceptance criterion | Cases |
  |---|---|
  | `fix` stage order | 3 |
  | default unchanged | 1, 2, 13, 14, 15, 17, 20 |
  | unknown workflow | 6 |
  | invalid stage | 7 |
  | criteria pre-flight | 8 |
  | prompts | 4 |
  | resume `fix` | 10 |
  | workflow mismatch | 11 |
  | start actions | 5 |
  | manual dev fix | 12 |
  | legacy state | 14 |
  | suite itself | all |

- **Golden prompts:**
  - Case 2's expected strings are captured from the current `orchestrate.sh` (on `claude-101`) before it is edited.
  - The suite's fake records them, and the volatile parts are replaced by placeholders: the feature, the item and absolute paths.
  - They are committed as `.claude/orchestration/tests/fixtures/prompts-full.txt`.
  - `CAPTURE=1 test-orchestrate.sh` rewrites the fixture. Use it only when a prompt is changed on purpose; the diff of the fixture is then reviewed in the commit.
- **Live check (optional, at the user's discretion):** one cheap real `fix` run on B-30 later, as the first real use. Not part of this item.

## Risks / open questions

- `set -u` with `read -ra STAGES`: the workflow is validated before the read, so the array is never empty.
- Variable order: the prompt variables must be set after workflow resolution, and `DEV_RESULT_CONTRACT` currently expands at definition. It moves below resolution. Case 2 catches any change to the full-mode strings.
- The fake parses only the `"stage":"…"` contract from the prompt. If that wording changes later, the fake fails loudly (no stage found), which points straight at the cause.

## Related ADRs

- [ADR-0005](../../adr/0005-pipeline-workflows.md): pipeline workflows are named stage lists; `fix` uses the request as its spec.

## Agentic instructions

Not run through the pipeline: implemented interactively (it changes the orchestrator itself).

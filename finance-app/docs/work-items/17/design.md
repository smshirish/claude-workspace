# Design

**Issue:** #17

## Overview

The four agent artifacts move from `docs/work-items/<id>/` to `pipeline/work-items/<id>/`, using one new path variable in `orchestrate.sh`. The agent prompts already build their paths from variables, so they follow the change automatically. Hooks and settings contain no work-item paths, so they need no change. The rest of the work is `.gitignore`, `git mv` of the existing artifacts, wall tests and documentation.

## Components

### 1. `orchestrate.sh` — paths (req 3, 4, 9)

```bash
WI="docs/work-items/$ITEM"           # design documents and review records
PI="$PIPELINE/work-items/$ITEM"      # agent artifacts
...
HANDOFF_FILE="$PI/handoff.md"
COST_FILE="$PI/cost.md"
STATE_FILE="$PI/workflow-state.json"
RESULT_FILE="$PI/result.json"
```

- `REQUEST_DOC`, `REQ_FILE`, `DESIGN_FILE` and the three review files (`*_REVIEW_FILE`, `REVIEW_FILE`) stay under `$WI`.
- Main: `mkdir -p "$PIPELINE" "$WI" "$PI"` runs **before** `load_state`, because `STATE_FILE` now lives in `$PI`. `handoff_log` writes with `printf >`, so the folder must exist before it runs.
- **Prompts (req 4):** every artifact path in them comes from `$HANDOFF_FILE`, `$RESULT_FILE` and similar variables, so no prompt text changes. The implementation greps lines 320–490 for any literal `docs/work-items` and fixes what it finds.
- **Header comments:**
  - Line 9 (`--item`) becomes: "documents in docs/work-items/<issue#>/, agent artifacts in pipeline/work-items/<issue#>/".
  - Lines 20–24 describe the work-item layout by folder.
  - The `MAX_COST_USD` comment refers to `pipeline/work-items/<id>/cost.md`.
  - The `usage` text on line 95 is reworded the same way.

### 2. `orchestrate.sh` — pre-flight dirty check (req 5)

**Today:** `grep -vE "(^| |/)$PIPELINE/|$COST_FILE\$|$HANDOFF_FILE\$"` ignores all of `pipeline/`. With the move, this would also hide another item's uncommitted `pipeline/work-items/<other>/handoff.md`. A stage would then sweep it into its commit with `git add -A`, and the out-of-scope guard would escalate only after a paid agent run.

**New:** ignore only this item's artifacts and the top-level run debris.

```bash
PFX=$(git rev-parse --show-prefix)     # "finance-app/": porcelain paths are relative to the repo root
dirty=$(git status --porcelain --untracked-files=all \
  | grep -vE "(^.. |-> )\"?$PFX($PI/|$PIPELINE/[^/]+\$|$PIPELINE/archive/)" || true)
```

- The pattern is anchored at the path start (after the two status letters, or after `-> ` for a rename) and the repo prefix. Today's `(^| |/)$PIPELINE/` would also hide a file such as `src/main/java/x/pipeline/Foo.java`.

- `$PI/`: this item's `handoff.md` and `cost.md` (the json files are gitignored anyway).
- `$PIPELINE/[^/]+$`: `.last_*` and `REQUEST_<Feature>.md`, as today.
- `$PIPELINE/archive/`: gitignored already; kept so that behaviour does not depend on `.gitignore`.
- Another item's dirty file under `pipeline/work-items/<other>/` now fails pre-flight before any agent runs.
- The comment above the check is updated to match.

### 3. `orchestrate.sh` — stage commits and out-of-scope guard (req 6, 7)

- `git add -A` stages `pipeline/work-items/<id>/handoff.md` and `cost.md`, because nothing in `.gitignore` covers them (component 5). No code change is needed.
- Guard:

```bash
foreign=$(git diff --cached --name-only \
  | grep -E '^finance-app/(docs|pipeline)/work-items/[^/]+/' \
  | grep -vF -e "finance-app/$WI/" -e "finance-app/$PI/" || true)
```

### 4. Hooks and settings (req 10, 11)

- `hooks/policy.sh`, `role-guard.sh`, `stage-check.sh` and `settings/*.json` contain no `docs/` or `pipeline/` paths. They are deny-lists covering `src/`, `e2e/` and `.claude/`, so `pipeline/work-items/` is already writable for every role and nothing else changes. **No edits.**
- `hooks/test-walls.sh`: the `result.json` case moves to the new path, and two cases are added.

```bash
expect allow spec-agent     Write "$(w pipeline/work-items/13/result.json)"   "write result"
expect allow spec-agent     Write "$(w pipeline/work-items/13/handoff.md)"    "write handoff"
expect deny  spec-agent     Write "$(w .claude/orchestration/orchestrate.sh)" "write orchestrator"
```

  The existing `design.md`, `requirements-review.md` and `code-review.md` cases under `docs/work-items/13/` stay. They cover "review records still allowed".

### 5. `.gitignore` (req 12)

Replace the two `docs/work-items` lines (11–12) with:

```
finance-app/pipeline/work-items/*/result.json
finance-app/pipeline/work-items/*/workflow-state.json
```

The obsolete `finance-app/pipeline/WORKFLOW_STATE.json`, `RESULT.json`, `PLAN_*.md` and `REVIEW_*.md` lines are left alone, because the rest of `pipeline/` is out of scope.

### 6. Existing work items (req 15, 16)

| Item | `git mv` (tracked) | `mv` (gitignored, on disk) |
|---|---|---|
| #8 | `handoff.md` | — |
| #13 | `handoff.md`, `cost.md` | `result.json`, `workflow-state.json` |
| #16 | `handoff.md` | — |
| #17 | — (created at the new path in this change) | — |

- `git mv` needs the target folder first: `mkdir -p pipeline/work-items/{8,13,16,17}`.
- Links inside the moved handoffs, and live documents that point to `docs/work-items/<id>/handoff.md`, are found with the acceptance grep and updated. Relative links inside a moved file (for example `[design](design.md)`) become `../../../docs/work-items/<id>/design.md`.
- `docs/backlog.md` line 4 ("Stage-level status lives in that work item's `handoff.md`") gains the path `pipeline/work-items/<id>/handoff.md`.

### 7. Rules, docs and templates (req 13, 14)

| File | Change |
|---|---|
| `CLAUDE.md` | "Document Structure": add `pipeline/work-items/<id>/` for `handoff.md`. "Agentic Pipeline" bullet: split the documents (docs) from state (`handoff`, `cost`, `workflow-state.json`, `result.json` in `pipeline/work-items/<issue#>/`); `pipeline/` also holds run debris and `REQUEST_<Feature>.md`. |
| `docs/work-items.md` | Two-folder layout with a short table: which file, which folder, committed or not, who writes it (req 14). |
| `docs/work-items/README.md` | The "agent artifacts" table gets the new folder. |
| `docs/agentic-workflow.md`, `docs/ai-workflow.md` | Path text, and step 0 of `ai-workflow.md`: also create `pipeline/work-items/<id>/`. Its line "Update `docs/work-items/<id>/handoff.md`" becomes `pipeline/work-items/<id>/handoff.md`. |
| `.claude/rules/spec.md`, `dev.md`, `doc-review.md`, `docs/adr/agent-instructions.md` | Where they name `handoff.md`, give its folder. |
| `.claude/agents/project-guide.md` | Lines 25 and 45 move to the new paths. The frontmatter description ("Reads HANDOFF.md, PLAN files, WORKFLOW_STATE.json") is stale and becomes `pipeline/work-items/<id>/handoff.md` and `workflow-state.json`. |
| `docs/backlog.md` | Line 4 (see component 6). |
| `templates/README.md`, `templates/design.md`, `templates/requirements.md` | The "Agentic instructions" document table notes that `handoff.md` and `cost.md` live in `pipeline/work-items/<id>/`. |

## Data flow / behaviour

The pipeline behaves as before, with only the paths changed:

1. `orchestrate.sh` resolves `$WI` and `$PI`, then creates both folders.
2. `load_state` reads `$PI/workflow-state.json`. A finished foreign state is archived to `pipeline/archive/` as before (req 8; the `mv` source path changes, the target does not).
3. Pre-flight ignores this item's artifacts and the top-level debris only.
4. Each agent writes the documents under `$WI` and `result.json` and `handoff.md` under `$PI`. The orchestrator appends the pipeline log to `$PI/handoff.md` and cost rows to `$PI/cost.md`.
5. `commit_stage` runs `git add -A` (documents and tracked artifacts) and rejects anything under another item's `docs/` or `pipeline/` work-item folder.

## Test approach

No Java code changes, so there are no unit, MockMvc or E2E tests. Verification uses shell checks, run from `finance-app/`:

1. **Layout:** `find docs/work-items -name handoff.md -o -name cost.md -o -name result.json -o -name workflow-state.json` prints nothing.
2. **History:** `git log --follow --oneline pipeline/work-items/13/handoff.md` shows commits from before the move.
3. **References:** the acceptance-criteria grep, narrowed to the old location, finds nothing outside the accepted history:

   ```bash
   grep -rnE "docs/work-items/([^/ ]+|<[^>]+>)/(handoff|cost|result|workflow-state)" \
     --exclude-dir={archive,ai,target,node_modules,.git,pipeline,16,17} .
   ```

   Accepted exceptions:
   - The records of #16 and #17, which describe the move.
   - Appended `## Pipeline log` lines inside moved handoffs, which are history and are not rewritten.
4. **Ignore rules:** `git check-ignore -q pipeline/work-items/13/result.json` succeeds; `git check-ignore -q pipeline/work-items/13/handoff.md` fails.
5. **Walls:** `.claude/orchestration/hooks/test-walls.sh` passes.
6. **Pre-flight and guard, in a throwaway worktree** (`git worktree add <scratchpad>/wt HEAD`), so that `git add -A` cannot touch the real tree. The worktree is on branch `feature/Test17`, which the branch guard requires.

   A fake `claude` script, first on `PATH`, does the following and then exits:
   - writes `docs/work-items/99/requirements.md`, because the spec stage checks that it exists;
   - writes a PASS `result.json` to `$PI`;
   - prints `{"total_cost_usd":0}` to stdout, for the cost log.

   No paid agent runs.
   - **a. Clean tree:** first commit a stub `docs/work-items/99/request.md` in the worktree, or pre-flight reports it as dirty. Then `orchestrate.sh Test17 --item 99 --stage spec` passes pre-flight and commits only `docs/work-items/99/` and `pipeline/work-items/99/` files.
   - **b. Dirty foreign artifact:** an uncommitted `pipeline/work-items/98/handoff.md` makes pre-flight fail and list that file.
   - **c. Guard:** for this run, the fake `claude` also writes `pipeline/work-items/98/x.md`. `commit_stage` escalates "OUT OF SCOPE" and nothing is committed.
   - The worktree and its branch are removed afterwards.

## Risks / open questions

1. **Active pipeline run.** A run started before the move would still write the old paths. No run is active (#13 state is `done`); the move must not overlap a run.
2. **Stricter pre-flight** (component 2) is a small behaviour change: a foreign item's dirty artifact now blocks pre-flight. It is the intended effect, since before the move such a file under `docs/work-items/<other>/` was also reported as dirty.
3. **Defaults the human confirms** (from requirements): `code-review.md` stays in `docs/`; the rest of `pipeline/` is unchanged.
4. **Branch base.** This branch starts from `feature/16-doc-restructure`. Merge #16 first, or rebase #17 onto `main` after #16 is merged.
5. **`issue_17.md`.** It is untracked and conflicts with req 1. Delete it once the issue text is on GitHub; never commit it.

## Related ADRs

- None. Candidate: "Work-item documents in `docs/`, agent artifacts in `pipeline/`". It is small enough that `docs/work-items.md` may be enough; the human decides.

## Commit plan

1. Orchestrator: `orchestrate.sh` (components 1–3), `test-walls.sh` (4), `.gitignore` (5).
2. Moves: `git mv` artifacts (6), then link fixes in the moved files.
3. Docs, rules and templates (7), plus `pipeline/work-items/17/handoff.md`.
4. Verification run (test approach 1–6), recorded in the handoff.

## Agentic instructions

This item is implemented interactively, not by `orchestrate.sh`: its stage commits use `git add -A`, and the change rewrites the orchestrator itself.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Original intent. Do not modify. |
| `requirements.md` | Single source of truth for what to build. |
| `design.md` | Single source of truth for how to build. |
| `pipeline/work-items/17/handoff.md` | Status and open items. Update after each commit. |
| `docs/adr/` | Read related ADRs before deciding. |

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not merge branches.

# Plan: 018 - Cross-branch status view for work items

**Status:** `Done`  
**Linked Request:** [request.md](request.md)  
**Test plan:** [test-plan.md](test-plan.md)

## Overview

The work has three parts, and none of them adds a new mechanism:

- a new read-only script, `bin/status.sh`;
- one new function in `orchestrate.sh` that commits the item's start files and pushes before the first stage;
- documentation changes.

## Components

### 1. `bin/status.sh` (req 1–11)

**Repository location.** The script uses `git -C "$APP_DIR"`, where `APP_DIR` is the parent of the script's own folder. This means it works from any working directory (req 9). If `APP_DIR` is not inside a git repository, it prints `not a git repository` and exits 1 (req 10).

The repository prefix (`finance-app/`) comes from `git rev-parse --show-prefix` and is not hardcoded.

**Steps:**

1. **Arguments.**
   - `--no-fetch` sets `FETCH=0` (req 2).
   - `-h` or `--help` prints usage and exits 0 (req 11).
   - Any other argument prints usage to stderr and exits 2. *(This exit code is an addition to req 10. It is the shell convention for misuse.)*
2. **Fetch** (req 1).
   ```
   git fetch -q --prune origin || echo "warning: git fetch failed — showing existing refs" >&2
   ```
3. **Branches** (req 3, 6).
   ```
   git for-each-ref --format='%(refname:short)' refs/remotes/origin/feature/
   ```
   A trailing-slash prefix, not a `*` glob, so nested names such as `feature/x/y` are listed too.
   For each ref, list only the handoffs it changed relative to the base (req 5):
   ```
   BASE=${STATUS_BASE:-origin/claude-101}
   git diff --name-only --diff-filter=d "$BASE...$ref" -- ":(top)${PFX}pipeline/work-items/"
   ```
   If `$BASE` does not resolve, print a warning to stderr and fall back to:
   ```
   git ls-tree -r --full-tree --name-only "$ref" -- "${PFX}pipeline/work-items/"
   ```
   *Pathspecs are top-relative (`:(top)`, `--full-tree`), because `git -C finance-app` would otherwise resolve them under `finance-app/` a second time.*
   Keep only paths matching `/<id>/handoff.md`, where `<id>` is digits. A branch with no match is skipped (req 6).
4. **Parse** each handoff with `git show "$ref:$path" | awk` (req 4). The awk script tracks the current `## ` section:
   - **Stage:** the last `- [x] ` line under `## Status`, cut at the first ` (`. For example, `Done (merged …)` becomes `Done`. If none is checked, the stage is `-`.
   - **Open items:** the count of `- ` lines under `## Open items` that do not start with `- None`.
   - **Last updated** and **Feature:** the text after the bold label, with trailing spaces trimmed. If a value is missing, it is `-`.

     The pipeline's minimal handoff, which `handoff_log` creates, has no `## Status` and no `Last updated`. It is shown with `-` in those fields.
5. **Output** (req 4, 5, 7).
   - Each row is printed as `id<TAB>line`, then run through `sort -t$'\t' -k1,1n -k2` and `cut -f2-`. This orders rows by issue, then by line text (which begins with the branch).
   - Format:
     ```
     printf '#%-4s %-32s %-20s open:%-2s %-10s %s'
     ```
     The fields are id, branch, stage, open, date and feature.
   - If there are no rows, it prints `no in-flight work items` and exits 0 (req 7).

**Read-only** (req 8). The script uses only `fetch`, `for-each-ref`, `ls-tree`, `show` and `rev-parse`. It runs no `checkout`, `add`, `commit` or `push`, and creates no temporary files.

### 2. `orchestrate.sh` — `start_publish` (req 13, 14)

The new function is called right after the branch checkout at line 532, and before the `MANUAL_DEV_FIX` block and the stage loop.

```
start_publish() {
  if [[ "$START" == spec ]]; then
    [[ -n "$REQUEST_FILE" ]] || resolve_request
    [[ "$REQUEST_FILE" == "$REQUEST_DOC" ]] || { cp "$REQUEST_FILE" "$REQUEST_DOC"; REQUEST_FILE="$REQUEST_DOC"; }
    handoff_log "work item started on $BRANCH"
    git add -- "$REQUEST_DOC" "$HANDOFF_FILE"
    git diff --cached --quiet -- "$REQUEST_DOC" "$HANDOFF_FILE" \
      || { git commit -q -m "docs: start $FEATURE (#$ITEM)" -- "$REQUEST_DOC" "$HANDOFF_FILE"; log "committed start files"; }
  fi
  local err
  if err=$(GIT_TERMINAL_PROMPT=0 git push -q -u origin "$BRANCH" 2>&1); then log "pushed $BRANCH"
  else log "WARNING: push of $BRANCH failed (${err%%$'\n'*}) — continuing; bin/status.sh will not show it"; fi
}
```

- **Only the two paths are committed** (`commit -- <paths>`), never `git add -A`. Pre-flight has already rejected a dirty tree outside `$PI/` and pipeline debris, so nothing else can be swept in.
- **Why the request copy moves here.** `stage_spec` copies `pipeline/REQUEST_<F>.md` into `$REQUEST_DOC`. Doing that copy earlier, in `start_publish`, lets the start commit include it. The line in `stage_spec` then becomes a no-op and stays as it is, for `--only spec` runs that resume later.
- **When the push runs.** It runs for every start stage, so a resumed run also publishes the branch. If the push fails, the run warns and continues (req 13). The push sets `GIT_TERMINAL_PROMPT=0` so a credential prompt fails fast instead of hanging.
- **Final log line** (req 14):
  > "Orchestrator pushed the branch at start only and never merges — push, review and merge yourself."

  *(Reworded during implementation: later stage commits are not pushed.)*

  A `# Git:` line is added to the header comment.

### 3. Documentation (req 12, 15, 16)

| File | Change |
|------|--------|
| `docs/ai-workflow.md` | Step 0: "… create branch → commit `request.md` + `handoff.md` → `git push -u origin <branch>`". Add a line: cross-branch status is shown by `bin/status.sh`. |
| `docs/agentic-workflow.md` | Diagram end (line 106) and the "No stage ever pushes or merges" bullet (line 113). Agents still never push, because `git push` is denied in every role's settings. The **orchestrator** pushes once at start. Mention `bin/status.sh`. |
| `CLAUDE.md` | Agentic Pipeline "Git" bullet: the orchestrator pushes the branch at start. |
| `.claude/agents/project-guide.md` | In the lifecycle section: for "what is in flight on other branches", run `bin/status.sh`. The frontmatter description gains "cross-branch status". |

`templates/handoff.md` is unchanged (out of scope).

## Data flow / behaviour

```
start (interactive or orchestrate.sh)
  → commit request.md + handoff.md → git push -u origin feature/…
                                          │
any agent / human:  bin/status.sh  → git fetch → origin/feature/* → git show …/handoff.md → one line per item
```

## Risks / open questions

- **The push runs as the human's git identity**, from a non-interactive process. If credentials prompt, the push could hang. Mitigation: set `GIT_TERMINAL_PROMPT=0` on the push, so it fails fast and then warns.
- **Handoff format drift.** The parser depends on the `## Status` and `## Open items` headings and the `**Feature:**` and `**Last updated:**` labels. Missing parts show as `-`; they do not cause an error.
- **The handoff's Last updated line is ignored** by the pipeline's `handoff_log`, which appends dated log lines. For pipeline-only items the date column is therefore `-`. This is accepted: the human can see the date in `git log`.

## Related ADRs

None.

## Commit plan

1. `bin/status.sh`, verified by test checks 1–7.
2. `orchestrate.sh` `start_publish` and the final log line, verified by test checks 8–11.
3. Documentation (component 3), then the verification results recorded in the handoff.

## Agentic instructions

This item is implemented interactively, not by `orchestrate.sh`, because it changes the orchestrator itself.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` (Original request) | Original intent. Do not modify. |
| `request.md` | Single source of truth for what to build. |
| `plan.md` | Single source of truth for how to build. |
| `pipeline/work-items/18/handoff.md` | Status and open items. Update after each commit. |

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not merge branches.

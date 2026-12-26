# Test Plan: 017 - Move pipeline status files out of `docs/work-items/` into `pipeline/work-items/<id>/`

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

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

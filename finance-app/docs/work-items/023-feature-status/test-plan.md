# Test Plan: 023 - Pipeline keeps features.md and backlog status up to date

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

`tools/ai/test-status-wiring.sh` is self-contained. It exits non-zero on the first failure and prints `PASS: <n> checks`. It does not touch the real repo.

1. **Setup:**
   - `git clone -q` the repo into `mktemp -d`.
   - Create a scratch bare repo and set it as `origin`, so pushes never reach GitHub.
   - Check out a test branch from HEAD.
   - Add backlog rows: `#99` (feature), `#98` (process), and none for `#97`.
   - Write `docs/work-items/99/request.md` with `**Title:** Test feature 99`, then commit.
2. **Script checks (AC 2, 3):**
   - `features_status.py start 99`: one new row, exact text as in AC 2. A second run leaves `git diff` empty.
   - `done 99`: only the Status cell changes. A second run gives no diff.
   - `start 98`: prints `n/a (process)`, no diff, exit 0.
   - `start 97`: exit 1, no diff.
   - Reset the scratch tree afterwards.
3. **Stub agents:**
   - Prepend `$tmp/bin` to `PATH`.
   - `claude` writes `pipeline/work-items/99/result.json` as `{"stage":"e2e","result":"PASS","summary":"stub"}` and prints `{"total_cost_usd":0}`. `STUB_FAIL=1` makes it print the JSON and write nothing.
   - `mvn` exits 0.
4. **Pre-flight (AC 4):** `orchestrate.sh T97 --item 97` gives exit 4, the output names `#97`, HEAD is unchanged and no `pipeline/.last_*` file exists.
5. **Start path (AC 5):**
   - `STUB_FAIL=1 orchestrate.sh T99 --item 99 --stage spec`. The spec agent writes no result, so the stage fails after the start commit.
   - Assert that `git show --name-only` of the `docs: start T99 (#99)` commit lists request, handoff, backlog and features.
   - Assert that the backlog row is `in-progress` and the features row is `work started`.
   - Assert that the scratch origin has `feature/T99`.
6. **End path (AC 6):**
   - `orchestrate.sh T99 --item 99 --from e2e --force`. The stub writes PASS.
   - Assert the HEAD subject is `docs: pipeline complete for T99 (#99)`, that the commit includes backlog and features, that the `#99` row is under `## Done / dropped` with `done`, and that the features row is `done`.
   - Assert the handoff has both `backlog B-… → …` lines.
7. **AC 7:** `bash -n orchestrate.sh` and the existing `test-walls.sh`, run by hand as today.
8. **Merge (AC 8–10)**, folded into steps 1 and 6:
   - Setup: push the test base as `claude-101` to the scratch origin.
   - Before the end path, a second clone of the scratch origin pushes a commit to `claude-101` that edits the `#99` backlog row, so the merge conflicts. Step 6's run then fails at `merge` (AC 9): exit 1, origin `claude-101` unchanged, still on `feature/T99`, one worktree, state `failed`/`merge`.
   - The second clone pushes `git revert` of that commit. A plain re-run resumes at `merge` (the stub `claude` counts its calls; the count must not change) and merges; local `claude-101` is fast-forwarded first. Step 6's assertions then run against the first "pipeline complete" commit, plus AC 8 on origin `claude-101`.
   - `merge_branch.sh feature/T99 99` again: exit 0, origin `claude-101` unchanged (AC 10).
9. **Progress (AC 11):** the merge runs set `WORKFLOW_STATE_LOG`. The failed run's state has `step=merge`. The re-run's state has `step=""` and `merge_commit` = origin `claude-101`; the log's merge-stage steps read `status-done commit push-branch update-claude-101 merge push-claude-101` in that order.

Risk: the e2e stage's wall check (`stage-check.sh`) runs against the stub's writes. The stub writes only `result.json` under `pipeline/work-items/99/`, which the orchestrator expects. If the walls reject it, the test writes the result file from the stub through the same path the real agent uses. This is verified during implementation.

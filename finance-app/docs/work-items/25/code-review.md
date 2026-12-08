# Review

**Issue:** #25  
**Stage:** implementation

## Round 1

Diff: `git diff claude-101...feature/25-minimal-workflows` (a3bbcd4, 0711a4c). Checked against `requirements.md`, `design.md`, and ADR-0005.

### Verdict

[x] APPROVE  
[ ] REQUEST_CHANGES  
[ ] NEEDS_REVISION

### Findings

#### Blocking
- None.

#### Non-blocking / suggestions
1. **Rerunning the first stage of `fix` repeats the start actions.** `start_publish` runs whenever `START == STAGES[0]`. So `--from unit_test` or `--stage unit_test` on a `fix` run that has already started does three things again:
   - adds a second "work item started" handoff line;
   - makes a second `docs: start` commit, because the handoff changed;
   - re-sets the status rows. `backlog.py status` and `features_status.py start` are idempotent, so these rows are unharmed.

   `full` behaves the same on `--stage spec` today. But `unit_test` is more likely to be rerun than `spec`, so the extra commits will show up more often. FR-5 says only that a run that "resumes later" must not repeat the start actions, so this is not a defect. A possible later fix: skip the start block when the state file already records this workflow.
2. **The template placeholder passes the pre-flight check.** `templates/request.md` has `- [ ] ...` under `## Acceptance criteria`, and `has_criteria` counts it. A request copied from the template with that section unfilled would start a `fix` run. Possible fixes: make the placeholder a non-list line, or reject `...` in `has_criteria`.
3. **Test case 17, second half, cannot tell whether the `full`-only guard is there.** In `fix`, a document-based `COMPLETED` (`spec` or `design`) is not a `fix` stage, so `stage_index` returns -1 and the run starts at `STAGES[0]` with or without the guard. The guard is defensive, and nothing in the suite can observe it. This is acceptable. Read the design's case 17 note "in `fix` the same file is ignored" as a smoke check, not proof.

### Requirements coverage

- FR-1, FR-2, FR-3, FR-6 and FR-7: implemented as the design describes. Test cases 3, 6, 7, 10, 11, 12, 13, 14, 15, 16 and 19 cover them.
- FR-4: covered by cases 4, 8, 9 and 18. Pre-flight stays free: case 8 shows no agent call and HEAD unchanged.
- FR-5: covered by case 5. The start commit is the first commit on the branch, contains the backlog row and the handoff, and the branch is pushed.
- FR-8: updated `docs/agentic-workflow.md` (Workflows table, flag row, "Testing the orchestrator"), `CLAUDE.md` and `templates/request.md`.
- FR-9: the suite is in `.claude/orchestration/tests/` with fixtures in `tests/fixtures/`. It runs 21 cases (60 checks) in about 36 s, offline.
- Unchanged `full` behaviour: case 2 compares all 13 `full` prompts, including the test-defect and review-round prompts, with the fixture captured before the change. Both match. `test-walls.sh` 91/91 and `test-status-wiring.sh` 48/48 pass.

### Notes

- The only intended change in `full` is the handoff start line, which now ends `(workflow full)` (FR-7). The state file also gains the `workflow` field (FR-3).
- `--force` with a different workflow reuses `completed` from the old workflow's state. When that stage is not in the new list, the run starts at the new list's first stage. Acceptable, since `--force` is an explicit override.
- No new decision for `docs/adr/`. ADR-0005 covers it.

## Round 2

Fixes for round 1's notes 1 and 2. Note 3 stays as written.

1. `start_publish` skips the start actions when `docs: start <Feature> (#<item>)` is already in the branch history. The check uses the commit rather than the state file, so a start that failed in `set_item_status` is retried. This applies to `full` as well (`--stage spec` reruns). Test case 22.
2. `has_criteria` ignores the template placeholder (`- ...` or `- [ ] ...`). Test case 8.

`test-orchestrate.sh` 64/64, `test-walls.sh` 91/91, `test-status-wiring.sh` 48/48.

### Verdict

[x] APPROVE

# Design Review

**Issue:** #18  
**Status:** Closed — accepted changes applied to design.md

Record only; the live design is `design.md`.

## Alignment with requirements

- Requirements 1–16 are covered: component 1 covers req 1–11, component 2 covers req 13–14, and component 3 covers req 12 and 15–16.
- **One addition beyond the requirements:** an unknown argument exits 2. This is the shell convention for misuse, and it is flagged in the design.
- **Req 9, "any directory inside the repository", is met more widely than asked.** The script finds the repository from its own location, so it also works from outside the repository.

## Simplicity

- **One script, one function, no new state file.** The status view reads only what branches already hold.
- **`start_publish` reuses `resolve_request` and `handoff_log`.** Copying the request earlier does not change `stage_spec`.
- **Agents' git rights are unchanged.** `git push` is still denied in every role's settings. Only the orchestrator process pushes, once per run. `docs/agentic-workflow.md` line 15 ("only the orchestrator touches git history") stays true.

## Correctness / completeness

1. **The `for-each-ref` glob missed nested branch names.** `'refs/remotes/origin/feature/*'` is matched as a glob, so `feature/x/y` could be skipped. It now uses the prefix `refs/remotes/origin/feature/`.
2. **Push errors were thrown away.** With `2>/dev/null`, the warning gave no reason, such as auth, network or a rejected non-fast-forward. Stderr is now captured, and its first line is shown in the warning.
3. **Test 8 did not check what stays out of the start commit.** `pipeline/REQUEST_<F>.md` is not gitignored, and it is committed later by the spec stage's `git add -A`, as it is today. The start commit must hold only the two item files, so test 8 now asserts that the request is absent from it.
4. **Checked, no change needed:**
   - **Pre-flight and the start commit agree.**
     - An untracked `$REQUEST_DOC` already fails pre-flight, because it is dirty under `$WI`. So the start commit can only add the copy from `pipeline/REQUEST_<F>.md`, or a dirty handoff, which pre-flight allows under `$PI/`.
     - `git commit -- <paths>` cannot sweep in other files.
   - **Pipeline handoffs do get ticked boxes.** #13's handoff has 6. So the stage column is useful for pipeline items too, and `-` is only the fallback for a minimal handoff.
   - **A re-run from spec appends another "work item started" log line** and makes one small commit. This is accepted: the pipeline log is history.
   - **`--prune` deletes only remote-tracking refs**, which is within req 8.
   - **The remote uses HTTPS**, so a credential prompt is possible. `GIT_TERMINAL_PROMPT=0` makes the push fail fast, and the failure is then logged.

## Accepted changes applied to design.md

- Component 1, step 3: the `for-each-ref` prefix replaces the glob.
- Component 2: the push captures stderr into the warning.
- Test approach 8: assert that `pipeline/REQUEST_Test18.md` is not in the start commit.

## ADR

None extracted. No significant decision is beyond what `design.md` records.

## Verdict

[ ] Approved  
[x] Approved with changes (listed above and applied)  
[ ] Needs revision

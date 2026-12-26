# Test Plan: 018 - Cross-branch status view for work items

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

All tests run in a scratch clone, under `$SCRATCH`, of `feature/18-status-view`. Its `origin` is a scratch bare repository, so **nothing is pushed to the real remote**. A clone is used instead of a worktree because worktrees share the real `origin` config. The clone and bare repository are deleted afterwards.

**Status view** (fixtures pushed to the bare repository). Every fixture branch starts from a `claude-101` fixture that holds an inherited handoff, #1:

| Branch | Content |
|--------|---------|
| `feature/a` | Handoff #5: Request and Design checked, 2 open items, Feature and Last updated set |
| `feature/b` | No handoff |
| `feature/c` | Handoffs #3 and #12; #12 has no checked box and `- None` as its open item |
| `feature/d` | Minimal pipeline handoff (no Status, no Last updated) |
| `other` | A handoff (must not be listed) |

Checks:

1. The output is ordered #3, #5, #12, then `feature/d`'s item. The fields match, including `Design`, `open:2`, `-` and `open:0`. `feature/b`, `other` and the inherited #1 are absent.
   - **1b.** With `STATUS_BASE=origin/nope`: a warning is printed, and inherited #1 is listed for every branch.
2. Run from `/` with the full path, the output is the same (req 9).
3. With `--no-fetch` after a new fixture push, the new item is absent. After a normal run, it is present.
4. With `origin` pointed at a missing path: a warning on stderr, the existing refs are listed, and the exit code is 0.
5. **Read-only:** `git status --porcelain`, `HEAD`, `refs/heads` and the stash list are identical before and after a run.
6. A copy of the script in a non-git folder exits 1. `-h` exits 0. `--bogus` exits 2.
7. With every `feature/*` branch deleted on the bare repository, the script prints `no in-flight work items` and exits 0.

**Orchestrator** (same scratch clone, fake `claude` as in #17, test 6):

8. Start at spec with an uncommitted `pipeline/REQUEST_Test18.md`:
   - the first new commit is `docs: start Test18 (#98)` and contains exactly `docs/work-items/98/request.md` and `pipeline/work-items/98/handoff.md`;
   - `pipeline/REQUEST_Test18.md` itself is not in that commit;
  - the fake `claude` records `git ls-remote origin feature/Test18` when it is invoked, and the branch is already there.
9. With `origin` unreachable, the warning is logged and the spec stage still runs and commits.
10. `hooks/test-walls.sh` still passes 61 out of 61.
11. `bash -n` passes on both scripts. `shellcheck` is run if it is installed.

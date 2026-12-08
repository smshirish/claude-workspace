# Requirements review: #24

**Date:** 2026-12-08 · **Verdict:** APPROVE with changes (applied to `requirements.md`)

## Changes applied

1. **Deny-rule bypass (FR-6, AC 8):** the spec agent denies `Bash(mvn *)` and `Bash(npx *)`, the reviewer `Bash(npx *)`. If permissions are checked against the wrapped command, the wrapper would no longer match those rules. FR-6 now names `permissions.deny` along with the guard hooks; AC 8 tests a denied covered command.
2. **`cd <dir> &&` prefix (FR-3):** the documented E2E command is `cd e2e && npx playwright test`; without this it would never be wrapped. Other compound commands are still left alone.
3. **Docs that pipe covered commands (FR-7):** `CLAUDE.md` Lean Commands and `project-guide.md` show `mvn test | grep …` and `mvn … -q`. Agents following them would skip the hook and get no log. They switch to plain forms. The workspace-level `CLAUDE.md` is out of scope.
4. **`git status` dropped (FR-3):** it runs often and its output is short. Each run would add a log and push the failure logs the agent needs out of the 50-log limit. User decision.

## Considered, not changed

- **Keep a log only when output is cut:** fewer logs, but changes the decision that full output is always logged. The user chose to drop `git status` instead.
- **Wrap piped commands too:** would close the last no-log case, but reverses a user decision. Agents are told to stop piping covered commands (FR-7), so the case should be rare.
- **Quiet flags (`-q`, `--oneline`):** removed earlier by user decision. The full log is the point.

## Scope check

- No requirement beyond the request and decisions. `orchestrate.sh`'s own `mvn` calls run outside Claude and are not affected.

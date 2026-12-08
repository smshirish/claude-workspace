# Requirements: Reduce CLI output in context

**Issue:** #24 · **Backlog:** B-28 · **Goal:** process

## Scope

Noisy shell commands run by Claude in finance-app run unchanged. Their full output goes to a log file, and only an excerpt taken from that log goes into the context. The agent can read the log when it needs more. On a failure, the agent finds the cause in the log and does not rerun the command to see more output. This applies to interactive sessions (new workspace-root `.claude/settings.json`, because sessions start at the workspace root, which holds only finance-app) and to the five pipeline agents (`.claude/orchestration/settings/*.json`).

Out of scope: shortening Claude's replies; commands outside finance-app; non-Bash tools (Read, Grep); third-party filters (`rtk`).

## Functional requirements

**FR-1 Output cap**
- `BASH_MAX_OUTPUT_LENGTH` is set to `2000` in the `env` block of the workspace-root `.claude/settings.json` and of every pipeline agent settings file.

**FR-2 Log-and-excerpt hook**
- A PreToolUse hook on Bash wraps commands that match FR-3, without asking or blocking.
- The wrapped command:
  - runs the original command unchanged: no quiet flags or changed arguments, so the log is complete
  - writes its full stdout and stderr to a log file (FR-5)
  - prints an excerpt (FR-4) and the log path
  - exits with the original command's exit code
- Commands that do not match FR-3 run unchanged.

**FR-3 Commands covered**
- **Maven:** `mvn` compile, test, verify, package and install goals.
- **git:** `git log`, `git diff` and `git show`. `git status` is not covered (short output; its logs would push older logs out).
- **Playwright:** `npx playwright test`.
- **npm:** `npm install`, `npm ci` and `npm run build`.
- A covered command preceded by `&&`-joined setup segments (`cd`, `source`, `.`, `export`) is covered (e.g. `cd e2e && source ../bin/env.sh && npx playwright test`, the e2e rule's form).
- Not wrapped:
  - Other compound commands (`;`, `||`, or several commands joined by `&&`).
  - Commands that already pipe (`|`) or redirect (`>`, `2>`) their output. Only the cap applies to them.
  - Long-running servers (`mvn spring-boot:run`).

**FR-4 Excerpt**
- **Success:** at most 5 lines: the tool's own summary line (e.g. Maven `Tests run: …, Failures: 0`, Playwright `N passed`) and the log path.
- **Failure:** the log path, plus for each failing test or build error:
  - its name
  - the assertion or error message
  - the first lines of its stack trace
- The whole excerpt fits within the FR-1 cap. If it would not, it is cut and says how many failures were left out.
- **git:** the first lines of the output, up to the cap, followed by the line count and the log path when the output was cut.

**FR-5 Log files**
- **Pipeline runs:** logs go to `pipeline/work-items/<id>/logs/`. The orchestrator tells the hook the work-item id.
- **Interactive sessions:** logs go to `pipeline/logs/`.
- Each log starts with a header: the command as written, the folder it ran in, and the start time. Its last line is the exit code.
- Each log file name contains a timestamp and the command name, e.g. `20261208-142301-mvn-test.log`.
- After each new log, only the newest 50 are kept in that folder.
- Both folders are gitignored.
- Agents can read the logs, including the read-only reviewer agent.

**FR-6 Safety**
- The hook never changes the command or its arguments, only where its output goes.
- The existing guard hooks (`role-guard.sh`, `policy.sh`) and each agent's `permissions.deny` rules (e.g. `Bash(mvn *)`, `Bash(npx *)`) apply to the command as the agent wrote it. Wrapping a command cannot be used to get around them: a command an agent may not run is never wrapped into one it may run.
- If the hook itself fails, the original command runs unchanged.

**FR-7 Documentation**
- `docs/agentic-workflow.md` and `CLAUDE.md` describe the cap, the hook, the commands it covers, and where the logs are.
- Docs that show these commands quieted or piped use the plain form instead, so the hook covers them: the Lean Commands in `CLAUDE.md` and the commands in `.claude/agents/project-guide.md`. (The workspace-level `CLAUDE.md` is outside finance-app and is not changed.)
- `CLAUDE.md` and the pipeline agent rules (`.claude/rules/*.md`) tell the agent: on a failure, search or read the log at the path given (grep, or Read with offset). Do not rerun the command to get more output. Rerun only after changing code or setup.
- The `CLAUDE.md` token rules no longer ask the model to quiet or filter these commands itself (no `-q`, no `| grep`/`| tail`).

## Acceptance criteria

1. The workspace-root `.claude/settings.json` and all five agent settings files set `BASH_MAX_OUTPUT_LENGTH=2000` and register the hook.
2. A hook test script, like `test-walls.sh`, feeds sample commands to the hook and checks the result:
   - each FR-3 command is wrapped, with the original command text unchanged inside the wrapper
   - piped or redirected commands, `mvn spring-boot:run` and unlisted commands are unchanged
3. A successful `mvn test` adds no more than 5 lines to the agent's output, and the log file holds the full output.
4. A `mvn test` with one failing test shows the test name, the assertion message and the log path, and exits non-zero.
5. After the failing `mvn test` of AC 4, the log holds the failing test's full stack trace, the header (command, folder, start time) and the exit code as its last line.
6. A pipeline run (simulated with a work-item id set) writes to `pipeline/work-items/<id>/logs/`. An interactive run writes to `pipeline/logs/`.
7. With 50 logs already in a folder, one more run still leaves 50 files, and the oldest one is gone.
8. A covered command blocked for an agent by `role-guard.sh` or by a `permissions.deny` rule (e.g. `mvn test` for the spec agent) is still blocked after the hook runs.
9. `git status -s` shows no log files. `cd e2e && npx playwright test` is wrapped; `git status` is not.
10. Existing `test-walls.sh` cases still pass.
11. `CLAUDE.md` and every pipeline agent rules file have the read-the-log-on-failure rule (FR-7).

## Open items

- None

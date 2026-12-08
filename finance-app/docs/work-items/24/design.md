# Design: Reduce CLI output in context

**Issue:** #24 · **Requirements:** [requirements.md](requirements.md)

## Overview

A PreToolUse hook puts a small runner, `runlog`, in front of covered commands. The runner runs the command exactly as written, writes all of its output to a log file, and prints only an excerpt plus the log path. `BASH_MAX_OUTPUT_LENGTH=2000` caps everything else.

```
agent: cd e2e && npx playwright test
hook:  cd e2e && <FA>/.claude/hooks/runlog.py -- npx playwright test
```

`<FA>` is the absolute path of `finance-app`.

## Components

| File | Role |
|------|------|
| `.claude/hooks/runlog-hook.sh` (new) | PreToolUse hook (bash + jq). Decides whether to wrap and returns `updatedInput`. |
| `.claude/hooks/runlog.py` (new, executable) | Runner: runs the command, writes the log, prints the excerpt, keeps 50 logs. |
| `.claude/hooks/test-runlog.sh` (new) | Tests for the hook and the runner (no paid runs). |
| `/workspaces/claude-workspace/.claude/settings.json` (new) | Interactive: `env.BASH_MAX_OUTPUT_LENGTH`; Bash hook `"$CLAUDE_PROJECT_DIR"/finance-app/.claude/hooks/runlog-hook.sh`. |
| `.claude/orchestration/settings/*.json` (5) | Same `env` entry. A second PreToolUse Bash hook entry after `role-guard.sh`. |
| `.claude/orchestration/orchestrate.sh` | Exports `RUNLOG_WORK_ITEM=$ITEM` and `RUNLOG_SETTINGS=<stage settings file>` with the existing `ROLE_GUARD_*` variables. |
| `.claude/orchestration/hooks/role-guard.sh` | Unwraps the runner prefix before checking a Bash segment (see Hook interplay). |
| `/workspaces/claude-workspace/.gitignore` | Adds `finance-app/pipeline/logs/` and `finance-app/pipeline/work-items/*/logs/`. |
| Docs (FR-7) | Update `CLAUDE.md`, `.claude/agents/project-guide.md`, `.claude/rules/{dev,testing,e2e,reviewer,spec}.md` and `docs/agentic-workflow.md`. |

The hook files live under `.claude/`, which headless agents cannot write. An agent therefore cannot change its own hook.

**Versioned, no copies (user, 2026-12-08):** the hook, the runner and the workspace-root `settings.json` are all committed. The user runs the workspace on several PCs, and `git pull` is the only sync. The settings refer to the hook through `$CLAUDE_PROJECT_DIR`, so no path depends on the machine. Each PC needs `jq` and `python3`, which the pipeline already requires. Nothing is copied or synced at startup. `~/.claude/settings.json` is read only for its deny/allow rules and is never required.

## Data flow / behaviour

### Hook (`runlog-hook.sh`)

Any error exits 0 with no output, so the original command runs unchanged (FR-6).

1. Not `Bash`: exit.
2. Split off an optional setup prefix: `&&`-joined segments that each start with `cd`, `source`, `.` or `export` (e.g. `cd e2e && source ../bin/env.sh && `, the e2e rule's form). What remains is the *body*. Any other segment before the body → not wrapped.
3. Leave the command alone (no output) if any of these holds:
   - it contains a newline, `|`, `;`, `&` other than the one `&&`, `>`, `<`, `` ` `` or `$(`
   - it is already wrapped
   - the body does not match a covered pattern:
     - `mvn …` with a `compile|test|verify|package|install` goal, and not `spring-boot:run`
     - `git log|diff|show …`
     - `npx playwright test …`
     - `npm install|i|ci|run build …`
4. **Deny mirror.** Permission rules are checked against the command the hook returns, not the original. A wrapped `mvn test` would therefore no longer match `Bash(mvn *)`.
   - The hook reads the `Bash(...)` deny rules from `$RUNLOG_SETTINGS` (pipeline). Interactively it reads them from the workspace `.claude/settings.json`, `.claude/settings.local.json` and `~/.claude/settings.json`.
   - If the `cd` part or the body matches a deny rule, the hook leaves the command alone and the deny rule blocks it as usual.
   - Rules are matched as globs; legacy `X:*` is read as `X*`.
5. **Allow mirror (interactive only).** Allow rules also stop matching once a command is wrapped.
   - With `$RUNLOG_SETTINGS` set (pipeline), the hook returns no decision; `role-guard.sh` decides.
   - Interactively, if the body matches an allow rule from the same files, the hook returns `permissionDecision: "allow"`. Deny and ask rules are still applied after hooks.
   - Otherwise it returns no decision, and the usual prompt shows the wrapped command.
6. Output: `updatedInput` = the full original `tool_input` with `command` = `[<prefix>]<FA>/.claude/hooks/runlog.py -- <body>`.
   - The body is passed as ordinary shell words. The runner gets the exact argv the shell would have run, so quoting needs no special handling.
   - The prefix stays outside the runner, so `cd` and sourced variables apply as before.

### Runner (`runlog.py`)

- **Log folder:** `$RUNLOG_WORK_ITEM` set → `<FA>/pipeline/work-items/<id>/logs/`; otherwise `<FA>/pipeline/logs/`. The folder is created if missing.
- **File name:** `YYYYMMDD-HHMMSS-<word1>-<word2>.log` (e.g. `…-mvn-test.log`, `…-playwright-test.log`). On a name clash, `-2`, `-3` and so on are added.
- **Log content:**
  - header: `# cmd: <shlex-joined argv>`, `# cwd: <dir>`, `# start: <ISO time>`
  - then stdout and stderr, merged in order, with ANSI colour codes removed (Maven colours `[ERROR]`, which broke matching)
  - last line: `# exit: <rc>`
- **Run:** `subprocess` with argv, no shell; stdin is passed through. The runner exits with the command's exit code. If the command cannot be started, it exits 127 with a one-line message.
- **Path first, log as it runs:** the runner prints `log: <path>` as its first line, before starting the command. It writes output to the log as it arrives.
- **Killed by a timeout:** if the Bash tool kills the runner (timeout or interrupt), the agent has already seen the path and the log holds everything up to that point. On SIGTERM or SIGINT the runner passes the signal on to the command, writes `# exit: killed (<signal>)` and exits.
- **Retention:** after writing, the runner deletes the oldest `*.log` files until 50 remain in that folder.
- **Excerpt:** at most 1800 characters, so the excerpt plus the log-path line stays within the 2000 cap. The `log:` line comes first (see above).

| Kind | Success | Failure |
|------|---------|---------|
| mvn | Last `Tests run: … Failures …` total line, `BUILD SUCCESS` | Each `<<< FAILURE!`/`<<< ERROR!` test line + the next message line + 3 `at` lines + the last `Caused by:` line of its stack (root cause of Spring context errors); `[ERROR] …java:[l,c]` compile errors; `BUILD FAILURE` |
| playwright | `N passed (…)` line | Each numbered failure from its header: non-blank lines up to 14, code frame dropped except the `>` line, stopping at `Error Context`; the summary lines |
| npm | Last line matching `added|up to date|built` | `npm ERR!`/`error` lines |
| git | Output from the start, up to the limit | Same |
| Fallback | Last 3 lines | Last 20 lines |

- Excerpt lines are cut to 300 characters (one Spring error line is 2400+ and would use the whole budget).
- If the excerpt would go over the limit, whole failure blocks are dropped and the excerpt ends with `… <n> more failures in log`.
- git output that is cut ends with `… <total> lines in log`.

### Hook interplay

Matching PreToolUse hooks run in parallel. The docs do not say which input each hook sees, nor how one hook's `updatedInput` combines with another hook's `allow`.

- `role-guard.sh` strips a leading `<FA>/.claude/hooks/runlog.py -- ` from each segment before checking it. It therefore makes the same decision whether it sees the original or the wrapped command.
- `runlog-hook.sh` adds no decision in the pipeline (step 5): `role-guard` already allows or denies there.

## Test approach

`test-runlog.sh` (no paid runs), wired like `test-walls.sh`:
1. **Wrap cases:** each FR-3 pattern, with and without `cd e2e &&`. The command is wrapped and the body is kept word for word.
2. **No-wrap cases:**
   - pipes, redirects and `;`
   - `mvn spring-boot:run` and `git status`
   - unlisted commands and commands already wrapped
3. **Deny mirror:** with `RUNLOG_SETTINGS=spec-agent.settings.json`, `mvn test` and `npx playwright test` are not wrapped, while `git log` is. With `reviewer-agent`, `npx playwright test` is not wrapped (AC 8).
4. **Allow mirror:** with a settings file allowing `Bash(mvn test*)`, the hook returns `allow` for `mvn test` and no decision for `npm ci`.
5. **Runner** with fake `mvn`, `npx`, `npm` and `git` scripts on `PATH` that print sample output from fixtures. The Maven and Playwright fixtures are captured once from real runs, one passing and one with a deliberately failing test, in a scratch copy:
   - success prints 5 lines or fewer (AC 3)
   - a failure shows the test name, message and log path and keeps the exit code (AC 4)
   - the log has the header, the full stack trace and `# exit:` (AC 5)
   - logs go to the pipeline folder when `RUNLOG_WORK_ITEM` is set and to `pipeline/logs/` otherwise (AC 6)
   - with 50 logs present, one more run still leaves 50 and the oldest is gone (AC 7)
   - a long excerpt is cut with the `more failures` line
   - a fake command that sleeps, sent SIGTERM: the path was printed first, the log ends `# exit: killed (SIGTERM)`, and the child is gone
6. **`test-walls.sh`:** add wrapped variants. The dev agent's wrapped `mvn test` is allowed; the spec agent's wrapped `mvn test` is denied. All existing cases still pass (AC 8, AC 10).
7. **Real `mvn test`:** run once through `runlog.py` in the repo. The excerpt is 5 lines or fewer and the log is complete.
8. **One cheap live check** (`claude -p --model haiku`, dev-agent settings, scratch clone):
   - `git log` produces a log file and a short result
   - `seq 1 5000` is cut by the cap
   - this confirms the hooks combine as designed and the `env` cap applies to headless agents
9. **Docs check:** `grep` finds the read-the-log rule in `CLAUDE.md` and in each rule file (AC 11), and finds no `mvn … |` or `-q` advice (FR-7).

## Risks / open questions

- **Hook merge behaviour is not documented.** Test 8 (2026-12-08, Claude Code 2.1.337, Haiku, dev-agent settings) confirmed it: `role-guard.sh` returned `allow` on the original `mvn test`, `runlog-hook.sh`'s `updatedInput` was applied, the wrapped command ran, the log was written to `pipeline/work-items/<id>/logs/`, and an uncovered 5000-line `cat` came back as a 2 KB preview. The fallback (role-guard calls runlog-hook) is not needed. Re-run test 8 after a Claude Code upgrade if logs stop appearing.
- **Interactive auto mode** may refuse a changed call ("auto mode can deny the changed call"). The user would see that as a prompt or a block. The test of record is the pipeline run.
- **`bashOutputMaxChars`,** if set anywhere, overrides `BASH_MAX_OUTPUT_LENGTH`. Neither settings file sets it.
- **Rule matching is approximate.** The deny/allow mirror uses glob matching, not Claude Code's matcher. For the covered commands and the current rules (`Bash(mvn *)`, `Bash(npx *)`, `Bash(mvn test*)`) the results are the same. The risk is limited because deny rules decide on the original command: in the worst case the hook leaves a command unwrapped.

## Related ADRs

- [ADR-0004: Command output goes to a log; the context gets an excerpt](../../adr/0004-command-output-log-and-excerpt.md)

## Agentic instructions

Standard rules from `templates/design.md`. This work item changes `.claude/`, so it is built interactively, not by the pipeline: headless agents cannot write `.claude/`.

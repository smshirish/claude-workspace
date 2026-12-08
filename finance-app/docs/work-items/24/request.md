# Request

**Issue:** #24
**Title:** Reduce CLI output in context

## Original idea

From [I-14](../../ideas.md#i-14-reduce-cli-output-in-context-2026-12-07) (2026-12-07): output from builds, test runs and git fills the context. The token rules in `CLAUDE.md` work only if the model remembers them.

Backlog: B-28 in `docs/backlog.md` (process).

## Why

- Each successful `mvn test` or `git log` adds hundreds of lines that are never read again; every later turn pays for them.
- Headless pipeline agents run many builds per stage, so the cost multiplies.
- A hook and a setting are deterministic; a prompt rule is not.

## Rough scope

- Hard cap on Bash output size (`BASH_MAX_OUTPUT_LENGTH`).
- PreToolUse hook that wraps noisy commands: full output to a log file, a short excerpt to the agent.
- Applies to interactive sessions and to the pipeline agents.

## Decisions (user, 2026-12-08)

- Scope: interactive sessions and all pipeline agents.
- Hook wraps commands silently (no block-and-retry). Commands run unchanged (no quiet flags): the full log is written and the agent gets an excerpt from it (user, 2026-12-08).
- Cap about 2000 characters.
- Commands: Maven, git (log, diff, show; not status — review, 2026-12-08), Playwright, npm.
- Full output always goes to a log file; the agent gets an excerpt and the log path.
- On a failing test run: failures plus the log path. The goal: on a failure the agent reads the log, so the step does not need to run again (user, 2026-12-08).
- Logs per work item for pipeline runs, `pipeline/logs/` for interactive sessions; keep the newest 50.
- Commands the agent already pipes or redirects are left alone.
- Not chosen: third-party `rtk`; "caveman" reply-shortening skills (they do not touch command output).

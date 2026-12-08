# ADR-0004: Command output goes to a log; the context gets an excerpt

**Status:** Accepted
**Date:** 2026-12-08
**Related work item:** #24

## Context

Builds, test runs and git output fill the context of interactive sessions and pipeline agents. Prompt rules ("use `-q`", "pipe through grep") depend on the model remembering them. They also lose detail: after a failure the agent reruns the command to see more output.

## Decision

- A PreToolUse hook (`.claude/hooks/runlog-hook.sh`) runs covered commands through a runner (`.claude/hooks/runlog.py`). The covered commands are Maven, git log/diff/show, Playwright and npm.
- The runner runs the command unchanged, with no quiet flags, and writes the full output to a log file. Pipeline runs log to `pipeline/work-items/<id>/logs/` and interactive sessions to `pipeline/logs/`; the newest 50 logs are kept.
- The agent sees the log path and an excerpt: the summary on success; failures with messages and the first stack lines on failure.
- On a failure the agent reads the log; it does not rerun the command to get more output.
- `BASH_MAX_OUTPUT_LENGTH=2000` caps all other Bash output.
- Agents and docs do not quiet or pipe covered commands themselves; doing so skips the log.
- Permission rules are checked against the command the hook returns, so the hook applies deny rules itself and never wraps a denied command.

## Consequences

- Positive: a successful build or test run costs a few lines of context; failures need no rerun.
- Positive: the behaviour lives in a versioned hook, not in prompts, so it is the same on every machine and for every agent.
- Negative: the command the harness runs differs from the one the agent wrote. A rule or hook that inspects Bash commands must allow for the runner prefix (as `role-guard.sh` does).
- Negative: piped or compound commands are not covered and get no log.
- Neutral: adding a command to the covered list means extending the hook pattern and adding an excerpt rule.

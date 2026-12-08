# Design review: #24

**Date:** 2026-12-08 · **Verdict:** APPROVE with changes (applied to `design.md`)

## Changes applied

1. **Allow mirror contradiction:** step 5 returned `allow` from `$RUNLOG_SETTINGS`, while Hook interplay said the hook adds no decision in the pipeline. Now the allow mirror is interactive only; in the pipeline `role-guard.sh` alone decides.
2. **Timeouts lost the log path:** the path was printed only at the end, so a command killed by the Bash tool's timeout left the agent without it, and the agent would rerun the command. This defeated the requirement goal. The path is now printed first and the log written as the command runs; on SIGTERM or SIGINT the signal is passed to the child and `# exit: killed` is recorded. Test step 5 covers it.
3. **Fixture realism:** the excerpt rules for Maven and Playwright depend on exact output formats. The fixtures are now captured from real passing and failing runs, not written by hand.
4. **ADR-0004:** command output going to a log, with an excerpt in the context, applies to every agent and every future command, and would surprise a future agent. It is linked from `design.md`.

## Checked, no change

- **Requirements coverage:**
  - FR-1: `env` in 6 settings files
  - FR-2, FR-3: hook steps 1–3 and 6
  - FR-4: excerpt table
  - FR-5: log folder, name, header, retention, gitignore
  - FR-6: deny mirror, role-guard unwrap, exit 0 on error
  - FR-7: the docs row
  - AC 1–11 map to test steps 1–9.
- **Deny bypass closed:** deny rules are checked against the returned command. The hook checks the original against them and does not wrap a denied command, so the rule still blocks it.
- **Quoting:** passing the body as shell words gives the runner the exact argv, with no re-quoting.
- **Working directory:** the `cd` prefix stays outside the runner, so it carries over between commands as before.
- **No self-modification:** the hook and runner are under `.claude/`, which headless agents cannot write.
- **Multi-PC:** everything is versioned; paths go through `$CLAUDE_PROJECT_DIR`.

## Considered, not changed

- **One combined hook** (role-guard calls runlog) instead of two parallel hooks: it would avoid the undocumented merge but couple the two scripts. It stays as the documented fallback if live test 8 shows the merge drops `updatedInput`.
- **Wrap piped commands:** reverses a user decision; FR-7 removes the piped forms from the docs.
- **`bashOutputMaxChars` instead of `BASH_MAX_OUTPUT_LENGTH`:** the requirement names the env var, and neither setting is set elsewhere.

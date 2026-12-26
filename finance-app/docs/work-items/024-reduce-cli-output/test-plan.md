# Test Plan: 024 - Reduce CLI output in context

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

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

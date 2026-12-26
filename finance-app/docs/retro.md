# Retrospective Lessons

- Keep project-wide state separate from task-specific execution records.
- Never edit `## Original request` in a `request.md`: the pipeline treats it as the marker that the spec stage is complete.
- After changing a prompt in `orchestrate.sh`, recapture the fixture (`CAPTURE=1 .claude/orchestration/tests/test-orchestrate.sh`) and review its diff.
- Orchestrator tests run in a clone of the committed HEAD: files moved but not committed are missing there unless the test setup copies them.

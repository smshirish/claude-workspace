# Test Plan: 025 - Minimal pipeline workflows for small changes

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

- **Automated:** `test-orchestrate.sh`, cases 1–21 above, plus the existing `test-walls.sh` and `tools/ai/test-status-wiring.sh` unchanged.

  | Acceptance criterion | Cases |
  |---|---|
  | `fix` stage order | 3 |
  | default unchanged | 1, 2, 13, 14, 15, 17, 20 |
  | unknown workflow | 6 |
  | invalid stage | 7 |
  | criteria pre-flight | 8 |
  | prompts | 4 |
  | resume `fix` | 10 |
  | workflow mismatch | 11 |
  | start actions | 5 |
  | manual dev fix | 12 |
  | legacy state | 14 |
  | suite itself | all |

- **Golden prompts:**
  - Case 2's expected strings are captured from the current `orchestrate.sh` (on `claude-101`) before it is edited.
  - The suite's fake records them, and the volatile parts are replaced by placeholders: the feature, the item and absolute paths.
  - They are committed as `.claude/orchestration/tests/fixtures/prompts-full.txt`.
  - `CAPTURE=1 test-orchestrate.sh` rewrites the fixture. Use it only when a prompt is changed on purpose; the diff of the fixture is then reviewed in the commit.
- **Live check (optional, at the user's discretion):** one cheap real `fix` run on B-30 later, as the first real use. Not part of this item.

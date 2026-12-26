# Test Plan: 016 - Project documentation restructure: maintenance (ideas → goals → backlog) and current-state docs

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

There is no unit, MockMvc or E2E testing, because no code changes. Verify with these checks, run from `finance-app/`:

```bash
# 1. No stale references outside history
grep -rnE "projectplan\.md|project-initiation-goal|\.claude/context" \
  --exclude-dir={archive,ai,target,node_modules,.git,work-items} --exclude-dir=resources . \
  | grep -v "archive/\.claude/context"          # expect: no output

# 2. README index links resolve
grep -oE "\]\(([^)#]+)\)" README.md | sed -E 's/\]\((.*)\)/\1/' | while read -r p; do [ -e "$p" ] || echo "MISSING $p"; done

# 3. Traceability: every backlog Goal exists in goals.md (or is "process")
for g in $(grep -oE "G-[AB][0-9]+" docs/backlog.md | sort -u); do grep -q "$g" docs/goals.md || echo "UNKNOWN $g"; done

# 4. Every accepted idea points at an existing goal
for g in $(grep -oE "accepted → [^|]*" docs/ideas.md | grep -oE "G-[AB][0-9]+" | sort -u); do grep -q "$g" docs/goals.md || echo "UNKNOWN $g"; done

# 5. Deleted files are gone
ls docs/projectplan.md project-initiation-goal.md 2>&1 | grep -c "No such"   # expect: 2
```

Manual checks:

- `features.md` has rows 1.0 to 2.7.
- `architecture.md` has the Domain Model and CSV Import Format sections.
- In `ai-workflow.md`, the stage names match `agentic-workflow.md` line 1.

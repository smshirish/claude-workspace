# FR-5 prototype — per-role wall policy. Sourced by role-guard.sh and stage-check.sh.
# Mirrors .claude/orchestration/settings/<role>.settings.json (deny/allow), keyed on subagent name.
# Globs are bash patterns matched against repo-relative paths / whole Bash segments ('*' crosses '/').

ROLES="spec-agent unit-test-agent dev-agent reviewer-agent e2e-agent"

# Paths each role must never write (Edit/Write/NotebookEdit + post-stage diff backstop).
# .claude/** is denied for every agent (orchestrator-owned).
declare -A DENY_WRITE=(
  [spec-agent]="src/* e2e/* .claude/*"
  [unit-test-agent]="src/main/* e2e/* .claude/*"
  [dev-agent]="src/test/* e2e/* .claude/*"
  [reviewer-agent]="src/* e2e/* .claude/*"
  [e2e-agent]="src/main/* src/test/* .claude/*"
)

# Bash segments each role may run beyond the shared read-only set. Anything else is denied.
declare -A BASH_ALLOW=(
  [spec-agent]=""
  [unit-test-agent]="mvn\ test* mvn\ test-compile* mvn\ clean\ compile* mvn\ -q\ test*"
  [dev-agent]="mvn\ test* mvn\ compile* mvn\ clean\ compile* mvn\ -q\ test*"
  [reviewer-agent]="git\ diff* git\ log* git\ show*"
  [e2e-agent]="mvn\ spring-boot:run* npx\ playwright* curl\ *localhost* sleep\ * lsof\ * kill\ * pkill\ * bin/start.sh* ../bin/start.sh* bin/stop.sh* ../bin/stop.sh* source\ bin/env.sh source\ ../bin/env.sh .\ ../bin/env.sh"
)

# Read-only commands every role may run (no redirection allowed — checked separately).
READ_ONLY="cd\ * cd ls ls\ * cat\ * head\ * tail\ * grep\ * rg\ * wc\ * pwd jq\ * sort* uniq* cut\ * echo\ * sed\ -n\ * find\ * git\ status* git\ diff* git\ log* git\ show* git\ branch tree\ * test\ * true"

# Denied for every agent regardless of allow lists (substring match on the whole command).
HARD_DENY="git commit|git push|git merge|git reset|git checkout|git rebase|git stash|rm -rf"

# Orchestrator (main session, no agent_type): may only run the stage commit script and read-only cmds;
# may not write source.
ORCH_BASH_ALLOW=".claude/orchestration/hooks/stage-commit.sh\ * bash\ .claude/orchestration/hooks/stage-commit.sh\ *"
ORCH_DENY_WRITE="src/* e2e/*"

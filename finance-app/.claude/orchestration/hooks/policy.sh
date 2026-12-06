# Per-role wall policy. Sourced by role-guard.sh (PreToolUse hook) and stage-check.sh (diff backstop).
# Complements .claude/orchestration/settings/<role>.settings.json (defence in depth: settings deny lists
# stay; the hook adds whole-command Bash checks; the backstop catches writes made through Bash).
# Globs are bash patterns matched against repo-relative paths / single Bash segments ('*' crosses '/').

ROLES="spec-agent unit-test-agent dev-agent reviewer-agent e2e-agent"

# Paths each role must never write. .claude/** is orchestrator-owned for every role.
declare -A DENY_WRITE=(
  [spec-agent]="src/* e2e/* .claude/*"
  [unit-test-agent]="src/main/* e2e/* .claude/*"
  [dev-agent]="src/test/* e2e/* .claude/*"
  [reviewer-agent]="src/* e2e/* .claude/*"
  [e2e-agent]="src/main/* src/test/* .claude/*"
)

# Create-only exceptions to DENY_WRITE: the role may write a path matching these globs only while it
# is not in HEAD (a new file, e.g. unit-test-agent's compile skeletons for types the tests need).
# Committed files stay walled; deleting one is a violation.
declare -A CREATE_ONLY=(
  [unit-test-agent]="src/main/java/*"
)

# Paths a role may delete, only via `git rm [-q] [-r] [-f] [--] <path>...` (explicit paths, no globs or
# '..'). Plain `rm` stays denied; `rm -rf` is in HARD_DENY. Deleting an obsolete class is part of dev's job.
declare -A DELETE_ALLOW=(
  [dev-agent]="src/main/*"
)

# A test-side source with the same relative path as a production source shadows the production class
# on the test classpath (stale stubs broke `mvn test` in #20). Denied for every role; see shadow_of().
TEST_SRC="src/test/java/"; MAIN_SRC="src/main/java/"
shadow_of() { # $1 repo-relative path → prints the counterpart path if $1 is a .java source, else nothing
  case "$1" in
    "$TEST_SRC"*.java) echo "$MAIN_SRC${1#"$TEST_SRC"}" ;;
    "$MAIN_SRC"*.java) echo "$TEST_SRC${1#"$MAIN_SRC"}" ;;
  esac
}

# Bash segments each role may run beyond SHARED. Anything else is denied.
declare -A BASH_ALLOW=(
  [spec-agent]=""
  [unit-test-agent]="mvn\ *test* mvn\ *compile*"
  [dev-agent]="mvn\ *test* mvn\ *compile*"
  [reviewer-agent]=""
  [e2e-agent]="mvn\ spring-boot:run* npx\ * curl\ *localhost* sleep\ * lsof\ * kill\ * pkill\ * bin/start.sh* ../bin/start.sh* nohup\ *start.sh* bin/stop.sh* ../bin/stop.sh* source\ *bin/env.sh .\ *bin/env.sh"
)

# Read-only / harmless commands every role may run. Mutating flags are checked separately.
SHARED="cd\ * cd ls ls\ * cat\ * head\ * tail\ * grep\ * rg\ * wc\ * pwd jq\ * sort* uniq* cut\ * echo\ * printf\ * sed\ -n\ * find\ * git\ status* git\ diff* git\ log* git\ show* git\ branch tree\ * test\ * true mkdir\ * export\ *"

# Denied for every role (substring match on the whole command).
HARD_DENY="git commit|git push|git merge|git reset|git checkout|git rebase|git stash|git add|rm -rf"

#!/usr/bin/env bash
# Drives the Spec -> Requirements review -> Design -> Design review -> Unit Test -> [Skeleton] -> Dev -> Reviewer -> E2E -> Merge
# pipeline for one feature.
# Each stage runs as a separate headless `claude -p` process with its own
# settings.deny scope, so guardrails are enforced by the permission system,
# not by prompt convention.
#
# Usage: orchestrate.sh <FeatureName> --item <issue#> [--workflow full|fix] [--from <stage> | --stage <stage> [--no-loop]] [--e2e | --skip-e2e] [--force|-f]
#   --item <issue#>  work item: documents in docs/work-items/<id>/, agent artifacts in pipeline/work-items/<id>/,
#                    branch feature/<id>; <id> = <NNN>-<slug> (NNN: issue number padded to 3 digits; slug:
#                    FeatureName in kebab-case, max 30 chars)
#   --workflow <w>   stage list to run (default: the stored one when resuming, else full); see Workflows
#   (no flag)        resume after the last completed stage (fresh run if none)
#   --from <stage>   start at <stage>, then continue through the pipeline
#   --stage <stage>  run only <stage>, then exit
#   --no-loop        with --stage reviewer: one review pass, no test/dev fix rounds
#   --e2e            run the (slow) e2e stage without asking; --stage e2e and --from e2e imply it
#   --skip-e2e       go from the last stage before e2e straight to merge, without E2E tests
#                    neither: asks on a terminal, else stops before e2e with exit 3
#   --force, -f      skip prerequisite and foreign-state checks
# Workflows (ADR-005):
#   full  spec requirements_review design design_review unit_test skeleton dev reviewer e2e merge
#   fix   unit_test skeleton dev e2e merge — small fixes; request.md with an "Acceptance Criteria" list is the spec
#   skeleton runs only when unit_test lists missing types in missing-types.md; else unit_test → dev (ADR-006).
#   A run keeps its workflow (stored in workflow-state.json); a different --workflow on an unfinished run needs --force.
#   merge (no agent): status done, "pipeline complete" commit, then tools/ai/merge_branch.sh pushes the
#   branch and merges it into claude-101; the run is marked done only after that succeeds.
#
# Exit codes: 0 pass | 1 stage failed | 2 escalated to human (retries or budget
# exhausted) | 3 checkpoint/state refused | 4 pre-flight failed | 64 usage error
#
# Work item layout (docs/document_map.md):
#   docs/work-items/<id>/      request.md, plan.md, test-plan.md (live),
#                              reviews/{request,plan,test-plan,code}-review.md (records)
#   pipeline/work-items/<id>/  handoff.md (status), cost.md, result.json + workflow-state.json (gitignored)
# ADRs extracted in design review go to docs/adrs/.
#
# Git: commits per stage; pushes the branch once at start so bin/status.sh shows it
# (a failed push only warns); never merges.
#
# Env: MAX_COST_USD (default 10) — per-feature spend cap, summed over pipeline/work-items/<id>/cost.md.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
cd "$REPO_ROOT/finance-app"

SETTINGS=".claude/orchestration/settings"
GUARD=".claude/orchestration/hooks"
# pipeline/ keeps only gitignored run debris (.last_* transcripts, snapshots, guard logs, archive)
# and is where requirements-agent drops REQUEST_<F>.md before a work item exists.
PIPELINE="pipeline"
MAX_ATTEMPTS=3
MAX_COST_USD="${MAX_COST_USD:-10}"

# Model assignment per pipeline role.
# reviewer-agent uses Haiku (read-only diff scan — no code generation needed).
# All other roles use Sonnet (code writing, test authoring, planning).
# spec-agent also runs requirements_review, design and design_review (same walls: documents only).
declare -A AGENT_MODEL=(
  [spec-agent]="claude-sonnet-5-5"
  [unit-test-agent]="claude-sonnet-5-5"
  [dev-agent]="claude-sonnet-5-5"
  [reviewer-agent]="claude-haiku-4-5-20251001"
  [e2e-agent]="claude-sonnet-5-5"
)

# The design stage runs spec-agent on Opus (design quality matters most); spec stays on Sonnet.
DESIGN_MODEL="claude-opus-5-5"

# The skeleton stage runs dev-agent on Haiku: declarations and throwing bodies only (#26, ADR-006).
SKELETON_MODEL="claude-haiku-4-5-20251001"

# A review must run on a different model than the one that produced the artifact it reviews.
# REVIEW_MODEL: model of each review stage's reviewing agent. PRODUCER_MODEL: model that produced the artifact.
declare -A REVIEW_MODEL=(
  [requirements_review]="claude-haiku-4-5-20251001"   # reviews spec-agent's request.md
  [design_review]="claude-haiku-4-5-20251001"         # reviews spec-agent's plan.md, test-plan.md
  [reviewer]="${AGENT_MODEL[reviewer-agent]}"         # reviews dev-agent's code
)
declare -A PRODUCER_MODEL=(
  [requirements_review]="${AGENT_MODEL[spec-agent]}"   # spec stage
  [design_review]="$DESIGN_MODEL"                      # design stage
  [reviewer]="${AGENT_MODEL[dev-agent]}"               # dev stage
)

declare -A WORKFLOWS=(
  [full]="spec requirements_review design design_review unit_test skeleton dev reviewer e2e merge"
  [fix]="unit_test skeleton dev e2e merge"
)
WORKFLOW_NAMES="full fix"
STAGES=()   # set from WORKFLOWS after workflow resolution

log() { printf '[orchestrator %s] %s\n' "$(date '+%H:%M:%S')" "$*"; }
usage() { log "Usage: orchestrate.sh <FeatureName> --item <issue#> [--workflow full|fix] [--from <stage> | --stage <stage> [--no-loop]] [--e2e | --skip-e2e] [--force]"; log "$*"; exit 64; }

stage_index() {
  local s="$1" i
  for i in "${!STAGES[@]}"; do
    [[ "${STAGES[$i]}" == "$s" ]] && { echo "$i"; return 0; }
  done
  echo "-1"
}

# --- Argument parsing ---
FORCE=0; NO_LOOP=0; E2E=""; FROM=""; ONLY=""; ITEM=""; WF_ARG=""; ARGS=()
while (( $# )); do
  case "$1" in
    --force|-f) FORCE=1 ;;
    --no-loop)  NO_LOOP=1 ;;
    --e2e|--skip-e2e) [[ -z "$E2E" || "$E2E" == "$1" ]] || usage "--e2e and --skip-e2e are mutually exclusive"; E2E="$1" ;;
    --from)     [[ $# -ge 2 ]] || usage "--from needs a stage"; FROM="$2"; shift ;;
    --stage)    [[ $# -ge 2 ]] || usage "--stage needs a stage"; ONLY="$2"; shift ;;
    --item)     [[ $# -ge 2 ]] || usage "--item needs a GitHub issue number"; ITEM="$2"; shift ;;
    --workflow) [[ $# -ge 2 ]] || usage "--workflow needs a name ($WORKFLOW_NAMES)"; WF_ARG="$2"; shift ;;
    -*)         usage "unknown option: $1" ;;
    *)          ARGS+=("$1") ;;
  esac
  shift
done
(( ${#ARGS[@]} == 1 )) || usage "exactly one <FeatureName> required"
FEATURE="${ARGS[0]}"
[[ "$ITEM" =~ ^[0-9]+$ ]] || usage "--item <issue#> required (numeric GitHub issue; folders docs/work-items/<NNN>-<slug>/ and pipeline/work-items/<NNN>-<slug>/)"
ITEM=$((10#$ITEM)); NNN=$(printf '%03d' "$ITEM")   # issue number for GitHub/backlog, padded prefix for names
[[ -n "$FROM" && -n "$ONLY" ]] && usage "--from and --stage are mutually exclusive"
[[ -z "$WF_ARG" || -n "${WORKFLOWS[$WF_ARG]:-}" ]] || usage "unknown workflow '$WF_ARG' (valid: $WORKFLOW_NAMES)"
(( NO_LOOP )) && [[ "$ONLY" != "reviewer" ]] && usage "--no-loop only applies to --stage reviewer"

# Work-item name: <NNN>-<slug>, slug = FeatureName in kebab-case (max 30 chars), used for both folders and the
# branch feature/<NNN>-<slug>. An item already started under another slug keeps its folder name.
SLUG=$(sed -E 's/([a-z0-9])([A-Z])/\1-\2/g' <<<"$FEATURE" | tr 'A-Z' 'a-z' | sed -E 's/[^a-z0-9]+/-/g; s/^-+//; s/-+$//')
SLUG="${SLUG#"$NNN"-}"; SLUG="${SLUG#"$ITEM"-}"
[[ -n "$SLUG" && ${#SLUG} -le 30 ]] || usage "FeatureName must give a kebab-case slug of 1-30 characters (got '$SLUG')"
shopt -s nullglob; found=(docs/work-items/"$NNN"-*/ "$PIPELINE"/work-items/"$NNN"-*/); shopt -u nullglob
names=$( { for d in "${found[@]}"; do basename "$d"; done
           git for-each-ref --format='%(refname:lstrip=3)' "refs/heads/feature/$NNN-*"; } | sort -u)
(( $(grep -c . <<<"$names") <= 1 )) || usage "item #$ITEM has more than one folder name: $(tr '\n' ' ' <<<"$names")"
NAME="${names:-$NNN-$SLUG}"; BRANCH="feature/$NAME"
WI="docs/work-items/$NAME"            # design documents and review records
PI="$PIPELINE/work-items/$NAME"       # agent artifacts
TEMPLATES="docs/work-items/_template"
PI_TEMPLATES="$PIPELINE/work-items/_template"
REQUEST_DOC="$WI/request.md"          # raw request; the spec stage turns it into the spec, see seal_request
PLAN_FILE="$WI/plan.md"
TEST_PLAN_FILE="$WI/test-plan.md"
REQUEST_REVIEW_FILE="$WI/reviews/request-review.md"
PLAN_REVIEW_FILE="$WI/reviews/plan-review.md"
TEST_PLAN_REVIEW_FILE="$WI/reviews/test-plan-review.md"
REVIEW_FILE="$WI/reviews/code-review.md"   # code review rounds (reviewer stage)
HANDOFF_FILE="$PI/handoff.md"
COST_FILE="$PI/cost.md"
STATE_FILE="$PI/workflow-state.json"
RESULT_FILE="$PI/result.json"
MISSING_TYPES="$PI/missing-types.md"   # production types/members the tests need (unit_test → skeleton/dev)
MT_TOOL="tools/ai/missing_types.py"
RW_TOOL="tools/ai/record_widen.py"
COMPILE_LOG="$PIPELINE/.last_test-compile.log"
BACKLOG_TOOL="tools/ai/backlog.py"     # backlog row status (looked up by issue number)
FEATURES_TOOL="tools/ai/features_status.py"    # changelog.md row status (feature/bug items only)
MERGE_TOOL="tools/ai/merge_branch.sh"           # push branch, merge into claude-101, push claude-101
STATUS_FILES=(docs/project/backlog.md docs/project/changelog.md)

# --- Workflow resolution (ADR-005): before load_state, so a usage error has no side effects ---
WF_STORED=""
if [[ -f "$STATE_FILE" && "$(jq -r '.feature // empty' "$STATE_FILE")" == "$FEATURE" ]]; then
  WF_STORED=$(jq -r '.workflow // "full"' "$STATE_FILE")   # legacy state (no field) = full
fi
WORKFLOW="${WF_ARG:-${WF_STORED:-full}}"
if [[ -n "$WF_ARG" && -n "$WF_STORED" && "$WF_ARG" != "$WF_STORED" && $FORCE -eq 0 ]] \
   && [[ "$(jq -r '.status // empty' "$STATE_FILE")" != done && "$(jq -r '.stage // empty' "$STATE_FILE")" != done ]]; then
  log "ERROR: this run uses workflow '$WF_STORED'; --workflow $WF_ARG conflicts — re-run without --workflow, or with --force"
  exit 3
fi
read -ra STAGES <<< "${WORKFLOWS[$WORKFLOW]}"
for s in "$FROM" "$ONLY"; do
  [[ -z "$s" || "$(stage_index "$s")" != "-1" ]] || usage "unknown stage '$s' for workflow $WORKFLOW (valid: ${STAGES[*]})"
done

# Spec references in agent prompts: full names the live documents, fix names the request.
if [[ "$WORKFLOW" == fix ]]; then
  SPEC_DOCS="$REQUEST_DOC"
  TEST_BASIS='its "Acceptance Criteria" section'
  E2E_BASIS='its "Acceptance Criteria" section; capture screenshots only for criteria that describe a UI state'
  SPEC_FILES="$REQUEST_DOC"
else
  SPEC_DOCS="$REQUEST_DOC, $PLAN_FILE and $TEST_PLAN_FILE (plus any ADRs linked from $PLAN_FILE under docs/adrs/)"
  TEST_BASIS='the acceptance criteria and the test plan'
  E2E_BASIS='the acceptance criteria and the E2E scenarios and screenshot states in the test plan'
  SPEC_FILES="$REQUEST_DOC, $PLAN_FILE or $TEST_PLAN_FILE"
fi

# --- State ---
# workflow-state.json: {feature, workflow (full|fix; missing = full), branch, stage, attempt, max_attempts,
#   completed (last stage committed as PASS, "" if none), status
#   (running|failed|escalated|done), head (HEAD sha when written),
#   step (merge stage progress, "" elsewhere), merge_commit (claude-101 merge sha once done)}
# WORKFLOW_STATE_LOG=<file> (optional) appends every state written, one JSON line each.
COMPLETED=""; STATUS=""; CUR_STAGE=""; CUR_ATTEMPT=0; STEP=""; MERGE_COMMIT=

state_get() { [[ -f "$STATE_FILE" ]] && jq -r ".$1 // empty" "$STATE_FILE" || true; }

write_state() {
  [[ "$1" == "$CUR_STAGE" ]] || STEP=""
  CUR_STAGE="$1"; CUR_ATTEMPT="${2:-0}"; STATUS="${3:-running}"
  jq -n --arg f "$FEATURE" --arg w "$WORKFLOW" --arg s "$CUR_STAGE" --argjson a "$CUR_ATTEMPT" --arg b "$BRANCH" \
    --arg c "$COMPLETED" --arg st "$STATUS" --arg h "$(git rev-parse HEAD)" --arg p "$STEP" --arg m "$MERGE_COMMIT" \
    '{feature:$f, workflow:$w, stage:$s, attempt:$a, max_attempts:'"$MAX_ATTEMPTS"', branch:$b, completed:$c, status:$st, head:$h, step:$p, merge_commit:$m}' > "$STATE_FILE"
  [[ -z "${WORKFLOW_STATE_LOG:-}" ]] || jq -c . "$STATE_FILE" >> "$WORKFLOW_STATE_LOG"
}

# FR-10: record progress inside a stage (merge only) without changing stage, attempt or status.
write_step() { STEP="$1"; write_state "$CUR_STAGE" "$CUR_ATTEMPT" "$STATUS"; }

mark_complete() { COMPLETED="$1"; write_state "$1" "$CUR_ATTEMPT" "running"; }
escalate()      { log "$*"; write_state "$CUR_STAGE" "$CUR_ATTEMPT" "escalated"; handoff_log "$CUR_STAGE ESCALATED: ${1%%$'\n'*}"; exit 2; }
fail_stage()    { log "$*"; log "to resume: finish and commit this stage's work by hand, then rerun with --from <next stage> --force"; write_state "$CUR_STAGE" "$CUR_ATTEMPT" "failed"; handoff_log "$CUR_STAGE FAILED: ${1%%$'\n'*}"; exit 1; }

# Load state for this feature; archive a finished foreign one; refuse an active foreign one.
load_state() {
  [[ -f "$STATE_FILE" ]] || return 0
  local f s; f=$(state_get feature); s=$(state_get stage)
  if [[ -n "$f" && "$f" != "$FEATURE" ]]; then
    if [[ "$s" == "done" || "$(state_get status)" == "done" || $FORCE -eq 1 ]]; then
      mkdir -p "$PIPELINE/archive"
      mv "$STATE_FILE" "$PIPELINE/archive/workflow-state.${ITEM}.${f}.$(date +%Y%m%d%H%M%S).json"
      log "archived state of finished feature '$f'"
      return 0
    fi
    log "ERROR: $STATE_FILE belongs to active feature '$f' (stage '$s'). Finish it, or re-run with --force to archive it."
    exit 3
  fi
  STATUS=$(state_get status)
  if [[ -n "$(jq -r 'has("completed") | select(.)' "$STATE_FILE")" ]]; then
    COMPLETED=$(state_get completed)
  elif [[ "$s" == "done" ]]; then
    COMPLETED="merge"          # legacy state file (no 'completed' field)
  else
    local i; i=$(stage_index "$s")
    (( i > 0 )) && COMPLETED="${STAGES[$((i - 1))]}"
  fi
  if [[ "$s" == "done" || "$STATUS" == "done" ]]; then STATUS="done"; COMPLETED="merge"; fi
  return 0
}

# --- Pre-flight (FR-1): nothing here spends tokens ---
REQUEST_FILE=""
resolve_request() {
  local f
  for f in "$REQUEST_DOC" "$PIPELINE/REQUEST_${FEATURE}.md"; do
    [[ -f "$f" ]] && { REQUEST_FILE="$f"; return 0; }
  done
  return 1
}

# The request's "## [3. ]Acceptance Criteria" section has at least one list line (workflow fix);
# the template placeholder ("- [ ] ...") does not count.
has_criteria() {
  awk 'tolower($0) ~ /^## ([0-9]+\. )?acceptance criteria/{f=1;next} /^## /{f=0} f && /^- / && !/^- (\[[ xX]\] )?\.\.\.[ \t]*$/ {n++} END{exit !n}' "$1"
}

# request.md holds the spec, then the raw request under "## Original request" (always the last section).
# The orchestrator writes that section, not the agent, so the user's words survive every rewrite;
# its presence means the spec stage is complete.
is_sealed() { [[ -f "$REQUEST_DOC" ]] && grep -q '^## Original request' "$REQUEST_DOC"; }
original_request() { # the raw request, headings demoted below "## Original request"
  if is_sealed; then awk 'f{print} /^## Original request/{f=1}' "$REQUEST_DOC"
  else awk '/^[ \t]*(```|~~~)/{c=!c} !c && /^#+ /{$0="##" $0} {print}' "$REQUEST_DOC"; fi
}
seal_request() { # $1 raw request: (re)write the last section of $REQUEST_DOC
  local spec; spec=$(awk '/^## Original request/{exit} {print}' "$REQUEST_DOC")
  printf '%s\n\n## Original request\n\n%s\n' "$spec" "$(sed '/./,$!d' <<<"$1")" > "$REQUEST_DOC"
}

preflight() {
  local errs=() t
  for t in claude jq mvn git python3; do command -v "$t" >/dev/null || errs+=("'$t' not on PATH"); done
  git config user.name  >/dev/null || errs+=("git user.name not set — run: git config user.name \"<name>\"")
  git config user.email >/dev/null || errs+=("git user.email not set — run: git config user.email \"<email>\"")
  # This item's artifacts ($PI/) and top-level pipeline/ debris are orchestrator-owned; anything else,
  # including another item's pipeline/work-items/<id>/, would be swept into stage commits.
  # --untracked-files=all so a new folder is listed file by file. Porcelain paths are relative to the
  # repo root, so match from the path start (after "XY " or a rename's "-> ", optionally quoted).
  local pfx; pfx=$(git rev-parse --show-prefix)
  local dirty; dirty=$(git status --porcelain --untracked-files=all \
    | grep -vE "(^.. |-> )\"?$pfx($PI/|$PIPELINE/[^/]+\$|$PIPELINE/archive/)" || true)
  if [[ -n "$dirty" ]]; then
    local hint="commit or stash"
    [[ "$STATUS" == escalated || "$STATUS" == failed ]] && \
      hint="left by the $STATUS '$(state_get stage)' stage? commit your fix (git add -A && git commit), or discard (git stash -u)"
    errs+=("working tree not clean (stage commits use 'git add -A') — $hint:"$'\n'"$dirty")
  fi
  local r
  for r in "${!REVIEW_MODEL[@]}"; do
    [[ "${REVIEW_MODEL[$r]}" != "${PRODUCER_MODEL[$r]}" ]] || \
      errs+=("$r would review on the model that produced the artifact (${REVIEW_MODEL[$r]}) — set a different REVIEW_MODEL[$r]")
  done
  local row
  row=$(python3 "$BACKLOG_TOOL" show --issue "$ITEM" 2>&1) || \
    errs+=("docs/project/backlog.md needs exactly one row with Issue #$ITEM ($row) — add it: python3 $BACKLOG_TOOL add ... --issue $ITEM")
  if [[ "$1" == "${STAGES[0]}" ]]; then
    resolve_request || errs+=("no request file — write $REQUEST_DOC or $PIPELINE/REQUEST_${FEATURE}.md (e.g. via requirements-agent)")
  elif [[ "$WORKFLOW" == fix ]]; then
    [[ -f "$REQUEST_DOC" ]] && REQUEST_FILE="$REQUEST_DOC" || errs+=("$REQUEST_DOC missing (the start stage copies it)")
  fi
  if [[ "$WORKFLOW" == fix && -n "$REQUEST_FILE" ]] && ! has_criteria "$REQUEST_FILE"; then
    errs+=("$REQUEST_FILE has no \"Acceptance Criteria\" list (at least one '- ' line) — workflow fix uses it as the spec")
  fi
  if (( ${#errs[@]} )); then
    log "Pre-flight failed:"; printf '  - %s\n' "${errs[@]}"; exit 4
  fi
}

# --- Git ---
# Branch guard: another session may have switched branches mid-run; never run or commit elsewhere.
ensure_branch() {
  local cur; cur=$(git branch --show-current)
  [[ "$cur" == "$BRANCH" ]] || escalate "BRANCH CHANGED: on '${cur:-detached HEAD}', expected '$BRANCH' — another session switched branches? Nothing committed; check out $BRANCH and re-run."
}

commit_stage() {
  ensure_branch
  git add -A
  # Scope: a stage must not commit another work item's files.
  local foreign; foreign=$(git diff --cached --name-only | grep -E '^finance-app/(docs|pipeline)/work-items/[^/]+/' | grep -vF -e "finance-app/$WI/" -e "finance-app/$PI/" || true)
  [[ -z "$foreign" ]] || { git reset -q; escalate "OUT OF SCOPE: staged files belong to another work item — nothing committed:
$foreign"; }
  if ! git diff --cached --quiet; then
    git commit -q -m "$1"
    log "committed: $1"
  else
    log "no changes to commit for: $1"
  fi
}

result_field() { jq -r ".$1 // empty" "$RESULT_FILE" 2>/dev/null; }

# Append one line to the "## Pipeline log" section at the end of handoff.md (created if missing).
# Agents own the rest of handoff.md (Open items etc.); the orchestrator only appends here.
handoff_log() {
  if [[ ! -f "$HANDOFF_FILE" ]]; then
    printf '# Handoff\n\n**Issue:** #%s  \n**Feature:** %s\n' "$ITEM" "$FEATURE" > "$HANDOFF_FILE"
  fi
  grep -q '^## Pipeline log' "$HANDOFF_FILE" || printf '\n## Pipeline log\n\n(Appended by orchestrate.sh.)\n\n' >> "$HANDOFF_FILE"
  printf -- '- %s — %s\n' "$(date '+%Y-%m-%d %H:%M')" "$*" >> "$HANDOFF_FILE"
}

# Backlog row + changelog.md row for this item: in-progress (start) or done (merge stage).
# One handoff line per change (FR-7). On error both files are restored and the stage fails (no partial commit).
set_item_status() {
  local b="" f="" fs; fs=$([[ "$1" == done ]] && echo done || echo start)
  if b=$(python3 "$BACKLOG_TOOL" status --issue "$ITEM" "$1" 2>&1) && f=$(python3 "$FEATURES_TOOL" "$fs" "$ITEM" 2>&1); then
    handoff_log "backlog $b → $1; features: $f"
  else
    git checkout -q -- "${STATUS_FILES[@]}"
    fail_stage "status update ($1) failed: ${f:-$b}"
  fi
}

# Commit the item's start files (first stage of the workflow only) and push, so the branch is visible to bin/status.sh
# before any paid stage. Only request, handoff, backlog and changelog are committed; pre-flight already rejected other dirt.
# A rerun of the first stage (--from/--stage) finds the start commit on the branch and does not repeat it.
START_SUBJECT="docs: start $FEATURE (#$ITEM)"
start_publish() {
  if [[ "$START" == "${STAGES[0]}" ]] && git log --format=%s -F --grep="$START_SUBJECT" HEAD | grep -qxF "$START_SUBJECT"; then
    log "start files already committed — not repeating the start"
  elif [[ "$START" == "${STAGES[0]}" ]]; then
    [[ -n "$REQUEST_FILE" ]] || resolve_request
    [[ "$REQUEST_FILE" == "$REQUEST_DOC" ]] || { cp "$REQUEST_FILE" "$REQUEST_DOC"; REQUEST_FILE="$REQUEST_DOC"; }
    handoff_log "work item started on $BRANCH (workflow $WORKFLOW)"
    CUR_STAGE="${STAGES[0]}"
    set_item_status in-progress
    local files=("$REQUEST_DOC" "$HANDOFF_FILE" "${STATUS_FILES[@]}")
    git add -- "${files[@]}"
    if ! git diff --cached --quiet -- "${files[@]}"; then
      git commit -q -m "$START_SUBJECT" -- "${files[@]}"
      log "committed start files"
    fi
  fi
  local err
  if err=$(GIT_TERMINAL_PROMPT=0 git push -q -u origin "$BRANCH" 2>&1); then log "pushed $BRANCH"
  else log "WARNING: push of $BRANCH failed (${err%%$'\n'*}) — continuing; bin/status.sh will not show it"; fi
}

# --- Cost log (FR-4) ---
COST_HEADER="| Role | Attempt | Model(s) | Duration (ms) | Input Tok | Output Tok | Cache Read Tok | Cache Write Tok | Cost (USD) |"

# Sum of the last column over data rows.
cost_total() {
  [[ -f "$COST_FILE" ]] || { echo 0; return; }
  awk -F'|' '/^\| / && !/^\| Role/ {v=$(NF-1); gsub(/[ \t]/,"",v); if (v ~ /^[0-9.]+$/) s+=v} END{printf "%.6f", s+0}' "$COST_FILE"
}

# Rebuild the file as: title, header, all rows (+ optional new row), one Total line
# at the end. Legacy 8-column rows (no Cache Write column) get "-" inserted.
rebuild_cost_file() {
  local new_row="${1:-}" rows=""
  if [[ -f "$COST_FILE" ]]; then
    rows=$(awk -F'|' -v OFS='|' '/^\| / && !/^\| Role/ {
             if (NF == 10) $9 = " - |" $9
             print }' "$COST_FILE")
  fi
  [[ -n "$new_row" ]] && rows+="${rows:+$'\n'}$new_row"
  local total
  total=$(printf '%s\n' "$rows" | awk -F'|' '/^\| / {v=$(NF-1); gsub(/[ \t]/,"",v); if (v ~ /^[0-9.]+$/) s+=v} END{printf "%.6f", s+0}')
  { echo "# Token Cost & Timing Log: $FEATURE"
    echo
    echo "$COST_HEADER"
    echo "|---|---|---|---|---|---|---|---|---|"
    [[ -n "$rows" ]] && printf '%s\n' "$rows"
    echo
    echo "**Total cost: \$$total USD**"
  } > "$COST_FILE.tmp"
  mv "$COST_FILE.tmp" "$COST_FILE"
}

log_cost() {
  local role="$1" attempt="$2" src="$3" row
  row=$(jq -r --arg r "$role" --arg a "$attempt" '
    "| \($r) | \($a) | \((.modelUsage // {}) | keys | join(",") | if . == "" then "?" else . end) | \(.duration_ms // 0) | \(.usage.input_tokens // 0) | \(.usage.output_tokens // 0) | \(.usage.cache_read_input_tokens // 0) | \(.usage.cache_creation_input_tokens // 0) | \(.total_cost_usd // 0) |"' "$src" 2>/dev/null) \
    || row="| $role | $attempt | ? | 0 | 0 | 0 | 0 | 0 | 0 |"
  rebuild_cost_file "$row"
}

check_budget() {
  local total; total=$(cost_total)
  if awk -v t="$total" -v m="$MAX_COST_USD" 'BEGIN{exit !(t > m)}'; then
    escalate "budget exceeded: \$$total spent on $FEATURE > MAX_COST_USD=\$$MAX_COST_USD — escalating to human. See $COST_FILE"
  fi
}

# role, prompt, attempt -> runs headless, requires the agent to write $RESULT_FILE
run_agent() {
  local role="$1" prompt="$2" attempt="${3:-1}"
  local model="${4:-${AGENT_MODEL[$role]:-claude-sonnet-5-5}}"
  ensure_branch
  check_budget
  local t0=$SECONDS
  log "▶ START $CUR_STAGE — $role (attempt $attempt, $model)"
  rm -f "$RESULT_FILE"
  local snap="$PIPELINE/.last_snapshot_${role}.txt"
  "$GUARD/stage-check.sh" snapshot "$snap"
  # ROLE_GUARD_ROLE tells the PreToolUse hook (hooks/role-guard.sh) whose walls apply;
  # RUNLOG_* tell .claude/hooks/runlog-hook.sh where logs go and which deny rules to mirror (ADR-004)
  ROLE_GUARD_ROLE="$role" ROLE_GUARD_LOG="$PWD/$PIPELINE/.last_guard_${role}.jsonl" \
  RUNLOG_WORK_ITEM="$NAME" RUNLOG_SETTINGS="$PWD/$SETTINGS/${role}.settings.json" \
  claude -p "$prompt" \
    --model "$model" \
    --settings "$SETTINGS/${role}.settings.json" \
    --permission-mode acceptEdits \
    --output-format json > "$PIPELINE/.last_${role}.json" || true
  # diff backstop: files changed by the agent must lie inside the role's walls
  # (checked before log_cost, which writes the orchestrator-owned COST file)
  local violations=""
  "$GUARD/stage-check.sh" check "$role" "$snap" >"$snap.violations" || violations=$(cat "$snap.violations")
  log_cost "$role" "$attempt" "$PIPELINE/.last_${role}.json"
  local dt=$(( SECONDS - t0 )) run_cost
  run_cost=$(jq -r '.total_cost_usd // 0' "$PIPELINE/.last_${role}.json" 2>/dev/null || echo "?")
  log "■ END   $CUR_STAGE — $role: $(result_field result || true) ($((dt / 60))m$((dt % 60))s, \$$(printf '%.2f' "$run_cost" 2>/dev/null || echo "$run_cost"); total \$$(printf '%.2f' "$(cost_total)") / \$$MAX_COST_USD)"
  [[ -z "$violations" ]] || escalate "WALL VIOLATION by $role — nothing committed, working tree left for inspection:
$violations"
  if [[ ! -f "$RESULT_FILE" ]]; then
    fail_stage "ERROR: $role exited without writing $RESULT_FILE — see $PIPELINE/.last_${role}.json"
  fi
  check_budget
}

# --- Stages ---
stage_spec() {
  write_state "spec"
  [[ -n "$REQUEST_FILE" ]] || resolve_request
  # the work item keeps the committed request record (requirements-agent drops it in pipeline/)
  [[ "$REQUEST_FILE" == "$REQUEST_DOC" ]] || { cp "$REQUEST_FILE" "$REQUEST_DOC"; REQUEST_FILE="$REQUEST_DOC"; }
  local spec_prompt raw before
  raw=$(original_request); before=$(cat "$REQUEST_DOC")
  spec_prompt=$(cat <<EOF
Follow .claude/rules/spec.md and docs/document_map.md. Feature: $FEATURE. Work item: $WI, agent artifacts in $PI (GitHub issue #$ITEM).

Original request:
$raw

Write, using the templates as the structure:
- $REQUEST_DOC (from $TEMPLATES/request.md): rewrite it as the spec, with numbered requirements and testable acceptance criteria. Keep its **Issue:** and **Title:** lines. Leave out the original request: the orchestrator appends it as the last section.
- $HANDOFF_FILE (from $PI_TEMPLATES/handoff.md): status and open items. Keep any existing "## Pipeline log" section unchanged.
Do not write $PLAN_FILE or $TEST_PLAN_FILE: design is a later stage, after the requirements review.
When done, write $RESULT_FILE as {"stage":"spec","result":"PASS","summary":"<one line>"}.
EOF
)
  run_agent "spec-agent" "$spec_prompt"
  [[ "$(result_field result)" == "PASS" ]] || fail_stage "spec stage failed: $(result_field summary)"
  [[ "$(cat "$REQUEST_DOC")" != "$before" ]] || is_sealed || fail_stage "spec stage reported PASS but did not rewrite $REQUEST_DOC"
  grep -qiE '^## ([0-9]+\. )?acceptance criteria' "$REQUEST_DOC" || fail_stage "spec stage reported PASS but $REQUEST_DOC has no \"Acceptance Criteria\" section"
  seal_request "$raw"
  handoff_log "spec PASS: $(result_field summary)"
  commit_stage "spec: requirements for $FEATURE (#$ITEM)"
  mark_complete "spec"
}

# Review contract shared by requirements_review and design_review. FAIL = the live document cannot be
# fixed by the reviewer alone (contradicts the request, needs a human decision) -> escalate.
review_contract() { # $1 stage
  echo "Write $RESULT_FILE as {\"stage\":\"$1\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line: verdict and main changes>\"}.
PASS = approved as-is or with changes you applied. FAIL only if a human must decide (list the questions in $HANDOFF_FILE under open items)."
}

stage_requirements_review() {
  write_state "requirements_review"
  local raw; raw=$(original_request)
  run_agent "spec-agent" "Follow .claude/rules/doc-review.md and docs/document_map.md. Feature: $FEATURE. Work item: $WI, agent artifacts in $PI (GitHub issue #$ITEM).
Review the spec in $REQUEST_DOC against its \"Original request\" section as a simplicity rebuttal: challenge anything not needed for the request.
Write the review record to $REQUEST_REVIEW_FILE (from $TEMPLATES/reviews/request-review.md).
Apply the accepted changes to $REQUEST_DOC (the live document; never to its \"Original request\" section) and log each finding with its resolution in the review. Do not copy requirement text into the review.
$(review_contract requirements_review)" 1 "${REVIEW_MODEL[requirements_review]}"
  if is_sealed; then seal_request "$raw"; else fail_stage "requirements review removed the \"Original request\" section of $REQUEST_DOC"; fi
  [[ -f "$REQUEST_REVIEW_FILE" ]] || fail_stage "requirements review did not write $REQUEST_REVIEW_FILE"
  handoff_log "requirements_review $(result_field result): $(result_field summary)"
  commit_stage "review: requirements review for $FEATURE (#$ITEM)"
  [[ "$(result_field result)" == "PASS" ]] || escalate "requirements review needs a human decision: $(result_field summary). See $REQUEST_REVIEW_FILE and $HANDOFF_FILE"
  mark_complete "requirements_review"
}

stage_design() {
  write_state "design"
  run_agent "spec-agent" "Follow .claude/rules/spec.md and docs/document_map.md. Feature: $FEATURE. Work item: $WI, agent artifacts in $PI (GitHub issue #$ITEM).
Read $REQUEST_DOC (reviewed; the live source of truth) and docs/adrs/ for related decisions.
Write $PLAN_FILE (from $TEMPLATES/plan.md): components and data flow. Link related ADRs under \"Related ADRs\".
Write $TEST_PLAN_FILE (from $TEMPLATES/test-plan.md): the unit/MockMvc test scenarios and the E2E scenarios (including the UI states to screenshot).
Update open items in $HANDOFF_FILE if needed; keep its \"## Pipeline log\" section unchanged.
When done, write $RESULT_FILE as {\"stage\":\"design\",\"result\":\"PASS\",\"summary\":\"<one line>\"}." 1 "$DESIGN_MODEL"
  [[ "$(result_field result)" == "PASS" ]] || fail_stage "design stage failed: $(result_field summary)"
  local f
  for f in "$PLAN_FILE" "$TEST_PLAN_FILE"; do
    [[ -f "$f" ]] || fail_stage "design stage reported PASS but $f is missing"
  done
  handoff_log "design PASS: $(result_field summary)"
  commit_stage "design: design for $FEATURE (#$ITEM)"
  mark_complete "design"
}

stage_design_review() {
  write_state "design_review"
  run_agent "spec-agent" "Follow .claude/rules/doc-review.md, docs/document_map.md and docs/adrs/agent-instructions.md. Feature: $FEATURE. Work item: $WI, agent artifacts in $PI (GitHub issue #$ITEM).
Review $PLAN_FILE against $REQUEST_DOC: alignment, simplicity, correctness/completeness. Review $TEST_PLAN_FILE: does it cover every acceptance criterion?
Write the review records to $PLAN_REVIEW_FILE (from $TEMPLATES/reviews/plan-review.md) and $TEST_PLAN_REVIEW_FILE (from $TEMPLATES/reviews/test-plan-review.md).
Apply the accepted changes to $PLAN_FILE and $TEST_PLAN_FILE and log each finding with its resolution in its review. Do not copy plan text into the reviews.
Extract each significant decision (hard to reverse, affects more than this feature, or would surprise a future agent) into docs/adrs/NNN-short-title.md (from docs/adrs/template.md, next free number) and link it from $PLAN_FILE under \"Related ADRs\". If none qualify, say so in the review.
$(review_contract design_review)" 1 "${REVIEW_MODEL[design_review]}"
  local f
  for f in "$PLAN_REVIEW_FILE" "$TEST_PLAN_REVIEW_FILE"; do
    [[ -f "$f" ]] || fail_stage "design review did not write $f"
  done
  handoff_log "design_review $(result_field result): $(result_field summary)"
  commit_stage "review: design review for $FEATURE (#$ITEM)"
  [[ "$(result_field result)" == "PASS" ]] || escalate "design review needs a human decision: $(result_field summary). See $PLAN_REVIEW_FILE, $TEST_PLAN_REVIEW_FILE and $HANDOFF_FILE"
  mark_complete "design_review"
}

# --- Missing types (#26, ADR-006) ---
# Number of type entries in $MISSING_TYPES (0 if absent), or "parse-error".
missing_count() { python3 "$MT_TOOL" count "$MISSING_TYPES" 2>/dev/null || echo parse-error; }
# mvn test-compile into $COMPILE_LOG; 0 = the tests compile.
compile_tests() { mvn -q -B test-compile >"$COMPILE_LOG" 2>&1; }
# FR-3a: fail the stage unless $MISSING_TYPES explains $COMPILE_LOG exactly. $1 = label for the message.
check_missing_types() {
  local out; out=$(python3 "$MT_TOOL" check "$MISSING_TYPES" "$COMPILE_LOG" 2>&1) && return 0
  fail_stage "$1: $MISSING_TYPES does not match the compile errors (log: $COMPILE_LOG):"$'\n'"$out"
}
# Loop turns of unit-test-agent: a non-empty list must pass FR-3a before dev starts (no must-fail rule).
check_loop_missing_types() {
  [[ "$(missing_count)" == 0 ]] && return 0
  compile_tests || true
  check_missing_types "$1"
}
# FR-5: everything changed since $1 is an added file or added lines under src/main/java (own $PI artifacts aside).
# B-36: a changed line is allowed in a record header that only gains components ($RW_TOOL).
# --relative: paths relative to the app dir; changes outside it are the stage-check backstop's job.
additions_only() {
  local d=(git diff --cached --relative --no-renames --diff-algorithm=histogram "$1") bad f
  git add -A
  bad=$( { "${d[@]}" --name-status | awk -v pi="$PI/" '($1 != "A" && $1 != "M") || ($2 !~ /^src\/main\/java\// && index($2, pi) != 1)'
           "${d[@]}" --numstat -- src/main/java | awk '$2 != 0 {print $3}' | while read -r f; do
             python3 "$RW_TOOL" <(git show "$1:./$f") "$f" >/dev/null || echo "changed or deleted lines: $f"
           done; } )
  git reset -q
  [[ -z "$bad" ]] || fail_stage "skeleton changed more than additions under src/main/java:"$'\n'"$bad"
}
# skeleton is optional: it runs only when unit_test listed missing types (a parse error counts as listed,
# so stage_skeleton reports it). $1 = git ref to read the list from (default: the working tree).
skeleton_needed() {
  local n
  if [[ -n "${1:-}" ]]; then
    git cat-file -e "$1:./$MISSING_TYPES" 2>/dev/null || return 1
    n=$(git show "$1:./$MISSING_TYPES" | python3 "$MT_TOOL" count /dev/stdin 2>/dev/null || echo parse-error)
  else n=$(missing_count); fi
  [[ "$n" != 0 ]]
}
missing_note() { [[ "$(missing_count)" == 0 ]] || echo " The tests also need the types and members listed in $MISSING_TYPES: create them."; }
MISSING_RULE="If the tests use production types, or members of existing types, that do not exist yet, list them in $MISSING_TYPES in the format of .claude/rules/testing.md; do not create them."

stage_unit_test() {
  write_state "unit_test"
  run_agent "unit-test-agent" "Follow .claude/rules/testing.md. Read $SPEC_DOCS: $TEST_BASIS.
Write unit/MockMvc tests for feature $FEATURE, expected to fail (no production code exists yet). Write only under src/test/java.
$MISSING_RULE A later stage creates them.
Run mvn test-compile: every compile error must be one of the listed missing symbols; fix any other.
Write $RESULT_FILE as {\"stage\":\"unit_test\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line, note test IDs written>\"}."
  [[ "$(result_field result)" == "PASS" ]] || fail_stage "unit_test stage failed: $(result_field summary)"
  # FR-3/FR-3a: the orchestrator checks the agent's claim
  local n; n=$(missing_count)
  [[ "$n" == parse-error ]] && check_missing_types unit_test
  if compile_tests; then
    (( n == 0 )) || check_missing_types unit_test
    ! mvn -q test >/dev/null 2>&1 || fail_stage "unit_test: mvn test passes — the new tests must fail before dev"
  else
    (( n > 0 )) || fail_stage "unit_test: the tests do not compile and $MISSING_TYPES lists nothing (log: $COMPILE_LOG)"
    check_missing_types unit_test
  fi
  handoff_log "unit_test PASS: $(result_field summary)"
  commit_stage "test: add failing tests for $FEATURE"
  mark_complete "unit_test"
}

stage_skeleton() {
  write_state "skeleton"
  [[ "$(missing_count)" == parse-error ]] && fail_stage "skeleton: $MISSING_TYPES does not parse — see: python3 $MT_TOOL count $MISSING_TYPES"
  local base; base=$(git rev-parse HEAD)
  run_agent "dev-agent" "Follow .claude/rules/dev.md. Create compile skeletons only, from $MISSING_TYPES:
- each type under \"New types\", in src/main/java at its package path, with exactly the listed members;
- each member under \"New members of existing types\", added to that existing file: add lines only, change or delete none;
- for a new method on an existing interface, a throwing implementation in each implementing class in src/main/java.
Every method and constructor body is only: throw new UnsupportedOperationException(\"not implemented\"); (a record's canonical constructor needs no body). Constants get a placeholder value. No logic, no Spring wiring beyond annotations named in $SPEC_FILES.
Run mvn test-compile; it must pass. Do not make the tests pass.
Write $RESULT_FILE as {\"stage\":\"skeleton\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line: types and members created>\"}." 1 "$SKELETON_MODEL"
  [[ "$(result_field result)" == "PASS" ]] || fail_stage "skeleton stage failed: $(result_field summary)"
  additions_only "$base"
  compile_tests || fail_stage "skeleton: mvn test-compile fails (log: $COMPILE_LOG)"
  ! mvn -q test >/dev/null 2>&1 || fail_stage "skeleton: mvn test passes — skeletons must not implement behaviour"
  rm -f "$MISSING_TYPES"
  handoff_log "skeleton PASS: $(result_field summary)"
  commit_stage "skeleton: compile skeletons for $FEATURE"
  mark_complete "skeleton"
}

DEV_RESULT_CONTRACT="Write $RESULT_FILE as {\"stage\":\"dev\",\"result\":\"PASS|FAIL|TEST_DEFECT\",\"summary\":\"<one line>\"}.
Use TEST_DEFECT only when a failing test itself contradicts $SPEC_FILES (wrong stub, wrong expected value, wrong type): do NOT work around it in production code (e.g. loosening a return type); summary must list each defect as 'TestClass.method (file:line) — what is wrong — what the requirements/design say'."

# FR-3: a test defect is routed to the unit-test agent; it does not consume a Dev attempt.
fix_test_defect() {
  local report="$1" round="$2"
  log "dev reported a test defect — routing to unit-test-agent: $report"
  run_agent "unit-test-agent" "Follow .claude/rules/testing.md. The dev agent reports these tests contradict $SPEC_DOCS:
$report
Verify each against those documents. Fix only the tests that are actually wrong; do not modify src/main/java.
$MISSING_RULE
Write $RESULT_FILE as {\"stage\":\"unit_test\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line: test IDs fixed, or why the report was rejected>\"}." "defect-$round"
  [[ "$(result_field result)" == "PASS" ]] || fail_stage "unit-test-agent could not resolve test defect: $(result_field summary)"
  check_loop_missing_types "test-defect round $round"
  commit_stage "test: fix test defect for $FEATURE ($(result_field summary))"
}

stage_dev() {
  local attempt=0 defects=0 feedback=""
  while true; do
    attempt=$((attempt + 1))
    write_state "dev" "$attempt"
    run_agent "dev-agent" "Follow .claude/rules/dev.md. Read $SPEC_DOCS.
Implement production code so all tests for feature $FEATURE pass. Run mvn test to verify.$(missing_note)
$feedback
$DEV_RESULT_CONTRACT" "$attempt"
    case "$(result_field result)" in
      PASS)
        handoff_log "dev PASS (attempt $attempt): $(result_field summary)"
        rm -f "$MISSING_TYPES"
        commit_stage "feat: implement $FEATURE (attempt $attempt)"
        mark_complete "dev"
        return 0 ;;
      TEST_DEFECT)
        defects=$((defects + 1))
        (( defects <= MAX_ATTEMPTS )) || escalate "dev reported test defects $MAX_ATTEMPTS times — escalating to human: $(result_field summary)"
        fix_test_defect "$(result_field summary)" "$defects"
        attempt=$((attempt - 1))   # defect round does not consume a Dev attempt
        feedback="The test defect you reported was handled by the test agent. Continue from the current code; do not restart."
        continue ;;
    esac
    (( attempt < MAX_ATTEMPTS )) || escalate "dev stage failed after $MAX_ATTEMPTS attempts: $(result_field summary) — escalating to human"
    feedback="Previous attempt failed: $(result_field summary). Fix the specific failing tests, do not restart from scratch."
    log "dev attempt $attempt failed, retrying"
  done
}

stage_reviewer() {
  local round=0
  while true; do
    round=$((round + 1))
    write_state "reviewer" "$round"
    run_agent "reviewer-agent" "Follow .claude/rules/reviewer.md. Compare \`git diff claude-101...$BRANCH\` against $SPEC_DOCS.
Write your verdict to $REVIEW_FILE as a new \"## Round $round\" section (append; keep earlier rounds as the record).
Write $RESULT_FILE as {\"stage\":\"reviewer\",\"result\":\"PASS|FAIL\",\"summary\":\"APPROVE or REQUEST_CHANGES, one line\"}." "$round" "${REVIEW_MODEL[reviewer]}"
    [[ -f "$REVIEW_FILE" ]] || fail_stage "reviewer did not write $REVIEW_FILE"
    handoff_log "reviewer round $round: $(result_field result) — $(result_field summary)"
    commit_stage "review: round $round verdict for $FEATURE ($(result_field summary))"
    if [[ "$(result_field result)" == "PASS" ]]; then
      log "reviewer approved"
      mark_complete "reviewer"
      return 0
    fi
    (( NO_LOOP )) && fail_stage "reviewer requested changes (--no-loop: no fix round). See $REVIEW_FILE"
    (( round < MAX_ATTEMPTS )) || escalate "reviewer requested changes $MAX_ATTEMPTS times — escalating to human. See $REVIEW_FILE"
    run_agent "unit-test-agent" "Follow .claude/rules/testing.md. Read $REVIEW_FILE.
For every blocking [CRITICAL]/[HIGH] issue describing a correctness or behavior gap, add or strengthen tests in src/test/java that encode the correct expected behavior. Do not modify src/main/java. mvn test may legitimately fail against the current (buggy) implementation — that is expected.
$MISSING_RULE
Write $RESULT_FILE as {\"stage\":\"unit_test\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line, note test IDs added/changed>\"}." "review-$round"
    check_loop_missing_types "review round $round"
    commit_stage "test: encode review feedback for $FEATURE (round $round)"
    run_agent "dev-agent" "Follow .claude/rules/dev.md. Reviewer requested changes, see $REVIEW_FILE.
Address every point, then run mvn test.$(missing_note)
Write $RESULT_FILE as {\"stage\":\"dev\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line>\"}." "review-$round"
    # FR-5: drop the list only once the gap is closed (this turn's result is not checked)
    if [[ -f "$MISSING_TYPES" ]] && compile_tests; then rm -f "$MISSING_TYPES"; fi
    commit_stage "fix: address review feedback for $FEATURE (round $round)"
  done
}

# E2E is slow, so it runs only when asked for: 0 = run, 1 = skip; stops the run (exit 3) when nobody can answer.
e2e_wanted() {
  [[ "$E2E" == --e2e || "$ONLY" == e2e || "$FROM" == e2e ]] && return 0
  [[ "$E2E" == --skip-e2e ]] && return 1
  if [[ -t 0 ]]; then
    local answer; read -r -p "Run the E2E tests before merging? They are slow. [y/N] " answer
    [[ "$answer" == [yY]* ]]; return
  fi
  log "E2E not run: re-run with --e2e to run it, or --skip-e2e to merge without it: $0 $FEATURE --item $ITEM"
  exit 3
}

stage_e2e() {
  write_state "e2e"
  run_agent "e2e-agent" "Follow .claude/rules/e2e.md. Read $SPEC_DOCS: $E2E_BASIS.
Start the backend (bin/start.sh, background) if not already running, then write/run Playwright specs for $FEATURE (run \`source bin/env.sh\` first so ADMIN_PASSWORD is set).
Write $RESULT_FILE as {\"stage\":\"e2e\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line, e.g. 8/8 passed>\"}."
  handoff_log "e2e $(result_field result): $(result_field summary)"
  commit_stage "test(e2e): add e2e specs for $FEATURE"
  [[ "$(result_field result)" == "PASS" ]] || escalate "E2E failed: $(result_field summary) — inspect $PIPELINE/.last_e2e-agent.json; route back to dev or unit-test manually"
  mark_complete "e2e"
}

# Last step (FR-9, no agent): done status in the "pipeline complete" commit, then push + merge into
# claude-101 via $MERGE_TOOL. The run is done only once the merge is pushed; on failure a re-run resumes here.
stage_merge() {
  write_state "merge"
  write_step status-done
  set_item_status done
  handoff_log "pipeline done on $BRANCH — merging into claude-101"
  write_step commit
  commit_stage "docs: pipeline complete for $FEATURE (#$ITEM)"
  # The script prints "step: <name>" before each of its steps (FR-10); its exit code arrives as "rc:<n>".
  local line out="" rc=1
  while IFS= read -r line; do
    case "$line" in
      "step: "*) write_step "${line#step: }" ;;
      rc:*)      rc="${line#rc:}" ;;
      *)         out+="${out:+$'\n'}$line" ;;
    esac
  done < <(MERGE_STEPS=1 "$MERGE_TOOL" "$BRANCH" "$ITEM" 2>&1; echo "rc:$?")
  (( rc == 0 )) || fail_stage "merge into claude-101 failed: $out
Fix it (e.g. merge claude-101 into $BRANCH, resolve, commit), then re-run: $0 $FEATURE --item $ITEM"
  log "$out"
  MERGE_COMMIT=$(git rev-parse claude-101)
  write_state "done" 0 "done"
}

# --- Main ---
mkdir -p "$PIPELINE" "$WI/reviews" "$PI"
load_state

# Decide the first stage to run.
# No state but documents already committed: resume after the last one written (full only).
if [[ -z "$COMPLETED" && "$WORKFLOW" == full ]]; then
  if   [[ -f "$PLAN_FILE" && -f "$TEST_PLAN_FILE" ]]; then COMPLETED="design"
  elif is_sealed; then COMPLETED="spec"; fi
fi
if [[ -n "$ONLY" ]]; then START="$ONLY"
elif [[ -n "$FROM" ]]; then START="$FROM"
elif [[ "$STATUS" == "done" ]]; then log "Feature $FEATURE already complete. Use --from/--stage to re-run a stage."; exit 0
else
  if [[ -z "$COMPLETED" ]]; then START="${STAGES[0]}"
  else START="${STAGES[$(( $(stage_index "$COMPLETED") + 1 ))]}"; fi
  # FR-2: a human fixed an escalated/failed Dev stage and committed -> continue at the stage after dev.
  if [[ ( "$STATUS" == escalated || "$STATUS" == failed ) && "$(state_get stage)" == "dev" && "$(state_get head)" != "$(git rev-parse -q --verify "$BRANCH" || true)" ]]; then
    START="${STAGES[$(( $(stage_index dev) + 1 ))]}"
    MANUAL_DEV_FIX=1
  fi
fi

# Prerequisite: every stage before START must be completed (unless --force).
if (( ! FORCE )); then
  need=$(( $(stage_index "$START") - 1 ))
  have=$( [[ -n "$COMPLETED" ]] && stage_index "$COMPLETED" || echo -1 )
  if (( ${MANUAL_DEV_FIX:-0} )); then have=$(stage_index dev); fi
  # Optional skeleton: satisfied when unit_test is complete and listed no missing types.
  if [[ "${STAGES[$need]:-}" == skeleton ]] && (( have == need - 1 )) && ! skeleton_needed "$BRANCH"; then have=$need; fi
  if (( have < need )); then
    log "ERROR: stage '$START' needs '${STAGES[$need]}' completed; last completed is '${COMPLETED:-none}'. Re-run with --force to override."
    exit 3
  fi
fi

preflight "$START"
git rev-parse --verify "$BRANCH" >/dev/null 2>&1 && git checkout -q "$BRANCH" || git checkout -q -b "$BRANCH"
start_publish

if (( ${MANUAL_DEV_FIX:-0} )); then
  log "dev was $STATUS and the branch moved since — verifying the manual fix with mvn test"
  CUR_STAGE="dev"
  mvn -q test >/dev/null 2>&1 || fail_stage "mvn test fails after the manual dev fix — fix tests/code, commit, re-run"
  mark_complete "dev"
fi

log "starting at stage '$START'${ONLY:+ (only this stage)} (workflow $WORKFLOW)"
for (( i = $(stage_index "$START"); i < ${#STAGES[@]}; i++ )); do
  if [[ "${STAGES[$i]}" == skeleton ]] && ! skeleton_needed; then
    log "skeleton not needed: unit_test listed no missing types"
    [[ -n "$ONLY" ]] && exit 0
    continue
  fi
  if [[ "${STAGES[$i]}" == e2e ]] && ! e2e_wanted; then
    log "e2e skipped on request"
    handoff_log "e2e skipped on request"
    mark_complete "e2e"
    continue
  fi
  "stage_${STAGES[$i]}"
  [[ -n "$ONLY" ]] && { log "stage '$ONLY' complete"; exit 0; }
done

log "Feature $FEATURE complete: $BRANCH merged into claude-101 and pushed."

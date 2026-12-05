#!/usr/bin/env bash
# FR-5 prototype — per-subagent cost attribution for one headless session (G4).
# The result JSON gives exact costUSD per model only; subagent transcripts give token usage per call.
# Each subagent's share = model costUSD × its price-weighted tokens / model's total weighted tokens.
# Weights are Anthropic's fixed ratios to base input price: out 5, cache-read 0.1, 5m-write 1.25, 1h-write 2.
# Usage: session-cost.sh <claude -p --output-format json result> [project-dir=$PWD]  → markdown table on stdout
set -euo pipefail
OUT="${1:?result json}"; PROJ="$(cd "${2:-$PWD}" && pwd)"
SID=$(jq -r .session_id "$OUT")
DIR="$HOME/.claude/projects/$(sed 's/[^a-zA-Z0-9]/-/g' <<<"$PROJ")/$SID/subagents"

W='def units: (.input_tokens//0) + 5*(.output_tokens//0) + 0.1*(.cache_read_input_tokens//0)
   + 1.25*(.cache_creation.ephemeral_5m_input_tokens//0) + 2*(.cache_creation.ephemeral_1h_input_tokens//0);'

# one row per subagent invocation: {agent, model, units, out, start}
rows=$( [ -d "$DIR" ] && for f in $(ls "$DIR"/agent-*.jsonl 2>/dev/null); do
  jq -cs --slurpfile meta "${f%.jsonl}.meta.json" "$W"'
    [ .[] | select(.message.usage and .message.id) ] | unique_by(.message.id) as $m
    | { agent: $meta[0].agentType, desc: ($meta[0].description // ""), model: ($m[0].message.model // "?"),
        start: (.[0].timestamp // ""), units: ([ $m[].message.usage | units ] | add // 0),
        out: ([ $m[].message.usage.output_tokens ] | add // 0) }' "$f"
done | jq -cs 'sort_by(.start)' || echo '[]')

jq -r --argjson rows "${rows:-[]}" "$W"'
  .modelUsage as $mu
  | ($mu | with_entries(.value |= {cost: .costUSD,
        units: (.inputTokens + 5*.outputTokens + 0.1*.cacheReadInputTokens
                + 1.25*(.cacheCreationEphemeral5mInputTokens//0) + 2*(.cacheCreationEphemeral1hInputTokens//0))})) as $tot
  | def share($m; $u): if ($tot[$m].units // 0) > 0 then $tot[$m].cost * $u / $tot[$m].units else 0 end;
  "| # | Agent | Model | Output tok | Cost USD |", "|---|---|---|---|---|",
  ( $rows | to_entries[] | .value as $r
    | "| \(.key+1) | \($r.agent) | \($r.model) | \($r.out) | \(share($r.model; $r.units) * 10000 | round / 10000) |" ),
  ( $tot | to_entries[] | .key as $m
    | ($rows | map(select(.model == $m) | .units) | add // 0) as $sub
    | "| – | orchestrator | \($m) | – | \(share($m; ($tot[$m].units - $sub)) * 10000 | round / 10000) |" ),
  "| | **Total** | | | **\(.total_cost_usd * 10000 | round / 10000)** |"' "$OUT"

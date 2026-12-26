# Minimal agent instructions for ADRs

Copy these into the relevant agent prompt or settings file when agents are updated.

## For design / review agents

- Before finalizing a design, check `docs/adrs/` for existing decisions that affect this work.
- If you make a significant decision (hard to reverse, affects more than this feature, or would surprise a future agent), extract it into a proposed ADR under `docs/adrs/` using the template.
- Link the ADR from the work item’s `plan.md` under “Related ADRs”.
- Do not duplicate the full decision text into the work item; keep only the link.

## For implementation agents

- Before implementing, read the “Related ADRs” section in `plan.md` and the linked ADRs.
- Do not re-decide or ignore an accepted ADR. If the decision no longer fits, stop and record the conflict in `pipeline/work-items/<id>/handoff.md`.

## For closing / handoff

- When a work item is marked done, check whether any significant decisions from `plan.md` or `reviews/plan-review.md` still lack an ADR. If so, extract them before closing.

# Backlog

The only backlog. Every row traces to a goal milestone in [roadmap.md](roadmap.md), or is `process` (project and workflow upkeep).
A row gets an issue number when it becomes a work item (`docs/work-items/<id>/`). Stage-level status lives in that work item's `pipeline/work-items/<id>/handoff.md`.

- **Priority:** Open table is grouped by type (feature, bug, tech-debt, process); within a type, top row first.
- **Type:** `feature` · `bug` · `tech-debt` · `process`
- **Status:** `open` · `in-progress` · `done` · `dropped`
- New ideas go to [ideas.md](ideas.md) first, not here.

## Open / in progress

| ID | Item | Goal | Type | Status | Issue |
|---|---|---|---|---|---|
| B-1 | Portfolio MVP | G-A2 | feature | in-progress | #13 |
| B-3 | Total row visual styling on Accounts (bold, distinct colour, total icon) | G-A1 | feature | done | #19 |
| B-37 | Portfolio view: sort and filter the IBKR holdings, and warn when the latest IBKR report is more than 14 days old. Ported from the unmerged branch `feature/PortfolioView` | G-A2 | feature | done | |
| B-8 | Pension fund and pillar 3a holdings | G-A3 | feature | open | |
| B-9 | Allocation views | G-A4 | feature | open | |
| B-10 | Custom labels | G-A5 | feature | open | |
| B-11 | First Azure deployment, documented in `docs/deployment.md` | G-B1 | feature | open | |
| B-12 | Run the E2E suite against the Azure deployment | G-B2 | feature | open | |
| B-21 | End-to-end import in the web GUI for accounts and portfolio: clean, transform (column mapping) and import in the app, replacing the offline `tools/csv-converter` step (I-11) | G-A1, G-A2 | feature | in-progress | #20 |
| B-38 | Accounts screen: additional column with a logical name per account, from an account ID → logical name mapping kept in the existing anonymisation mapping file; empty when there is no mapping. Details: [I-16](ideas.md#i-16-logical-name-column-on-the-accounts-screen-2026-12-25) | G-A1 | feature | open | |
| B-40 | Import page: fetch a named IBKR Flex report, chosen from a drop-down, through the Flex Web Service, then use the existing preview and confirm; replaces the manual download and upload. Details: [I-17](ideas.md#i-17-fetch-a-named-ibkr-flex-report-2026-12-25) | G-A2 | feature | open | |
| B-41 | P&L for a period: realised and unrealised P&L between two dates, from two portfolio imports and the trades between them. Details: [I-18](ideas.md#i-18-pl-for-a-period-2026-12-25) | G-A2 | feature | open | |
| B-42 | Platform-neutral holdings model: each position and import carries its platform; stored IBKR imports still load. Details: [I-19](ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26) | G-A2 | feature | done | #35 |
| B-43 | Platform-neutral holdings CSV: one documented format for any platform, imported through the existing preview and confirm. Needs B-42. Details: [I-19](ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26) | G-A2 | feature | open | |
| B-44 | Portfolio view: holdings from all platforms in one table, using the latest import per platform, with a platform filter, a CHF subtotal per platform, and an as-of date and stale-data warning per platform. Needs B-42. Details: [I-19](ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26) | G-A2 | feature | open | |
| B-45 | UBS adapter: convert a UBS holdings export to the holdings CSV. Needs B-43 and a sample UBS export. Details: [I-19](ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26) | G-A2 | feature | open | |
| B-46 | Portfolio grand total counts nothing twice (investment accounts on the accounts sheet, realised P&L). Details: [I-19](ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26) | G-A2 | feature | open | |
| B-47 | Move the IBKR holdings import onto the holdings CSV, including its FX rates. After B-45 has proven the format; not in the B-42 … B-46 iteration. Details: [I-19](ideas.md#i-19-platform-neutral-holdings-csv-2026-12-26) | G-A2 | tech-debt | open | |
| B-4 | `data-testid` on the Accounts total label cell | G-A1 | tech-debt | done | #19 |
| B-6 | Automate Playwright/Chromium installation in the dev container (now comments in `devcontainer.json`) | process | tech-debt | open | |
| B-25 | Dev container: `postStartCommand` in `.devcontainer/devcontainer.json` installs only `glab`; check whether `gh` (GitHub CLI) is installed at startup and add it to the same check (`command -v gh || apt-get install -y gh`) if missing. Was on deleted local branch `feature/14-devpod-git-clis` (#14) | process | tech-debt | open | |
| B-33 | Move test scripts into dedicated `tests/` folders, like `.claude/orchestration/tests/` (#25): `.claude/hooks/test-runlog.sh` + `fixtures/`, `.claude/orchestration/hooks/test-walls.sh`, `tools/ai/test-status-wiring.sh`; fix their relative paths and the docs that name them | process | tech-debt | done | |
| B-34 | Check impact of the new skeleton step (#26) on the agentic workflow and its documentation | G-C1 | tech-debt | done | |
| B-35 | Pipeline: unit-test agent may `git rm` tests of removed production code (`src/test` only); failed stages log how to resume (`--from <next stage> --force`). Found in #30 | G-C1 | tech-debt | done | |
| B-36 | Pipeline: skeleton additions-only check allows a changed record header that only appends components (`tools/ai/record_widen.py`). Found in #32 | G-C1 | tech-debt | done | |
| B-15 | Agentic redesign for documentation organization | process | process | in-progress | #8 |
| B-7 | Extract ADRs from archived work items under `archive/` (agents ignore the archive by default) | process | process | open | |
| B-13 | Mobile dev loop via Azure | G-B3 | process | open | |
| B-14 | Operations runbook `docs/operations.md` | G-B4 | process | open | |
| B-22 | Work-item folders and branches named `<issue#>-<short-description>` (description at most 30 characters, kebab-case), e.g. `docs/work-items/20-gui-import/`; orchestrator and `bin/status.sh` updated to match; also covers the folder-naming criterion from B-32 (folder name recognisable from the directory listing) | G-C2 | process | done | |
| B-23 | Pipeline `skeleton` stage between unit_test and dev: unit-test-agent writes tests only and lists missing types/signatures in `pipeline/work-items/<id>/missing-types.md` (compile error = expected red); dev-agent creates only those skeletons (bodies throw `UnsupportedOperationException`); orchestrator runs `mvn test` and requires compile OK + new tests failing. Revert the create-only `src/main/java` exception for unit-test-agent (`policy.sh`, `role-guard.sh`, `stage-check.sh`, `test-walls.sh`, `testing.md`, settings) | G-C1 | process | done | #26 |
| B-24 | Let dev-agent delete obsolete files in `src/main` (e.g. allow `git rm src/main/...` in `BASH_ALLOW`, keep `rm -rf` hard-denied; add `test-walls.sh` cases). Also forbid test-side stubs that shadow `src/main/java` classes (stale ones in `src/test/java` broke `mvn test` in #20). Found in #20: reviewer escalated after 3 rounds because dev could not delete 3 classes | process | process | done | B-24: dev-agent `git rm src/main/...`; shadow wall; removed 16 stale shadows |

## Done / dropped

| ID | Item | Goal | Type | Status | Issue |
|---|---|---|---|---|---|
| B-16 | Orchestrator per-stage branch guard | process | process | done | #15 |
| B-17 | Orchestrator stage START/END logging | process | process | done | #15 |
| B-2 | Documentation restructure: ideas → goals → backlog; current-state docs | process | process | done | #16 |
| B-18 | Move `handoff.md` (pipeline status) out of `docs/work-items/<id>/` into a per-item folder under `pipeline/`, so `docs/work-items/` keeps only design documents | process | process | done | #17 |
| B-19 | Cross-branch status view: a read-only command that fetches and lists `pipeline/work-items/<id>/handoff.md` from every `feature/*` branch; commit and push the branch at work-item start so it is visible | process | process | done | #18 |
| B-32 | Pipeline keeps [changelog.md](changelog.md) up to date: add a Status column to the features table; a script (Python or bash), called by `orchestrate.sh`, looks up the feature row by work-item ID and sets Status to `work started` when implementation starts and `done` when the feature completes (adding the row if missing). Intro text of features.md changes from shipped-only to tracking in-progress and done features. Folder naming moved to B-22. Also: `orchestrate.sh` calls [`tools/ai/backlog.py`](../../tools/ai/backlog.py) to set the work item's backlog row to `in-progress` at start and `done` when the pipeline completes (row looked up by issue number) | G-C2 | process | done | #23 |
| B-28 | Reduce CLI output in context: `BASH_MAX_OUTPUT_LENGTH` in `.claude/settings.json` plus a PreToolUse hook that quiets noisy commands (mvn, git log, tests). Details: [I-14](ideas.md#i-14-reduce-cli-output-in-context-2026-12-07) | process | process | done | #24 |
| B-31 | Minimal pipeline workflows in `orchestrate.sh` for small changes, skipping stages that are not needed. Examples: UI bug fix = unit test + UI fix + E2E; small backend bug fix = unit test + code fix + E2E (no requirements, design or review stages) | G-C3 | process | done | #25 |
| B-30 | Very small bug fix: remove the "Welcome <username>" text from the top menu bar; show the username after the app name in the top-left corner instead, e.g. `Finance (<username>)` | G-A1 | bug | done | #27 |
| B-29 | Accounts screen still has its own import function; remove it, since the Import menu now handles account import (#22) | G-A1 | tech-debt | done | #28 |
| B-27 | Portfolio view: FX rate column per row (positions and realised P&L) and Platform column last in positions table. Details: [I-13](ideas.md#i-13-portfolio-view-per-row-fx-rate-and-platform-column-2026-12-05) | G-A2 | feature | done | #29 |
| B-5 | `AuthenticationApplicationService`: wire into the Spring Security filter chain, or remove it (login is driven by `DaoAuthenticationProvider`) | process | tech-debt | done | #30 |
| B-20 | Screen formatting rules: page headers, tables, cell formatting by data type (amounts, currencies, percentages, dates), date format; recorded as a convention (ADR) and applied to existing pages | process | tech-debt | done | #31 |
| B-26 | Portfolio import: take FX rates from the IBKR Flex Query "Conversion Rates" section, falling back to `fx-rates.json` when a currency is missing (today only the manual `fx-rates.json` is used). Design notes: [I-12](ideas.md#i-12-fx-rates-from-ibkr-conversion-rates-2026-12-06) | G-A1 | feature | done | #32 |
| B-39 | Imported-at date on all imports: keep every import as its own record, and switch the Portfolio and Accounts screens to an earlier import by its imported-at date | G-A1, G-A2 | feature | done | #34 |

Shipped product features are listed in [changelog.md](changelog.md).

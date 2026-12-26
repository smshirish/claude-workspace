# Project Rules
- NEVER read, search, or index files inside the `target/` directory. 
- All build artifacts and compiled classes are irrelevant to coding tasks. Focus entirely on `src/`.

## Project Map & Commands

### Stack & Config
* **Backend:** Java 21, Spring Boot 3.3, Spring Security, Maven, Embedded Tomcat (Port 8080)
* **Frontend:** Thymeleaf templates (`src/main/resources/templates/`: `login.html`, `dashboard.html`), Static CSS (`static/css/style.css`)
* **Persistence:** No DB. Local CSV file at `~/.finance-app/data/users.csv`
* **Properties:** `src/main/resources/application.yml` (Port 8080, CSV path, admin password from `ADMIN_PASSWORD` in the secrets file, see `bin/env.sh`)

### Architecture (`src/main/java/com/finance/app/`)
* `domain/[model|exception|port/in|port/out]` — Core domain logic and interfaces.
* `application/service/` — Use case implementations (Zero framework dependencies).
* `infrastructure/adapter/in/[web|security]` — Web and Security entry points.
* `infrastructure/adapter/out/[persistence|security]` — `CsvFileAdapter` for `User`, security providers.
* `infrastructure/config/` — Framework configuration.

### Lean Commands
Run noisy commands plain: a hook logs the full output and returns the log path plus an excerpt (ADR-004).
* **Build:** `mvn clean compile`
* **Test:** `mvn test`
* **Run App:** `mvn spring-boot:run`
* **Frontend Build:** `npm run build`
* **Git Status:** `git status -s`

### Command Logs
`mvn` builds/tests, `git log|diff|show`, `npx playwright test` and `npm install|ci|run build` print `log: <path>` and an excerpt; the full output is in that file (`pipeline/logs/`, or `pipeline/work-items/<id>/logs/` in the pipeline).
* When the excerpt is not enough, read the log (`grep`, `sed -n`, `tail`). Do not rerun the command to see more output.
* Do not pipe or redirect these commands yourself; a piped command is not logged.

### E2E Testing
- E2E tests: Node.js project under e2e/
- **Optional: always ask the user before running E2E tests** (any `npx playwright test`, `--stage e2e`, `--e2e`); the suite is slow. If they decline, say in the handoff that E2E was not run.
- Runner: `npx playwright test` (from e2e/ directory)
- NOT the Java Playwright port — never add com.microsoft.playwright to pom.xml
- Run backend first: `mvn spring-boot:run` then `cd e2e && npx playwright test`

## Document Structure

Interactive sessions: read `docs/document_map.md` first; it defines the structure, conventions and session lifecycle (handover → retro → active work item). Pipeline stage agents follow only their stage prompt.

Feature work lives under `docs/work-items/<id>/`.

- Live documents: `request.md`, `plan.md`, `test-plan.md`; review records only in `reviews/*-review.md`
- Status and open items: `pipeline/work-items/<id>/handoff.md` only
- Document rules: `docs/document_map.md`
- ADRs: `docs/adrs/`
- Short agent rules: section in `.claude/agents/project-guide.md`
- Project maintenance: `docs/project/` — `ideas.md` → `roadmap.md` → `backlog.md` (single backlog); shipped features: `changelog.md`

Full workflow details (load only when needed):
- Automated pipeline: `docs/agentic-workflow.md`
- Interactive workflow: `docs/ai-workflow.md`

## Agentic Pipeline (Spec -> Req review -> Design -> Design review -> Test -> Skeleton -> Dev -> Code review -> E2E -> Merge)
- Driver: `.claude/orchestration/orchestrate.sh <FeatureName> --item <issue#>` — runs each stage as a separate headless `claude -p` process with its own `.claude/orchestration/settings/*.json` (write-scope enforced via `permissions.deny`, not prompt convention).
- Roles: Spec Agent (`.claude/rules/spec.md`; also runs requirements review, design and design review per `.claude/rules/doc-review.md`) -> Unit Test Agent (`.claude/rules/testing.md`; writes tests only, lists missing production types in `pipeline/work-items/<id>/missing-types.md`) -> skeleton stage (Dev Agent on Haiku: compile skeletons from that list; ADR-006) -> Dev Agent (`.claude/rules/dev.md`, retries up to 3x against failing tests) -> Reviewer (`.claude/rules/reviewer.md`, read-only rubber duck, up to 3 request-changes rounds) -> E2E Agent (`.claude/rules/e2e.md`).
- Documents: `docs/work-items/<id>/` (`<id>` = `<NNN>-<slug>`, issue number padded to 3 digits, e.g. `020-gui-import`) (request, plan, test-plan, reviews/). Agent artifacts: `pipeline/work-items/<id>/` (handoff, cost; `workflow-state.json` and `result.json` gitignored). Both are outside `.claude/`, which is a hardcoded-protected path headless agents can never write into. The rest of `pipeline/` holds run debris and requirements-agent's `REQUEST_<Feature>.md`.
- Git: orchestrator commits per stage on `feature/<id>` and pushes the branch once at start. After E2E passes, its final `merge` stage pushes the branch and merges it into `claude-101` (`tools/ai/merge_branch.sh`). Agents may push so work is not lost. Agents must not merge.
- Workflows: `--workflow fix` runs only unit_test → skeleton → dev → e2e → merge, using `request.md`'s "Acceptance Criteria" section as the spec (ADR-005). Orchestrator tests: `.claude/orchestration/tests/test-orchestrate.sh`.
- Cross-branch status: `bin/status.sh` (read-only; one line per work item in flight on `origin/feature/*`).

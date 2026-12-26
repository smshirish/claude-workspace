# Goals

Three goals of **equal priority**. Each comes from ideas in [ideas.md](ideas.md).
Milestones are defined here; their status lives in [backlog.md](backlog.md). This file carries no status.

## Goal A: Finance app (consolidated portfolio view)

**Outcome:** one place to see cash and investments across all banks and platforms, as a mostly static portfolio analysis view.

**Non-goals:** transaction processing, budgeting, cost control, trading.

**From ideas:** I-2, I-3, I-4, I-5, I-6

| Milestone | Outcome | From |
|---|---|---|
| G-A1 Cash overview | Cash per account, per platform and in total, with as-of dates | I-2 |
| G-A2 Investment holdings | Holdings from several platforms (e.g. IBKR, UBS) in one view, in CHF | I-3 |
| G-A3 Pension and pillar 3a | Pension fund and pillar 3a holdings included in the consolidated view | I-4 |
| G-A4 Allocation views | Allocation by category, per platform and per portfolio | I-5 |
| G-A5 Custom labels | User-defined labels on investments, and views grouped by label | I-6 |

## Goal B: Azure learning (develop, deploy and test on Azure)

**Outcome:** the app runs and is tested on Azure, and each milestone teaches named Azure concepts.

**Non-goals:** production-grade scale or high availability; multi-user hosting.

**From ideas:** I-7, I-8

| Milestone | Outcome | Learning outcome | From |
|---|---|---|---|
| G-B1 First deployment | The app runs on Azure, reachable and secured | Named when the Azure service is chosen | I-7 |
| G-B2 Test on Azure | The E2E suite runs against the Azure deployment | Named when the milestone becomes a work item | I-7 |
| G-B3 Mobile dev loop | A change instructed from the phone is built and deployed on Azure | Named when the milestone becomes a work item | I-8 |
| G-B4 Operate | Configuration and secrets, logging and monitoring, backup and restore, cost checks | Named when the milestone becomes a work item | I-7 |

Azure service choices stay open until a milestone needs them. Durable choices are recorded in [adrs/](../adrs/).
Open choice for G-B1: data is stored today as local CSV files (`~/.finance-app/data/`); where data lives on Azure is not yet decided.

## Goal C: Deterministic agentic workflow

**Outcome:** the agentic development workflow (`orchestrate.sh` pipeline) stays, and is deterministic: each lifecycle stage runs reliably and every step can be traced.

**Non-goals:** replacing the agentic workflow with a manual process.

**From ideas:** I-15

| Milestone | Outcome | From |
|---|---|---|
| G-C1 Reliable stages | Each stage has fixed inputs and outputs and a check that passes or fails it; a failed check stops the run | I-15 |
| G-C2 Traceable runs | Every stage start, end, verdict and artefact is recorded and found from the work item and its branch | I-15 |
| G-C3 Right-sized workflows | A small change runs a fixed, shorter set of stages chosen by change type | I-15 |

## Shared principles (all goals)

From I-9:

- Build iteratively: start with the simplest use case and add small features.
- Keep unit and E2E test coverage high.
- Tech stack: Java web app with Spring Boot and Thymeleaf.
- Development setup today: VS Code, mostly orchestrating Claude Code; build, deploy and test on the local Linux machine.
- Development setup in future: instruct Claude Code from an Android phone; Azure checks out, builds and deploys the change for testing (G-B3).

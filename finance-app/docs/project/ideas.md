# Ideas

Inbox for high-level ideas. Append new ideas; never delete one, change only its State.
Accepted ideas become goals or milestones in [roadmap.md](roadmap.md); work is tracked in [backlog.md](backlog.md).

States: `new` · `accepted → G-xn` · `unconfirmed` · `rejected (reason)`.

| ID | Date | Idea | From | State |
|---|---|---|---|---|
| I-1 | 2026-08-30 | Original project idea (full text below) | — | split into I-2 … I-9 |
| I-2 | 2026-08-30 | Unified view of cash across all bank accounts, per platform and in total | I-1 | accepted → G-A1 |
| I-3 | 2026-08-30 | Investments (stocks, ESOPs) held on more than one platform, in one view | I-1 | accepted → G-A2 |
| I-4 | 2026-08-30 | Pension fund and pillar 3a holdings | I-1 | accepted → G-A3 |
| I-5 | 2026-08-30 | Investment allocation per category, per platform and at portfolio level | I-1 | accepted → G-A4 |
| I-6 | 2026-08-30 | Custom labels on investments, viewed as user-defined categories | I-1 | accepted → G-A5 |
| I-7 | 2026-08-30 | Develop, deploy and test on Azure to learn basic Azure concepts | I-1 | accepted → G-B1, G-B2, G-B4 |
| I-8 | 2026-08-30 | Develop on the go: instruct Claude Code from an Android phone; Azure checks out, builds and deploys the change for testing | I-1 | accepted → G-B3 |
| I-9 | 2026-08-30 | Engineering approach: iterative small features starting with login; strong unit and E2E coverage; Java web app with Spring Boot and Thymeleaf | I-1 | accepted → Shared principles |
| I-10 | 2026-08-30 | Phase 3 analytics: PnL over YTD/MTD/custom periods with FIFO cost basis; allocation by asset class, geography and sector vs. target with a concentration-risk flag; Total/Annualised Return, Volatility, Sharpe Ratio, Max Drawdown, benchmark comparison; charts (pie, bar, line, waterfall) | former `docs/projectplan.md` | unconfirmed — conflicts with the static-view emphasis of Goal A |
| I-11 | 2026-12-06 | End-to-end import in the web GUI, for accounts and portfolio (or one generic import): today import is two steps — a manual offline clean/transform step (`tools/csv-converter`, `tools/pdf_to_excel.py`) and then the upload. Move cleaning, transformation (column mapping) and import into the app | user | accepted → G-A1, G-A2 (B-21) |
| I-12 | 2026-12-06 | Portfolio import: FX rates from the IBKR Flex Query Conversion Rates section, with `fx-rates.json` as fallback (design notes below) | work item 20, first attempt | accepted → G-A1 (B-26) |
| I-13 | 2026-12-05 | Portfolio view: show the FX rate used in each row (positions and realised P&L) and add a Platform column as the last column of the positions table (details below) | work item 9 (never started) | accepted → G-A2 (B-27) |
| I-14 | 2026-12-07 | Reduce context use from CLI command output: cap Bash output size and rewrite noisy commands with a hook (details below) | user | accepted → process (B-28) |
| I-15 | 2026-12-08 | Keep the agentic development workflow, but make it deterministic: each lifecycle stage runs reliably and is traceable | user | accepted → G-C1, G-C2, G-C3 (B-22, B-23, B-31) |
| I-16 | 2026-12-25 | Logical name column on the Accounts screen (details below) | user | accepted → G-A1 (B-38) |
| I-17 | 2026-12-25 | Fetch a named IBKR Flex report from a drop-down (details below) | user | accepted → G-A2 (B-40) |
| I-18 | 2026-12-25 | P&L for a period (details below) | user | accepted → G-A2 (B-41) |
| I-19 | 2026-12-26 | Platform-neutral holdings CSV that can be filled from any platform, so that a new platform only needs an adapter to this CSV (details below) | chat 2026-12-26 | accepted → G-A2 (B-42 … B-47) |

Note on I-10: the unrealised and realised PnL delivered by the Portfolio MVP (#13) is not part of this unconfirmed idea.

## I-1 Original project idea (2026-08-30)

> The Azure part is also to help me learn  Azure skills . Let me rephrase my problem so that you can ask more questions and provide me the answer. I have 2 seperate goals  and both of them are equally important . So consider them  and provide me right suggestion and also a path to implement/do this setup.
>
> Goal a)
> Implement a  finance app to help me Manage my Porofolio  better. 
> The purpose is more a static portfolio analysis view than transctions and cost control concern.
> What I mean by that:
> I have multiple bank accounts . HAve investments (Stocks, ESOPs) in more than one platform.
> Have pension fund and also pillar 3a (Swiss specific pension fund account) investments.
>
> I want the ability to have a unified look at these various investments , see my current cash available across accounts.
> Per Platform (IBKR in Finpesion or my UBS account) cash available. Per platform or Portfolio level investment allocation per category view, Add labels to investments to view investments in custom labeled category.
>
>
> Goal b) Develop and deploy this on Azure so that I learn some basic azure concepts on the way. 
>
>
> My planned approach :
> Build this iteratively, startng with simplest usecase (login). Add smaller iterative features to the app.
>
> Make sure the app has very good unit and End to end test coverage.
>
> Tech stack: java web app with spring boot and thymeleaf.
>
> Development setup current:
> Develop using VS code (Mostly orchestrate Claude code ,rarely and coding), deploy and test on local machine (Linux)
>
> Development setup future:
> Development on the go using android phone (claude on android for instructing claude code),use Azure for checkout and deployment of The changed code for testing

## I-12 FX rates from IBKR Conversion Rates (2026-12-06)

From the first #20 attempt (offline converter design, branch `work-item-20-portfolio-import`, since deleted). Class names match the code of that time; check them against the current Import page before use.

- **Source:** Flex Query option *Include currency rates = Yes* adds a Conversion Rates section. Expected Flex fields (to confirm from the sanitised sample): `ReportDate`, `FromCurrency`, `ToCurrency`, `Rate`.
- **Conversion:** the section-aware converter maps it to a third optional section, `"Conversion Rates","Header"/"Data"`, with columns `Report Date`, `From Currency`, `To Currency`, `Rate`.
- **Parser:** `OpenCsvIbkrFlexQueryParser` reads the section if present. It keeps only rows with `To Currency` = `CHF` and, per `From Currency`, the row with the latest `Report Date` (≤ the positions Report Date). Missing section → empty map, no error. Present but missing columns, unparseable rate, or rate ≤ 0 → `CsvSchemaException` / row error, import rejected.
- **Model:** `IbkrSnapshot` gains `Map<String, BigDecimal> fxRates` (currency → CHF rate). Not anonymized (not sensitive).
- **Persistence:** `CsvFileIbkrSnapshotRepository` writes `~/.finance-app/data/ibkr-fx-YYYY-MM-DD.csv` (`currency,rate`) alongside the positions/trades files, in the same all-or-nothing write. A missing fx file for an older snapshot loads as an empty map.
- **Resolution:** `PortfolioApplicationService` builds `FxRates` by overlaying the latest snapshot's IBKR rates on `fx-rates.json` (IBKR wins per currency). `FxRates.rate()` is unchanged, so the fallback-to-1 marking still applies to currencies in neither source. The merged rates apply to every row, Accounts included.
- **Why IBKR wins:** rates are as of the report date and match IBKR's own CHF valuation; `fx-rates.json` is hand-maintained and can go stale.


## I-13 Portfolio view: per-row FX rate and Platform column (2026-12-05)

From work item 9 requirements (branch `work-item-9-portfolio-view-update`, since deleted). The other #9 requirements (CHF columns, total and subtotal rows, summed P&L, Accounts table spacing) were delivered by #13 and #19.

- **FX rate per row:** show the FX rate used for conversion to CHF in each row of the positions table and of the Realised P&L table, in the same style in both.
- **Platform column:** add a Platform column (e.g. IBKR) to the positions table, as its last column.
- Acceptance: positions table has an FX rate column and a Platform column (last); Realised P&L has an FX rate column per row; positions table layout otherwise unchanged.

## I-14 Reduce CLI output in context (2026-12-07)
Command output (Maven/Gradle builds, test runs, git) fills the context; the token rules in `CLAUDE.md` depend on the model remembering them.

- **Cap:** set `BASH_MAX_OUTPUT_LENGTH` low (about `2000` characters, ~30 lines) in the `env` block of `.claude/settings.json`; longer output is cut from the middle. On an error that gets truncated, rerun the command filtered with `grep`.
- **Rewrite hook:** a PreToolUse hook on Bash that makes noisy commands quiet, e.g. `-q` on `mvn`, `git log --oneline -20`, test runs piped through `grep`/`tail` for failures only.
- **Option, not chosen:** third-party filter `rtk` (Rust Token Killer); review its repo before installing.
- "Caveman mode" skills shorten Claude's replies, not command output, so they do not solve this.
- Acceptance: the setting is in place; hook covers the noisiest finance-app commands; a successful `mvn test` adds only a few lines to context.

## I-16 Logical name column on the Accounts screen (2026-12-25)

- **Column:** the Accounts table gets an additional column with a logical name for each account (e.g. "Household account").
- **Mapping:** account ID → logical name, maintained by the user in the existing anonymisation mapping file (`MAPPING_FILE`, default `local/anonym_to_real_id.json`), not in a separate file.
- **No mapping for an account:** the column is empty for that row; no error.
- **Unchanged:** the account number column; an anonymised ID that maps to a real account number still shows the real number.
- **For design:** the file is a flat `ANON-NNNN` → real number map today, so its format must be extended. Existing files must keep working, and an accounts import, which rewrites the file, must not lose the logical names. The offline `tools/csv-converter` uses the same file and must keep working too.
- Acceptance: an account with a logical name shows it in the new column; one without shows an empty cell; account numbers display as before; logical names survive an accounts import.

## I-17 Fetch a named IBKR Flex report (2026-12-25)

- **Drop-down:** the Import page lists the configured reports by name; the user picks one and fetches it. File upload stays available.
- **Generic:** reports are configuration, not code: name, Flex query ID and data type (Portfolio, Trades, IBKR FX rates). Adding a report of a supported type needs only a new entry. The user looks up each query ID in IBKR Client Portal.
- **Same path as an upload:** the fetched content goes through the existing preview, validation and confirm. Nothing is stored before confirm.
- **Dates:** optional from/to dates; without them the period saved in the Flex query applies. The service accepts a date range of at most 365 days (`fd`/`td`).
- **Protocol:** Flex Web Service version 3: `SendRequest` (token, query ID) returns a reference code, `GetStatement` returns the report once it is generated. Wait and retry while generation is in progress (error 1019), up to a limit; stay within 1 request per second and 10 per minute per token.
- **Token:** kept in the local secrets file, never in Git, logs, error messages or the browser.
- **Errors:** expired or invalid token, unknown query, rate limit and timeout each give a clear message on the Import page; existing data stays unchanged.
- **To check first:** output format of the user's queries (the import expects CSV with the current columns), how far back Open Positions can be fetched, and the token's lifetime.
- **Not included:** scheduled fetching; prices from Yahoo or other sources (IBKR's `MarkPrice` covers open positions).
- Acceptance: choosing a configured report shows the same preview as uploading that report's file, and confirming it stores the same data; a second report is added through configuration only; a failed fetch shows a message and changes nothing.

## I-18 P&L for a period (2026-12-25)

- **Unrealised:** the user picks two portfolio imports, one for the start date and one for the end date. Values come from IBKR's own figures per position (`MarkPrice` and unrealised P&L on the report date). Period change = end minus start.
- **Start report:** must be an Open Positions report for the start date, so that positions sold since are included.
- **Realised:** sum of the realised P&L stored per trade, for trades after the start date up to and including the end date.
- **CHF:** IBKR conversion rates for the matching dates where imported; a missing rate is flagged, not replaced silently.
- **Not included:** dates without a portfolio import, dividends, interest and separately charged fees. No outside price source and no split detection: IBKR's figures already reflect splits.
- **Dependencies:** none; works with manually uploaded reports. I-17 makes getting the reports easier.
- Acceptance: for two chosen imports the unrealised P&L at start and end, the change, and the realised P&L in between are shown per symbol and in total in CHF; a missing rate, or trades data that does not cover the period, is flagged.

## I-19 Platform-neutral holdings CSV (2026-12-26)

Iteration for milestone G-A2: holdings from several platforms (e.g. IBKR, UBS) in one view, in CHF.

- One documented holdings CSV format, the same for every platform, with the platform named in the file.
- The app imports this CSV; a new platform needs only an adapter that produces it.
- Order: B-42 (model), B-44 (combined view), B-43 (CSV), B-46 (grand total); B-45 (UBS adapter) once there is a sample export.

Decisions:

- IBKR keeps its direct Flex import in this iteration, stored in the platform-neutral model; it moves to the CSV later (B-47).
- Platform adapters run inside the app: the platform's own export is uploaded on the Import page and converted there, then previewed and confirmed. A hand-filled holdings CSV can be uploaded too.
- UBS: the holdings CSV is filled in by hand for now. B-45 waits until a sample UBS export is available.
- Grand total: an account of type `INVESTMENT` is left out when its platform has imported holdings; the row stays visible, marked "covered by holdings". Without holdings for that platform, the account counts. To settle in B-46: how an account's bank name is matched to a platform, and that a blank type on the accounts sheet becomes `SAVINGS`.
- Grand total = accounts + holdings. Realised P&L is taken out of it; its section and subtotal stay on the page (B-46).

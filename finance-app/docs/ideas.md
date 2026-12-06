# Ideas

Inbox for high-level ideas. Append new ideas; never delete one, change only its State.
Accepted ideas become goals or milestones in [goals.md](goals.md); work is tracked in [backlog.md](backlog.md).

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

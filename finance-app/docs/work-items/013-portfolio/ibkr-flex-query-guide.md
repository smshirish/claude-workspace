# IBKR Flex Query guide

**Issue:** #13 (Portfolio MVP)
**Purpose:** create the IBKR export that the Portfolio page uploads, and produce the sanitised sample that clears the #13 blocker ("IBKR CSV columns" in `pipeline/work-items/13/handoff.md`).

IBKR changes its portal menus from time to time. If a label below does not match, look for the closest one, and note the difference at the end of this file.

## 1. What the app expects today

`OpenCsvIbkrFlexQueryParser` reads one CSV file with two sections. Each row starts with a section name and a row type:

```
"Open Positions","Header","Symbol","Description",...
"Open Positions","Data","AAPL","Apple Inc",...
"Trades","Header","Symbol","Date/Time",...
"Trades","Data","AAPL","2026-11-15 10:30:00",...
```

It finds columns by header name, not position, so the column order does not matter and extra columns are ignored.

| Section | Required header names (exact) | Format |
|---|---|---|
| `Open Positions` | Symbol, Description, Asset Class, Currency, Quantity, Cost Basis, Mark Price, Position Value, FIFO Unrealized P&L, Report Date | numbers plain (`1400.00`); Report Date `yyyy-MM-dd` |
| `Trades` | Symbol, Date/Time, Quantity, T. Price, Proceeds, Comm/Fee, FIFO Realized P&L, Currency | Date/Time `yyyy-MM-dd HH:mm:ss` |

- The file must be UTF-8.
- Both sections must be present.
- A missing section or column is rejected with an error on the Portfolio page.

## 2. Create the Flex Query

1. Log in to the IBKR **Client Portal**.
2. Go to **Performance & Reports → Flex Queries**.
3. Under **Activity Flex Query**, click **+** (Create).
4. **Query name:** `finance-app-portfolio`.
5. **Sections.** Tick these two, and for each one select the fields below. Leave everything else unticked.

   **Open Positions**
   - Options: **Summary** (one row per position), not Lot.
   - Fields: Symbol, Description, Asset Class, Currency, Quantity, Cost Basis Money, Mark Price, Position Value, FIFO Unrealized P&L, Report Date.

   **Trades**
   - Options: **Execution**.
   - Fields: Symbol, Date/Time, Quantity, Trade Price, Proceeds, IB Commission, FIFO Realized P&L, Currency.

6. **Delivery configuration:**

   | Setting | Value |
   |---|---|
   | Format | **CSV** |
   | Include header and trailer records | No |
   | Include column headers | **Yes** |
   | Display single column header row | No |
   | Include section code and line descriptor | **Yes** |
   | Period | Last Business Day (positions); for trades choose the range you want, e.g. Year to Date |

7. **General configuration:**

   | Setting | Value |
   |---|---|
   | Date format | **yyyy-MM-dd** |
   | Time format | **HH:mm:ss** |
   | Date/time separator | **' ' (single space)** |
   | Profit and loss | Default |
   | Include cancelled trades | No |
   | Include currency rates | No (the app uses `fx-rates.json`) |
   | Breakout by day | No |

8. Click **Continue → Create**.

## 3. Run and download

1. On **Flex Queries**, click the run arrow (▶) next to `finance-app-portfolio`.
2. Format: **CSV**. Period: as configured. Click **Run**.
3. Download the file and open it in a text editor, not Excel. Excel changes dates and number formats.

## 4. Expected mismatch (this is the #13 blocker)

The parser's names come from the Activity **Statement** CSV, not from a Flex Query. A real Flex Query CSV probably differs in three ways. Check each one against your file:

| What | Parser expects | Flex Query CSV likely has |
|---|---|---|
| First two columns | `Open Positions`, `Header` / `Data` | the row type first and a short section code second, e.g. `HEADER`,`POST` / `DATA`,`POST` and `HEADER`,`TRNT` / `DATA`,`TRNT` |
| Column names | display names, e.g. `Asset Class`, `T. Price`, `Comm/Fee`, `FIFO Unrealized P&L` | field codes, e.g. `AssetClass`, `TradePrice`, `IBCommission`, `FifoPnlUnrealized` |
| Currency column | `Currency` | `CurrencyPrimary` |

If the file looks like the right-hand column, the upload fails with "Missing required section: Open Positions". Fixing this is a #13 change: map the Flex codes in the parser, update `design.md`, and record an ADR. It is not something to work around by editing the export.

**Likely mapping:** expected app column → Flex field in the UI → likely CSV header code. Please confirm it against your file.

| App column | Flex field (UI) | Likely CSV header |
|---|---|---|
| Symbol | Symbol | `Symbol` |
| Description | Description | `Description` |
| Asset Class | Asset Class | `AssetClass` |
| Currency | Currency | `CurrencyPrimary` |
| Quantity | Quantity | `Quantity` |
| Cost Basis | Cost Basis Money | `CostBasisMoney` |
| Mark Price | Mark Price | `MarkPrice` |
| Position Value | Position Value | `PositionValue` |
| FIFO Unrealized P&L | FIFO Unrealized P&L | `FifoPnlUnrealized` |
| Report Date | Report Date | `ReportDate` |
| Date/Time | Date/Time | `DateTime` |
| T. Price | Trade Price | `TradePrice` |
| Proceeds | Proceeds | `Proceeds` |
| Comm/Fee | IB Commission | `IBCommission` |
| FIFO Realized P&L | FIFO Realized P&L | `FifoPnlRealized` |

## 5. Send a sanitised sample (clears the blocker)

The export contains your account ID and real holdings. **Do not commit it, and do not paste it unedited.**

1. Keep only the following lines:
   - each section's header line;
   - one data line per section;
   - the `BOF`/`EOF` or trailer lines, if any.
2. Replace the account ID (`ClientAccountID`, `U1234567`-style) and the account alias with `U0000000` and `TEST`.
3. Replace every quantity, price and amount with an invented number, keeping the format: same decimals, sign and thousands style.
4. Keep the header lines and the date and time formats exactly as exported. That is what the blocker is about.
5. Paste the result into the chat, or save it as `docs/work-items/13/samples/ibkr-flex-sample.csv`, after checking it has no real data.

With that sample, #13 can:
- confirm or fix the parser's column map;
- update `design.md` ("IBKR Flex Query CSV structure");
- record an ADR if the format differs materially;
- close the blocker in `pipeline/work-items/13/handoff.md`.

## Differences found

_Note here any menu label or setting that did not match this guide (date, what you saw)._

- None yet.

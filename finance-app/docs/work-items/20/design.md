# Design

**Issue:** #20  
**Title:** Complete portfolio import feature

## Overview

Import portfolio data from an IBKR Flex Query result by reusing the existing Accounts offline converter pattern (`mapping.json` + normalized CSV upload). No new in-app mapping UI.

## Flow

1. User prepares an IBKR Flex Query result file.
2. An offline converter (same pattern as Accounts) uses a `mapping.json` configuration to transform the Flex Query into a normalized CSV.
3. The normalized CSV is uploaded through the app (same upload entry point style as Accounts).
4. Anonymization is applied using the same stable-identifier approach as Accounts.
5. The result is imported as a portfolio snapshot via the existing IBKR parser and snapshot repository.

## Design decisions

### Column mapping — section-aware mapping file
- Do **not** introduce an in-app column-mapping UI.
- Reuse the Accounts approach: an offline converter driven by a mapping file produces a normalized CSV, which the user uploads.
- **Boundary rule:** IBKR field names and section codes appear only in the mapping file. The parser, model and services use only the normalized names (the mapping's right-hand side). A change in the IBKR export is fixed by editing the mapping, not code.

**Converter extension.** The existing `CsvConverter` is single-table and account-specific (design review finding #1). Add a portfolio mode to the same tool, reusing its column mapping, date conversion and `Anonymiser`:

```bash
java -jar csv-converter.jar --portfolio <flex.csv> <portfolio-mapping.json> <output-dir>
```

- **Input:** IBKR Flex CSV with *Include section code and line descriptor = Yes*: rows `HEADER,<code>,...` and `DATA,<code>,...`. Other rows (BOF/EOF, trailers, unmapped sections) are ignored.
- **Per mapped section:** find its `HEADER` row, index columns by name, map each `DATA` row through the section's `columns` (same value forms as accounts: plain string or `{to, type, from}`).
- **Output:** one file `portfolio_anony_<reportDate>.csv` in the parser's format (`"Open Positions","Header",...` / `"Data"`), sections in mapping order, columns in mapping key order; plus the shared `anonym_to_real_id.json`. `reportDate` is the single Report Date of the Open Positions section.
- **Anonymization:** `Anonymiser` becomes configurable by field name; portfolio mode anonymizes `Account ID` in every section with the same reverse map as accounts, so one IBKR account gets one `ANON-*` id everywhere.

**Mapping format** (`tools/csv-converter/sample/portfolio-mapping.json`; section codes and field names to confirm from the sanitised sample):

```json
{
  "rowTypes": { "header": "HEADER", "data": "DATA" },
  "sections": {
    "POST": { "to": "Open Positions", "columns": {
      "ClientAccountID": "Account ID",
      "Symbol": "Symbol", "Description": "Description", "AssetClass": "Asset Class",
      "CurrencyPrimary": "Currency", "Quantity": "Quantity",
      "CostBasisMoney": "Cost Basis", "MarkPrice": "Mark Price",
      "PositionValue": "Position Value", "FifoPnlUnrealized": "FIFO Unrealized P&L",
      "ReportDate": { "to": "Report Date", "type": "date", "from": "yyyy-MM-dd" } } },
    "TRNT": { "to": "Trades", "columns": {
      "ClientAccountID": "Account ID",
      "Symbol": "Symbol", "DateTime": "Date/Time", "Quantity": "Quantity",
      "TradePrice": "T. Price", "Proceeds": "Proceeds", "IBCommission": "Comm/Fee",
      "FifoPnlRealized": "FIFO Realized P&L", "CurrencyPrimary": "Currency" } },
    "RATE": { "to": "Conversion Rates", "optional": true, "columns": {
      "ReportDate": "Report Date", "FromCurrency": "From Currency",
      "ToCurrency": "To Currency", "Rate": "Rate" } }
  }
}
```

**Change handling:**

| IBKR export change | Effect | Fix |
|---|---|---|
| Column added | Ignored (not in mapping) | None |
| Column renamed | Conversion fails: mapped column missing | Edit left-hand key in mapping |
| Column removed (mapped) | Conversion fails, names section + column | Re-add field in Flex Query, or remove from mapping if the app does not require it |
| Section code changed | Required section missing → fails | Edit section key in mapping |
| Row descriptor changed | No sections found → fails | Edit `rowTypes` |

Conversion errors stop before any output is written, so a bad export never reaches the upload.

**Tests (converter, unit):** sample Flex CSV → expected normalized CSV for all three sections; extra column ignored; renamed column passes after mapping edit only; missing mapped column / missing required section / optional section absent; `Account ID` gets the same `ANON-*` id across sections and across runs. **Integration:** converter output parsed by `OpenCsvIbkrFlexQueryParser` without error.

### Anonymization — reuse Accounts pattern
- Reuse the Accounts anonymizer.
- Accounts replaces `accountNumber` with stable `ANON-*` identifiers and stores the reverse mapping.
- For portfolio, apply the same stable-identifier treatment to the account identifier field(s) present in the Flex Query data.
- Anonymization happens before persistence. The reverse mapping is stored the same way as Accounts so display can resolve identifiers when needed.
- Sensitive field: the account identifier (consistent with Accounts). No additional sensitive fields are introduced unless they already exist in the Accounts pattern.

### Flex Query sections and parser
- The existing IBKR parser consumes separate `Open Positions` and `Trades` sections with their expected headers and required columns.
- The offline converter + `mapping.json` must produce output that satisfies those expected headers and required columns for each section.
- Required vs optional fields, date handling, and validation follow the existing parser’s rules.
- The mapped/normalized result is passed to the existing parser and snapshot repository. No new parser is introduced.

### FX rates — IBKR Conversion Rates, fx-rates.json fallback
- **Source:** Flex Query option *Include currency rates = Yes* adds a Conversion Rates section. Expected Flex fields (to confirm from the sanitised sample): `ReportDate`, `FromCurrency`, `ToCurrency`, `Rate`.
- **Conversion:** the section-aware converter maps it to a third optional section, `"Conversion Rates","Header"/"Data"`, with columns `Report Date`, `From Currency`, `To Currency`, `Rate`.
- **Parser:** `OpenCsvIbkrFlexQueryParser` reads the section if present. It keeps only rows with `To Currency` = `CHF` and, per `From Currency`, the row with the latest `Report Date` (≤ the positions Report Date). Missing section → empty map, no error. Present but missing columns, unparseable rate, or rate ≤ 0 → `CsvSchemaException` / row error, import rejected.
- **Model:** `IbkrSnapshot` gains `Map<String, BigDecimal> fxRates` (currency → CHF rate). Not anonymized (not sensitive).
- **Persistence:** `CsvFileIbkrSnapshotRepository` writes `~/.finance-app/data/ibkr-fx-YYYY-MM-DD.csv` (`currency,rate`) alongside the positions/trades files, in the same all-or-nothing write. A missing fx file for an older snapshot loads as an empty map.
- **Resolution:** `PortfolioApplicationService` builds `FxRates` by overlaying the latest snapshot's IBKR rates on `fx-rates.json` (IBKR wins per currency). `FxRates.rate()` is unchanged, so the fallback-to-1 marking still applies to currencies in neither source. The merged rates apply to every row, Accounts included.
- **Why IBKR wins:** rates are as of the report date and match IBKR's own CHF valuation; `fx-rates.json` is hand-maintained and can go stale.

### Failure behavior
- Missing mappings, missing sections/columns, invalid rows, invalid Conversion Rates rows, or anonymization-map errors must fail the import.
- Invalid input must not partially replace a stored snapshot.
- Observable failure (error message / no snapshot update) is required so the user can correct the source or mapping and retry.

## Data notes

- Source: IBKR Flex Query result.
- Intermediate: normalized CSV produced by the offline converter.
- Target: existing portfolio snapshot model via the existing parser and repository, plus the snapshot's FX rate map.
- No change to the Accounts import itself.

## Out of scope

- New in-app column-mapping UI.
- Changes to the Accounts import.
- Portfolio view / display work.
- New anonymization or parsing systems.

## Agentic instructions

- Treat this `design.md` as the live design document.
- Read only the live documents (`requirements.md`, `design.md`) and any linked ADRs.
- Status and open items go in `handoff.md` only.
- Do not duplicate content from the review documents.
- Implementation must stay minimal and reuse the Accounts offline converter + anonymization patterns exactly.

## Related ADRs

- None (direct reuse of existing Accounts design).

## Open items

- Confirm section codes (`POST`, `TRNT`, `RATE`) and field names in `portfolio-mapping.json`, and Conversion Rates field codes and whether a Year-to-Date period lists one rate per day or per report date (from the sanitised sample).

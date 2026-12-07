# Feature Request: 22-account-import (B-21 follow-up, issue #22)

## What it does
Adds **Accounts** as a data type on the existing Import page (built in #20 for Portfolio, extended in #21 for Trades). Today an accounts import takes two steps: a **manual offline step** (`tools/csv-converter/account_conversion.bash`: drop summary rows, rename columns, convert the date, anonymise account numbers) and then an **upload step** (the form on the Accounts page, which imports with no preview). This item merges both into one in-app step, with a **preview** before saving. Reuse the #20 design (`docs/work-items/20/design.md`) and its generic plugin architecture: add format plugins, a new `ImportDataType` value and a new import target. Do not rework the import workflow, controller or preview/confirm flow.

## User trigger
On the Import page the user picks the data type **Accounts**, uploads the raw bank spreadsheet export (CSV), checks the preview, then confirms. Same page, same steps as the Portfolio and Trades imports.

## Happy path
- The app detects the format from the file content. Two format plugins ship for Accounts:
  1. **Bank accounts sheet (raw)**: the raw spreadsheet export the offline converter takes today, as in `e2e/sample_data/sanitised_sample_accounts_raw.csv`.
     - Header (UTF-8 BOM possible, trailing empty column): `bank,main acc holder,account_purpose,acc_no,account_currency,amount_chf,amt_other_currency,other_currency,fx_other_cur_to_chf,as_of_date,status,Latest_comment,extra_info,available_as_cash,cash/Investment,country,can_you_withdraw,`. Detection keys on the required columns `bank`, `acc_no`, `amount_chf`, `account_currency` and `as_of_date`.
     - Account rows are followed by summary/totals rows. **A row whose first column is empty is a summary row and is dropped** (same as the offline tool). The sample has 19 account rows and 8 summary rows.
     - Column mapping (same as `tools/csv-converter/sample/mapping.json`):

       | File column | Domain field |
       |---|---|
       | bank | Bank Name |
       | acc_no | Account Number (anonymised, see below) |
       | accountType (optional column) | Account Type; blank or missing column defaults to `SAVINGS` |
       | amount_chf | Balance |
       | account_currency | Currency |
       | as_of_date (`dd-MMM-yy`, e.g. `10-Oct-26`) | As Of Date |

       All other columns are ignored.
  2. **Finance App accounts CSV**: the current upload format (`bankName,accountNumber,accountType,balance,currency,asOfDate`, ISO date), so already-converted files still import. Its existing validation rules apply (schema, row rules, date not in the future).
- **Anonymisation, as the offline tool does it today** (see `tools/csv-converter/README.md` and its source for the exact rules): each real account number from the raw sheet is stored as `ANON-NNNN`. The real↔ANON pairs live in the mapping file `finance.anonymisation.mapping-file` (`local/anonym_to_real_id.json`). A known account keeps its ANON id, a new account gets the next free id, existing entries are never removed. The mapping file is updated **on confirm only**, never on preview. The Accounts page must show real numbers for newly added accounts **without an app restart** (today `JsonFileAccountIdResolver` loads the file once at startup). Files in the Finance App format are not anonymised (their numbers are stored as given, same as today's upload).
- The file must contain exactly one as-of date; that date is the as-of date of the import (2026-10-10 for the sample).
- The preview shows the mapped rows in a table, with the detected format, the as-of date and the row count. The preview shows **real account numbers** (the user's own data in their own session), not ANON ids.
- On confirm, accounts are stored as the snapshot for that as-of date, replacing an existing snapshot for the same date (existing feature 2.7 behaviour). After confirm the user is redirected to the Accounts page for that date, which shows the imported accounts.
- **The upload form on the Accounts page is removed**; all accounts import goes through the Import page (as #20 did for Portfolio). The Accounts page links to the Import page (e.g. empty-state text and an "Import" link), with the Accounts data type preselected if the existing page supports it cheaply.

## Failure / edge cases
- Same rules as #20: any problem row (bad date, bad number, missing or empty required value) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, and nothing is saved until a fixed file is uploaded. All errors are reported at once.
- More than one distinct as-of date in the file is an error. No account rows (only header and/or summary rows) is an error ("no accounts found").
- An as-of date in the future is an error (existing rule).
- An unknown, present accountType value is an error (allowed: SAVINGS, CHECKING, CREDIT, INVESTMENT).
- Mapping file missing: start a new one. Mapping file unreadable or with an invalid key: the raw-sheet import fails with a clear error on confirm and nothing is saved (neither snapshot nor mapping). Mapping file path not configured: raw-sheet import is an error with a clear message.
- An unrecognised format gives a clear error listing the supported formats for the selected data type. Uploading a Portfolio or Trades file with data type Accounts (or the reverse) is an unrecognised format.

## Acceptance criteria (for the spec agent to refine)
- Uploading the sample raw sheet with data type Accounts shows format "Bank accounts sheet", as-of date 2026-10-10, 19 rows, no errors, enabled Confirm.
- Confirm saves the 2026-10-10 snapshot; the Accounts page for that date lists 19 accounts showing real account numbers; the stored snapshot file holds only ANON ids; the mapping file holds 19 entries.
- Re-importing the same file replaces the snapshot; still 19 accounts; the mapping file is unchanged (same ids).
- A Finance App format file imports with its own format name and its date.
- Invalid fixtures (bad number, bad date, two dates, unknown account type, header only) show errors and disable Confirm. Test agents create small fixtures under `e2e/data/` (e.g. `accounts_raw_invalid_bad_number.csv`); do not use the full sample for error cases. E2E tests must point the mapping file at a temporary path, never at the real `local/` file.
- The Accounts page has no upload form; sort, filter, totals and snapshot selector keep working.
- Portfolio (#20) and Trades (#21) imports keep working unchanged.

## Out of scope
- Removing or changing `tools/csv-converter` and `pdf_to_excel.py` (kept for now; a later cleanup item).
- PDF or .xlsx input, user-defined column mapping, other bank sheet layouts, import history or undo.
- Importing the ignored raw columns (holder, purpose, other currency, status, etc.).

## Dependencies
- #20 GUI Import (Portfolio) and #21 Trades: Import page, plugin interface, registry, preview/confirm flow, `PendingImport`. Reuse them.
- Existing accounts domain (`BankAccount`, `AccountType`, snapshot-by-date repository, `AccountCsvRowValidator`, `AccountIdResolver`).
- Offline converter logic in `tools/csv-converter` (reference for summary-row, date, defaulting and anonymisation rules).

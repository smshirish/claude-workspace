# Work Item: 022 - Account Import (raw bank accounts sheet + Finance App accounts CSV)

**Status:** `Done`  
**Created:** 2026-12-06  
**Issue:** #22  
**Title:** Account Import (raw bank accounts sheet + Finance App accounts CSV)

## 1. Objective

Adds **Accounts** as a third data type on the Import page built in #20 (extended in #21). Two new format plugins, "Bank accounts sheet" (the raw spreadsheet export) and "Finance App accounts CSV" (today's upload format), detect, parse and validate account files. The raw sheet is anonymised in-app the way `tools/csv-converter` does it today (summary rows dropped, columns renamed, date converted, account numbers replaced by `ANON-NNNN`), so the manual offline step goes away. The preview shows real account numbers; on confirm the snapshot (ANON ids only) and the anonymisation mapping file are saved. The upload form on the Accounts page is removed. The #20 workflow, controller and preview/confirm flow are reused, not reworked.

## 2. Context & Background

### Questions asked

- Where does the raw-sheet format detection key? → The required header columns `bank`, `acc_no`, `amount_chf`, `account_currency`, `as_of_date` (request).
- How are summary rows identified? → First column empty (same as the offline tool).
- When is the mapping file written? → On confirm only, never on preview (request).
- Does the preview show ANON or real numbers? → Real numbers (request).
- Are Finance App format files anonymised? → No, numbers stored as given (request).
- Is the old Accounts-page upload kept? → No, removed (request).

## Requirements

### Data type and detection

1. The Import page data-type selector offers "Accounts" in addition to "Portfolio" and "Trades". Selecting it uses only Accounts plugins.
2. A new `ImportDataType` value `ACCOUNTS` and a new import target (save an account snapshot for an as-of date) are added. The #20 plugin interface, registry, controller and preview/confirm flow, and `PendingImport`, are reused without rework.
3. Two Accounts plugins ship:
   - **Bank accounts sheet** (raw): detected when the header line (after an optional UTF-8 BOM, tolerating a trailing empty column) contains the columns `bank`, `acc_no`, `amount_chf`, `account_currency` and `as_of_date`.
   - **Finance App accounts CSV**: detected when the header is `bankName,accountNumber,accountType,balance,currency,asOfDate`.
4. A file that matches no Accounts plugin gives an error listing the supported formats for Accounts ("Bank accounts sheet", "Finance App accounts CSV"). Nothing is imported. A Portfolio or Trades file uploaded as Accounts, or an accounts file uploaded as Portfolio or Trades, is unrecognised.

### Bank accounts sheet: parsing and mapping

5. Rows whose first column is empty are summary rows and are dropped. Remaining rows are account rows. If none remain, the error is "no accounts found".
6. Columns map to the account domain fields as follows; all other columns are ignored:

   | File column | Domain field |
   |---|---|
   | bank | Bank Name |
   | acc_no | Account Number (anonymised, req. 9) |
   | accountType (optional column) | Account Type; blank or missing column defaults to `SAVINGS` |
   | amount_chf | Balance |
   | account_currency | Currency |
   | as_of_date (`dd-MMM-yy`, e.g. `10-Oct-26`) | As Of Date |

7. A present, non-blank accountType must be one of SAVINGS, CHECKING, CREDIT, INVESTMENT; anything else is a row error.
8. The file must contain exactly one distinct as-of date; it becomes the import's as-of date. More than one distinct date is an error.

### Anonymisation (raw sheet only)

9. Each account number from the raw sheet is stored as `ANON-NNNN`. The real-to-ANON pairs live in the mapping file configured by `finance.anonymisation.mapping-file` (`local/anonym_to_real_id.json`). A known account number keeps its ANON id; a new one gets the next free id; existing entries are never removed (same rules as `tools/csv-converter`).
10. The mapping file is not modified during preview (ids shown are never persisted) and is written only on confirm, together with the snapshot. If either write fails, neither snapshot nor mapping change persists.
11. Mapping file missing: a new one is started. Mapping file unreadable, or containing a key not of the form `ANON-NNNN`: the import fails on confirm with a clear error, and neither snapshot nor mapping is saved. Mapping file path not configured: a raw-sheet import is an error with a clear message.
12. After a confirm, the Accounts page shows the real account numbers of newly added accounts without an app restart (the account id resolver must see mapping changes made by the import).
13. Finance App format files are not anonymised; account numbers are stored as given.

### Finance App accounts CSV

14. Columns are `bankName,accountNumber,accountType,balance,currency,asOfDate` with an ISO date. The existing validation rules apply unchanged (schema, row rules via `AccountCsvRowValidator`, date not in the future). The as-of date of the import is the file's single distinct as-of date (as req. 8).

### Validation and preview

15. As in #20: any problem row (bad date, bad number, missing or empty required value, unknown account type) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, all errors are reported at once, and nothing is saved until a fixed file is uploaded. Confirm is disabled while errors exist.
16. An as-of date in the future is an error (existing rule), for both formats.
17. The preview shows the mapped rows in a table, the detected format name, the as-of date and the row count. Account numbers shown are the real numbers (raw sheet) or as given (Finance App format), never ANON ids.

### Confirm and Accounts page

18. On confirm, accounts are stored as the snapshot for the as-of date, replacing an existing snapshot for the same date (feature 2.7 behaviour). The stored snapshot holds only ANON ids for raw-sheet imports. The user is then redirected to the Accounts page for that date, which lists the imported accounts.
19. Re-importing the same raw file replaces the snapshot and leaves the mapping file unchanged (same ids).
20. The upload form on the Accounts page (and its upload endpoint, if no longer used) is removed. The Accounts page links to the Import page (empty-state text and an "Import" link). The Accounts data type is preselected via the link only if the existing Import page supports it cheaply (e.g. an existing query-parameter mechanism); otherwise the Import page is not changed for this.
21. Accounts page sorting, filtering, totals and the snapshot selector keep working. Portfolio (#20) and Trades (#21) imports keep working unchanged.
22. New Thymeleaf elements follow the `data-testid` rules in `.claude/rules/thymeleaf-templates.md` (e.g. the Import link on the Accounts page).

## 3. Acceptance Criteria

- [ ] Uploading `e2e/sample_data/sanitised_sample_accounts_raw.csv` with data type Accounts shows format "Bank accounts sheet", as-of date 2026-10-10, 19 rows, no errors, enabled Confirm. (reqs 3, 5, 8, 17)
- [ ] The 8 summary rows of the sample are dropped; the BOM and trailing empty column do not break detection. (reqs 3, 5)
- [ ] Preview shows real account numbers, and the mapping file is unchanged after preview. (reqs 10, 17)
- [ ] Confirm saves the 2026-10-10 snapshot; the Accounts page for that date lists 19 accounts with real numbers, with no app restart; the snapshot file holds only `ANON-NNNN` ids; the mapping file holds 19 entries. (reqs 9, 12, 18)
- [ ] Re-importing the same file leaves 19 accounts and an unchanged mapping file. (req 19)
- [ ] A file with a new account number added gets the next free ANON id and existing ids are kept. (req 9)
- [ ] A Finance App format file imports with format "Finance App accounts CSV" and its own date, numbers stored as given. (reqs 13, 14)
- [ ] Invalid fixtures each show errors with row and column and disable Confirm: bad number, bad date, two distinct as-of dates, unknown account type, header only / summary rows only ("no accounts found"), future date. (reqs 5, 7, 8, 15, 16)
- [ ] A blank accountType and a missing accountType column both default to `SAVINGS`. (req 6)
- [ ] Unreadable mapping file or invalid key: confirm fails with a clear error; no snapshot and no mapping change. Missing mapping file: created on confirm. Path not configured: clear error. (reqs 10, 11)
- [ ] A Portfolio or Trades file uploaded as Accounts gives an unrecognised-format error listing the Accounts formats. (req 4)
- [ ] The Accounts page has no upload form and has an Import link; sort, filter, totals and snapshot selector still work. (reqs 20, 21)
- [ ] E2E tests point the mapping file at a temporary path, never the real `local/` file; error-case fixtures are small files under `e2e/data/`, not the full sample.
- [ ] Portfolio and Trades import tests still pass unchanged. (req 21)

## 4. Constraints & Out of Scope

- Removing or changing `tools/csv-converter` and `pdf_to_excel.py` (a later cleanup item).
- PDF or .xlsx input, user-defined column mapping, other bank sheet layouts, import history or undo.
- Importing the ignored raw columns (holder, purpose, other currency, status, etc.).
- Anonymising Finance App format files.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

## Original request

*Feature Request: 22-account-import (B-21 follow-up, issue #22)*

### What it does

Adds **Accounts** as a data type on the existing Import page (built in #20 for Portfolio, extended in #21 for Trades). Today an accounts import takes two steps: a **manual offline step** (`tools/csv-converter/account_conversion.bash`: drop summary rows, rename columns, convert the date, anonymise account numbers) and then an **upload step** (the form on the Accounts page, which imports with no preview). This item merges both into one in-app step, with a **preview** before saving. Reuse the #20 design (`docs/work-items/20/design.md`) and its generic plugin architecture: add format plugins, a new `ImportDataType` value and a new import target. Do not rework the import workflow, controller or preview/confirm flow.

### User trigger

On the Import page the user picks the data type **Accounts**, uploads the raw bank spreadsheet export (CSV), checks the preview, then confirms. Same page, same steps as the Portfolio and Trades imports.

### Happy path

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

### Failure / edge cases

- Same rules as #20: any problem row (bad date, bad number, missing or empty required value) blocks the import. Each error shows its row and column, problem rows are highlighted in the preview, and nothing is saved until a fixed file is uploaded. All errors are reported at once.
- More than one distinct as-of date in the file is an error. No account rows (only header and/or summary rows) is an error ("no accounts found").
- An as-of date in the future is an error (existing rule).
- An unknown, present accountType value is an error (allowed: SAVINGS, CHECKING, CREDIT, INVESTMENT).
- Mapping file missing: start a new one. Mapping file unreadable or with an invalid key: the raw-sheet import fails with a clear error on confirm and nothing is saved (neither snapshot nor mapping). Mapping file path not configured: raw-sheet import is an error with a clear message.
- An unrecognised format gives a clear error listing the supported formats for the selected data type. Uploading a Portfolio or Trades file with data type Accounts (or the reverse) is an unrecognised format.

### Acceptance criteria (for the spec agent to refine)

- Uploading the sample raw sheet with data type Accounts shows format "Bank accounts sheet", as-of date 2026-10-10, 19 rows, no errors, enabled Confirm.
- Confirm saves the 2026-10-10 snapshot; the Accounts page for that date lists 19 accounts showing real account numbers; the stored snapshot file holds only ANON ids; the mapping file holds 19 entries.
- Re-importing the same file replaces the snapshot; still 19 accounts; the mapping file is unchanged (same ids).
- A Finance App format file imports with its own format name and its date.
- Invalid fixtures (bad number, bad date, two dates, unknown account type, header only) show errors and disable Confirm. Test agents create small fixtures under `e2e/data/` (e.g. `accounts_raw_invalid_bad_number.csv`); do not use the full sample for error cases. E2E tests must point the mapping file at a temporary path, never at the real `local/` file.
- The Accounts page has no upload form; sort, filter, totals and snapshot selector keep working.
- Portfolio (#20) and Trades (#21) imports keep working unchanged.

### Out of scope

- Removing or changing `tools/csv-converter` and `pdf_to_excel.py` (kept for now; a later cleanup item).
- PDF or .xlsx input, user-defined column mapping, other bank sheet layouts, import history or undo.
- Importing the ignored raw columns (holder, purpose, other currency, status, etc.).

### Dependencies

- #20 GUI Import (Portfolio) and #21 Trades: Import page, plugin interface, registry, preview/confirm flow, `PendingImport`. Reuse them.
- Existing accounts domain (`BankAccount`, `AccountType`, snapshot-by-date repository, `AccountCsvRowValidator`, `AccountIdResolver`).
- Offline converter logic in `tools/csv-converter` (reference for summary-row, date, defaulting and anonymisation rules).

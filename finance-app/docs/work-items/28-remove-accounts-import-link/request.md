# Request

**Issue:** #28  
**Title:** Remove the Accounts screen's own Import link (B-29)

## Original idea

Backlog B-29 (tech-debt, G-A1): the Accounts screen still has its own import function; remove it, since the Import menu now handles account import (#22).
#22 already removed the `POST /accounts/import` upload. What remains is a redundant "Import" link above the Accounts table; the top menu has its own Import link.

## Acceptance criteria

- The Accounts page no longer shows its own "Import" link above the table (`accounts-import-link`).
- The top menu's Import link still opens the import page.
- After a successful account import, the Accounts page still shows "Imported N accounts for <date>".
- With no accounts, the Accounts page still shows "No accounts imported yet." with its "Import accounts" link.

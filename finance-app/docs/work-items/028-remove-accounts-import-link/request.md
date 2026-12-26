# Work Item: 028 - Remove the Accounts screen's own Import link (B-29)

**Status:** `Done`  
**Created:** 2026-12-08  
**Issue:** #28  
**Title:** Remove the Accounts screen's own Import link (B-29)

## 1. Objective

Remove the Accounts screen's own Import link (B-29).

## 2. Context & Background

Backlog B-29 (tech-debt, G-A1): the Accounts screen still has its own import function; remove it, since the Import menu now handles account import (#22).
#22 already removed the `POST /accounts/import` upload. What remains is a redundant "Import" link above the Accounts table; the top menu has its own Import link.

## 3. Acceptance Criteria

- The Accounts page no longer shows its own "Import" link above the table (`accounts-import-link`).
- The top menu's Import link still opens the import page.
- After a successful account import, the Accounts page still shows "Imported N accounts for <date>".
- With no accounts, the Accounts page still shows "No accounts imported yet." with its "Import accounts" link.

## 4. Constraints & Out of Scope

Not recorded (`fix` workflow).

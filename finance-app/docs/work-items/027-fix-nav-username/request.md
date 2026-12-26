# Work Item: 027 - Remove "Welcome <username>" from the top menu; show the username after the app name (B-30)

**Status:** `Done`  
**Created:** 2026-12-08  
**Issue:** #27  
**Title:** Remove "Welcome <username>" from the top menu; show the username after the app name (B-30)

## 1. Objective

Remove "Welcome <username>" from the top menu; show the username after the app name (B-30).

## 2. Context & Background

Backlog B-30 (bug, G-A1): remove the "Welcome <username>" text from the top menu bar; show the username after the app name in the top-left corner instead, e.g. `Finance (<username>)`.

## 3. Acceptance Criteria

- The top menu bar no longer shows "Welcome, <username>".
- The app name in the top-left corner reads "Finance (<username>)" for the logged-in user, on every page that uses the shared nav.
- The username element keeps a data-testid (`nav-username`) so E2E can assert it.
- The dashboard's in-page "Welcome back, <username>." text is unchanged (out of scope).

## 4. Constraints & Out of Scope

Not recorded (`fix` workflow).

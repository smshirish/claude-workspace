# Request

**Issue:** #20 — Complete portfolio import feature

## Request

Complete the portfolio import feature.

Given a Flex Query result from IBKR, the portfolio data should be imported.

It should follow the same design pattern as the accounts import. Specifically:
- Column mapping design should be the same as accounts.
- Anonymization design should be the same as accounts.

## Why

Portfolio data from IBKR Flex Query needs to be imported in a consistent, familiar way that matches the existing accounts import flow (mapping + anonymization).

## Scope

- Implement portfolio import from IBKR Flex Query results.
- Reuse the accounts import patterns for column mapping and anonymization.
- Design first (follow work-items process). Implementation after design is approved.

## Success looks like

- User can provide an IBKR Flex Query result and import portfolio data.
- Column mapping works the same way as accounts.
- Anonymization works the same way as accounts.

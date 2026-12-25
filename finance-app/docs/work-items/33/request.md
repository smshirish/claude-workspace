# Request

**Issue:** #33 — Android UI with thin REST API (Dashboard first)

## Request

Build a native Android UI for the finance web application while keeping the existing backend and web UI unchanged.

Approach:
- Add a thin REST/JSON API layer on top of the existing use cases.
- The Android app consumes these new endpoints.
- Start with the Dashboard as the first use case.

## Why

Enable a native mobile experience without rewriting the backend or changing the current web application.

## Scope

- Thin REST API layer (new controllers under `/api/...`) that reuses existing use cases.
- First endpoint and screen: Dashboard.
- Android client (Kotlin + Jetpack Compose recommended).
- Design first (follow work-items process). Implementation after design is approved.

## Success looks like

- Existing web UI continues to work unchanged.
- A REST endpoint returns Dashboard data as JSON.
- An Android app can display the Dashboard by calling that endpoint.

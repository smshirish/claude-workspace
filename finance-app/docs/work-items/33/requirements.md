# Requirements

**Issue:** #33  
**Title:** Android UI with thin REST API (Dashboard first)

## Summary

Add a thin REST/JSON API layer on top of the existing use cases and build a native Android app that consumes it. The first use case is the Dashboard. The existing web UI must remain unchanged.

## Questions asked

- Approach? → Thin REST API on existing use cases + native Android client.
- First screen? → Dashboard.
- Android tech? → Kotlin + Jetpack Compose (recommended default).

## Requirements

1. **Thin REST API layer**  
   Add REST/JSON endpoints (under `/api/...`) that call the existing use cases. Do not change the current Spring MVC web controllers or templates.

2. **Dashboard endpoint**  
   Provide a REST endpoint that returns the same Dashboard data currently shown on the web Dashboard, as JSON.

3. **Android Dashboard screen**  
   The Android app must be able to call the Dashboard endpoint and display the data. Use Kotlin + Jetpack Compose for the first screen.

4. **No impact on web UI**  
   The existing web application (Dashboard, Portfolio, Accounts, Authentication) must continue to work exactly as before.

5. **Authentication**  
   For the first version, the Android app may use a simple approach (e.g. session/cookie reuse or a basic token). Full auth design can be refined later. The endpoint must not be publicly open without any protection if the web app is not.

## Acceptance criteria

- [ ] Existing web UI works unchanged.
- [ ] A REST endpoint returns Dashboard data as JSON.
- [ ] Android app displays the Dashboard by calling that endpoint.
- [ ] The API layer only reuses existing use cases (no business logic duplicated).

## Out of scope

- Full Android app with all screens (only Dashboard first).
- Rewriting the web UI.
- New business logic or domain changes.
- Production-grade OAuth/JWT (basic protection is enough for the first version).

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

# Work Item: 030 - Remove the unused AuthenticationApplicationService (B-5)

**Status:** `Done`  
**Created:** 2026-12-08  
**Issue:** #30  
**Title:** Remove the unused AuthenticationApplicationService (B-5)

## 1. Objective

Remove the unused AuthenticationApplicationService (B-5).

## 2. Context & Background

Backlog B-5 (tech-debt): `AuthenticationApplicationService` is not wired into the Spring Security filter chain; login is driven by `DaoAuthenticationProvider`. Nothing in `src/main` calls it or its port `AuthenticateUserUseCase`. Decision: remove it.

## 3. Acceptance Criteria

- `AuthenticationApplicationService` (`application/service`) and `AuthenticateUserUseCase` (`domain/port/in`) are deleted, together with `AuthenticationApplicationServiceTest`.
- No remaining code refers to either type; `mvn test` passes.
- Logging in with valid credentials still opens the dashboard.
- Logging in with wrong credentials still shows the login error.

## 4. Constraints & Out of Scope

Not recorded (`fix` workflow).

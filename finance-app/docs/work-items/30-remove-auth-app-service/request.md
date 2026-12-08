# Request

**Issue:** #30  
**Title:** Remove the unused AuthenticationApplicationService (B-5)

## Original idea

Backlog B-5 (tech-debt): `AuthenticationApplicationService` is not wired into the Spring Security filter chain; login is driven by `DaoAuthenticationProvider`. Nothing in `src/main` calls it or its port `AuthenticateUserUseCase`. Decision: remove it.

## Acceptance criteria

- `AuthenticationApplicationService` (`application/service`) and `AuthenticateUserUseCase` (`domain/port/in`) are deleted, together with `AuthenticationApplicationServiceTest`.
- No remaining code refers to either type; `mvn test` passes.
- Logging in with valid credentials still opens the dashboard.
- Logging in with wrong credentials still shows the login error.

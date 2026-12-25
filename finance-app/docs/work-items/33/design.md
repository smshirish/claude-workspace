# Design

**Issue:** #33  
**Title:** Android UI with thin REST API (Dashboard first)

## Overview

Add a thin REST/JSON API layer that reuses existing use cases, plus a first Android Dashboard screen. Existing web UI stays unchanged. Deploy the Spring Boot app to Azure App Service so the Android phone can reach it without exposing a local laptop.

## API layer

- New REST controllers under `/api/...` (e.g. `/api/dashboard`).
- Controllers call the same use cases already used by the web controllers.
- Return JSON. No business logic in the API layer.
- Existing Spring MVC controllers and Thymeleaf templates are left untouched.

## Android client

- Kotlin + Jetpack Compose.
- First screen: Dashboard, calling the new `/api/dashboard` endpoint.
- Base URL configurable (points to the Azure App Service URL).

## Configuration analysis (what must be externalised for Azure)

Current `application.yml` already externalises some values via environment variables or `${user.home}`:

| Setting | Current value | Azure implication |
|---------|---------------|-------------------|
| `server.port` | `${APP_PORT}` | App Service sets `PORT`. Spring Boot reads it automatically. No code change. |
| `finance.security.default-admin-password` | `${ADMIN_PASSWORD}` | Set as App Service application setting. |
| `finance.anonymisation.mapping-file` | `${MAPPING_FILE}` | Must point to a persistent location (see storage below). |
| `finance.storage.users-file` | `${user.home}/.finance-app/data/users.csv` | Local home directory. Must be moved. |
| `finance.storage.accounts-file` | `${user.home}/.finance-app/data/accounts.csv` | Same. |
| `finance.storage.ibkr-data-dir` | `${user.home}/.finance-app/data` | Same. |
| `finance.storage.fx-rates-file` | `${user.home}/.finance-app/data/fx-rates.json` | Same. |
| `finance.storage.fx-pairs-file` | `${user.home}/.finance-app/data/FxRates.yaml` | Same. |
| `spring.config.import` | `optional:file:./app.env` | Optional local file. Not required on Azure. |

### Storage recommendation for Azure
The app currently stores all data as local files under the user home directory. On App Service the local filesystem is ephemeral (or limited). For a first version:

- Mount an **Azure Files** share (or use **Azure Blob Storage**) and set the `finance.storage.*` paths to point at the mounted location.
- Alternatively, set the paths via App Service application settings to a persistent directory if one is available.
- No Java code change is required if the paths remain configurable via properties/environment variables (they already are).

### Secrets
- `ADMIN_PASSWORD` and any future secrets go into App Service application settings (or Key Vault references). Do not hard-code them.

## Azure deployment notes

- Target: **Azure App Service** (Linux, Java 17 or 21).
- Deploy the regular Spring Boot JAR (`mvn package`). No code changes required for basic deployment.
- App Service terminates TLS. The app can listen on HTTP internally.
- Restrict access so the app is not publicly open:
  - Enable **Easy Auth** (Azure AD / Microsoft account) and allow only the owner’s identity, **or**
  - Use IP restrictions + private access.
- Android app calls the App Service URL (e.g. `https://your-app.azurewebsites.net/api/dashboard`).
- Existing web UI continues to work on the same App Service instance.

## Out of scope

- Full multi-screen Android app.
- Database migration (file storage remains, only location changes).
- Production-grade OAuth/JWT (Easy Auth or basic protection is sufficient for the first version).

## Agentic instructions

- Treat this `design.md` as the live design document.
- Read only the live documents and any linked ADRs.
- Status and open items go in `handoff.md` only.
- Do not duplicate content from review documents.

## Related ADRs

- None

## Open items

- None

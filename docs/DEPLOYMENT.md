# CivicDesk container deployment

This repository ships a browser UI, Spring Boot API, and PostgreSQL/pgvector Compose stack. Compose is a deployment template, not a production deployment: it does not provision TLS, an identity provider, cloud secret storage, firewall rules, backups, or monitoring. Do not expose it publicly until the production checklist below is complete.

## Required configuration

Copy `.env.example` to `.env` and set real values using a password manager or secret manager. `.env` is ignored by Git and excluded from both Docker build contexts.

| Variable | Required | Purpose |
|---|---|---|
| `GEMINI_API_KEY` | Yes | Backend chat provider credential. Never place it in frontend configuration. |
| `DB_USERNAME`, `DB_PASSWORD` | Yes | Restricted PostgreSQL application credentials; use a long random password. |
| `POSTGRES_BOOTSTRAP_PASSWORD` | Yes | PostgreSQL initialization password for a new Compose volume. Keep it separate from the application password and protect it as a database administrator secret. |
| `POSTGRES_BOOTSTRAP_USER` | No | Bootstrap role name; defaults to `postgres`. It must differ from `DB_USERNAME`. |
| `POSTGRES_DB` | No | Database name; defaults to `spring_ai_assistant`. |
| `OAUTH2_ISSUER_URI` | Yes | Exact JWT issuer configured in the backend resource server and OIDC client discovery. |
| `OIDC_ORIGIN` | Yes | The identity-provider origin only (scheme and host, optional port), used for the frontend Content Security Policy. |
| `OIDC_CLIENT_ID` | Yes | Public OIDC SPA client identifier; it is not a secret and has no client secret. |
| `OAUTH2_ROLES_CLAIM` | No | JWT claim containing `ADMIN` and/or `CONTENT_EDITOR`; defaults to `roles`. |
| `CIVICDESK_HTTP_PORT` | No | Host port for the frontend; defaults to `8088`. |
| `CIVICDESK_BIND_ADDRESS` | No | Host address to bind; defaults to loopback (`127.0.0.1`). |
| `APP_EMBEDDING_ENABLED` | No | Defaults to `false` to prevent unplanned embedding calls/costs. |
| `APP_EMBEDDING_MODEL`, `APP_EMBEDDING_DIMENSIONS` | No | Embedding model and fixed schema dimensions (`768`) when enabled. |
| `APP_EMBEDDING_TIMEOUT_MILLIS` | No | Provider timeout; defaults to `10000`. |
| `APP_ANSWER_CONTENT_RETENTION_DAYS`, `APP_FEEDBACK_RETENTION_DAYS` | No | Privacy retention settings; defaults to 30 and 365 days. |

The OIDC provider must support Authorization Code with PKCE (`S256`) for a public SPA. Register the browser origin and exact redirect URI `https://<deployment-host>/` (for local use, `http://localhost:8088/`) with the provider. The provider must allow the frontend origin to call its discovery and token endpoints. Configure the API access token to include the configured role claim. Assign `CONTENT_EDITOR` to editors and `ADMIN` to administrators. The backend remains the authorization authority; frontend role checks only control what the UI displays.

The browser holds the access token in memory only. It is not put in `localStorage`, cookies, URLs, analytics, or logs. A page reload requires signing in again. The frontend uses same-origin `/api` reverse proxying, so no backend CORS allow-list is needed. The public-facing chat screen follows the existing authenticated CivicDesk API contract; feedback also requires sign-in. Language selection and landing information are available before authentication.

## Start locally

1. Copy and edit the ignored environment file:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Set `GEMINI_API_KEY`, strong separate `DB_PASSWORD` and `POSTGRES_BOOTSTRAP_PASSWORD` values, the real `OAUTH2_ISSUER_URI`, matching `OIDC_ORIGIN`, and an `OIDC_CLIENT_ID` registered for the local redirect URL.
3. Start the stack:

   ```powershell
   docker compose up --build -d
   ```

4. Open `http://localhost:8088`. Check `http://localhost:8088/actuator/health` for the sanitized application health response and `docker compose ps` for service health.

The UI container is an unprivileged Nginx image; the application runs as a dedicated non-root user. PostgreSQL uses the `pgvector/pgvector:pg16` image required by the existing vector schema. Application and database ports are not published to the host; only the UI is bound to loopback by default.

## Startup, migrations, and persistent data

PostgreSQL readiness gates application startup. On a new volume, the PostgreSQL initialization script uses the bootstrap role to create the separate application login, assign it ownership of the application database, and install pgvector before Flyway runs. The application login is not a PostgreSQL superuser. Initialization scripts run only when PostgreSQL initializes an empty data directory; changing these environment variables does not update credentials or roles in an existing volume. For an existing volume, have a DBA provision a restricted application role, grant database ownership/required schema privileges, and install pgvector before changing the app credentials. Spring Boot runs Flyway migrations at startup; Hibernate validates the resulting schema and does not create/update tables. The `civicdesk-postgres` named volume persists database files across container recreation. Do not run `docker compose down -v` unless permanent deletion of the database is explicitly intended.

The migration locations are defined by `application-prod.yml`. The database-specific migrations use versions 4–6; CivicDesk feedback uses version 7 so Flyway does not encounter the previous duplicate version-4 collision. The new PostgreSQL migration set resolves seven versioned migrations in total. Before the first production start, run PostgreSQL integration tests against the exact selected image and verify migration resolution/application against a disposable database. Do not point a first-start or migration experiment at an existing production database. Preserve Flyway history and take a verified backup before any migration change.

The version-7 feedback migration was not previously deployed by this change. If an existing database’s Flyway history already contains version 4 for the feedback schema (for example, an earlier local development run), stop and inspect the migration history before upgrading; do not delete the database, edit Flyway history, or rerun migrations to force a match. A real PostgreSQL database with the existing PostgreSQL V4–V6 history should retain those migrations and apply the new V7 migration.

## Operations

- **Health:** the app health check uses `/actuator/health/readiness`; Compose also checks database readiness. Only sanitized health paths are proxied by Nginx. Metrics and other actuator endpoints are not exposed through the frontend.
- **Logs:** `docker compose logs -f app` shows application logs. Nginx access logs are disabled to avoid recording OIDC callback query strings; its warning/error output goes to stderr. Do not enable body/header logging or collect bearer tokens, prompts, answers, or provider credentials. Follow the retention policy for application logs at the host/logging platform.
- **Backups:** schedule encrypted PostgreSQL logical or physical backups outside this Compose file; retain off-host copies, protect backup credentials, and periodically test restore into an isolated PostgreSQL/pgvector instance. The Docker volume alone is not a backup.
- **Rollback:** keep the previous application image/build artifact and deployment configuration. Roll the app/frontend back together when API/UI contracts change. Flyway migrations are forward-only by default: restore the verified pre-migration backup or apply a reviewed forward fix; do not delete migration history or manually downgrade production schema.
- **Updates:** pin base images to reviewed patch versions or digests and rebuild regularly for security updates. Review dependency and image vulnerabilities before promotion. Initial Dockerfile tags are versioned but not digest-pinned.

## Production security checklist

- Terminate TLS at a maintained reverse proxy/load balancer; forward only to the loopback-bound frontend, and enforce HTTPS/HSTS at that edge.
- Store `GEMINI_API_KEY` and database credentials in deployment secret management, not a committed `.env`, image layer, build argument, shell history, or CI log.
- Use a dedicated least-privilege PostgreSQL role and network; Compose initializes a non-superuser application role for new volumes, while existing volumes need an explicit DBA role setup. Restrict database ingress to the application network and apply host/network firewall rules.
- Register exact production OIDC redirect/origin URLs. Validate issuer, audience, signing-key rotation, token expiry, role claim mapping, and role assignment with the identity-provider owner. Require MFA for administrative roles.
- Keep `APP_EMBEDDING_ENABLED=false` unless the organization approves sending the redacted source/query text to the provider and accepts the cost/privacy impact.
- Review the configured retention periods, audit/log retention, source content, data residency, and legal requirements. Pattern redaction is not comprehensive.
- Configure and test off-host encrypted backups, restore procedures, disk-capacity alerts, resource monitoring, and incident response.
- Run the full test suite and PostgreSQL Testcontainers verification with Docker before release. Compose health alone does not establish migration correctness or application security.
- Set resource limits appropriate to the actual workload and load-test them. Compose `mem_limit`/`cpus` values here are conservative starting points, not capacity guarantees.

The dependency-free frontend contract smoke tests can be run with `python -m unittest discover -s frontend -p "test_*.py"`. They validate DOM references, configured languages, API DTO declarations, token-storage constraints, and responsive breakpoints; they are not browser-driven end-to-end tests.

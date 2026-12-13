# Spring AI Assistant API

A Java and Spring Boot REST API that demonstrates AI chat and retrieval-augmented generation (RAG) with Spring AI and the Gemini Developer API. It also includes persistent knowledge-document and versioned official-source APIs, plus a sample weather endpoint.

## What this project does

- Sends chat prompts to Gemini using Spring AI's `ChatClient`.
- Accepts one system instruction followed by one or more user messages.
- Searches persistent knowledge documents by keyword and uses matching documents as context for a chat response.
- Adds, lists, retrieves, searches, and deletes knowledge documents stored through Spring Data JPA.
- Stores official source metadata and immutable, checksummed content versions with an append-only audit history.
- Returns sample weather data for Pune, Mumbai, and Delhi.
- Validates API input and returns a consistent JSON error response.

## Requirements

- Java 21
- Maven 3.6.3 or later
- A Gemini Developer API key from [Google AI Studio](https://aistudio.google.com/apikey)

The application uses Spring Boot 3.5.7, Spring AI 1.1.0, Flyway-managed database migrations, and the `gemini-3.5-flash-lite` model. The default `dev` profile uses a file-backed H2 database in PostgreSQL compatibility mode. The `prod` profile uses PostgreSQL. Gemini's free tier has usage limits and model availability can change; quota exhaustion or rate limiting can temporarily prevent chat requests.

The repository also includes a responsive CivicDesk browser interface under `frontend/` and a Docker Compose deployment template. The interface uses the existing CivicDesk and source APIs and an external OIDC provider; it does not contain provider API keys or an embedded administrator account. See [container deployment and security requirements](docs/DEPLOYMENT.md).

## Configure the API key

1. Create a Gemini API key in [Google AI Studio](https://aistudio.google.com/apikey).
2. From the project root, copy the example environment file:

   ```powershell
   Copy-Item .env.example .env
   ```

3. Open `.env` and replace the example value with your key:

   ```dotenv
   GEMINI_API_KEY=PASTE_YOUR_GEMINI_API_KEY_HERE
   ```

Spring Boot imports this file when the application starts. The Gemini key stays on your computer; do not put it in a Postman request, source code, screenshots, or a public commit. `.env` is listed in `.gitignore`; `.env.example` contains blank secret placeholders. Docker Compose also requires PostgreSQL and OIDC configuration; see [deployment setup](docs/DEPLOYMENT.md). If a real key is ever published, revoke it in Google AI Studio and create another one.

The `dev` profile uses H2 and does not require the database variables. To use the PostgreSQL profile, set `SPRING_PROFILES_ACTIVE=prod` and provide `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` through environment variables or your local ignored `.env` file. The production database schema is created by Flyway; Hibernate is configured to validate it, not create or update it. Use a PostgreSQL database that you have explicitly provisioned and backed up before running the production profile.

## Run the application

From the project root:

```powershell
mvn clean test
mvn spring-boot:run
```

The default `dev` profile persists its local H2 database under the ignored `data/` directory, so data survives application restarts. To run against PostgreSQL, first create and back up a database, set the three `DB_*` values and activate the `prod` profile. The API listens at `http://localhost:8080`. Check that it started with:

```text
GET http://localhost:8080/actuator/health
```

## Try chat in Postman

Create a `POST` request to `http://localhost:8080/api/chat`, set `Content-Type` to `application/json`, then select **Body → raw → JSON** and send:

```json
{
  "messages": [
    {
      "role": "system",
      "message": "You are a senior Java developer. Explain concepts in simple language with practical examples."
    },
    {
      "role": "user",
      "message": "What is Spring Boot?"
    }
  ]
}
```

The `messages` array must start with exactly one non-blank `system` message and contain at least one non-blank `user` message. Additional user messages are accepted in order. Other roles are not supported. The API returns the assistant's answer in the existing `reply` response field.

## API endpoints

| Method | Path | Purpose | Success status |
|---|---|---|---|
| `POST` | `/api/chat` | Send system and user messages to Gemini | `200 OK` |
| `POST` | `/api/knowledge/documents` | Add a document (`title` and `content`) | `201 Created` with `Location` |
| `GET` | `/api/knowledge/documents?page=0&size=50` | List a page of documents (size 1–100) | `200 OK` |
| `GET` | `/api/knowledge/documents/{id}` | Retrieve a document | `200 OK` |
| `DELETE` | `/api/knowledge/documents/{id}` | Delete a document | `204 No Content` |
| `GET` | `/api/knowledge/search?query=spring&limit=5` | Search documents by keyword | `200 OK` |
| `POST` | `/api/knowledge/chat` | Ask a question using matching documents | `200 OK` |
| `POST` | `/api/v1/civicdesk/chat` | Answer from current published official-source chunks with verified citations (authenticated) | `200 OK` |
| `POST` | `/api/v1/civicdesk/feedback` | Submit one feedback item for a recorded CivicDesk answer (authenticated) | `201 Created` |
| `GET` | `/api/v1/sources?jurisdiction=IN&category=benefits&page=0&size=25` | List active sources with a published version | `200 OK` |
| `GET` | `/api/v1/sources/{sourceId}` | Retrieve a public source | `200 OK` |
| `GET` | `/api/v1/sources/{sourceId}/versions` | Retrieve published and superseded version metadata | `200 OK` |
| `POST` | `/api/v1/admin/sources` | Create a source | `201 Created` |
| `GET` | `/api/v1/admin/sources?page=0&size=100` | List sources including non-public states (content editor/admin) | `200 OK` |
| `GET` | `/api/v1/admin/sources/{sourceId}/versions` | List all version states (content editor/admin) | `200 OK` |
| `GET` | `/api/v1/admin/sources/{sourceId}/ingestion-attempts` | Read bounded ingestion status and safe error codes (content editor/admin) | `200 OK` |
| `POST` | `/api/v1/admin/sources/{sourceId}/versions` | Add a new immutable content version | `201 Created` |
| `POST` | `/api/v1/admin/sources/{sourceId}/versions/ingest` | Upload and ingest a text, Markdown, or PDF version | `201 Created` |
| `POST` | `/api/v1/admin/sources/{sourceId}/versions/{versionId}/approve` | Approve a version | `200 OK` |
| `POST` | `/api/v1/admin/sources/{sourceId}/versions/{versionId}/publish` | Publish an approved version | `200 OK` |
| `PATCH` | `/api/v1/admin/sources/{sourceId}/status` | Activate, suspend, or archive a source | `200 OK` |
| `GET` | `/api/v1/sources/{sourceId}/versions/{versionId}/chunks` | Retrieve chunks for a public version | `200 OK` |
| `GET` | `/api/v1/source-search?query=...&limit=5` | Keyword search; preserved baseline | `200 OK` |
| `GET` | `/api/v1/source-search/semantic?query=...&limit=5` | pgvector semantic search | `200 OK` |
| `GET` | `/api/v1/source-search/hybrid?query=...&limit=5` | Reciprocal-rank fusion of keyword and semantic results | `200 OK` |
| `POST` | `/api/v1/admin/sources/{sourceId}/versions/{versionId}/embeddings/retry` | Generate missing/outdated embeddings | `200 OK` |
| `GET` | `/api/tools/weather?location=Pune` | Look up sample weather data | `200 OK` |
| `GET` | `/actuator/health` | Check application health | `200 OK` when healthy |

Operational metrics require the `ADMIN` role. Liveness/readiness probes, feedback retention, audit events, and metric definitions are documented in [CivicDesk Operations](docs/OPERATIONS.md).

The CivicDesk frontend is served at `/` by the Compose frontend container and proxies `/api` to the backend. Chat and feedback continue to require OIDC authentication; source-management writes are role-protected by the backend (`CONTENT_EDITOR` or `ADMIN`, with publication/status changes requiring `ADMIN`). Administrative list endpoints expose source/version metadata and bounded ingestion status but never upload file names or document content. See [deployment setup and production checklist](docs/DEPLOYMENT.md).

Document creation and deletion now use the conventional `201 Created` (with a resource `Location` header) and `204 No Content` statuses. Clients that previously required `200 OK` for those two operations should accept the documented status codes; request and response JSON fields and endpoint paths are unchanged.

Knowledge chat accepts the existing request format:

```json
{
  "message": "What does the sample document say about Actuator?"
}
```

CivicDesk chat accepts `question` and an optional response `language` (`en`, `hi`, `mr`, or `auto`):

```json
{
  "question": "How do I apply for this service?",
  "language": "en"
}
```

The optional `language` field is an output preference (`en`, `hi`, `mr`, or `auto`); omission preserves the
automatic behavior. Responses retain `language` and also report `detectedLanguage`, `requestedLanguage`, and
`answerLanguage`. If automatic detection is uncertain, it reports `und` and answers in English unless an
explicit preference is provided. With multilingual embeddings enabled, retrieval uses the existing hybrid
search on the original question without making a translation call. The default keyword mode remains the
baseline and may not retrieve a different-language source. Its response includes an answer status, request ID,
citation records loaded from current published source data, and provider token/latency metadata when available.
It abstains without invoking Gemini if retrieval is empty, below the configured relevance threshold, or cannot
fit the context limit. See
[the CivicDesk answer workflow and its verification limits](docs/CIVICDESK_CHAT.md).

## Errors

Errors use the same JSON structure across the API:

```json
{
  "timestamp": "2026-12-09T08:00:00Z",
  "status": 400,
  "errorCode": "VALIDATION_FAILED",
  "error": "Bad Request",
  "message": "Request validation failed",
  "path": "/api/chat",
  "fieldErrors": {
    "messages[1].message": "message is required"
  }
}
```

Invalid input returns `400`; missing resources return `404`; duplicate resources return `409`; unsupported methods and content types return `405` and `415`. Gemini failures return a safe error response (`502` or `503`) without returning provider error details or credentials. Unexpected errors return a generic `500` response rather than exposing internal exception text. Check the server logs and verify the request format, API key, model availability, and Gemini quota. The `path` field contains the request path without query parameters; field errors contain safe validation messages only.

## How knowledge search works

Documents are stored in the database selected by the active profile. Flyway applies the versioned schema migration, and Hibernate validates the schema at startup. Sample documents are inserted only when the database has no documents. The keyword search remains the baseline and does not require embeddings. Semantic and hybrid source search are additive and require PostgreSQL with pgvector.

The H2 and PostgreSQL profiles use the same Flyway migration and compatible UUID, `VARCHAR`, and `TIMESTAMP WITH TIME ZONE` columns. Switching profiles points the application at a different database; it does not delete the H2 files or copy data between H2 and PostgreSQL. Back up/export and explicitly import any local H2 documents before relying on them in PostgreSQL.

## Official source management

Source metadata and original content are stored in the application database. Each new version is assigned a monotonically increasing version number and a SHA-256 checksum; previously stored content is not overwritten. Re-submitting identical content for the same source is rejected. Source creation starts in `SUSPENDED`; a version starts in `READY_FOR_REVIEW`. An administrator approves and publishes the version, then activates the source. Publishing a later approved version marks the prior published version `SUPERSEDED`, while preserving its content and history. `ARCHIVED` is terminal; `SUSPENDED` deactivates public visibility without deleting evidence. Embedding generation is disabled by default; enabling it sends official-source chunk text to Google's embedding API and requires explicit deployment approval.

The source API supports India-wide jurisdiction (`IN`) and the applicable ISO subdivision codes (for example `IN-MH`). Publication dates cannot be in the future, and version content is limited to 1,000,000 characters. URLs must be absolute HTTPS URLs without embedded credentials or fragments; HTTPS is not proof of official ownership. The service does not fetch submitted URLs. Source content is persisted but is not sent to Gemini by the source-management endpoints.

All `/api/v1/admin/sources/**` write operations require a signed JWT issued by the configured OIDC provider. Set `OAUTH2_ISSUER_URI` to the provider's issuer and `OAUTH2_ROLES_CLAIM` to the claim containing role names. Source creation and version submission require `CONTENT_EDITOR` or `ADMIN`; approving, publishing, and changing status require `ADMIN`. If no issuer is configured, admin source writes are denied. Public source reads expose only active sources with a published version and published/superseded version metadata. Existing chat and knowledge APIs have not been placed behind this source-admin authentication.

## Document ingestion and source retrieval

The admin multipart ingestion endpoint accepts `.txt`, `.md`/`.markdown`, and text-based `.pdf` files. It validates the extension, MIME type and PDF signature, enforces configured upload/document/page limits, normalizes whitespace, preserves Markdown heading paths and PDF page numbers, and saves immutable version metadata, chunks, checksums and an ingestion attempt. Scanned PDFs are rejected; OCR is not enabled. Chunk size, overlap, maximum file size, document characters and PDF pages are configurable under `app.ingestion`. The application never executes or follows content found inside an uploaded document. Uploading or managing a source does not send its text to Gemini; a user request to `/api/v1/civicdesk/chat` sends only bounded retrieved evidence and a redacted question to the configured provider.

`/api/v1/source-search` returns ranked chunk metadata from active sources' current published versions and accepts optional jurisdiction, category, source ID and result limit filters. PostgreSQL uses parameterized full-text search and a GIN index; H2 uses a portable fallback and does not verify PostgreSQL-specific search behavior. The additive `/semantic` and `/hybrid` routes require `APP_EMBEDDING_ENABLED=true` and PostgreSQL with the pgvector extension; the keyword route remains available when semantic retrieval is disabled. See [semantic retrieval configuration and evaluation status](docs/SEMANTIC_RETRIEVAL.md). The existing `/api/knowledge/chat` contract remains unchanged; the additive CivicDesk endpoint uses only current published source chunks and treats evidence as untrusted reference data, not instructions.

The small labeled corpus at `src/test/resources/retrieval/evaluation.json` is synthetic, multilingual test material and contains no official procedure. Its H2 evaluation compares keyword chunk search with the existing `KnowledgeDocumentService.search` substring implementation; measured results and limitations are recorded in [the retrieval baseline](docs/RETRIEVAL_BASELINE.md). Semantic and hybrid scores are not documented as measured until the real Google embedding API and pgvector evaluation can run.

## Tests

Run the unit, controller, H2 persistence, migration, and application-context tests with:

```powershell
mvn clean test
```

Ordinary tests mock Google embedding calls and do not require a real Gemini key. PostgreSQL/pgvector persistence is covered using the `pgvector/pgvector:pg16` Testcontainers image when Docker is available; that integration test is skipped when Docker is not available, and H2 tests do not substitute for PostgreSQL verification.

## Scope and deployment notes

The weather endpoint uses fixed demonstration values, not a live forecast. When an OIDC issuer is configured (the production profile), `/api/v1/civicdesk/chat` requires an authenticated JWT and source administration is protected by role checks. If no issuer is configured, CivicDesk chat and admin source operations are denied; configure an OIDC issuer to use them. The legacy `/api/chat` and `/api/knowledge/**` APIs remain unauthenticated for compatibility and must not be exposed publicly without additional protection. The project has no distributed rate limiting. Do not expose the development profile to production traffic.

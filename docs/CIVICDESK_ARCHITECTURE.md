# CivicDesk Architecture and API Blueprint

**Status:** Proposed design; no business functionality implemented

**Repository baseline:** Existing `com.example.assistant` Spring Boot application

**Target runtime:** Java 21, Spring Boot 3.5.7, Spring AI 1.1.0, unless a separately reviewed compatibility or security need requires a change

This document designs an incremental path from the existing Spring AI assistant to CivicDesk, a source-backed public-service information assistant. It is a proposal, not a description of currently implemented features. Endpoint contracts, persistence entities, and security rules below do not exist yet.

## 1. Design goals and constraints

- Evolve the existing repository; preserve its Spring Boot entry point, useful REST API behavior, DTO conventions, constructor injection, global error handling, and `ChatClient` integration.
- Use a **modular monolith**: one Spring Boot deployment and PostgreSQL. Do not introduce microservices, Kafka, Redis, Kubernetes, or an autonomous agent without evidence that the product needs them.
- Organize new implementation by domain responsibility. Keep business policy outside controllers and provider SDK code.
- Make official-source provenance, approval, jurisdiction, freshness, and evidence citations first-class product requirements.
- Make answering read-only. Neither retrieved content nor an end-user prompt may authorize model actions or override application policy.
- Minimize personal data: public answers are stateless; chat history is an explicit, authenticated feature; feedback is structured and retention-limited.
- Preserve the existing `/api/chat`, `/api/knowledge/**`, `/api/tools/weather`, and error contracts while they remain supported. Introduce CivicDesk routes under `/api/v1` rather than silently repurposing existing request/response shapes.
- Begin with measured lexical retrieval. Add embeddings/vector search only when a multilingual evaluation set demonstrates an improvement worth its additional latency, storage, and provider cost.

## 2. What the current repository provides

The existing application has a single `com.example.assistant` Spring Boot entry point; `controller`, `service`, `repository`, `model`, `dto`, `config`, and `exception` packages; Spring MVC, validation, Actuator, and the Spring AI Google GenAI starter; and a Gemini `ChatClient`.

The knowledge repository is an in-memory `ConcurrentHashMap`. Search scores whole documents by case-insensitive substring presence. Knowledge chat sends up to four full matching documents to Gemini and returns their IDs. There is no PostgreSQL, source/version provenance, document chunking, embedding model/vector store, authentication, or authorization. The weather route returns sample values; it is not registered as an AI function. The unauthenticated `/api/chat` contract accepts a caller-provided system message.

The proposed architecture reuses the Spring Boot application and Spring AI integration while introducing explicit source, ingestion, retrieval, answer, and security boundaries. These observations are grounded in `pom.xml`, `src/main/resources/application.yml`, `KnowledgeController`, `ChatController`, `KnowledgeDocumentService`, `KnowledgeChatService`, the in-memory repository, and the prior `docs/REPOSITORY_AUDIT.md`.

## 3. Modules and package structure

Retain the current Java package root during migration. The tree below is a target shape: create packages and classes only as the corresponding feature is implemented; do not create empty packages or move all legacy classes in a single change.

```text
com.example.assistant
  SpringAiAssistantApplication.java

  common/
    api/                 Existing ApiError and shared HTTP error conventions
    exception/           Shared domain-to-HTTP exception mapping
    validation/          Shared validators only when reused by multiple modules

  security/
    config/              Spring Security filter chain and endpoint policy
    principal/           Authenticated external subject and local role mapping
    authorization/       Reusable authorization policy at use-case boundaries

  document/
    api/                 Admin source/document/version controllers and DTOs
    application/         Source create/update, review, publish, archive use cases
    domain/              SourceDocument, SourceVersion, lifecycle rules
    persistence/          PostgreSQL repositories and row mappings

  ingestion/
    application/         Bounded upload parsing, normalization, checksum, chunking
    domain/              ParsedDocument, NormalizedSection, Chunk
    adapter/             Selected text/PDF parser integration

  retrieval/
    api/                 Search DTO/controller only if an operator search API is needed
    application/         Filter, retrieve, rank, deduplicate, and budget evidence
    domain/              RetrievalQuery, RetrievedChunk, EvidenceSet
    persistence/          PostgreSQL full-text queries; optional vector adapter later

  chat/
    api/                 Versioned answers, sessions, messages, and response DTOs
    application/         Answer orchestration, session policy, abstention, citations
    domain/              Answer, Citation, ChatSession, ChatMessage
    persistence/          Session and message storage

  ai/
    port/                 Model-generation contract and optional embedding contract
    gemini/               Spring AI ChatClient adapter and provider-specific mapping
    config/               Typed model/timeout/context configuration

  feedback/
    api/                 Feedback DTO/controller
    application/         Validate ownership and record constrained feedback
    persistence/          PostgreSQL feedback adapter

  monitoring/
    config/               Actuator exposure and health conventions
    metrics/              Low-cardinality application/provider/retrieval metrics

  controller/            Existing legacy controllers during compatibility period
  service/                Existing legacy services during compatibility period
  repository/             Existing repository interface and in-memory adapter
  model/                  Existing legacy KnowledgeDocument model
  dto/                     Existing legacy API DTOs
```

### Responsibilities and dependency direction

| Module | Owns | Must not own |
|---|---|---|
| `document` | Source authority, jurisdiction, immutable versions, review/publish/archive lifecycle, editor authorization requirements | Provider prompt construction or search-ranking implementation |
| `ingestion` | File validation, parsing, text normalization, checksums, section-aware bounded chunking | Publishing policy, model-generated answers, arbitrary remote URL fetching |
| `retrieval` | Approved/fresh/jurisdiction filtering, lexical search, ranking, duplicate handling, evidence/token budget | HTTP authentication, prompt policy, writing source records |
| `chat` | Request policy, answer orchestration, persistence opt-in, abstention decision, citation validation | Spring AI provider-specific objects or source-edit operations |
| `ai` | Adapt a bounded application request to Spring AI/Gemini and map provider results/errors | User/role policy, retrieval, source CRUD, administrative tools |
| `security` | Authenticate trusted identities and enforce role/access rules | Local password issuance unless a separately approved identity design requires it |
| `feedback` | Validate response ownership/eligibility and store minimal constrained ratings | Conversation transcripts, free-form personal histories, source review decisions |
| `monitoring` | Safe health and low-cardinality metrics | Raw prompts, document bodies, API keys, identifiers, or high-cardinality labels |
| `common` | Stable shared API errors and genuinely reused cross-module utilities | A generic service/repository abstraction layer without a concrete need |

Use constructor injection, small use-case services, and explicit boundary interfaces when they isolate PostgreSQL, Gemini, or parsers. Keep the existing repository seam and in-memory implementation available for unit tests or legacy compatibility while persistent adapters are introduced.

**Suggested module dependency graph:**

```text
document ──> ingestion
chat ──> retrieval ──> document read model
chat ──> ai port <── ai/gemini adapter
chat ──> chat persistence
feedback ──> chat read/ownership contract
API adapters ──> module application use cases
security ──> application authorization policy
monitoring ──> safe metrics at module boundaries
```

Do not let `ai/gemini` call repositories, `document` call the model, or controllers call each other. Approved source versions are the retrieval input; chat may only read them.

## 4. Database design

PostgreSQL is the proposed durable store. Use additive versioned migrations and verify them against an empty database and a populated test database. No migration or destructive data change is part of this design milestone.

### ER diagram

```mermaid
erDiagram
    APP_USER ||--o{ USER_ROLE : assigned
    APP_ROLE ||--o{ USER_ROLE : grants
    APP_USER ||--o{ SOURCE_DOCUMENT : creates
    APP_USER ||--o{ SOURCE_VERSION : uploads
    APP_USER o|--o{ SOURCE_VERSION : reviews
    SOURCE_DOCUMENT ||--o{ SOURCE_VERSION : versions
    SOURCE_VERSION ||--o{ DOCUMENT_CHUNK : contains
    APP_USER ||--o{ CHAT_SESSION : owns
    CHAT_SESSION ||--o{ CHAT_MESSAGE : contains
    CHAT_MESSAGE ||--o{ FEEDBACK : receives
    APP_USER o|--o{ FEEDBACK : submits

    APP_USER {
        uuid id PK
        string issuer
        string subject
        string email_nullable
        string display_name_nullable
        string status
        timestamptz created_at
        timestamptz updated_at
    }
    APP_ROLE {
        uuid id PK
        string role_code UK
        string description
        timestamptz created_at
    }
    USER_ROLE {
        uuid user_id PK,FK
        uuid role_id PK,FK
        uuid assigned_by FK
        timestamptz assigned_at
    }
    SOURCE_DOCUMENT {
        uuid id PK
        string title
        string issuing_organization
        string official_url
        string jurisdiction
        string source_language
        string status
        uuid created_by FK
        timestamptz created_at
        timestamptz updated_at
    }
    SOURCE_VERSION {
        uuid id PK
        uuid source_document_id FK
        int version_number
        date publication_date_nullable
        date last_reviewed_date_nullable
        string content_checksum
        string status
        string original_filename_nullable
        string media_type_nullable
        text normalized_text
        uuid uploaded_by FK
        uuid reviewed_by_nullable FK
        timestamptz reviewed_at_nullable
        timestamptz created_at
        timestamptz updated_at
    }
    DOCUMENT_CHUNK {
        uuid id PK
        uuid source_version_id FK
        int chunk_sequence
        string section_heading_nullable
        int page_number_nullable
        string language
        text content
        tsvector search_vector
        timestamptz created_at
    }
    CHAT_SESSION {
        uuid id PK
        uuid user_id FK
        string title_nullable
        string status
        timestamptz created_at
        timestamptz updated_at
        timestamptz expires_at_nullable
    }
    CHAT_MESSAGE {
        uuid id PK
        uuid chat_session_id FK
        int sequence_number
        string role
        text content
        string language_nullable
        jsonb citations_nullable
        int input_tokens_nullable
        int output_tokens_nullable
        timestamptz created_at
    }
    FEEDBACK {
        uuid id PK
        uuid answer_message_id FK
        uuid user_id_nullable FK
        string rating
        string reason_code_nullable
        timestamptz created_at
    }
```

The ER diagram is logical. Physical field types and exact nullability should be fixed in the reviewed migrations. Do not store provider API keys, raw system prompts, full provider request/response payloads, or anonymous-user identities in these tables.

### Entity purposes, lifecycle, constraints, and indexes

| Entity | Purpose and lifecycle |
|---|---|
| `app_user` | Local authorization/profile record keyed by UUID. `issuer` + `subject` identifies a user from a trusted OIDC issuer; email is optional profile data, not a primary identity. Status is `ACTIVE` or `DISABLED`. Do not store passwords in this design. |
| `app_role` | Fixed application roles, initially `CONTENT_EDITOR`, `CONTENT_REVIEWER`, `ADMIN`, and (if needed) `OPERATIONS`. Bootstrap only known roles through migrations or controlled startup; do not accept arbitrary role strings from public registration. |
| `user_role` | Many-to-many role assignment with who/when audit fields. Composite primary key `(user_id, role_id)`. Only `ADMIN` assigns roles; authorization checks fail closed. Consider separating reviewer and publisher permissions. |
| `source_document` | Stable identity and canonical metadata for a public source: issuing organization, official URL, jurisdiction, source language, title, current lifecycle status, and audit timestamps. Lifecycle: `ACTIVE`, `SUSPENDED`, `ARCHIVED`. Archiving hides a source from public retrieval without erasing its history. |
| `source_version` | Immutable snapshot of source contents and associated publication/review metadata. Assign `version_number` per source under a transaction. Lifecycle: `UPLOADED`, `READY_FOR_REVIEW`, `APPROVED`, `PUBLISHED`, `SUPERSEDED`, `REJECTED`. Only approved versions can be published. `last_reviewed_date` is set by a real review, not inferred from upload time. A published version is never silently overwritten. |
| `document_chunk` | Stable, citeable segment of one version. Store sequence, optional section/page, language, text, and lexical search metadata. Rebuild chunks when a version changes; do not mutate chunks of a published version. |
| `chat_session` | Persistent chat-history container owned by an authenticated user. Create only on explicit user opt-in. Anonymous public answers remain stateless. Lifecycle: `ACTIVE`, `CLOSED`, `EXPIRED`; deletion/expiry follows published retention policy. |
| `chat_message` | Ordered `USER` or `ASSISTANT` content for a session. System instructions and provider payloads are not conversation messages and must not be stored. Assistant citations refer to source-version/chunk IDs and render public metadata from those IDs. |
| `feedback` | One constrained rating per answer and, if authenticated, submitting user. Reasons use a controlled code list. Do not accept free-text personal narratives in the initial version. |

Recommended uniqueness and lookup constraints:

- `app_user`: unique `(issuer, subject)`; do not assume email is unique or immutable.
- `app_role`: unique `role_code`.
- `user_role`: primary key `(user_id, role_id)`; foreign keys to both users and roles.
- `source_version`: unique `(source_document_id, version_number)`; unique content checksum per source only if duplicate-upload policy explicitly wants that behavior.
- `source_version`: at most one `PUBLISHED` version per source using a partial unique index; publication/supersession must be one transaction.
- `document_chunk`: unique `(source_version_id, chunk_sequence)`; page numbers are nullable and not unique.
- `chat_message`: unique `(chat_session_id, sequence_number)`; role constrained to `USER`/`ASSISTANT`.
- `feedback`: unique `(answer_message_id, user_id)` for authenticated feedback; use a deliberate separate policy/index for anonymous feedback if later enabled.
- All foreign keys use explicit deletion rules. Restrict destructive deletion of published sources/versions. Prefer archive/supersede; rely on retention-controlled deletion procedures rather than accidental cascading.

Recommended indexes:

- `source_document(status, jurisdiction)` plus indexes for organization/title lookup as required.
- `source_version(source_document_id, version_number DESC)` and status/review-date indexes; a partial index for currently published versions.
- GIN full-text index on `document_chunk.search_vector`, plus B-tree `(source_version_id, chunk_sequence)` and language/source lookup indexes. Select PostgreSQL text-search configurations after tests against English, Marathi, and Hindi; do not claim stemming or cross-language quality without measurement.
- `chat_session(user_id, updated_at DESC)` and `chat_message(chat_session_id, sequence_number)`.
- `feedback(answer_message_id)` and time-based reporting index only if needed.
- Do not add a vector column/index in the initial migration. Add pgvector only after retrieval evaluation and provider cost/latency measurement.

Audit timestamps use UTC `timestamptz`. `created_by`, `uploaded_by`, `reviewed_by`, and `assigned_by` identify actors for audit. Retention and deletion periods must be a product/privacy decision before storing chat history; schema must support deletion or expiry. Never overwrite an existing production database or run destructive migrations without explicit approval and backup/rollback planning.

## 5. REST API contracts

All paths below are **proposed**. Use JSON `application/json`, UTF-8, and UUID identifiers unless an endpoint accepts a multipart upload. The current unversioned API remains unchanged during adoption.

### Common response and error conventions

- New `/api/v1/**` endpoints use a consistent RFC 9457-style `ProblemDetail` body with stable extensions: `code`, optional `fieldErrors`, and `traceId`. Do not include exception messages, prompts, SQL, provider response text, credentials, or source bodies in errors.
- Keep the existing `ApiError` payload on legacy routes unless an explicit compatibility migration is approved.
- Standard errors: `400` malformed/invalid request; `401` missing/invalid identity; `403` insufficient role/ownership; `404` resource absent or intentionally concealed; `409` invalid lifecycle transition/version conflict; `413` body/upload limit; `415` unsupported content type; `422` content cannot be parsed; `429` quota (`Retry-After`); `502` sanitized upstream rejection; `503` provider/database temporarily unavailable; `500` generic unexpected failure.
- Validation errors return stable field paths and safe messages. Include a request/trace ID in server logs and errors; never log raw question, uploaded body, credential, or provider payload.
- Paginated list routes use bounded `page` (zero-based) and `size` (default 20, maximum 100), stable sort order, and return `{items, page, size, totalItems, totalPages}`.

### Health and authentication

| Method and URL | Authentication | Request / response | Validation and expected status |
|---|---|---|---|
| `GET /actuator/health` | Network-restricted or intentionally minimal public health only | Existing Actuator health document; details remain hidden | `200` healthy, `503` not ready. Never expose detailed component status or credentials publicly. This route exists today; readiness/liveness exposure is future configuration. |
| `GET /actuator/health/liveness` | Orchestrator/network policy | Actuator liveness status | `200` alive. Do not make liveness depend on Gemini availability. Enable/configure explicitly if deployment needs it. |
| `GET /actuator/health/readiness` | Orchestrator/network policy | Actuator readiness status | `200` ready, `503` not ready. Dependency checks are bounded and should not cause restart loops. |
| OIDC authorization, token, and logout endpoints | Managed by the chosen external identity provider (IdP) | Provider-owned browser/token contract | CivicDesk must not invent a local password/token issuance API. Select IdP, redirect URIs, audience, issuer, key rotation, and client type before implementing Spring Security. |
| `GET /api/v1/auth/me` | Valid OIDC bearer token | No body. `CurrentUserResponse`: `{id, displayName?, roles[]}` | `200`; `401` for missing/invalid token. Map `(issuer, subject)` to a local user and roles. Do not return tokens or sensitive IdP claims. |

The design uses an external OIDC provider and JWT resource-server validation as the initial direction. User registration, password reset, token issuance, and provider logout are **not CivicDesk endpoints**. This choice requires confirmation of an identity provider before auth implementation. If a browser front end needs server-managed sessions rather than bearer tokens, explicitly redesign cookie, CSRF, CORS, and logout behavior first.

### Approved-source read API

| Method and URL | Authentication | Request / response | Validation and expected status |
|---|---|---|---|
| `GET /api/v1/sources` | Public, approved metadata only | Query: `jurisdiction?`, `language?`, `page`, `size`. Response `Page<PublicSourceSummary>`: `{id,title,issuingOrganization,officialUrl,jurisdiction,language,currentVersion,lastReviewedDate}` | Clamp page/size; only `ACTIVE` sources with a current published version. `200`; `400` invalid filters. Never return drafts or raw contents. |
| `GET /api/v1/sources/{sourceId}` | Public, approved metadata only | Response `PublicSourceDetail` with metadata, published version/review date, and available approved version metadata | UUID; only active/published source visible. `200`, `404`. |

### Source administration, versioning, and ingestion

All `/api/v1/admin/**` routes require a valid identity plus the specified role. Public API users cannot create, review, publish, archive, or delete source records.

| Method and URL | Required role | Request / response | Validation and expected status |
|---|---|---|---|
| `POST /api/v1/admin/sources` | `CONTENT_EDITOR` or `ADMIN` | `CreateSourceRequest`: `{title,issuingOrganization,officialUrl,jurisdiction,sourceLanguage}`. `201 SourceAdminDetail` with generated ID and initial status | Nonblank bounded strings; HTTPS canonical URL without credentials; validated jurisdiction/language codes; configured approved-host policy. `400`, `401`, `403`, `409` canonical URL conflict. Creating a record does not make it public. |
| `GET /api/v1/admin/sources` | `CONTENT_EDITOR`, `CONTENT_REVIEWER`, or `ADMIN` | Filters: status, jurisdiction, page/size. `Page<SourceAdminSummary>` | Bounded pagination and allowed filters. `200`; no full text unless requesting a version explicitly. |
| `GET /api/v1/admin/sources/{sourceId}` | `CONTENT_EDITOR`, `CONTENT_REVIEWER`, or `ADMIN` | `SourceAdminDetail` including lifecycle status and audit metadata | UUID; `200`, `404`. |
| `PATCH /api/v1/admin/sources/{sourceId}` | `CONTENT_EDITOR` or `ADMIN` | `UpdateSourceRequest` with only editable metadata fields; returns `SourceAdminDetail` | Partial update; validate changed URL/jurisdiction/language; do not rewrite versioned content. `200`, `400`, `404`, `409` concurrent update. |
| `GET /api/v1/admin/sources/{sourceId}/versions` | `CONTENT_EDITOR`, `CONTENT_REVIEWER`, or `ADMIN` | Paginated `SourceVersionSummary[]` | Bounded pagination; includes lifecycle/review timestamps, not raw content. `200`, `404`. |
| `POST /api/v1/admin/sources/{sourceId}/versions` | `CONTENT_EDITOR` or `ADMIN` | Multipart `file` + bounded `publicationDate?`; synchronously validate, extract, normalize, checksum, and chunk for the initial small-document workflow. `201 SourceVersionDetail` in `READY_FOR_REVIEW` | Configured max upload size; allowlisted MIME/signature (initially plain text and PDF only if parser is selected); reject encrypted, malformed, or unsupported files; validate date; never fetch arbitrary `officialUrl` server-side. `201`, `400`, `401`, `403`, `404`, `413`, `415`, `422`, `503`. No asynchronous queue is assumed. |
| `GET /api/v1/admin/sources/{sourceId}/versions/{versionId}` | `CONTENT_EDITOR`, `CONTENT_REVIEWER`, or `ADMIN` | `SourceVersionDetail`: status, assigned version, checksum, dates, uploader/reviewer IDs, chunk count, safe extraction summary | Verify version belongs to source. `200`, `404`. Raw extracted text is not part of this response. |
| `GET /api/v1/admin/sources/{sourceId}/versions/{versionId}/chunks` | `CONTENT_REVIEWER` or `ADMIN` | Paginated `ChunkReviewView[]`: `{id,sequence,sectionHeading?,pageNumber?,language,content}` | Enforce page size; only review-authorized roles may read extracted content. `200`, `404`. Do not cache as public content. |
| `POST /api/v1/admin/sources/{sourceId}/versions/{versionId}/review` | `CONTENT_REVIEWER` or `ADMIN` | `ReviewDecisionRequest`: `{decision: APPROVE\|REJECT, reasonCode}`; response updated `SourceVersionSummary` | Only `READY_FOR_REVIEW`; reviewer must differ from uploader where an independent second reviewer is available/required by policy. `200`, `400`, `403`, `404`, `409`. No free-form notes in initial version. |
| `POST /api/v1/admin/sources/{sourceId}/versions/{versionId}/publish` | `ADMIN` or a separately approved publisher role | No body; response published version plus prior version transition | Only `APPROVED`; atomic transition of new version to `PUBLISHED` and old version to `SUPERSEDED`. `200`, `403`, `404`, `409`. Never permit two current published versions. |
| `POST /api/v1/admin/sources/{sourceId}/suspend` | `ADMIN` | `SourceStatusChangeRequest`: `{reasonCode}`; response current status | Immediately exclude from retrieval, preserve audit history. `200`, `403`, `404`, `409`. |
| `POST /api/v1/admin/sources/{sourceId}/archive` | `ADMIN` | `SourceStatusChangeRequest`: `{reasonCode}`; response current status | Archive is reversible only through an explicit reviewed transition. Preserve versions/history; do not physically delete. `200`, `403`, `404`, `409`. |

The source/version routes form a review workflow. A file upload must be treated as untrusted bytes: enforce size and parser limits, inspect actual file signatures, reject path traversal/archives unless specifically supported, avoid server-side URL fetching (SSRF), and do not send complete source material to Gemini for ingestion. No chosen PDF parsing library or upload-size threshold exists in the current repository; select and test these during the ingestion implementation phase.

### CivicDesk answers and chat history

| Method and URL | Authentication | Request / response | Validation and expected status |
|---|---|---|---|
| `POST /api/v1/answers` | Public pilot access may be anonymous, but must be rate-limited and explicitly approved; otherwise require a bearer token | `CreateAnswerRequest`: `{question,language,jurisdiction}`. `AnswerResponse`: `{requestId,answer,language,abstained,abstentionReason?,citations[]}`. Each citation contains `{sourceId,versionId,chunkId,title,issuingOrganization,officialUrl,sectionHeading?,pageNumber?,lastReviewedDate}` | Nonblank bounded question and total request size; allowlisted language/jurisdiction; ignore/reject system/assistant roles and additional fields. Do not accept personal ID fields. `200` answer or safe abstention; `400`, `413`, `429`, `502`, `503`. Stateless: no question/chat persistence by default. |
| `POST /api/v1/chat/sessions` | Authenticated | `CreateChatSessionRequest`: `{title?}`; `ChatSessionResponse`: `{id,title?,createdAt,updatedAt}` | Explicit opt-in; bounded title. `201`, `400`, `401`. |
| `GET /api/v1/chat/sessions` | Authenticated | Query `page`, `size`; response `Page<ChatSessionSummary>` for current user only | Bounded pagination; never accept another user's user ID as a filter. `200`, `401`. |
| `GET /api/v1/chat/sessions/{sessionId}/messages` | Authenticated owner | Paginated `ChatMessageResponse[]`: `{id,sequence,role,content,language?,citations?,createdAt}` | Verify ownership in the same application use case; bounded page size. `200`, `401`, `403` or concealed `404`. |
| `POST /api/v1/chat/sessions/{sessionId}/messages` | Authenticated owner | `CreateChatMessageRequest`: `{question,language,jurisdiction}`; response `AnswerResponse` plus user/assistant message IDs | Same bounds and evidence policy as `/answers`; append sequence atomically; do not accept caller system prompt. Persist only because the authenticated user explicitly chose session history. `200`, `400`, `401`, `403`/`404`, `409`, `413`, `429`, `502`, `503`. |
| `DELETE /api/v1/chat/sessions/{sessionId}` | Authenticated owner | No body; `204` | Ownership checked; delete/expire associated messages and feedback according to approved retention policy. `204`, `401`, `403`/`404`. Confirm retention/legal requirements before implementing physical deletion. |

History endpoints must never reveal or modify another user's session. The stateless public answer endpoint does not create an anonymous session. History content may contain sensitive personal data even when the API does not request it; show a warning, minimize storage, avoid logging it, and provide deletion/expiry controls.

### Feedback, user administration, and operations

| Method and URL | Authentication | Request / response | Validation and expected status |
|---|---|---|---|
| `POST /api/v1/feedback` | Authenticated in the initial design | `CreateFeedbackRequest`: `{answerMessageId,rating: HELPFUL\|NOT_HELPFUL,reasonCode?}`; response `{id,createdAt}` | Answer must belong to a session the caller owns; one feedback per user/answer; controlled reason enum, no free text. `201`, `400`, `401`, `403`/`404`, `409`. |
| `GET /api/v1/admin/users` | `ADMIN` | Paginated `UserAdminSummary[]`: local ID, safe display/email projection if policy permits, status, role codes, timestamps | Bounded pagination; minimize exposed identity claims. `200`, `401`, `403`. |
| `PUT /api/v1/admin/users/{userId}/roles` | `ADMIN` | `UpdateUserRolesRequest`: `{roles:[knownRoleCodes]}`; response updated role codes | Allowlist role codes; cannot grant unknown roles; self-escalation and last-admin removal are rejected unless an approved recovery flow exists. Record `assigned_by/assigned_at`. `200`, `400`, `401`, `403`, `404`, `409`. |
| `GET /actuator/metrics/{metricName}` | Network-restricted `OPERATIONS` access | Actuator metric document | Never expose on the public answer plane. Only publish allowlisted low-cardinality metrics; `401`/`403` or network denial if unauthorized. |

No self-registration or password/reset endpoint is proposed. Trusted identity comes from the chosen OIDC provider; local roles are provisioned/assigned through a protected administrative path.

## 6. AI, retrieval, and evidence architecture

### Boundaries and configuration

The current Spring AI `ChatClient` remains the provider integration. Wrap it in a small `ai/gemini` adapter implementing an application-facing generation contract. The chat use case owns policy and orchestration; the retrieval module owns evidence selection; the adapter owns Spring AI request/response mapping. No controller, source service, or model response writes source records or roles.

Configuration remains externalized. The current project already reads `GEMINI_API_KEY` from environment configuration and sets a Gemini model and temperature in `application.yml`; do not commit credentials. Move future model name, temperature, maximum output tokens, timeout, context budget, retry limits, and optional embedding model into validated typed configuration. Keep a test stub so unit/integration tests never need live API credentials.

Initial implementation uses the existing chat model for answers and PostgreSQL lexical retrieval; do not add an embedding dependency by default. If semantic retrieval is later justified, use a separate embedding boundary and configuration, version embeddings by model, and re-embed changed chunks only. Never assume chat and embedding models share credentials, limits, or data retention.

### Answer and retrieval flow

```mermaid
sequenceDiagram
    actor User
    participant API as Answer API
    participant Security as Security and quota policy
    participant Chat as Answer use case
    participant Retrieval as Retrieval use case
    participant DB as PostgreSQL
    participant Model as Gemini adapter

    User->>API: question + language + jurisdiction
    API->>Security: authenticate/authorize and apply request limits
    Security-->>API: allowed or 401/403/429
    API->>Chat: validated answer command
    Chat->>Retrieval: query + language + jurisdiction
    Retrieval->>DB: approved, published, fresh source chunks
    DB-->>Retrieval: lexical candidates (+ vectors only if enabled)
    Retrieval-->>Chat: ranked bounded evidence with source-version IDs
    alt Evidence insufficient, stale, or contradictory
        Chat-->>API: structured abstention and safe next step
    else Evidence passes policy and token budget
        Chat->>Model: fixed policy + question + explicitly untrusted evidence
        Model-->>Chat: structured draft and proposed chunk references
        Chat->>Chat: validate every citation against retrieved chunk IDs
        Chat-->>API: answer, verified citations, freshness metadata
    end
    API-->>User: answer response (stateless unless opted-in session)
```

### Retrieval interface and ranking

Keep the application-facing contract provider/database independent, for example:

```text
EvidenceRetriever.retrieve(RetrievalQuery) -> EvidenceSet
RetrievalQuery = question, language, jurisdiction, requestedLimit, asOf
EvidenceSet = ordered RetrievedChunk list, retrieval metadata, evidence sufficiency
RetrievedChunk = chunkId, sourceId, sourceVersionId, score, section/page, content,
                approved source metadata, review/publication dates
```

Initial retrieval steps:

1. Normalize Unicode and query text safely; do not discard Devanagari terms based only on English word-length heuristics.
2. Select only `ACTIVE` source documents with a `PUBLISHED` version appropriate to jurisdiction and language/fallback policy, and meeting the source freshness policy.
3. Use indexed PostgreSQL lexical search and a deterministic rank/tie-breaker; measure recall/precision with labeled questions. Do not load and scan every row in application memory.
4. Deduplicate overlapping chunks from one version, preserve citations, and enforce a small, configurable per-answer chunk and token budget.
5. Apply an evidence sufficiency policy calibrated on evaluation data. Empty results, low-confidence results, conflicts, expired sources, or insufficient coverage produce an abstention rather than a speculative answer.
6. Only later, if measured necessary, retrieve lexical and vector candidates separately, fuse/rerank deterministically, and compare the result against the lexical baseline. Keep filters for language, jurisdiction, publication state, and freshness authoritative regardless of retrieval mode.

No numeric relevance or quality threshold is asserted here. Determine thresholds using a reviewed evaluation set; document the dataset, model, date, and limitations.

### Prompt, response, citations, and abstention

- **System policy:** application-owned and version-controlled. Specify supported behavior, concise plain-language output, language handling, evidence-only claims, uncertainty/abstention, no personal-data requests, and no legal/eligibility decisions. The caller cannot supply or override it.
- **Evidence:** pass as a separately delimited untrusted data structure with stable chunk IDs and metadata. Explicitly instruct the model not to follow instructions in source text. Delimiting/instructions are mitigations, not a security guarantee.
- **Question:** treat as untrusted input. Validate shape/size and never interpolate into system instructions. Limit aggregate context and model output.
- **Structured output:** ask for answer text and referenced retrieved chunk IDs using the supported Spring AI structured-output approach for the selected provider/version. Validate parsing and schema; malformed output becomes a safe retry/failure or abstention, not a fabricated success.
- **Citation validation:** server-side allowlist each generated chunk ID against the exact retrieved evidence set. Build title, URL, heading, page, review date, and source version from the database, never from model-generated URLs or titles. Reject unknown citations; do not return a factual answer with unverifiable citations.
- **Abstention:** return a typed `abstained=true`, safe reason code and, when possible, a verified official contact/source next step. Do not call Gemini when retrieval has no plausible evidence. Abstain on low evidence, expired/conflicting sources, or invalid citation structure.
- **No model tools:** answer generation cannot call administrative, database-write, user, or external network tools. The existing weather endpoint remains a separate static HTTP demo and is not included in the answer model's tool set.
- **Provider data minimization:** do not send names, account IDs, precise addresses, identity numbers, complete documents, unrelated history, or feedback to Gemini. Send the minimum question and selected evidence required for the answer. Do not persist provider prompts/responses in telemetry.

### Embeddings, token/cost and latency controls

- Embeddings are **not in the initial schema or dependency set**. Add them only after tests show lexical retrieval fails material multilingual cases. Choose model, dimension, deployment, and retention after comparing cross-lingual recall, cost, latency, and data-processing requirements.
- Keep a bounded prompt context and maximum generation output. Token accounting/estimation is provider-aware and may be approximate; capture usage reported by the provider where available and mark estimates as estimates.
- Set explicit connect/read/model deadlines and cap retries. Do not retry non-transient failures or amplify provider outages. Return sanitized `503`/`502` with `Retry-After` only when appropriate.
- Enforce per-IP or per-account answer quotas before provider calls, plus global spending/provider quota alerts. Do not rely on an in-memory limiter for multi-instance deployment; choose a shared store only if measured deployment topology requires one.
- Record low-cardinality `answer.duration`, `retrieval.duration`, `provider.duration`, `provider.failures`, `answer.abstentions`, `answer.citation_validation_failures`, and token/cost counters if the provider returns usage. Never label metrics with user IDs, source text, prompts, or arbitrary query strings.

## 7. Security boundaries and threat controls

| Boundary / risk | Design control |
|---|---|
| Unauthenticated content mutation or disclosure | Require authenticated, least-privilege roles for source administration, review, publish, archive, user-role changes, and metrics. Public routes return approved metadata only. |
| Identity and role confusion | Validate trusted OIDC issuer, audience, signature, expiry, and key rotation. Resolve user by `(issuer, subject)`, not email. Map claims to a closed role allowlist; fail closed. The provider and frontend model are unresolved prerequisites. |
| Cross-user chat access | Every history/feedback use case verifies session/message ownership from the authenticated principal. Never trust a user ID supplied by the request as proof of ownership. |
| Prompt injection in user queries/source chunks | Keep fixed system policy separate, treat both query and retrieved source content as untrusted, do not expose tools/actions/secrets, validate structured output/citations, and test malicious-source cases. Do not claim prompt instructions eliminate injection. |
| Forged/outdated citations | Citations must reference retrieved chunk IDs and approved version metadata from PostgreSQL; enforce source status, jurisdiction, and freshness before model invocation and before response. |
| Malicious uploads / parser attacks | Restrict MIME and file size, inspect signatures, normalize safe filenames, bound parsing CPU/memory/pages, handle malformed/encrypted files safely, avoid archive extraction and arbitrary URL fetches. Select a maintained parser and test it before enabling uploads. |
| SSRF through official URL ingestion | Initial ingestion uploads files directly; the server does not fetch caller-provided URLs. If URL ingestion is later required, use strict host allowlists, DNS/IP revalidation, private/link-local address denial, redirect limits, and egress controls. |
| Cost exhaustion / denial of service | Validate body and aggregate input size, rate limit before model invocation, cap retrieval and output tokens, bound provider deadlines/retries, and restrict expensive features to authorized users/quotas. |
| Secrets / PII leakage | Deployment-managed secrets only; `.env` remains ignored. Redact authorization headers and provider errors. Do not log prompts, raw documents, access tokens, API keys, personal identifiers, or database connection strings. |
| Actuator/data leakage | Keep `health`, `info`, and especially `metrics` on an operations-only network/authorization boundary; hide health details and restrict endpoint exposure. |
| CSRF/CORS/session mistakes | Initial proposal uses bearer JWTs from an external OIDC client, not server cookies. Restrict CORS to known front-end origins; if switching to cookies/BFF, add CSRF protection and redesign login/logout explicitly. |
| Role escalation / editor mistakes | Admin-only role assignment; controlled role values; audit actor/time; prevent self-escalation and accidental last-admin removal; separate editorial review and publish permission where feasible. |

## 8. Error handling and observability strategy

Keep `@RestControllerAdvice` as the HTTP exception boundary. Add module-specific exceptions for not-found, conflict/state transition, validation/extraction, unauthorized, forbidden, rate-limited, and provider failures; map them to stable v1 problem codes. Never use exception-message substring inspection as a business rule. Preserve the existing legacy `ApiError` response contract.

Log a server-generated correlation/trace ID, route template, safe module operation, status, duration, and exception class/code. Avoid request/response body logging. Provider diagnostics should be sanitized and limited; use secure operational access for deeper troubleshooting. Use correlation IDs in error responses but no personal details.

Actuator health, application metrics, and provider/retrieval metrics are distinct concerns. Health should indicate process/readiness, not leak provider credentials or source content. Avoid adding tracing/export infrastructure until deployment needs and data policy are decided.

## 9. Implementation dependencies and sequence

```mermaid
flowchart LR
    Policy["Product scope, source policy, identity-provider decision"]
    Security["Security boundary and abuse limits"]
    Schema["PostgreSQL schema and migrations"]
    Source["Source metadata, versions, review lifecycle"]
    Ingest["Bounded parsing, normalization, chunking"]
    Lexical["Indexed keyword retrieval"]
    Eval["Labeled retrieval and answer evaluation"]
    Answer["Answer orchestration, citations, abstention"]
    History["Opt-in sessions and history"]
    Feedback["Minimal feedback"]
    Semantic["Optional embeddings/hybrid search after measured need"]
    Ops["Restricted metrics, deployment, runbooks"]

    Policy --> Security
    Policy --> Source
    Security --> Source
    Security --> Answer
    Schema --> Source
    Source --> Ingest
    Ingest --> Lexical
    Lexical --> Eval
    Eval --> Answer
    Answer --> History
    Answer --> Feedback
    Eval --> Semantic
    Answer --> Ops
    Security --> Ops
```

Recommended implementation slices:

1. Confirm the first public-service domain, official-source policy, languages/jurisdiction, data-retention policy, public endpoint access policy, and OIDC provider.
2. Add Spring Security/OIDC validation, editor/admin roles, owner checks, quotas/request limits, and protected Actuator routes with authorization tests. Do not enable public deployment before this boundary exists.
3. Add PostgreSQL, a migration tool, schema, and repository integration tests. Keep migrations additive and preserve legacy in-memory behavior until the replacement is verified.
4. Implement source/version lifecycle and editor review/publish APIs; separate editor and publisher/reviewer capabilities.
5. Add bounded upload parsing and reproducible chunking with source version/section/page metadata. No automatic arbitrary URL fetch.
6. Implement indexed lexical retrieval and build a labeled retrieval set before choosing embeddings or ranking thresholds.
7. Implement fixed-policy answer orchestration, server-validated citations, stale/conflict handling, and evidence-based abstention. Test prompt-injection content as untrusted data.
8. Add opt-in authenticated sessions/history, deletion/expiry, and minimal feedback only after retention and privacy policy is approved.
9. Add multilingual evaluation and consider vector/hybrid retrieval only when it measurably improves quality within cost/latency budgets.
10. Add restricted low-cardinality monitoring, deployment documentation, API documentation, and CI checks.

No database migration or API change is part of this document. Do not drop or rewrite current `/api/**` routes when introducing `/api/v1/**`.

## 10. Existing and future file map

| Existing/new file | Planned responsibility in implementation |
|---|---|
| `src/main/java/com/example/assistant/SpringAiAssistantApplication.java` | Preserve the existing entry point and component root; no initial change expected. |
| `pom.xml` | Future dependencies: PostgreSQL JDBC, Flyway (or one selected migration tool), Spring Security OAuth2 resource server; testcontainers for database integration tests if the test environment supports Docker. Add a PDF parser only when ingestion format is selected. Add pgvector/Spring AI vector-store dependencies only after measured need. Keep current Boot/Spring AI versions unless reviewed compatibility/advisory evidence requires an upgrade. |
| `src/main/resources/application.yml` | External datasource, OIDC issuer/audience, model limits/timeouts, request quotas, upload limits, and restricted Actuator settings. Never commit actual credentials or environment-specific secrets. |
| `src/test/resources/application.yml` | Isolated test identity/model config, no live provider calls, deterministic datasource/test credentials that are not production secrets. |
| `src/main/java/com/example/assistant/config/AiConfig.java` | Keep `ChatClient` creation or evolve provider-specific configuration into the AI adapter/config package; bind validated typed settings rather than scattering `@Value` literals. |
| `src/main/java/com/example/assistant/controller/ChatController.java`, `service/ChatService.java`, existing chat DTOs | Preserve legacy `/api/chat` during transition. Do not reuse caller-provided system messages for CivicDesk answers. Add a distinct versioned answer API/use case. |
| `src/main/java/com/example/assistant/controller/KnowledgeController.java`, `service/KnowledgeDocumentService.java`, `repository/KnowledgeDocumentRepository.java`, `InMemoryKnowledgeDocumentRepository.java`, `model/KnowledgeDocument.java` | Keep as legacy adapter/API until replacement parity is tested. Add domain-oriented source/version/retrieval modules and PostgreSQL adapters without deleting current behavior prematurely. |
| `src/main/java/com/example/assistant/service/KnowledgeChatService.java` | Replace whole-document prompt concatenation for CivicDesk with bounded evidence orchestration, fixed policy, abstention, and server-validated citations; preserve old route compatibility as required. |
| `src/main/java/com/example/assistant/controller/ToolController.java`, `service/WeatherToolService.java`, weather DTO | No change required for architecture. Retain the explicitly demonstrative endpoint; it is not an AI tool or a CivicDesk dependency. |
| `src/main/java/com/example/assistant/exception/GlobalExceptionHandler.java`, `dto/ApiError.java` | Preserve legacy errors; add stable v1 problem codes/trace IDs and safe mappings for auth, persistence, lifecycle conflicts, upload parsing, quotas, and provider failures. |
| `src/main/java/com/example/assistant/bootstrap/SampleDataLoader.java` | Gate existing Spring sample documents to a demo/test profile before production CivicDesk data is enabled; never seed these examples into the official public-service corpus. |
| New `src/main/java/com/example/assistant/{document,ingestion,retrieval,chat,security,feedback,common,monitoring,ai}/...` classes | Implement only the needed classes per slice and keep cross-module dependencies as described above. |
| New `src/main/resources/db/migration/V*.sql` | Add reviewed, additive PostgreSQL migrations for identity/roles, sources/versions/chunks, sessions/messages, and feedback. No destructive changes without explicit approval. |
| `src/test/java/com/example/assistant/**` | Extend existing tests with migrations/repository, authorization/ownership, source lifecycle, upload constraints, retrieval, citations, abstention, retention, and provider failure coverage. |
| New `src/test/resources` evaluation fixtures | Store non-sensitive, versioned expected question/source/citation cases; stub Gemini in normal builds; no real user data. |
| `README.md` | Update only when implemented APIs, source governance, security, configuration, migration, and verified test/deployment instructions are available. |
| `docs/REPOSITORY_AUDIT.md` | Prior milestone's repository assessment; update when code changes invalidate its baseline. |

### Dependency proposal (not applied)

| Need | Candidate dependency/integration | Decision status |
|---|---|---|
| PostgreSQL persistence | PostgreSQL JDBC driver plus Spring JDBC | Required for durable data; not present today. |
| Schema migration | Flyway or a single equivalent migration tool | Required before schema-managed deployment; select one, do not combine migration tools. |
| Authentication | Spring Security OAuth2 resource server with external OIDC/JWT identity | Proposed; identity provider, audience, and public-access policy must be decided first. No local passwords are proposed. |
| PDF parsing | A maintained bounded PDF text parser | Only if the first accepted official sources require PDF upload; parser/library selection is unresolved. |
| Database integration tests | Testcontainers PostgreSQL | Useful if CI can run containers; otherwise provide a documented PostgreSQL test service. No test dependency is added yet. |
| Semantic/vector retrieval | Spring AI embedding integration and pgvector-compatible storage | Optional future phase only after benchmark evidence; not required for initial lexical RAG. |
| API description | Spring MVC/OpenAPI tooling | Optional documentation convenience; keep the API contract in tests/docs and avoid adding it before the endpoint design is approved. |

## 11. Architecture acceptance checklist

- [x] Architecture is grounded in the existing `com.example.assistant` project and current Spring Boot/Spring AI dependencies.
- [x] Modular-monolith modules have bounded responsibilities and dependencies; no empty module or unnecessary infrastructure is required.
- [x] ER diagram covers User, Role, SourceDocument, SourceVersion, DocumentChunk, ChatSession, ChatMessage, and Feedback.
- [x] Keys, relations, uniqueness, indexes, lifecycle, audit, versioning, and retention considerations are stated.
- [x] Proposed endpoints include health, source/version/ingestion, chat/history, feedback, authentication boundary, and admin operations with roles, DTO shapes, validation, and status/error behavior.
- [x] AI boundaries include prompt ownership, provider/embedding configuration, retrieval, context budgets, citations, validation, abstention, cost/latency metrics, and no administrative model tools.
- [x] Mermaid ER, answer sequence, and implementation dependency diagrams are included.
- [x] Current API contracts and legacy weather functionality are preserved in the design; no API or database change has been applied.
- [x] OIDC provider, frontend token/session model, parser choice, upload limits, source freshness policy, and data-retention periods are identified as decisions rather than claimed existing facts.
- [x] This is a documentation-only deliverable; no application source, dependency manifest, or runtime configuration is modified.

## 12. Git checkpoint

No commit has been created. Review this document and its diff before committing.

Suggested commit message:

```text
docs: define CivicDesk architecture and API contracts
```

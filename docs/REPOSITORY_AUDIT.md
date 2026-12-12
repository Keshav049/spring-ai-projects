# CivicDesk Repository and Architecture Audit

**Audit date:** 2026-12-10

**Repository:** `spring-ai-assistant`

**Scope:** Read-only application review and initial CivicDesk architecture proposal. This audit adds no application implementation.

## Executive summary

The repository is a small, working Spring Boot REST API with Gemini chat, an in-memory document collection, keyword-based retrieval, a prompt-based RAG flow, a demonstration weather endpoint, request validation, and sanitized API errors. Its layered packages, constructor-injected production services, explicit request/response DTOs, and passing tests are a reasonable foundation for a modular monolith.

It is **not yet a source-backed public-service assistant**. Documents have no persistence, provenance, versions, or chunks; retrieval is a basic substring score; generated answers cannot cite a source section or URL; there is no authentication or authorization; and no application-level throttling or RAG quality evaluation is present. The general chat API also allows each caller to supply the system instruction.

The most important release boundary is security: before any network-accessible pilot, protect document read/write/delete operations, constrain access to Gemini-backed endpoints, and limit request and provider spend. Build CivicDesk incrementally in the existing application; do not start with microservices or an agent framework.

## Repository inspection and baseline

- The application has **24 main Java source files and 8 test source files** under `src/`, plus `src/main/resources/application.yml` and `src/test/resources/application.yml`.
- The package root and Maven coordinates are `com.example.assistant` and `com.example:spring-ai-assistant`.
- The build declares Java 21, Spring Boot 3.5.7, and Spring AI 1.1.0 in `pom.xml`. The audit machine ran Maven on Java 25.0.5.1; the successful build verifies this checkout in that environment, not a separate Java 21 runtime.
- The runtime AI configuration selects `gemini-3.5-flash-lite`, temperature `0.2`, and resolves the API key from `GEMINI_API_KEY`.
- There is no tracked Maven wrapper, Docker/Compose file, CI workflow, application profile file, database migration, or deployment manifest.
- `.env` exists locally but is ignored and is not tracked. `.env.example` is tracked and is intended as a placeholder template. This audit did not read or reproduce either file's credential value. The checked-in configuration refers to an environment variable rather than embedding a credential.
- `.gitignore` excludes `target/`, IDE directories, local environment files, common local Spring configuration, and private-key/certificate extensions. At inspection, Git reported a clean `main` branch tracking `origin/main`; generated `target/`, `.idea/`, and `.env` were ignored.
- `mvn -B verify` completed successfully: **26 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. Test configuration supplies a test API-key value; the tests do not call Gemini.
- Maven emitted environment/dependency warnings (including Guice `Unsafe`, Commons Logging discovery, and Mockito dynamic-agent warnings). They did not fail verification and are not evidence of an application failure.

### Source and test structure

```text
src/
  main/
    java/com/example/assistant/
      SpringAiAssistantApplication.java
      bootstrap/SampleDataLoader.java
      config/AiConfig.java
      controller/
        ChatController.java
        KnowledgeController.java
        ToolController.java
      dto/
        ApiError.java
        ChatMessagesRequest.java
        ChatRequest.java
        ChatResponse.java
        CreateDocumentRequest.java
        DocumentResponse.java
        KnowledgeChatResponse.java
        SearchResponse.java
        WeatherResponse.java
      exception/GlobalExceptionHandler.java
      model/KnowledgeDocument.java
      repository/
        KnowledgeDocumentRepository.java
        InMemoryKnowledgeDocumentRepository.java
      service/
        ChatService.java
        DocumentNotFoundException.java
        KnowledgeChatService.java
        KnowledgeDocumentService.java
        WeatherToolService.java
    resources/application.yml
  test/
    java/com/example/assistant/
      SpringAiAssistantApplicationTest.java
      controller/
        ChatControllerTest.java
        KnowledgeControllerTest.java
        ToolControllerTest.java
      exception/GlobalExceptionHandlerTest.java
      service/
        ChatServiceTest.java
        KnowledgeDocumentServiceTest.java
        WeatherToolServiceTest.java
    resources/application.yml
```

The root also contains `pom.xml`, `README.md`, `.gitignore`, `.env.example`, local ignored `.env`, ignored IDE metadata, and ignored Maven build output.

## Existing architecture and feature inventory

The application entry point is `SpringAiAssistantApplication`. Spring Boot component scanning wires controllers to services and services to the single in-memory document repository. `AiConfig` builds one Spring AI `ChatClient` from Spring AI's auto-configured builder. There is no security configuration or persistence configuration.

| Area | Implemented behavior | Evidence |
|---|---|---|
| General chat | `POST /api/chat` maps caller-provided `system` and `user` messages into Spring AI messages and synchronously calls Gemini. The response retains the `reply` field. | `controller/ChatController.java:9-21`; `service/ChatService.java:21-39`; `dto/ChatMessagesRequest.java:14-43` |
| Document management | JSON `title` and `content` can be added, listed, retrieved by ID, and deleted. This is not a file-upload or URL-ingestion pipeline. | `controller/KnowledgeController.java:36-53`; `dto/CreateDocumentRequest.java:6-14` |
| Document storage | A `ConcurrentHashMap` stores documents for the lifetime of one application process. | `repository/InMemoryKnowledgeDocumentRepository.java:12-38`; `model/KnowledgeDocument.java:5-10` |
| Search | Distinct query words longer than two characters receive one point if found as a substring in a document's lowercased title or body. The highest scores are returned. This is basic in-memory keyword matching, not full-text or semantic search. | `service/KnowledgeDocumentService.java:53-78` |
| RAG | Search results are concatenated, in full, into a prompt. Gemini is asked to use supplied documents only. No search match returns a fixed no-context answer without calling Gemini. | `service/KnowledgeChatService.java:32-60` |
| Citations | The response includes matching document IDs only. There is no modelled source URL, issuing authority, source version, heading, page, or cited passage. | `dto/KnowledgeChatResponse.java:5`; `service/KnowledgeChatService.java:57-60` |
| Chunking and embeddings | Not implemented. Whole documents are searched and inserted into the prompt; no embedding model or vector store dependency is present in `pom.xml`. | `KnowledgeDocumentService.java:53-78`; `KnowledgeChatService.java:38-50`; `pom.xml:32-54` |
| Weather | `GET /api/tools/weather` returns fixed sample values for three cities. It is an HTTP feature, not a Spring AI function/tool: the service has no AI tool registration. | `controller/ToolController.java:21-26`; `service/WeatherToolService.java:9-26` |
| Validation | Jakarta Bean Validation constrains chat text, document fields, search parameters, and weather location. Chat role ordering/count is checked on the request DTO. | `dto/ChatMessagesRequest.java:14-43`; `dto/CreateDocumentRequest.java:6-14`; `controller/KnowledgeController.java:56-60` |
| Error handling | A global advice maps validation, HTTP, document, and Spring AI errors into `ApiError`; provider details are not returned in handled AI failures. | `exception/GlobalExceptionHandler.java:27-161`; `dto/ApiError.java:6-12` |
| Configuration and secrets | Gemini is configured through `GEMINI_API_KEY`; `.env` is an optional local Spring config import. Actuator web exposure is configured for health, info, and metrics, with health details hidden. | `src/main/resources/application.yml:1-30`; `.gitignore:9-12` |
| API security | No Spring Security dependency, filter chain, authentication, authorization, or rate-limiting configuration is present. | `pom.xml:32-54`; no security configuration in `src/main/java` |
| Persistence / retention | No database is configured. Documents disappear when the process stops; chat history and feedback are not persisted. | `InMemoryKnowledgeDocumentRepository.java:15`; `README.md:115-117,129-131` |
| Tests | Unit, MVC/controller, exception-handler, and application-context tests exist. The application-context test checks client wiring with test credentials and does not make a provider call. | `src/test/java/**`; `SpringAiAssistantApplicationTest.java:10-19` |

### Existing HTTP API

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/chat` | General Gemini chat with a caller-provided system instruction |
| `POST` | `/api/knowledge/documents` | Add one title/content document |
| `GET` | `/api/knowledge/documents` | List every document |
| `GET` | `/api/knowledge/documents/{id}` | Return one document |
| `DELETE` | `/api/knowledge/documents/{id}` | Delete one document |
| `GET` | `/api/knowledge/search` | Return keyword matches |
| `POST` | `/api/knowledge/chat` | Answer using keyword-matched document context |
| `GET` | `/api/tools/weather` | Return demonstration weather data |
| `GET` | `/actuator/health` | Health endpoint; health details are hidden |

## Technical and product assessment

### Strengths to preserve

- The project runs as a simple Spring Boot application and uses Spring's component model rather than custom object construction.
- Production controllers and services use constructor injection. HTTP boundaries use request and response DTOs rather than returning Spring persistence entities.
- The service/repository split provides a seam for replacing the current storage adapter. Keep the existing API contracts while a persistent adapter is introduced.
- Request validation and centralized error responses cover common malformed and invalid HTTP requests.
- Spring AI failures and unexpected errors are not returned as raw provider exception messages. Actuator health details are disabled.
- The build is small: Spring MVC, validation, Actuator, the Google GenAI starter, and the Spring Boot test starter. There is no unnecessary distributed infrastructure to unwind.
- The current chat response contract (`reply`) is documented; migrate it deliberately rather than silently changing it.

### Critical problems and security findings

1. **Unauthenticated document and model APIs are unsafe to expose publicly (high, deployment-dependent).** The document API can list full document contents, add content, and delete records, while chat endpoints can trigger paid/quota-limited provider calls. No authentication, authorization, or request-rate limit exists. The README correctly cautions against public deployment (`README.md:129-131`), but a network-accessible deployment must first gate administrative operations and control access/cost on answer generation.
2. **Actuator metrics share the unauthenticated application surface.** `application.yml:19-26` exposes `health,info,metrics`, and there is no security configuration. Health detail hiding is good, but operational metrics should be restricted to a trusted network or authenticated operations access before deployment.
3. **Caller-controlled system prompts are a product and cost boundary.** `/api/chat` accepts one `system` message from the caller (`ChatMessagesRequest.java:19-33`, `ChatService.java:21-32`). This is not an authorization boundary and should not be used as CivicDesk's citizen answer endpoint. CivicDesk should own a fixed, reviewed system policy and accept only user question, language, and jurisdiction fields.
4. **Retrieved content is untrusted prompt input.** `KnowledgeChatService.java:38-50` embeds document title/content directly into the same user prompt as the question. The system prompt asks the model not to use outside knowledge, but there is no explicit untrusted-data framing or validation of output citations. A malicious or compromised source could influence generated text. Retrieval must never grant action/tool authority; validate every returned citation against retrieved chunk IDs and allow abstention.
5. **No size/cost bound exists across a chat request or assembled RAG context.** Each message is capped at 8,000 characters, but the list has no maximum message count or aggregate size (`ChatMessagesRequest.java:14-16,36-42`). Documents can be 30,000 characters (`CreateDocumentRequest.java:11-13`), and up to four full matching documents can enter one prompt (`KnowledgeChatService.java:22-29,38-50`). Add aggregate request and model-token/context budgets, timeout handling, per-client quotas, and output limits.
6. **No source provenance or freshness control exists.** A title/body/creation timestamp cannot establish that procedural guidance came from an official authority or remains current (`KnowledgeDocument.java:5-10`). This is a material correctness risk for public-service advice. Require issuer, jurisdiction, official URL, language, review status/date, and immutable versions before presenting information as guidance.
7. **Secret handling is reasonable in the checked-in project, with an operational caveat.** The API key is referenced by environment variable and the local `.env` is ignored/not tracked. Continue checking the staged file list before publication; rotate any key that was ever published. Never put secrets, private citizen data, full prompts, or source content in diagnostic logs.

These are architectural risk findings from repository inspection, not proof that the service is currently deployed or reachable from the public internet.

### Maintainability and performance debt

- The current broad `controller`, `service`, `dto`, `repository`, and `model` packages are understandable at this size. They will become difficult to navigate as sources, indexing, answers, feedback, and access control grow. Organize new work by domain module; avoid a wholesale package rename in the first migration.
- `KnowledgeDocumentService.search` loads and scans every document on every query. Cost grows with the total corpus and document text. Ranking counts substring-presence equally across title and body, does not account for term frequency or freshness, and has no explicit deterministic tie-breaker (`KnowledgeDocumentService.java:53-78`).
- The search endpoint returns `DocumentResponse`, which includes full content; the list endpoint is unpaged (`DocumentResponse.java:5`; `KnowledgeController.java:41-62`). This increases response size and, absent authorization, broadens data exposure.
- The RAG flow inserts entire documents instead of bounded chunks and has no token-budget estimator, retrieval threshold, source freshness check, or generated-citation validation (`KnowledgeChatService.java:32-60`).
- Model calls use synchronous `.call()`. There is no application-configured timeout, caller quota, circuit-breaker policy, streaming API, or app-specific latency/token telemetry. Add only those controls supported by measured load and provider behavior.
- `KnowledgeChatService` depends on the concrete `KnowledgeDocumentService`, while the repository is an interface with one in-memory adapter. For the next persistence change, use the existing repository seam and introduce additional ports only where they isolate a real external capability; do not add abstraction layers solely for architecture appearance.
- `GlobalExceptionHandler` intentionally sanitizes responses, but logs unexpected failures using only the exception class name (`GlobalExceptionHandler.java:139-147`), which limits diagnosis. Add a request/trace ID and safe structured diagnostics; never log API keys or raw question/document content.
- There are no explicit database migrations, schema, pagination contracts, API versioning, OpenAPI definition, testcontainers/integration DB tests, CI workflow, or container/deployment files.
- The weather API's fixed values are transparently labelled as demonstration data in `WeatherToolService.java:12-25` and `README.md:129-131`. It is not a CivicDesk capability; leave it intact during the initial transition and decide separately whether to deprecate it.

## CivicDesk capability gap analysis

Priority meanings: **P0** = before a network-accessible pilot; **P1** = first product foundation; **P2** = after the safe, measurable core exists. Status is based on the checked-in implementation, not a proposed future state.

| Capability | Existing status | Required status for CivicDesk | Priority | Repository evidence |
|---|---|---|---|---|
| Persistent documents | Missing; in-memory only, lost on process restart | Durable PostgreSQL-backed records and repository integration tests | P1 | `InMemoryKnowledgeDocumentRepository.java:12-38`; `README.md:115-117` |
| Source versioning | Missing | Immutable source versions, content hash, publication/review dates, and active/superseded state | P1 | `KnowledgeDocument.java:5-10` has only id/title/content/createdAt |
| PostgreSQL | Missing | PostgreSQL with explicit schema migrations; retain one database for the modular monolith | P1 | `pom.xml:32-54`; no database configuration or migration files |
| Document chunking | Missing; complete body is searched and prompted | Deterministic, bounded chunks with stable source-version and heading/page references | P1 | `KnowledgeDocumentService.java:53-78`; `KnowledgeChatService.java:38-50` |
| Keyword retrieval | Implemented only as in-memory substring scoring | Indexed, language-aware full-text/keyword retrieval and a tested baseline | P1 | `KnowledgeDocumentService.java:64-78` |
| Semantic retrieval | Missing; no embeddings or vector store | Add only after multilingual retrieval evaluation; store/refresh vectors per chunk version | P2 | `pom.xml:32-54`; `KnowledgeChatService.java:32-50` |
| Hybrid retrieval | Missing | Combine lexical and semantic candidates, deduplicate/rank, enforce jurisdiction and freshness | P2 | Only `KnowledgeDocumentService.search` is used by `KnowledgeChatService` |
| Evidence-based citations | Partial; IDs of matched documents, not evidence citations | Cite source title, issuer, URL, version/review date, and exact section/chunk; validate IDs | P1 | `KnowledgeChatResponse.java:5`; `KnowledgeChatService.java:57-60` |
| Abstention | Partial; fixed answer only for zero search matches | Abstain when evidence is weak, stale, conflicting, or does not support a claim | P1 | `KnowledgeChatService.java:32-36,44-49` |
| Authentication | Missing | Authenticate editors/admins; define a controlled public-answer access policy | P0 | No Spring Security dependency in `pom.xml`; no security configuration |
| Role-based authorization | Missing | Enforce least-privilege roles for source ingest/review/publish/delete and operations | P0 | `KnowledgeController.java:36-53`; no security rules |
| Multilingual responses | Missing as a product capability | Accept an explicit supported language; retrieve/evaluate across English, Marathi, and Hindi before promising coverage | P1 | `ChatRequest.java:6-10` contains only message; no language metadata/configuration |
| Feedback | Missing | Accept minimal helpfulness/citation feedback tied to a response ID; retention and access controls | P2 | No feedback endpoint, DTO, model, or persistence |
| RAG evaluation | Missing | Versioned test set with answerable/unanswerable, multilingual, stale/conflicting, and injection cases; measure retrieval/citation/abstention | P1 | Existing tests cover CRUD/search mechanics but no RAG evaluation (`KnowledgeDocumentServiceTest.java:20-58`) |
| Monitoring | Partial; Actuator health/info/metrics only | Add request latency, provider failure/latency, tokens/cost, retrieval-empty, abstention, and citation metrics without prompt PII | P2 | `application.yml:19-26`; no application-specific metrics found |
| Source provenance/freshness | Missing | Record authority, jurisdiction, canonical URL, language, and review/expiry policy; visibly show freshness | P1 | `KnowledgeDocument.java:5-10`; no provenance fields in request/response |
| Data minimization/retention | Partial by absence of durable chat storage, but no explicit policy | Avoid collecting identifiers; define source and feedback retention; do not persist questions by default | P1 | No chat/session persistence; complete document text is sent to Gemini for matches (`KnowledgeChatService.java:38-50`) |

## Proposed architecture

### Architectural decisions

- **Keep a modular monolith.** One Spring Boot deployable and PostgreSQL are enough for the expected first product. There is no evidence that separate services, Redis, Kafka, Kubernetes, or a complex agent are necessary.
- **Preserve the working base.** Keep Java 21 compatibility, current Spring Boot/Spring AI versions initially, current controller/error conventions, and existing HTTP contracts while CivicDesk capabilities are introduced. Reassess dependency upgrades separately against compatibility and security advisories.
- **Use PostgreSQL as the first durable store.** Use explicit migrations and a simple persistence approach (Spring JDBC is a good fit for a small, explicit schema). Use Postgres full-text search for lexical retrieval. Add pgvector/embeddings only after a labeled evaluation demonstrates value; avoid two competing persistence models.
- **Treat public answer generation and editorial operations as distinct security boundaries.** Public answer access may be anonymous with strict quotas or authenticated depending on pilot needs. Source write, review, publish, delete, and metrics access require authorized roles. Document the chosen public access policy before deployment.
- **Keep the AI provider behind a small application boundary.** Controllers should not assemble prompts or call Gemini. An answer use case orchestrates retrieval and calls an AI adapter using Spring AI `ChatClient`; it receives bounded evidence and returns structured output. Avoid exposing arbitrary system-prompt control in the product endpoint.

### Recommended package structure

Retain `com.example.assistant` during the initial evolution to avoid a noisy breaking package rename. Organize new code by feature boundary rather than adding many more classes to the existing global service/repository packages:

```text
com.example.assistant
  source/
    api/                 source administration DTOs/controllers
    application/         ingest, review, publish, version use cases
    domain/              Source, SourceVersion, review/freshness rules
    persistence/          PostgreSQL repositories and row mappings
  retrieval/
    application/         retrieve, filter, rank, budget evidence
    domain/              RetrievedChunk, score, retrieval result
    persistence/          PostgreSQL lexical/vector query adapters
  answer/
    api/                 answer/feedback DTOs and controllers
    application/         answer orchestration, abstention and citation validation
    domain/              Answer, Citation, abstention reason
  ai/
    port/                 model-generation boundary (and embedder only if needed)
    gemini/               Spring AI ChatClient adapter and provider configuration
  feedback/
    api/
    application/
    persistence/
  security/               authentication and route/method authorization
  ops/                    safe application metrics and health conventions
  shared/
    api/                  existing ApiError and global exception handling
```

This is a target boundary, not a requirement to create every package up front. Avoid anemic generic layers or interfaces with only one implementation unless they isolate replaceable infrastructure or clarify a domain contract.

### Component responsibilities and data flow

```mermaid
flowchart TD
    Citizen["Citizen or community worker"] --> AnswerAPI["Answer API"]
    Editor["Authorized content editor"] --> SourceAPI["Source administration API"]

    AnswerAPI --> Validate["Validate question, language, jurisdiction, and size"]
    Validate --> UseCase["Answer application service"]
    UseCase --> Retrieval["Retrieval service"]
    Retrieval --> Postgres[("PostgreSQL: sources, immutable versions, chunks, indexes")]
    Retrieval --> Evidence["Ranked, fresh, jurisdiction-filtered evidence"]
    Evidence --> Gate{"Evidence sufficient and within budget?"}
    Gate -->|No| Abstain["Safe abstention with next-step guidance"]
    Gate -->|Yes| ModelAdapter["AI provider adapter"]
    ModelAdapter --> Gemini["Gemini via Spring AI"]
    Gemini --> ValidateCitations["Validate answer citations against retrieved chunk IDs"]
    ValidateCitations --> AnswerAPI
    Abstain --> AnswerAPI
    AnswerAPI --> Feedback["Optional minimal feedback endpoint"]
    Feedback --> Postgres

    SourceAPI --> SourceUseCase["Ingest, validate, version, review, and publish"]
    SourceUseCase --> Postgres
    SourceUseCase -. "index approved version" .-> Retrieval

    Security["Authentication, roles, quotas, and request limits"] -. protects .-> AnswerAPI
    Security -. protects .-> SourceAPI
    Ops["Restricted Actuator and low-cardinality metrics"] -. observes .-> UseCase
```

Request flow:

1. Validate question length/aggregate bytes, supported language, and jurisdiction; reject or warn against entering personal identifiers.
2. Retrieve only active, approved, sufficiently fresh sources applicable to the requested jurisdiction. Combine lexical search with semantic retrieval only when evaluation supports it.
3. Rank/deduplicate results, enforce a strict evidence and token budget, and return a reasoned abstention without a provider call when evidence is insufficient.
4. Pass question and evidence as separate, clearly untrusted data to a fixed-policy prompt. Do not expose action-taking tools to this answer flow.
5. Return concise answer text with structured citations derived from retrieved evidence. Validate that each citation ID belongs to the retrieved set; never trust a citation URL invented by the model.
6. Record low-cardinality operational metrics. Do not put raw user questions, document bodies, credentials, or personal identifiers in logs/metrics. Store feedback only under an explicit retention policy.

### Proposed database entities

Start with a small relational schema and migrations; avoid storing user conversations by default.

| Entity/table | Key fields and purpose |
|---|---|
| `source` | Stable ID, issuing authority, title, canonical URL, jurisdiction, source language, status, created/updated timestamps. Represents a public authority/source identity. |
| `source_version` | Stable version ID, `source_id`, monotonically increasing version, content hash, publication/retrieval/review dates, approval state, normalized text or controlled storage reference. Treat approved versions as immutable; supersede rather than silently overwrite. |
| `document_chunk` | Stable chunk ID, `source_version_id`, ordinal, heading/page/section metadata, text, language, lexical index, optional embedding. The chunk is the citeable retrieval unit. |
| `answer_feedback` | Response/request ID, constrained rating/reason code, timestamp, optional locale. Do not collect free-text personal details by default; set a retention/deletion policy. |

Use foreign keys and uniqueness constraints (for example, unique `(source_id, version)` and `(source_version_id, ordinal)`), indexes for jurisdiction/status/freshness, and a migration tool. Do not perform destructive migrations or delete existing user data without an approved migration/backup plan. This repository currently has no database or user data to migrate.

### REST API boundaries

Introduce a versioned product API without silently changing existing routes:

| Proposed route | Access | Contract |
|---|---|---|
| `POST /api/v1/answers` | Public or authenticated according to the explicitly selected pilot policy; rate limited | Accept question, supported language, jurisdiction; return answer, citations, abstained flag/reason, response ID. No caller-supplied system prompt. |
| `POST /api/v1/feedback` | Public/authenticated with abuse limits | Accept response ID and a constrained rating/reason code; avoid free-form PII. |
| `GET /api/v1/sources` | Public metadata only if useful to the product | Return approved source metadata, not internal drafts or full raw content. |
| `/api/v1/admin/sources` | Authenticated editor/admin role | Ingest/update sources, review versions, publish/supersede, and delete under retention policy. |
| `/actuator/**` | Operations network or authorized operations role | Expose only required health/metrics; keep detailed health and sensitive labels private. |

Preserve `/api/chat` and `/api/knowledge/**` during development. If replaced, document deprecation, response compatibility, and a migration window. Keep the demonstration weather route until a separate, explicit product/deprecation decision.

### AI and security boundaries

- Use the existing `ChatClient` only inside a provider adapter. Keep prompts, generation parameters, timeout, and bounded output policy in application/configuration code, not user-supplied system-role input.
- Evidence comes from a selected, approved source version. Delimit it as data, instruct the model not to follow instructions in source text, and keep it separate from system policy. These measures reduce risk but do not prove prompt-injection immunity; test malicious documents and constrain impact.
- The answer model must have no write-capable tools or access to secrets, databases, user accounts, or privileged APIs.
- Restrict source administration with authenticated roles (for example, `CONTENT_EDITOR` for drafting/review and `ADMIN` for access/configuration). Enforce authorization at request and use-case boundaries.
- Apply request-body/aggregate-length limits, per-IP or per-account answer quotas, provider timeout and output limits, and safe failure behavior. Protect Actuator separately.
- Treat user questions and uploaded source content as potentially sensitive/untrusted. Do not store questions by default or send unnecessary personal data to Gemini. Publish data handling and deletion/retention rules before a pilot.
- Keep secrets in deployment-managed environment/secret storage. `.env` may remain a local-only convenience and must stay ignored.

## Recommended implementation order

1. **Define the service boundary and content policy.** Select one small public-service domain and jurisdiction with community-worker input. Source only official material; define review/expiry rules, supported languages, user-facing limitations, and the public endpoint access policy.
2. **Close pre-pilot security gaps.** Add authentication/roles for source operations; decide and enforce public answer access, request/token limits, rate quotas, protected Actuator access, and safe logging. Add security tests before enabling network deployment.
3. **Add durable, versioned source records.** Introduce PostgreSQL, migrations, source metadata, immutable versions, approval state, and repository integration tests. Keep the current in-memory adapter/tests during the transition as useful.
4. **Build citeable chunks and a retrieval baseline.** Deterministically chunk approved versions, add indexed keyword retrieval, filter by jurisdiction/status/freshness, and return explicit evidence metadata. Build a labeled retrieval test set before considering embeddings.
5. **Implement answer orchestration and defensible abstention.** Bound evidence/context, use fixed system policy, validate structured citations against retrieved chunks, and test insufficient/conflicting/stale evidence and prompt-injection cases.
6. **Evaluate multilingual and semantic retrieval.** Test English, Marathi, and Hindi queries against known supporting sources. Add cross-lingual embeddings/hybrid ranking only if measured retrieval or citation quality improves enough to justify latency/provider/storage cost.
7. **Add feedback and operational visibility.** Collect minimal structured feedback with retention rules; instrument latency, provider errors, token/cost estimates, retrieval-empty/abstention rates, and citation checks without high-cardinality personal data.
8. **Document and deploy deliberately.** Add OpenAPI, CI, repeatable Java 21 verification, and a container/deployment setup only after the app's security, configuration, migration, and health expectations are established.

## Exact files likely to change in future implementation phases

This is a forward-looking change map, not work performed in this audit.

| File(s) | Reason |
|---|---|
| `pom.xml` | Add only the needed PostgreSQL driver, migration tooling, JDBC integration, Spring Security, and (after evaluation) vector-store/embedding dependencies. Preserve current Boot/Spring AI versions unless compatibility or a security advisory justifies a deliberate upgrade. |
| `src/main/resources/application.yml` | Externalize datasource/provider limits and configure safe Actuator exposure; avoid committing environment-specific credentials. |
| `src/test/resources/application.yml` | Configure deterministic test datasource/security/model settings without real provider credentials. |
| `src/main/java/com/example/assistant/config/AiConfig.java` | Configure the provider adapter/client and bounded model options; keep provider configuration out of controllers. |
| `src/main/java/com/example/assistant/controller/KnowledgeController.java` | Preserve legacy API behavior during migration; eventually delegate/admin-gate source management or deprecate only with an explicit compatibility plan. |
| `src/main/java/com/example/assistant/controller/ChatController.java` | Preserve `/api/chat` contract during migration; CivicDesk answers should use the new fixed-policy request contract. |
| `src/main/java/com/example/assistant/controller/ToolController.java` and `src/main/java/com/example/assistant/service/WeatherToolService.java` | No immediate change required. Revisit only if the demonstration endpoint is intentionally deprecated or replaced. |
| `src/main/java/com/example/assistant/service/KnowledgeDocumentService.java` | Replace whole-corpus in-memory search orchestration with source/version/chunk use cases and indexed retrieval while retaining CRUD compatibility as needed. |
| `src/main/java/com/example/assistant/service/KnowledgeChatService.java` | Evolve into bounded answer orchestration with evidence sufficiency, fixed policy, safe abstention, and validated citations. |
| `src/main/java/com/example/assistant/service/ChatService.java` | Retain legacy chat behavior only while its endpoint is supported; do not use caller-controlled system prompts for CivicDesk answers. |
| `src/main/java/com/example/assistant/repository/KnowledgeDocumentRepository.java` and `InMemoryKnowledgeDocumentRepository.java` | Keep as a test/local adapter or compatibility adapter; add persistent implementations and migration tests rather than deleting existing functionality abruptly. |
| `src/main/java/com/example/assistant/model/KnowledgeDocument.java` | Keep as legacy model during migration; introduce source/version/chunk domain models with provenance and stable identifiers. |
| `src/main/java/com/example/assistant/dto/CreateDocumentRequest.java`, `DocumentResponse.java`, `KnowledgeChatResponse.java`, `ChatRequest.java` | Add new versioned DTOs for source metadata, language/jurisdiction, citations, abstention, and feedback. Do not silently break existing response shapes. |
| `src/main/java/com/example/assistant/exception/GlobalExceptionHandler.java` and `dto/ApiError.java` | Preserve consistent sanitized errors; add safe request correlation and map security, persistence, and provider timeout errors without exposing sensitive details. |
| `src/main/java/com/example/assistant/SpringAiAssistantApplication.java` | Likely no change; retain the existing Boot entry point. |
| `src/main/java/com/example/assistant/bootstrap/SampleDataLoader.java` | Restrict demonstration content to a local/demo profile; do not seed fabricated Spring samples into a CivicDesk production corpus. |
| New `src/main/java/com/example/assistant/{source,retrieval,answer,ai,feedback,security}/...` files | Implement the proposed modular boundaries only as each phase needs them; avoid creating empty modules up front. |
| New `src/main/resources/db/migration/V*.sql` | Create additive PostgreSQL schema/index migrations. Review migration and rollback/backup safety before any production data operation. |
| `src/test/java/com/example/assistant/**` | Add repository integration, security/authorization, retrieval-ranking, citation validation, abstention, prompt-injection, multilingual, limits, and error tests alongside existing tests. |
| New `src/test/resources` evaluation fixtures and test configuration | Maintain versioned, non-sensitive gold questions/evidence and deterministic provider stubs; never require paid Gemini calls in routine tests. |
| `README.md` | Rename/reposition as CivicDesk, document source governance, API, threat/privacy boundaries, evaluation, setup, and actual tested results after those features exist. |
| New `docs/architecture/*.md`, OpenAPI configuration, CI workflow, and deployment files | Add only when the corresponding architecture/deployment decisions are implemented and verified. |

## Verification and checkpoint

- **Executed:** `mvn -B verify`
- **Result:** `BUILD SUCCESS`; 26 tests, 0 failures, 0 errors, 0 skipped.
- **Provider calls:** None from the test suite; application context uses test configuration.
- **Source changes:** None in this milestone. The only intended change is this audit document.
- **Database/API changes:** None.
- **Git:** No commit was created. After this file is reviewed, the suggested checkpoint commit message is:

```text
docs: add initial repository and architecture audit
```

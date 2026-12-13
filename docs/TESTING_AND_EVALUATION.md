# CivicDesk testing and retrieval evaluation

## Test architecture

The test suite uses the project’s existing JUnit 5, Mockito, Spring Boot Test/MockMvc, H2, Flyway, and Testcontainers dependencies. Unit tests use deterministic fakes or mocks for chat and embedding providers; no test requires live provider credentials. Spring context and persistence tests use the test profile and H2. `PostgreSqlPersistenceIntegrationTest` uses Testcontainers with PostgreSQL 16 and pgvector when Docker is available.

Coverage is organized around:

| Area | Verification |
|---|---|
| Controllers and API compatibility | MockMvc request validation, authorization, error responses, and existing chat/document/tool routes |
| Chat and RAG orchestration | Explicit and detected language metadata, evidence thresholds, empty/irrelevant retrieval abstention, stale source versions, conflicting evidence, prompt-injection resistance, citation-marker validation, and provider timeout handling |
| Retrieval and embeddings | Keyword, semantic and hybrid query wiring; Reciprocal Rank Fusion; filters; redacted provider inputs; disabled-provider behavior |
| Provider contracts | Empty response, timeout, token usage, malformed/configuration/error classification using deterministic tests |
| Persistence and ingestion | Flyway/H2 startup, source/version ingestion, metadata, feedback retention, and audit/operational records |
| Security and operations | Fail-closed source administration, feedback authentication/validation, actuator metric access, sanitized readiness, and metric recording |
| PostgreSQL | PostgreSQL/pgvector migrations, Unicode, indexes, ranking, hybrid merging and source metadata, conditional on Docker availability |

These are regression and contract tests, not a substitute for production monitoring or independent human review. The suite currently emits deprecation warnings for Spring’s `@MockBean` and runtime-agent warnings from Mockito on the local JDK; these did not fail verification.

## Reproducible commands

Run all unit, context, persistence, and evaluation tests with:

```powershell
mvn -B clean verify
```

Run focused deterministic chat and evaluation tests with:

```powershell
mvn -B "-Dtest=SourceChunkRetrievalEvaluationTest,CivicDeskChatServiceTest" test
```

Run the PostgreSQL/pgvector integration test with Docker available:

```powershell
mvn -B -Dtest=PostgreSqlPersistenceIntegrationTest test
```

Check whitespace in the current Git diff with:

```powershell
git diff --check
```

Tests do not call live AI or embedding services. The PostgreSQL test may be skipped if Testcontainers cannot find Docker; Maven’s `BUILD SUCCESS` in that case does not mean PostgreSQL behavior was verified.

## Versioned evaluation dataset and methodology

`src/test/resources/retrieval/civicdesk-multilingual-evaluation.json` is dataset version `1.0.0`. It has **6 synthetic source documents and 17 labeled queries**: Marathi (6), Hindi (5), English (4), unsupported French (1), and uncertain/ambiguous (1). The queries cover native-script, paraphrase, mixed-language, romanized/cross-language, unsupported-language, and short ambiguous cases. Each query records answerability, expected source IDs, relevant chunk IDs, and evaluation notes; the source fixtures use stable synthetic identifiers.

`SourceChunkRetrievalEvaluationTest` runs the currently configured H2 keyword retrieval with `k=3`. It reports Recall@3, Precision@3, MRR, no-result rate, cross-language hit counts, and mean latency by query language. Latency is an average over five timed passes per query in one local test run and varies with the environment. The expected relevance labels are manually assigned to artificial fixtures; they are not official information or a representative user distribution.

### Latest observed multilingual H2 keyword run

Command: `mvn -B clean verify`. Environment: H2 test database; one local run; not a production or PostgreSQL measurement.

| Query language | Queries | Recall@3 | Precision@3 | MRR | No-result rate | Cross-language hits | Mean retrieval latency |
|---|---:|---:|---:|---:|---:|---:|---:|
| Marathi (`mr`) | 6 | 0.667 | 0.222 | 0.667 | 0.333 | 1/3 | 5.286 ms |
| Hindi (`hi`) | 5 | 0.600 | 0.200 | 0.500 | 0.400 | 0/2 | 4.744 ms |
| English (`en`) | 4 | 0.750 | 0.333 | 0.750 | 0.250 | 1/1 | 4.321 ms |
| French (`fr`, unsupported) | 1 | n/a | n/a | n/a | 1.000 | n/a | 2.964 ms |
| Uncertain (`und`, ambiguous) | 1 | n/a | n/a | n/a | 1.000 | n/a | 2.275 ms |

The separate empty-retrieval “abstention” figures emitted by the test are only a retrieval-empty proxy; they do not measure whether the final generated answer correctly abstains. Likewise, chunk-label precision/recall are retrieval-label proxies, not end-to-end citation correctness. Actual answer/citation behavior is covered by deterministic chat tests that validate citation markers against retrieved evidence and repository source metadata.

### Baseline comparison

The same clean verification run compared ranked source-chunk retrieval with the existing `KnowledgeDocumentService.search` over six synthetic English/Hindi/Marathi questions. Both returned Recall@3 **1.000**, Precision@3 **0.333**, and no-result rate **0.167**. Ranked chunks had MRR **1.000** versus **0.700** for the legacy search. Mean latency was **5.712 ms** versus **5.662 ms** in this run. The rank difference is driven by an intentionally reordered exact-phrase confuser; this small fixture does not establish a general quality or performance improvement.

The same latest run reports ranked-chunk latency **7.973 ms** versus legacy-search latency **14.016 ms**; these are single-run H2 fixture timings, not a performance claim. This comparison is **not** keyword-only versus semantic-only versus hybrid: the current evaluation harness measures the configured keyword path. Semantic and hybrid service wiring and fusion behavior have deterministic unit tests, but semantic-only/hybrid relevance against real multilingual embeddings is not measured. No live answer latency, token consumption, provider cost, human-rated answer completeness, terminology consistency, or end-to-end abstention accuracy is claimed.

## Actual verification results

Latest full command: `mvn -B clean verify`

- Result: `BUILD SUCCESS`.
- Maven reported **146 tests, 0 failures, 0 errors, 1 skipped** (145 executed successfully).
- The skipped test was `PostgreSqlPersistenceIntegrationTest`; Testcontainers could not find a Docker environment.
- `git diff --check` completed with exit code 0. Git printed a line-ending conversion warning for `src/main/resources/application.yml`; no whitespace errors were reported.
- The focused chat/evaluation run completed with **20 tests, 0 failures, 0 errors, 0 skipped**.
- A direct PostgreSQL test attempt completed with **1 skipped** because Docker was unavailable. PostgreSQL migrations, pgvector indexes, Unicode behavior, and query execution therefore remain unverified in this environment.

## Known limitations and next validation

1. Run `mvn -B -Dtest=PostgreSqlPersistenceIntegrationTest test` in CI or a developer environment with a working Docker daemon; retain its actual result with the release evidence.
2. Before claiming semantic or hybrid quality, run the labeled cases against PostgreSQL/pgvector and a configured multilingual embedding provider. Compare keyword-only, semantic-only, and hybrid results on the same corpus and report separate per-language metrics and provider latency/cost. Do not send sensitive production questions or source text to a provider without an approved data-handling basis.
3. Grow the dataset with reviewed, non-sensitive real-domain examples and independently validated source/chunk labels. Report sample sizes and label provenance; the current set is only a small synthetic regression fixture.
4. Add an end-to-end deterministic answer evaluator for citation correctness and final abstention outcomes, and human review for answer completeness and official-term preservation. Do not use an LLM judge as the sole evaluator.
5. Capture stable benchmark repetitions and runtime/database/provider configuration before making latency or improvement claims.

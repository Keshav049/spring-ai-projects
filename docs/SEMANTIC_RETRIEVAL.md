# Semantic and hybrid source retrieval

## Compatibility and provider

The project is pinned to Spring AI 1.1.0. That release has a separate `spring-ai-starter-model-google-genai-embedding` integration; the existing chat starter alone does not provide an embedding model. This implementation uses the configured Google GenAI client and the multilingual `text-multilingual-embedding-002` model (768 dimensions), which supports the English, Hindi, and Marathi evaluation corpus. The Spring AI 1.1.0 embedding adapter does not forward its task-type option, so the provider uses the same configured client with the Google GenAI SDK to explicitly set `RETRIEVAL_DOCUMENT` for source inputs and `RETRIEVAL_QUERY` for search inputs.

The production database must be PostgreSQL with the pgvector extension available. The integration test targets PostgreSQL 16 using `pgvector/pgvector:pg16`. The deployment's PostgreSQL version and extension availability are not pinned by the current production JDBC configuration; confirm them with the database operator before applying V6. The migration creates the extension, vector table, and HNSW cosine index.

## Enablement and API

Embedding is disabled by default (`APP_EMBEDDING_ENABLED=false`) to avoid unexpected provider charges and disclosure of document text. Set it to `true` only after confirming that the source corpus and queries may be sent to Google's embedding service. Keep `GEMINI_API_KEY` private. `APP_EMBEDDING_MODEL` defaults to `text-multilingual-embedding-002`; `APP_EMBEDDING_DIMENSIONS` must remain `768` because the migration uses `vector(768)`. Model and dimension metadata are stored per chunk and every search filters to the configured model and dimension.

- `GET /api/v1/source-search` remains the keyword baseline.
- `GET /api/v1/source-search/semantic` uses cosine similarity and the configurable `app.embedding.minimum-similarity`.
- `GET /api/v1/source-search/hybrid` combines each list with Reciprocal Rank Fusion (`k=60`); this is an experiment, not an asserted improvement.
- CivicDesk uses the keyword baseline unless `APP_EMBEDDING_ENABLED=true`; then it uses this existing hybrid path for question retrieval. No machine-translation request is made. CivicDesk keeps the original query only for local keyword search. Query text is redacted at the shared embedding-service boundary, so both standalone semantic search and hybrid retrieval are covered; source text is also redacted before document embeddings are requested. Original source records and citation text are unchanged.
- `POST /api/v1/admin/sources/{sourceId}/versions/{versionId}/embeddings/retry` regenerates missing or outdated embeddings for a source version. It requires `CONTENT_EDITOR` or `ADMIN`.

Jurisdiction, category, source, current-version, and active-source filters are applied to semantic results. Embeddings are generated during ingestion only when enabled. The checksum is based on the redacted embedding input plus model identifier and dimension; a model change causes the admin retry action to regenerate vectors. Provider calls use `APP_EMBEDDING_TIMEOUT_MILLIS` (default 10 seconds, bounded to 100–120,000 ms) and emit `app.embedding.provider.latency` timers tagged only by operation and outcome. HTTP 429, 5xx, authentication/client errors, timeouts, malformed responses, and unknown provider failures are classified without returning provider messages to clients. CivicDesk falls back to local keyword retrieval for classified embedding-provider failures; standalone semantic endpoints return a generic 503. Database/vector persistence failures are not disguised as successful semantic retrieval or silently converted to keyword results. No retry loop is added, so rate limits do not trigger repeated provider charges.

Retrieved source text is untrusted. The redactor covers email addresses, Indian phone-number patterns, Aadhaar-like 12-digit patterns, and PAN-shaped identifiers. It is pattern-based and can both miss other identifiers (for example bank/account details) and redact coincidental matching strings. This is not comprehensive PII protection; inspect/curate source corpora and avoid sending unnecessary personal data. Semantic retrieval does not replace keyword matching. Hybrid fusion scores are rank-fusion scores, not calibrated relevance values; CivicDesk therefore relies on each underlying retriever's relevance threshold rather than comparing the small RRF values to the keyword score threshold a second time.

## Evaluation status

No semantic or hybrid relevance metrics or provider cost are claimed yet. Running the labeled dataset against actual vectors requires both a configured Google embedding API key and a PostgreSQL/pgvector database. Ordinary tests deliberately mock embedding calls and test vector persistence through the PostgreSQL integration test; they are not semantic-quality measurements. At the time this implementation was prepared, no Docker or local PostgreSQL service was available, and no live API evaluation was run.

The synthetic multilingual H2 evaluation is in `src/test/resources/retrieval/civicdesk-multilingual-evaluation.json` (six synthetic documents and 17 labeled queries, including native, mixed-script, romanized, cross-language, ambiguous, and unsupported cases). `SourceChunkRetrievalEvaluationTest` reports keyword-only Recall@3, Precision@3, MRR, no-result rate, and average latency by labeled question language; these H2 measurements are only regression/evaluation-fixture observations. The tests do not make real semantic-only or hybrid quality claims. A real PostgreSQL/pgvector verification is provided by `PostgreSqlPersistenceIntegrationTest` and runs only when Docker/Testcontainers is available:

```powershell
mvn -B -Dtest=PostgreSqlPersistenceIntegrationTest test
```

Its deterministic vectors verify query mechanics, Unicode matching, ranking, candidate merging, metadata preservation, schema compatibility, and indexes, not embedding quality. A true semantic-only versus hybrid quality comparison still requires a controlled PostgreSQL/pgvector run using the configured multilingual embedding provider and this labeled set, with provider costs/latency recorded. Human-rated completeness and official-term preservation also remain unmeasured; keep keyword as the default and do not claim human-level translation quality.

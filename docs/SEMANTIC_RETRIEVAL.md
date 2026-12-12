# Semantic and hybrid source retrieval

## Compatibility and provider

The project is pinned to Spring AI 1.1.0. That release has a separate `spring-ai-starter-model-google-genai-embedding` integration; the existing chat starter alone does not provide an embedding model. This implementation uses the configured Google GenAI client and the multilingual `text-multilingual-embedding-002` model (768 dimensions), which supports the English, Hindi, and Marathi evaluation corpus. The Spring AI 1.1.0 embedding adapter does not forward its task-type option, so the provider uses the same configured client with the Google GenAI SDK to explicitly set `RETRIEVAL_DOCUMENT` for source inputs and `RETRIEVAL_QUERY` for search inputs.

The production database must be PostgreSQL with the pgvector extension available. The integration test targets PostgreSQL 16 using `pgvector/pgvector:pg16`. The deployment's PostgreSQL version and extension availability are not pinned by the current production JDBC configuration; confirm them with the database operator before applying V6. The migration creates the extension, vector table, and HNSW cosine index.

## Enablement and API

Embedding is disabled by default (`APP_EMBEDDING_ENABLED=false`) to avoid unexpected provider charges and disclosure of document text. Set it to `true` only after confirming that the source corpus and queries may be sent to Google's embedding service. Keep `GEMINI_API_KEY` private. `APP_EMBEDDING_MODEL` defaults to `text-multilingual-embedding-002`; `APP_EMBEDDING_DIMENSIONS` must remain `768` because the migration uses `vector(768)`. Model and dimension metadata are stored per chunk and every search filters to the configured model and dimension.

- `GET /api/v1/source-search` remains the keyword baseline.
- `GET /api/v1/source-search/semantic` uses cosine similarity and the configurable `app.embedding.minimum-similarity`.
- `GET /api/v1/source-search/hybrid` combines each list with Reciprocal Rank Fusion (`k=60`); this is an experiment, not an asserted improvement.
- `POST /api/v1/admin/sources/{sourceId}/versions/{versionId}/embeddings/retry` regenerates missing or outdated embeddings for a source version. It requires `CONTENT_EDITOR` or `ADMIN`.

Jurisdiction, category, source, current-version, and active-source filters are applied to semantic results. Embeddings are generated during ingestion only when enabled. The text checksum plus model identifier and dimension make unchanged content idempotent; a model change causes the admin retry action to regenerate vectors. Provider failures abort the embedding transaction and surface as failures rather than persisting partial vectors.

Retrieved source text is untrusted. Do not send secrets or unnecessary personal data to the embedding provider; ingest public official content only. Semantic retrieval does not replace keyword matching or change the chat retrieval strategy.

## Evaluation status

No semantic or hybrid relevance metrics or provider cost are claimed yet. Running the labeled dataset against actual vectors requires both a configured Google embedding API key and a PostgreSQL/pgvector database. Ordinary tests deliberately mock embedding calls and test vector persistence through the PostgreSQL integration test; they are not semantic-quality measurements. At the time this implementation was prepared, no Docker or local PostgreSQL service was available, and no live API evaluation was run.

Until that controlled evaluation records Recall@3, Precision@3, MRR, no-result rate, latency, request/input usage and actual billing data, there is no evidence that semantic or hybrid retrieval improves on the measured keyword baseline. Keep keyword as the default and compare the methods before enabling semantic search for user traffic.

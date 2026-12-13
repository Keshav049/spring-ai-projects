# Synthetic retrieval baseline

This is a small regression fixture, not a production-quality relevance benchmark. `src/test/resources/retrieval/evaluation.json` is explicitly synthetic and contains no official procedural information. It has six questions (English, Hindi, and Marathi): five answerable and one unanswerable. Each answerable question has one labeled relevant document. The test compares ranked source-chunk retrieval with the existing `KnowledgeDocumentService.search` implementation on the same titles and contents. Latency uses one warm-up pass followed by five timed passes over the six queries; relevance metrics use the first timed pass.

## Latest observed synthetic H2 run

Command: `mvn -B clean verify`

The benchmark compares `SourceChunkSearchService` with the actual legacy `KnowledgeDocumentService.search` implementation over the same six synthetic queries. The latest rerun produced:

| Metric | Ranked source chunks | Legacy `KnowledgeDocumentService.search` |
|---|---:|---:|
| Recall@3 | 1.000 | 1.000 |
| Precision@3 | 0.333 | 0.333 |
| Mean reciprocal rank | 1.000 | 0.700 |
| No-result rate | 0.167 | 0.167 |
| Average search latency | 5.712 ms | 5.662 ms |

These are synthetic H2 measurements from the latest `mvn -B clean verify` run, not production or PostgreSQL performance results. The MRR difference comes from the deliberately reordered exact-phrase confuser and is not evidence of general retrieval accuracy. Latency is an average over 30 calls per strategy in one run and is environment-sensitive; earlier runs measured 7.290/10.219 ms, 4.894/6.472 ms, 6.846/11.815 ms, 7.116/10.814 ms, and 6.708/8.218 ms. The previously supplied latency values (2.953 ms and 6.482 ms) were not reproduced by these reruns and are not published as the latest results.

The PostgreSQL-specific `tsvector`/GIN search path requires a PostgreSQL integration run. It was not measured by this H2 baseline; that verification remains pending until the PostgreSQL integration test can run.

## Semantic and hybrid evaluation

Semantic and Reciprocal Rank Fusion hybrid scores, latency, request usage, and provider cost are **not measured**. A configured Google embedding API key and a PostgreSQL/pgvector database are required to evaluate actual vectors against the same dataset. Ordinary mock-based tests validate wiring and ranking behavior only; they do not establish semantic relevance or improvement. See [semantic retrieval status](SEMANTIC_RETRIEVAL.md).

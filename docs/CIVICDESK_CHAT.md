# CivicDesk evidence-grounded answer workflow

## API contract

`POST /api/v1/civicdesk/chat` accepts a validated JSON request:

```json
{
  "question": "How do I apply for this service?",
  "language": "en"
}
```

`language` may be `en`, `hi`, `mr`, or `auto`; omission is equivalent to `auto`. This existing request field is the explicit output-language preference when set and always takes precedence over detection. Automatic detection uses Unicode script markers and conservative Devanagari/Latin language markers for English, Hindi, Marathi, and some romanized forms. Devanagari alone cannot distinguish Hindi from Marathi; short, mixed, romanized, or otherwise ambiguous questions may remain `und`, and the answer-language fallback is English. Clients should pass an explicit preference when needed. This is a heuristic, not a general-purpose language-identification model; script detection does not establish perfect Hindi/Marathi classification.

The response retains the legacy `language` field (same value as `answerLanguage`) and adds `detectedLanguage`, `requestedLanguage`, and `answerLanguage`. It also contains status, citation list, request ID, token counts and provider latency when the Gemini response exposes them, and a note explaining evidence validation. Citation metadata (including title, issuing organization, official URL, source/version/chunk IDs, section, page and publication/review dates) is loaded from the database, never from model output.

`ANSWERED` is returned only when the model emits at least one valid application-assigned evidence marker (`[E1]`, etc.), all markers map to bounded retrieved chunks, the answer contains no model-generated URL, and the cited chunks still belong to active sources' current published versions. If retrieval is absent/irrelevant, the source version changes, context cannot fit, or citations cannot be validated, the service returns `INSUFFICIENT_EVIDENCE` or `SOURCE_UNAVAILABLE` with no citations and no unsupported generated answer. Technical provider/database failures use structured HTTP errors instead of fabricated success-shaped responses; `PROCESSING_ERROR` is reserved for a future non-technical response path.

## Grounding and limits

The dedicated versioned system prompt is `src/main/resources/prompts/civicdesk-system-v2.st`. It restricts procedural facts to supplied evidence, treats user and source content as untrusted, prohibits eligibility decisions/legal guarantees and unnecessary personal data requests, preserves official terminology during multilingual answers, and requires evidence markers. The request keeps the question and JSON-encoded evidence in the user message, separate from system instructions.

Only active sources' current published chunks are eligible. `app.rag.max-results`, `minimum-relevance`, `max-context-characters`, `max-response-tokens`, and `provider-timeout-millis` bound retrieval, context and Gemini invocation. Defaults are 4 chunks, 0.3 retrieval score, 12,000 serialized context characters, 512 response tokens and 20 seconds. Provider calls that exceed the configured wait are cancelled/interrupted, mapped to HTTP 504, and included in provider latency metrics. Token usage is returned when Spring AI/Gemini supplies it.

The original question is passed to local keyword retrieval without translation. With `APP_EMBEDDING_ENABLED=false`, the existing keyword search remains the baseline and does not provide dependable cross-language matches. When explicitly enabled, CivicDesk uses the existing keyword-plus-semantic hybrid search with `text-multilingual-embedding-002` (768 dimensions); no separate translation call is made. The shared embedding service redacts supported patterns in both query and source-chunk text before sending them to Google, while local keyword retrieval and stored source/citation text remain unchanged. Supported patterns are Aadhaar-like 12-digit sequences, Indian phone numbers, email addresses, and PAN-shaped identifiers. This pattern-based redaction is incomplete and can miss other PII or redact coincidental matches. Cross-language recall has not been measured against real provider embeddings and PostgreSQL/pgvector. Embeddings remain disabled by default because redacted queries and source chunks are still sent to the configured provider. The answer prompt preserves official names/terminology, distinguishes official wording from explanations, and does not translate citation metadata.

The expanded synthetic H2 evaluation contains six documents and 17 labeled queries. The latest run of `SourceChunkRetrievalEvaluationTest` measured the keyword baseline as follows (latency is local H2 test latency, not production service latency):

| Question language | Queries | Recall@3 | Precision@3 | MRR | No-result rate | Cross-language hits | Avg. latency (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|
| Marathi | 6 | 0.667 | 0.222 | 0.667 | 0.333 | 1/3 | 3.045 |
| Hindi | 5 | 0.600 | 0.200 | 0.500 | 0.400 | 0/2 | 2.852 |
| English | 4 | 0.750 | 0.333 | 0.750 | 0.250 | 1/1 | 2.715 |
| Unsupported French | 1 | n/a | n/a | n/a | 1.000 | n/a | 2.074 |
| Ambiguous (`und`) | 1 | n/a | n/a | n/a | 1.000 | n/a | 1.557 |

This is a tiny synthetic fixture; the two apparent cross-language hits contain lexical overlap and do not demonstrate semantic cross-language capability. The comparison is therefore: keyword-only was measured on H2; semantic-only and hybrid quality were **not measured** because live provider vectors and PostgreSQL/pgvector were unavailable. The deterministic PostgreSQL integration test verifies search mechanics only. Citation metadata tests verify provenance and response routing, not claim entailment, completeness, or translation quality. Human-rated completeness and terminology consistency have not been measured.

The shared embedding layer redacts supported patterns before query and source-chunk embeddings. CivicDesk chat also redacts its prompt question and evidence. This is not a general-purpose PII detector; callers should avoid submitting personal data. The standalone semantic endpoint is a GET endpoint whose query parameter may appear in upstream access logs; do not include sensitive information in that parameter and configure infrastructure logging accordingly.

The CivicDesk chat route requires an authenticated JWT when `app.security.jwt.issuer-uri` is configured. If the issuer is missing, the route is denied rather than exposed anonymously; configure an OIDC issuer to use CivicDesk chat. The project does not implement distributed rate limiting, so production deployments should also apply gateway-level quotas/rate limits for cost control.

## Verification limitation

Marker validation confirms that citations refer to chunks retrieved by the application and rechecks their current published version. It does **not** prove claim-by-claim entailment: no independent factual verifier is implemented. The response exposes this limitation in `evidenceValidationNote`; the answer is not a legal determination or eligibility decision. A future claim verifier would need its own labeled evaluation before being treated as a safety guarantee.

The existing `/api/knowledge/chat` remains unchanged for backward compatibility. It is not the CivicDesk source-citation workflow and should not be treated as equivalent.

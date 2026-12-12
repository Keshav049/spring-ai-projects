# CivicDesk evidence-grounded answer workflow

## API contract

`POST /api/v1/civicdesk/chat` accepts a validated JSON request:

```json
{
  "question": "How do I apply for this service?",
  "language": "en"
}
```

`language` may be `en`, `hi`, `mr`, or `auto`; omission is equivalent to `auto`. English is identified by Latin script. Hindi and Marathi use a small deterministic Devanagari keyword heuristic; ambiguous Devanagari text defaults to Hindi. Clients should pass an explicit language when that distinction matters.

The response contains the answer, detected/requested language, status, citation list, request ID, token counts and provider latency when the Gemini response exposes them, and a note explaining evidence validation. Citation metadata (including title, issuing organization, official URL, source/version/chunk IDs, section, page and publication/review dates) is loaded from the database, never from model output.

`ANSWERED` is returned only when the model emits at least one valid application-assigned evidence marker (`[E1]`, etc.), all markers map to bounded retrieved chunks, the answer contains no model-generated URL, and the cited chunks still belong to active sources' current published versions. If retrieval is absent/irrelevant, the source version changes, context cannot fit, or citations cannot be validated, the service returns `INSUFFICIENT_EVIDENCE` or `SOURCE_UNAVAILABLE` with no citations and no unsupported generated answer. Technical provider/database failures use structured HTTP errors instead of fabricated success-shaped responses; `PROCESSING_ERROR` is reserved for a future non-technical response path.

## Grounding and limits

The dedicated versioned system prompt is `src/main/resources/prompts/civicdesk-system-v1.st`. It restricts procedural facts to supplied evidence, treats user and source content as untrusted, prohibits eligibility decisions/legal guarantees and unnecessary personal data requests, and requires evidence markers. The request keeps the question and JSON-encoded evidence in the user message, separate from system instructions.

Only active sources' current published chunks are eligible. `app.rag.max-results`, `minimum-relevance`, `max-context-characters`, `max-response-tokens`, and `provider-timeout-millis` bound retrieval, context and Gemini invocation. Defaults are 4 chunks, 0.3 retrieval score, 12,000 serialized context characters, 512 response tokens and 20 seconds. Provider calls that exceed the configured wait are cancelled/interrupted, mapped to HTTP 504, and included in provider latency metrics. Token usage is returned when Spring AI/Gemini supplies it.

Before sending the question and selected evidence to Gemini, the service redacts Aadhaar-like 12-digit values, Indian phone numbers and email addresses. This pattern-based redaction is not a general-purpose PII detector; callers should avoid submitting personal data. Source management and ingestion do not call Gemini, but invoking CivicDesk chat sends the bounded retrieved evidence and redacted question to the configured Gemini provider.

When `app.security.jwt.issuer-uri` is configured, the CivicDesk chat route requires an authenticated JWT. With no issuer configured, it remains open for local development; do not expose that development configuration publicly. The project does not implement distributed rate limiting, so production deployments should also apply gateway-level quotas/rate limits for cost control.

## Verification limitation

Marker validation confirms that citations refer to chunks retrieved by the application and rechecks their current published version. It does **not** prove claim-by-claim entailment: no independent factual verifier is implemented. The response exposes this limitation in `evidenceValidationNote`; the answer is not a legal determination or eligibility decision. A future claim verifier would need its own labeled evaluation before being treated as a safety guarantee.

The existing `/api/knowledge/chat` remains unchanged for backward compatibility. It is not the CivicDesk source-citation workflow and should not be treated as equivalent.

# CivicDesk Operations

## Metrics

Spring Boot Actuator exposes health and Micrometer metrics. Metrics require a JWT with the `ADMIN` role; all other actuator routes are denied. Health checks expose status only. Liveness and readiness probes are available at `/actuator/health/liveness` and `/actuator/health/readiness`; readiness includes the configured database health indicator.

The application records:

| Metric | Measurement |
|---|---|
| `civicdesk.chat.requests` | Chat requests received |
| `civicdesk.chat.latency` | End-to-end answer and persistence latency |
| `civicdesk.chat.responses` | Returned answer status |
| `civicdesk.chat.abstentions` | Insufficient-evidence and unavailable-source responses |
| `civicdesk.chat.failures` | Technical chat failures |
| `civicdesk.retrieval.latency` | Retrieval duration |
| `civicdesk.retrieval.no_result` | Retrievals with no usable evidence |
| `civicdesk.ai.provider.latency` | Gemini request latency |
| `civicdesk.ai.provider.failures` | Failed Gemini chat or embedding calls |
| `civicdesk.ai.tokens` | Provider-reported prompt and completion tokens |
| `app.embedding.provider.latency` | Embedding request latency, with operation and outcome |
| `civicdesk.feedback.submissions` | Successfully accepted feedback, by fixed feedback type |
| `civicdesk.ingestion.failures` | Failed ingestion attempts, by bounded error code |

Metrics do not include questions, answers, request IDs, actor identifiers, or other user-provided values. Provider token meters are recorded only when the provider reports usage. This application does not send an active health-check request to Gemini: it could incur cost and would not reliably represent end-user request health. Provider latency/failure metrics provide operational signals instead.

## Feedback and retention

`POST /api/v1/civicdesk/feedback` requires authentication. Submit a `requestId`, one of `HELPFUL`, `NOT_HELPFUL`, `INCORRECT_INFORMATION`, `MISSING_INFORMATION`, or `INCORRECT_CITATION`, and optionally an explanation of at most 500 characters. Each recorded answer accepts one feedback submission. Feedback is linked to its answer record by a database foreign key.

The service stores no question, conversation history, client IP, or feedback submitter identity. Answer text is retained for 30 days by default, then cleared; the minimal answer record and linked feedback are retained for 365 days by default, then deleted together. Retention is configurable with `APP_ANSWER_CONTENT_RETENTION_DAYS` and `APP_FEEDBACK_RETENTION_DAYS`; answer-text retention must not exceed feedback-record retention. Cleanup runs daily at 02:00 by default and can be changed with `APP_PRIVACY_CLEANUP_CRON`. Explanations are length-limited and passed through the existing pattern-based PII redactor before persistence. Redaction is not comprehensive; users should not include sensitive information.

## Administrative audit

Source creation, version creation/approval/publication, and lifecycle changes (including withdrawal by archiving) are recorded in `source_audit_events` with the JWT subject, source/version reference, event time, and bounded lifecycle metadata. Successful embedding-retry operations are recorded with the actor, source, operation code, and regenerated count. Audit records are not exposed through a public API.

User-role changes are managed by the configured JWT issuer, not by this application. The application has no role-management API or issuer event integration and therefore cannot audit those changes; configure audit logging at the identity provider.

## Request correlation and privacy

Each HTTP request receives a server-generated UUID in the `X-Request-Id` response header and logging MDC. Caller-supplied correlation IDs are not trusted. Logs should retain the request ID for support investigations and must not add prompts, answers, tokens, credentials, or raw provider errors. Do not include high-cardinality request data in metric tags.

Operational logs and database backups have their own infrastructure retention policies; align those policies with applicable organizational and legal requirements. The application-level retention job does not purge backups or source-ingestion history.

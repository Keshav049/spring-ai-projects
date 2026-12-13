CREATE TABLE civicdesk_answers
(
    request_id         UUID                     NOT NULL,
    answer_text        VARCHAR(20000),
    answer_status      VARCHAR(32)              NOT NULL,
    language           VARCHAR(8)               NOT NULL,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    content_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_civicdesk_answers PRIMARY KEY (request_id),
    CONSTRAINT ck_civicdesk_answers_status
        CHECK (answer_status IN (
            'ANSWERED', 'INSUFFICIENT_EVIDENCE', 'SOURCE_UNAVAILABLE', 'PROCESSING_ERROR'
        )),
    CONSTRAINT ck_civicdesk_answers_language
        CHECK (language IN ('en', 'hi', 'mr', 'und')),
    CONSTRAINT ck_civicdesk_answers_retention
        CHECK (content_expires_at <= expires_at)
);

CREATE INDEX idx_civicdesk_answers_retention
    ON civicdesk_answers (expires_at);

CREATE TABLE civicdesk_feedback
(
    id            UUID                     NOT NULL,
    request_id    UUID                     NOT NULL,
    feedback_type VARCHAR(32)              NOT NULL,
    explanation   VARCHAR(4000),
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_civicdesk_feedback PRIMARY KEY (id),
    CONSTRAINT uq_civicdesk_feedback_answer UNIQUE (request_id),
    CONSTRAINT fk_civicdesk_feedback_answer
        FOREIGN KEY (request_id) REFERENCES civicdesk_answers (request_id) ON DELETE CASCADE,
    CONSTRAINT ck_civicdesk_feedback_type
        CHECK (feedback_type IN (
            'HELPFUL', 'NOT_HELPFUL', 'INCORRECT_INFORMATION',
            'MISSING_INFORMATION', 'INCORRECT_CITATION'
        ))
);

CREATE INDEX idx_civicdesk_feedback_retention
    ON civicdesk_feedback (expires_at);

ALTER TABLE source_audit_events
    DROP CONSTRAINT ck_source_audit_events_type;

ALTER TABLE source_audit_events
    ADD CONSTRAINT ck_source_audit_events_type
        CHECK (event_type IN (
            'SOURCE_CREATED', 'VERSION_CREATED', 'VERSION_APPROVED',
            'VERSION_PUBLISHED', 'STATUS_CHANGED', 'ADMIN_OPERATION'
        ));

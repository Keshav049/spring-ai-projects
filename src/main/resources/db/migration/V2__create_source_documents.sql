CREATE TABLE source_documents
(
    id                    UUID                     NOT NULL,
    title                 VARCHAR(200)             NOT NULL,
    description           VARCHAR(1000),
    issuing_organization  VARCHAR(200)             NOT NULL,
    official_url          VARCHAR(2048)            NOT NULL,
    jurisdiction          VARCHAR(12)              NOT NULL,
    category              VARCHAR(80)              NOT NULL,
    publication_date      DATE,
    current_version_id    UUID,
    status                VARCHAR(20)              NOT NULL,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    row_version           BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT pk_source_documents PRIMARY KEY (id),
    CONSTRAINT ck_source_documents_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ARCHIVED')),
    CONSTRAINT ck_source_documents_jurisdiction
        CHECK (jurisdiction IN (
            'IN', 'IN-AN', 'IN-AP', 'IN-AR', 'IN-AS', 'IN-BR', 'IN-CH', 'IN-CT',
            'IN-DH', 'IN-DL', 'IN-GA', 'IN-GJ', 'IN-HR', 'IN-HP', 'IN-JK', 'IN-JH',
            'IN-KA', 'IN-KL', 'IN-LA', 'IN-LD', 'IN-MP', 'IN-MH', 'IN-MN', 'IN-ML',
            'IN-MZ', 'IN-NL', 'IN-OD', 'IN-PY', 'IN-PB', 'IN-RJ', 'IN-SK', 'IN-TN',
            'IN-TG', 'IN-TR', 'IN-UP', 'IN-UT', 'IN-WB'
        ))
);

CREATE TABLE source_versions
(
    id                UUID                     NOT NULL,
    source_document_id UUID                    NOT NULL,
    version_number    INTEGER                  NOT NULL,
    content_checksum  VARCHAR(64)              NOT NULL,
    original_content  VARCHAR(1000000)         NOT NULL,
    publication_date  DATE,
    review_date       DATE,
    ingestion_status  VARCHAR(24)              NOT NULL,
    published_slot    SMALLINT,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_source_versions PRIMARY KEY (id),
    CONSTRAINT fk_source_versions_source
        FOREIGN KEY (source_document_id) REFERENCES source_documents (id) ON DELETE RESTRICT,
    CONSTRAINT uq_source_versions_source_number UNIQUE (source_document_id, version_number),
    CONSTRAINT uq_source_versions_source_id UNIQUE (source_document_id, id),
    CONSTRAINT uq_source_versions_source_checksum UNIQUE (source_document_id, content_checksum),
    CONSTRAINT uq_source_versions_published_slot UNIQUE (source_document_id, published_slot),
    CONSTRAINT ck_source_versions_version_number CHECK (version_number > 0),
    CONSTRAINT ck_source_versions_checksum CHECK (length(content_checksum) = 64),
    CONSTRAINT ck_source_versions_published_slot CHECK (published_slot IS NULL OR published_slot = 1),
    CONSTRAINT ck_source_versions_review_date
        CHECK (review_date IS NULL OR publication_date IS NULL OR review_date >= publication_date),
    CONSTRAINT ck_source_versions_status
        CHECK (ingestion_status IN (
            'READY_FOR_REVIEW', 'APPROVED', 'PUBLISHED', 'SUPERSEDED', 'REJECTED'
        ))
);

ALTER TABLE source_documents
    ADD CONSTRAINT fk_source_documents_current_version
        FOREIGN KEY (id, current_version_id)
        REFERENCES source_versions (source_document_id, id)
        ON DELETE RESTRICT;

CREATE INDEX idx_source_documents_public_listing
    ON source_documents (status, jurisdiction, category, title);

CREATE INDEX idx_source_versions_history
    ON source_versions (source_document_id, version_number DESC);

CREATE TABLE source_audit_events
(
    id                 UUID                     NOT NULL,
    source_document_id UUID                     NOT NULL,
    source_version_id  UUID,
    event_type         VARCHAR(32)              NOT NULL,
    previous_value     VARCHAR(64),
    new_value          VARCHAR(64),
    reason_code        VARCHAR(64),
    actor_subject      VARCHAR(255)             NOT NULL,
    occurred_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_source_audit_events PRIMARY KEY (id),
    CONSTRAINT fk_source_audit_events_source
        FOREIGN KEY (source_document_id) REFERENCES source_documents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_source_audit_events_version
        FOREIGN KEY (source_document_id, source_version_id)
        REFERENCES source_versions (source_document_id, id)
        ON DELETE RESTRICT,
    CONSTRAINT ck_source_audit_events_type
        CHECK (event_type IN (
            'SOURCE_CREATED', 'VERSION_CREATED', 'VERSION_APPROVED',
            'VERSION_PUBLISHED', 'STATUS_CHANGED'
        ))
);

CREATE INDEX idx_source_audit_events_history
    ON source_audit_events (source_document_id, occurred_at DESC);

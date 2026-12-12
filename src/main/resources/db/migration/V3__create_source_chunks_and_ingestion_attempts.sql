CREATE TABLE source_chunks
(
    id                UUID                     NOT NULL,
    source_document_id UUID                     NOT NULL,
    source_version_id UUID                     NOT NULL,
    chunk_sequence    INTEGER                  NOT NULL,
    heading           VARCHAR(1000),
    page_number       INTEGER,
    text_content      VARCHAR(10000)           NOT NULL,
    character_count   INTEGER                  NOT NULL,
    token_count       INTEGER,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_source_chunks PRIMARY KEY (id),
    CONSTRAINT fk_source_chunks_source
        FOREIGN KEY (source_document_id) REFERENCES source_documents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_source_chunks_version
        FOREIGN KEY (source_document_id, source_version_id)
        REFERENCES source_versions (source_document_id, id) ON DELETE RESTRICT,
    CONSTRAINT uq_source_chunks_version_sequence UNIQUE (source_version_id, chunk_sequence),
    CONSTRAINT ck_source_chunks_sequence CHECK (chunk_sequence >= 0),
    CONSTRAINT ck_source_chunks_page CHECK (page_number IS NULL OR page_number > 0),
    CONSTRAINT ck_source_chunks_characters CHECK (character_count = length(text_content)),
    CONSTRAINT ck_source_chunks_token_count CHECK (token_count IS NULL OR token_count >= 0),
    CONSTRAINT ck_source_chunks_content CHECK (length(text_content) > 0)
);

CREATE INDEX idx_source_chunks_version_sequence
    ON source_chunks (source_version_id, chunk_sequence);

CREATE INDEX idx_source_chunks_source_version
    ON source_chunks (source_document_id, source_version_id);

CREATE TABLE source_ingestion_attempts
(
    id                 UUID                     NOT NULL,
    source_document_id UUID                     NOT NULL,
    source_version_id  UUID,
    input_checksum     VARCHAR(64),
    file_name          VARCHAR(255)             NOT NULL,
    media_type         VARCHAR(128)             NOT NULL,
    status             VARCHAR(16)              NOT NULL,
    error_code         VARCHAR(64),
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_source_ingestion_attempts PRIMARY KEY (id),
    CONSTRAINT fk_source_ingestion_attempts_source
        FOREIGN KEY (source_document_id) REFERENCES source_documents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_source_ingestion_attempts_version
        FOREIGN KEY (source_document_id, source_version_id)
        REFERENCES source_versions (source_document_id, id) ON DELETE RESTRICT,
    CONSTRAINT ck_source_ingestion_attempts_checksum
        CHECK (input_checksum IS NULL OR length(input_checksum) = 64),
    CONSTRAINT ck_source_ingestion_attempts_status CHECK (status IN ('SUCCEEDED', 'FAILED'))
);

CREATE INDEX idx_source_ingestion_attempts_history
    ON source_ingestion_attempts (source_document_id, created_at DESC);

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE source_chunk_embeddings
(
    chunk_id             UUID                     NOT NULL,
    embedding            vector(768)              NOT NULL,
    model_identifier     VARCHAR(120)             NOT NULL,
    embedding_dimensions SMALLINT                 NOT NULL,
    content_checksum     CHAR(64)                 NOT NULL,
    generated_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_source_chunk_embeddings PRIMARY KEY (chunk_id),
    CONSTRAINT fk_source_chunk_embeddings_chunk
        FOREIGN KEY (chunk_id) REFERENCES source_chunks (id) ON DELETE CASCADE,
    CONSTRAINT ck_source_chunk_embeddings_dimensions
        CHECK (embedding_dimensions = 768 AND vector_dims(embedding) = 768),
    CONSTRAINT ck_source_chunk_embeddings_checksum
        CHECK (length(content_checksum) = 64),
    CONSTRAINT ck_source_chunk_embeddings_model
        CHECK (length(model_identifier) > 0)
);

CREATE INDEX idx_source_chunk_embeddings_cosine
    ON source_chunk_embeddings
    USING hnsw (embedding vector_cosine_ops);

CREATE INDEX idx_source_chunk_embeddings_model
    ON source_chunk_embeddings (model_identifier, embedding_dimensions);

CREATE INDEX idx_source_documents_title_full_text
    ON source_documents
    USING GIN (to_tsvector('simple', title));

CREATE INDEX idx_source_chunks_full_text
    ON source_chunks
    USING GIN (to_tsvector('simple', coalesce(heading, '') || ' ' || text_content));

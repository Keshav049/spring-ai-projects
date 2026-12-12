CREATE TABLE knowledge_documents
(
    id         UUID                     NOT NULL,
    title      VARCHAR(200)             NOT NULL,
    content    VARCHAR(30000)           NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_knowledge_documents PRIMARY KEY (id)
);

CREATE INDEX idx_knowledge_documents_created_at_id
    ON knowledge_documents (created_at, id);

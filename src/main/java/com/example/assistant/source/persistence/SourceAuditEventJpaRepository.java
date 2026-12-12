package com.example.assistant.source.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SourceAuditEventJpaRepository extends JpaRepository<SourceAuditEventEntity, UUID> {
}

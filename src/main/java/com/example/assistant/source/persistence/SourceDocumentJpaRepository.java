package com.example.assistant.source.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SourceDocumentJpaRepository
        extends JpaRepository<SourceDocumentEntity, UUID>, JpaSpecificationExecutor<SourceDocumentEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select source from SourceDocumentEntity source where source.id = :id")
    Optional<SourceDocumentEntity> findByIdForUpdate(@Param("id") UUID id);
}

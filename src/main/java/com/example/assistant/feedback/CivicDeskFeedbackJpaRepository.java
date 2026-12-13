package com.example.assistant.feedback;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CivicDeskFeedbackJpaRepository extends JpaRepository<CivicDeskFeedbackEntity, UUID> {

    boolean existsByAnswer_RequestId(UUID requestId);
}

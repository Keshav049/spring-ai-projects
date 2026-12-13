package com.example.assistant.feedback;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface CivicDeskAnswerJpaRepository extends JpaRepository<CivicDeskAnswerEntity, UUID> {

    boolean existsByRequestIdAndExpiresAtAfter(UUID requestId, Instant now);

    @Modifying
    @Query("""
            UPDATE CivicDeskAnswerEntity answer
            SET answer.answerText = null
            WHERE answer.answerText IS NOT NULL AND answer.contentExpiresAt <= :now
            """)
    int clearExpiredAnswerText(@Param("now") Instant now);

    @Modifying
    @Query("DELETE FROM CivicDeskAnswerEntity answer WHERE answer.expiresAt <= :now")
    int deleteExpiredAnswers(@Param("now") Instant now);
}

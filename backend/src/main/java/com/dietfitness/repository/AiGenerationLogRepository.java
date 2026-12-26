package com.dietfitness.repository;

import com.dietfitness.entity.AiGenerationLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AiGenerationLogRepository extends JpaRepository<AiGenerationLog, Long> {
    List<AiGenerationLog> findTop30ByOrderByCreatedAtDesc();
    List<AiGenerationLog> findAllByOrderByCreatedAtDesc();
    List<AiGenerationLog> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<AiGenerationLog> findTopByUserIdAndPlanDateOrderByCreatedAtDesc(Long userId, LocalDate planDate);
}

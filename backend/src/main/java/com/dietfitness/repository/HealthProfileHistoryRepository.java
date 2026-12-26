package com.dietfitness.repository;

import com.dietfitness.entity.HealthProfileHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HealthProfileHistoryRepository extends JpaRepository<HealthProfileHistory, Long> {
    List<HealthProfileHistory> findByUserIdOrderByVersionDesc(Long userId);
    Optional<HealthProfileHistory> findTopByUserIdAndTriggerTypeOrderByCreatedAtDesc(Long userId, String triggerType);
}

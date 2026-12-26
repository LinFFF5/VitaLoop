package com.dietfitness.repository;

import com.dietfitness.entity.BodyMetricLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BodyMetricLogRepository extends JpaRepository<BodyMetricLog, Long> {
    List<BodyMetricLog> findByUserIdOrderByRecordDateAsc(Long userId);
    Optional<BodyMetricLog> findByUserIdAndRecordDate(Long userId, LocalDate recordDate);
    List<BodyMetricLog> findByUserIdAndRecordDateGreaterThanEqualOrderByRecordDateAsc(Long userId, LocalDate startDate);
    List<BodyMetricLog> findByUserIdAndRecordDateBetweenOrderByRecordDateAsc(Long userId, LocalDate startDate, LocalDate endDate);
    Optional<BodyMetricLog> findTopByUserIdAndFastingGlucoseIsNotNullOrderByRecordDateDesc(Long userId);
    Optional<BodyMetricLog> findTopByUserIdOrderByRecordDateDesc(Long userId);
}

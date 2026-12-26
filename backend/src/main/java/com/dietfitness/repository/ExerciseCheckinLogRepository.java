package com.dietfitness.repository;

import com.dietfitness.entity.ExerciseCheckinLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ExerciseCheckinLogRepository extends JpaRepository<ExerciseCheckinLog, Long> {
    List<ExerciseCheckinLog> findByUserIdAndCheckinDateOrderByCreatedAtAsc(Long userId, LocalDate checkinDate);
    List<ExerciseCheckinLog> findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(Long userId, LocalDate startDate);
    List<ExerciseCheckinLog> findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(Long userId, LocalDate startDate, LocalDate endDate);

    @Query("select distinct e.checkinDate from ExerciseCheckinLog e where e.userId = :userId")
    List<LocalDate> findDistinctCheckinDatesByUserId(@Param("userId") Long userId);
}

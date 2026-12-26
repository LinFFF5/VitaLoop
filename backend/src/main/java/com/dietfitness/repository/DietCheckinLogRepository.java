package com.dietfitness.repository;

import com.dietfitness.entity.DietCheckinLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface DietCheckinLogRepository extends JpaRepository<DietCheckinLog, Long> {
    List<DietCheckinLog> findByUserIdAndCheckinDateOrderByCreatedAtAsc(Long userId, LocalDate checkinDate);
    List<DietCheckinLog> findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(Long userId, LocalDate startDate);
    List<DietCheckinLog> findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(Long userId, LocalDate startDate, LocalDate endDate);

    @Query("select distinct d.checkinDate from DietCheckinLog d where d.userId = :userId")
    List<LocalDate> findDistinctCheckinDatesByUserId(@Param("userId") Long userId);
}

package com.dietfitness.repository;

import com.dietfitness.entity.ExercisePlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface ExercisePlanRepository extends JpaRepository<ExercisePlan, Long> {
    Optional<ExercisePlan> findByUserIdAndPlanDate(Long userId, LocalDate planDate);
}

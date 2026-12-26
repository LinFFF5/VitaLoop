package com.dietfitness.repository;

import com.dietfitness.entity.ExercisePlanItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExercisePlanItemRepository extends JpaRepository<ExercisePlanItem, Long> {
    List<ExercisePlanItem> findByPlanIdOrderByIdAsc(Long planId);
    void deleteByPlanId(Long planId);
    boolean existsByExerciseId(Long exerciseId);
}

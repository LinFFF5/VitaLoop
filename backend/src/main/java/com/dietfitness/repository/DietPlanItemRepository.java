package com.dietfitness.repository;

import com.dietfitness.entity.DietPlanItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DietPlanItemRepository extends JpaRepository<DietPlanItem, Long> {
    List<DietPlanItem> findByPlanIdOrderByIdAsc(Long planId);
    void deleteByPlanId(Long planId);
    boolean existsByFoodId(Long foodId);
}

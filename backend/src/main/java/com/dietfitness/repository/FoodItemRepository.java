package com.dietfitness.repository;

import com.dietfitness.entity.FoodItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FoodItemRepository extends JpaRepository<FoodItem, Long> {
    List<FoodItem> findByEnabledOrderByIdAsc(Integer enabled);
    List<FoodItem> findByNameContainingIgnoreCaseAndEnabledOrderByIdAsc(String keyword, Integer enabled);
}

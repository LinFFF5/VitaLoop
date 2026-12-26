package com.dietfitness.repository;

import com.dietfitness.entity.ExerciseItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExerciseItemRepository extends JpaRepository<ExerciseItem, Long> {
    List<ExerciseItem> findByEnabledOrderByIdAsc(Integer enabled);
    List<ExerciseItem> findByNameContainingIgnoreCaseAndEnabledOrderByIdAsc(String keyword, Integer enabled);
}

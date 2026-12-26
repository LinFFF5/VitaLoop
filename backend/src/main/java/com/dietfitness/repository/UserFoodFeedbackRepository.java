package com.dietfitness.repository;

import com.dietfitness.entity.UserFoodFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserFoodFeedbackRepository extends JpaRepository<UserFoodFeedback, Long> {
    List<UserFoodFeedback> findByUserId(Long userId);
    Optional<UserFoodFeedback> findByUserIdAndFoodId(Long userId, Long foodId);
    boolean existsByFoodId(Long foodId);
}

package com.dietfitness.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_food_feedback")
public class UserFoodFeedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long foodId;
    private BigDecimal preferenceScore = BigDecimal.ZERO;
    private Integer likeCount = 0;
    private Integer skipCount = 0;
    private LocalDate lastRecommendedDate;
    private LocalDate lastEatenDate;

    @Column(insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getFoodId() { return foodId; }
    public void setFoodId(Long foodId) { this.foodId = foodId; }
    public BigDecimal getPreferenceScore() { return preferenceScore; }
    public void setPreferenceScore(BigDecimal preferenceScore) { this.preferenceScore = preferenceScore; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public Integer getSkipCount() { return skipCount; }
    public void setSkipCount(Integer skipCount) { this.skipCount = skipCount; }
    public LocalDate getLastRecommendedDate() { return lastRecommendedDate; }
    public void setLastRecommendedDate(LocalDate lastRecommendedDate) { this.lastRecommendedDate = lastRecommendedDate; }
    public LocalDate getLastEatenDate() { return lastEatenDate; }
    public void setLastEatenDate(LocalDate lastEatenDate) { this.lastEatenDate = lastEatenDate; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

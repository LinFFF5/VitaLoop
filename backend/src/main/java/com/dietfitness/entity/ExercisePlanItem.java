package com.dietfitness.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "exercise_plan_item")
public class ExercisePlanItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long planId;
    private Long exerciseId;
    private String timeSlot;
    private Integer durationMin;
    private BigDecimal estimatedCalories;
    private String recommendReason;
    private String feedbackStatus = "NONE";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getExerciseId() { return exerciseId; }
    public void setExerciseId(Long exerciseId) { this.exerciseId = exerciseId; }
    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer durationMin) { this.durationMin = durationMin; }
    public BigDecimal getEstimatedCalories() { return estimatedCalories; }
    public void setEstimatedCalories(BigDecimal estimatedCalories) { this.estimatedCalories = estimatedCalories; }
    public String getRecommendReason() { return recommendReason; }
    public void setRecommendReason(String recommendReason) { this.recommendReason = recommendReason; }
    public String getFeedbackStatus() { return feedbackStatus; }
    public void setFeedbackStatus(String feedbackStatus) { this.feedbackStatus = feedbackStatus; }
}

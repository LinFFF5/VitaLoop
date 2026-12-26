package com.dietfitness.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "diet_plan_item")
public class DietPlanItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long planId;
    private String mealType;
    private Long foodId;

    @Column(name = "portion_g")
    private Integer portionG;

    private BigDecimal calories;

    @Column(name = "carbs_g")
    private BigDecimal carbsG;

    @Column(name = "protein_g")
    private BigDecimal proteinG;

    @Column(name = "fat_g")
    private BigDecimal fatG;
    private BigDecimal recommendScore;
    private String recommendReason;
    private String feedbackStatus = "NONE";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public String getMealType() { return mealType; }
    public void setMealType(String mealType) { this.mealType = mealType; }
    public Long getFoodId() { return foodId; }
    public void setFoodId(Long foodId) { this.foodId = foodId; }
    public Integer getPortionG() { return portionG; }
    public void setPortionG(Integer portionG) { this.portionG = portionG; }
    public BigDecimal getCalories() { return calories; }
    public void setCalories(BigDecimal calories) { this.calories = calories; }
    public BigDecimal getCarbsG() { return carbsG; }
    public void setCarbsG(BigDecimal carbsG) { this.carbsG = carbsG; }
    public BigDecimal getProteinG() { return proteinG; }
    public void setProteinG(BigDecimal proteinG) { this.proteinG = proteinG; }
    public BigDecimal getFatG() { return fatG; }
    public void setFatG(BigDecimal fatG) { this.fatG = fatG; }
    public BigDecimal getRecommendScore() { return recommendScore; }
    public void setRecommendScore(BigDecimal recommendScore) { this.recommendScore = recommendScore; }
    public String getRecommendReason() { return recommendReason; }
    public void setRecommendReason(String recommendReason) { this.recommendReason = recommendReason; }
    public String getFeedbackStatus() { return feedbackStatus; }
    public void setFeedbackStatus(String feedbackStatus) { this.feedbackStatus = feedbackStatus; }
}

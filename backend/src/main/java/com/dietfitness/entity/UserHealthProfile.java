package com.dietfitness.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_health_profile")
public class UserHealthProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String gender;
    private LocalDate birthDate;
    private BigDecimal heightCm;
    private BigDecimal weightKg;
    private BigDecimal targetWeightKg;
    private String activityLevel;
    private String fitnessLevel;
    private String goalType;
    private BigDecimal bmi;
    private Integer bmr;
    private Integer tdee;
    private Integer dailyCalorieTarget;
    private Integer dailyExerciseBurnTarget;
    private Integer carbRatio;
    private Integer proteinRatio;
    private Integer fatRatio;
    @Column(name = "carb_target_g")
    private BigDecimal carbTargetG;

    @Column(name = "protein_target_g")
    private BigDecimal proteinTargetG;

    @Column(name = "fat_target_g")
    private BigDecimal fatTargetG;
    private String allergensJson;
    private String jointRestrictionsJson;
    private String preferredExerciseTypesJson;
    private String tagWeightsJson;
    private Long boundDietitianId;
    private Integer version = 1;
    private LocalDateTime lastIteratedAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public BigDecimal getHeightCm() { return heightCm; }
    public void setHeightCm(BigDecimal heightCm) { this.heightCm = heightCm; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public BigDecimal getTargetWeightKg() { return targetWeightKg; }
    public void setTargetWeightKg(BigDecimal targetWeightKg) { this.targetWeightKg = targetWeightKg; }
    public String getActivityLevel() { return activityLevel; }
    public void setActivityLevel(String activityLevel) { this.activityLevel = activityLevel; }
    public String getFitnessLevel() { return fitnessLevel; }
    public void setFitnessLevel(String fitnessLevel) { this.fitnessLevel = fitnessLevel; }
    public String getGoalType() { return goalType; }
    public void setGoalType(String goalType) { this.goalType = goalType; }
    public BigDecimal getBmi() { return bmi; }
    public void setBmi(BigDecimal bmi) { this.bmi = bmi; }
    public Integer getBmr() { return bmr; }
    public void setBmr(Integer bmr) { this.bmr = bmr; }
    public Integer getTdee() { return tdee; }
    public void setTdee(Integer tdee) { this.tdee = tdee; }
    public Integer getDailyCalorieTarget() { return dailyCalorieTarget; }
    public void setDailyCalorieTarget(Integer dailyCalorieTarget) { this.dailyCalorieTarget = dailyCalorieTarget; }
    public Integer getDailyExerciseBurnTarget() { return dailyExerciseBurnTarget; }
    public void setDailyExerciseBurnTarget(Integer dailyExerciseBurnTarget) { this.dailyExerciseBurnTarget = dailyExerciseBurnTarget; }
    public Integer getCarbRatio() { return carbRatio; }
    public void setCarbRatio(Integer carbRatio) { this.carbRatio = carbRatio; }
    public Integer getProteinRatio() { return proteinRatio; }
    public void setProteinRatio(Integer proteinRatio) { this.proteinRatio = proteinRatio; }
    public Integer getFatRatio() { return fatRatio; }
    public void setFatRatio(Integer fatRatio) { this.fatRatio = fatRatio; }
    public BigDecimal getCarbTargetG() { return carbTargetG; }
    public void setCarbTargetG(BigDecimal carbTargetG) { this.carbTargetG = carbTargetG; }
    public BigDecimal getProteinTargetG() { return proteinTargetG; }
    public void setProteinTargetG(BigDecimal proteinTargetG) { this.proteinTargetG = proteinTargetG; }
    public BigDecimal getFatTargetG() { return fatTargetG; }
    public void setFatTargetG(BigDecimal fatTargetG) { this.fatTargetG = fatTargetG; }
    public String getAllergensJson() { return allergensJson; }
    public void setAllergensJson(String allergensJson) { this.allergensJson = allergensJson; }
    public String getJointRestrictionsJson() { return jointRestrictionsJson; }
    public void setJointRestrictionsJson(String jointRestrictionsJson) { this.jointRestrictionsJson = jointRestrictionsJson; }
    public String getPreferredExerciseTypesJson() { return preferredExerciseTypesJson; }
    public void setPreferredExerciseTypesJson(String preferredExerciseTypesJson) { this.preferredExerciseTypesJson = preferredExerciseTypesJson; }
    public String getTagWeightsJson() { return tagWeightsJson; }
    public void setTagWeightsJson(String tagWeightsJson) { this.tagWeightsJson = tagWeightsJson; }
    public Long getBoundDietitianId() { return boundDietitianId; }
    public void setBoundDietitianId(Long boundDietitianId) { this.boundDietitianId = boundDietitianId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getLastIteratedAt() { return lastIteratedAt; }
    public void setLastIteratedAt(LocalDateTime lastIteratedAt) { this.lastIteratedAt = lastIteratedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

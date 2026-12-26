package com.dietfitness.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "exercise_plan")
public class ExercisePlan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private LocalDate planDate;
    private Integer profileVersion;
    private String sourceType;
    private Integer targetBurnCalories;
    private Integer plannedBurnCalories;
    private Integer plannedDurationMin;
    private String planNote;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public Integer getProfileVersion() { return profileVersion; }
    public void setProfileVersion(Integer profileVersion) { this.profileVersion = profileVersion; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Integer getTargetBurnCalories() { return targetBurnCalories; }
    public void setTargetBurnCalories(Integer targetBurnCalories) { this.targetBurnCalories = targetBurnCalories; }
    public Integer getPlannedBurnCalories() { return plannedBurnCalories; }
    public void setPlannedBurnCalories(Integer plannedBurnCalories) { this.plannedBurnCalories = plannedBurnCalories; }
    public Integer getPlannedDurationMin() { return plannedDurationMin; }
    public void setPlannedDurationMin(Integer plannedDurationMin) { this.plannedDurationMin = plannedDurationMin; }
    public String getPlanNote() { return planNote; }
    public void setPlanNote(String planNote) { this.planNote = planNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

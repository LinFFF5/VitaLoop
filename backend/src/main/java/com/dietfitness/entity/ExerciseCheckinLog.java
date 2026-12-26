package com.dietfitness.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "exercise_checkin_log")
public class ExerciseCheckinLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private LocalDate checkinDate;
    private Long exerciseId;
    private String exerciseName;
    private Integer durationMin;
    private BigDecimal caloriesBurned;
    private String fatigueLevel = "MODERATE";
    private Integer rpeScore = 3;
    private String discomfortPart;
    private Long fromPlanItemId;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDate getCheckinDate() { return checkinDate; }
    public void setCheckinDate(LocalDate checkinDate) { this.checkinDate = checkinDate; }
    public Long getExerciseId() { return exerciseId; }
    public void setExerciseId(Long exerciseId) { this.exerciseId = exerciseId; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer durationMin) { this.durationMin = durationMin; }
    public BigDecimal getCaloriesBurned() { return caloriesBurned; }
    public void setCaloriesBurned(BigDecimal caloriesBurned) { this.caloriesBurned = caloriesBurned; }
    public String getFatigueLevel() { return fatigueLevel; }
    public void setFatigueLevel(String fatigueLevel) { this.fatigueLevel = fatigueLevel; }
    public Integer getRpeScore() { return rpeScore; }
    public void setRpeScore(Integer rpeScore) { this.rpeScore = rpeScore; }
    public String getDiscomfortPart() { return discomfortPart; }
    public void setDiscomfortPart(String discomfortPart) { this.discomfortPart = discomfortPart; }
    public Long getFromPlanItemId() { return fromPlanItemId; }
    public void setFromPlanItemId(Long fromPlanItemId) { this.fromPlanItemId = fromPlanItemId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

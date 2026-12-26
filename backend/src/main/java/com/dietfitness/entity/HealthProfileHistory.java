package com.dietfitness.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "health_profile_history")
public class HealthProfileHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Integer version;
    private String triggerType;
    private String triggerReason;
    private Integer prevCalorieTarget;
    private Integer newCalorieTarget;
    private Integer prevExerciseBurnTarget;
    private Integer newExerciseBurnTarget;
    private String prevMacroJson;
    private String newMacroJson;
    private String snapshotJson;
    private Long operatorId;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public String getTriggerReason() { return triggerReason; }
    public void setTriggerReason(String triggerReason) { this.triggerReason = triggerReason; }
    public Integer getPrevCalorieTarget() { return prevCalorieTarget; }
    public void setPrevCalorieTarget(Integer prevCalorieTarget) { this.prevCalorieTarget = prevCalorieTarget; }
    public Integer getNewCalorieTarget() { return newCalorieTarget; }
    public void setNewCalorieTarget(Integer newCalorieTarget) { this.newCalorieTarget = newCalorieTarget; }
    public Integer getPrevExerciseBurnTarget() { return prevExerciseBurnTarget; }
    public void setPrevExerciseBurnTarget(Integer prevExerciseBurnTarget) { this.prevExerciseBurnTarget = prevExerciseBurnTarget; }
    public Integer getNewExerciseBurnTarget() { return newExerciseBurnTarget; }
    public void setNewExerciseBurnTarget(Integer newExerciseBurnTarget) { this.newExerciseBurnTarget = newExerciseBurnTarget; }
    public String getPrevMacroJson() { return prevMacroJson; }
    public void setPrevMacroJson(String prevMacroJson) { this.prevMacroJson = prevMacroJson; }
    public String getNewMacroJson() { return newMacroJson; }
    public void setNewMacroJson(String newMacroJson) { this.newMacroJson = newMacroJson; }
    public String getSnapshotJson() { return snapshotJson; }
    public void setSnapshotJson(String snapshotJson) { this.snapshotJson = snapshotJson; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

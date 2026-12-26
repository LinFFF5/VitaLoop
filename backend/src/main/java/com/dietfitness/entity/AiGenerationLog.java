package com.dietfitness.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_generation_log")
public class AiGenerationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private LocalDate planDate;
    private String provider;
    private String modelName;
    private Integer latencyMs;
    private Integer success = 1;
    private String fallbackReason;
    private String promptSummary;
    private Integer llmEstimatedCalories;
    private Integer verifiedCalories;
    private Integer blockedInvalidCount = 0;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public Integer getLatencyMs() { return latencyMs; }
    public void setLatencyMs(Integer latencyMs) { this.latencyMs = latencyMs; }
    public Integer getSuccess() { return success; }
    public void setSuccess(Integer success) { this.success = success; }
    public String getFallbackReason() { return fallbackReason; }
    public void setFallbackReason(String fallbackReason) { this.fallbackReason = fallbackReason; }
    public String getPromptSummary() { return promptSummary; }
    public void setPromptSummary(String promptSummary) { this.promptSummary = promptSummary; }
    public Integer getLlmEstimatedCalories() { return llmEstimatedCalories; }
    public void setLlmEstimatedCalories(Integer llmEstimatedCalories) { this.llmEstimatedCalories = llmEstimatedCalories; }
    public Integer getVerifiedCalories() { return verifiedCalories; }
    public void setVerifiedCalories(Integer verifiedCalories) { this.verifiedCalories = verifiedCalories; }
    public Integer getBlockedInvalidCount() { return blockedInvalidCount; }
    public void setBlockedInvalidCount(Integer blockedInvalidCount) { this.blockedInvalidCount = blockedInvalidCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

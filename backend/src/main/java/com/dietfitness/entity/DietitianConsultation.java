package com.dietfitness.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "dietitian_consultation")
public class DietitianConsultation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private Long dietitianId;
    private String questionTitle;
    private String questionContent;
    private String replyContent;
    private String status = "OPEN";
    private Integer triggeredProfileVersion;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime repliedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getDietitianId() { return dietitianId; }
    public void setDietitianId(Long dietitianId) { this.dietitianId = dietitianId; }
    public String getQuestionTitle() { return questionTitle; }
    public void setQuestionTitle(String questionTitle) { this.questionTitle = questionTitle; }
    public String getQuestionContent() { return questionContent; }
    public void setQuestionContent(String questionContent) { this.questionContent = questionContent; }
    public String getReplyContent() { return replyContent; }
    public void setReplyContent(String replyContent) { this.replyContent = replyContent; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getTriggeredProfileVersion() { return triggeredProfileVersion; }
    public void setTriggeredProfileVersion(Integer triggeredProfileVersion) { this.triggeredProfileVersion = triggeredProfileVersion; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getRepliedAt() { return repliedAt; }
    public void setRepliedAt(LocalDateTime repliedAt) { this.repliedAt = repliedAt; }
}

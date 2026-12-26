package com.dietfitness.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "exercise_item")
public class ExerciseItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String category;
    private BigDecimal metValue;
    private String intensity;
    private Integer defaultDurationMin;
    private Integer lowImpact = 1;
    private String contraindicationsJson;
    private String tagsJson;
    private String guideTips;
    private Integer enabled = 1;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public BigDecimal getMetValue() { return metValue; }
    public void setMetValue(BigDecimal metValue) { this.metValue = metValue; }
    public String getIntensity() { return intensity; }
    public void setIntensity(String intensity) { this.intensity = intensity; }
    public Integer getDefaultDurationMin() { return defaultDurationMin; }
    public void setDefaultDurationMin(Integer defaultDurationMin) { this.defaultDurationMin = defaultDurationMin; }
    public Integer getLowImpact() { return lowImpact; }
    public void setLowImpact(Integer lowImpact) { this.lowImpact = lowImpact; }
    public String getContraindicationsJson() { return contraindicationsJson; }
    public void setContraindicationsJson(String contraindicationsJson) { this.contraindicationsJson = contraindicationsJson; }
    public String getTagsJson() { return tagsJson; }
    public void setTagsJson(String tagsJson) { this.tagsJson = tagsJson; }
    public String getGuideTips() { return guideTips; }
    public void setGuideTips(String guideTips) { this.guideTips = guideTips; }
    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

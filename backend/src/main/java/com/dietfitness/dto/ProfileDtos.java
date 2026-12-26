package com.dietfitness.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ProfileDtos {

    public record ProfileUpsertRequest(
            @NotBlank(message = "请选择性别") String gender,
            @NotNull(message = "出生日期不能为空") LocalDate birthDate,
            @NotNull @DecimalMin("100.0") @DecimalMax("250.0") BigDecimal heightCm,
            @NotNull @DecimalMin("30.0") @DecimalMax("250.0") BigDecimal weightKg,
            BigDecimal targetWeightKg,
            @NotBlank(message = "请选择日常活动水平") String activityLevel,
            @NotBlank(message = "请选择运动体能基础") String fitnessLevel,
            @NotBlank(message = "请选择健康目标") String goalType,
            List<String> allergens,
            List<String> jointRestrictions,
            List<String> preferredExerciseTypes,
            Long boundDietitianId
    ) {}

    public record ProfileView(
            Long id,
            Long userId,
            String gender,
            LocalDate birthDate,
            BigDecimal heightCm,
            BigDecimal weightKg,
            BigDecimal targetWeightKg,
            String activityLevel,
            String fitnessLevel,
            String goalType,
            BigDecimal bmi,
            String bmiLevel,
            Integer bmr,
            Integer tdee,
            Integer dailyCalorieTarget,
            Integer dailyExerciseBurnTarget,
            Integer carbRatio,
            Integer proteinRatio,
            Integer fatRatio,
            BigDecimal carbTargetG,
            BigDecimal proteinTargetG,
            BigDecimal fatTargetG,
            List<String> allergens,
            List<String> jointRestrictions,
            List<String> preferredExerciseTypes,
            Map<String, Double> tagWeights,
            Long boundDietitianId,
            Integer version,
            LocalDateTime lastIteratedAt,
            boolean extremeRiskFlag,
            List<String> medicalWarnings,
            boolean inColdStart,
            int validCheckinDays,
            int coldStartThresholdDays,
            boolean lockedByDietitian,
            int lockRemainingDays,
            LocalDateTime lockedUntil
    ) {}

    public record BodyMetricRequest(
            LocalDate recordDate,
            @NotNull @DecimalMin("30.0") @DecimalMax("250.0") BigDecimal weightKg,
            BigDecimal waistCm,
            BigDecimal fastingGlucose,
            String moodNote
    ) {}

    public record BodyMetricView(
            Long id,
            Long userId,
            LocalDate recordDate,
            BigDecimal weightKg,
            BigDecimal waistCm,
            BigDecimal fastingGlucose,
            String moodNote,
            LocalDateTime createdAt,
            boolean extremeRiskFlag,
            List<String> medicalWarnings
    ) {}

    public record DietitianInterventionRequest(
            @NotNull Long userId,
            @NotNull Integer dailyCalorieTarget,
            @NotNull Integer dailyExerciseBurnTarget,
            @NotNull Integer carbRatio,
            @NotNull Integer proteinRatio,
            @NotNull Integer fatRatio,
            List<String> jointRestrictions,
            @NotBlank(message = "请填写干预说明") String reason
    ) {}
}

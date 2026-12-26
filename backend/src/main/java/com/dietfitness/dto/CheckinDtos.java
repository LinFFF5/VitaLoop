package com.dietfitness.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class CheckinDtos {

    public record DietCheckinRequest(
            LocalDate checkinDate,
            @NotBlank(message = "请选择餐次") String mealType,
            Long foodId,
            String foodName,
            @NotNull @Min(1) Integer portionG,
            BigDecimal customCalories,
            BigDecimal customCarbsG,
            BigDecimal customProteinG,
            BigDecimal customFatG,
            Integer satietyScore,
            Long fromPlanItemId
    ) {}

    public record ExerciseCheckinRequest(
            LocalDate checkinDate,
            Long exerciseId,
            String exerciseName,
            @NotNull @Min(1) Integer durationMin,
            BigDecimal customMet,
            String fatigueLevel,
            Integer rpeScore,
            String discomfortPart,
            Long fromPlanItemId
    ) {}

    public record DailyEnergyPoint(
            LocalDate date,
            double intakeCalories,
            double burnCalories,
            double netCalories,
            int targetDietCalories,
            int targetBurnCalories,
            Double weightKg
    ) {}

    public record WeeklySummaryView(
            double avgDailyIntake,
            double avgDailyBurn,
            double dietAdherencePercent,
            double exerciseAdherencePercent,
            long totalDietCheckins,
            long totalExerciseCheckins,
            List<DailyEnergyPoint> dailyPoints
    ) {}
}

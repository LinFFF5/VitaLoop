package com.dietfitness.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class PlanDtos {

    public record GeneratePlanRequest(
            LocalDate planDate,
            Boolean useDeepSeek,
            String customPreferenceNote
    ) {}

    public record DietPlanItemView(
            Long id,
            String mealType,
            Long foodId,
            String foodName,
            String category,
            String giLevel,
            Integer portionG,
            BigDecimal calories,
            BigDecimal carbsG,
            BigDecimal proteinG,
            BigDecimal fatG,
            BigDecimal recommendScore,
            String recommendReason,
            String feedbackStatus
    ) {}

    public record ExercisePlanItemView(
            Long id,
            Long exerciseId,
            String exerciseName,
            String category,
            String intensity,
            BigDecimal metValue,
            Boolean lowImpact,
            String timeSlot,
            Integer durationMin,
            BigDecimal estimatedCalories,
            String guideTips,
            String recommendReason,
            String feedbackStatus
    ) {}

    public record DietPlanSection(
            Long planId,
            Integer profileVersion,
            String sourceType,
            Integer targetCalories,
            Integer plannedCalories,
            String note,
            List<DietPlanItemView> items
    ) {}

    public record ExercisePlanSection(
            Long planId,
            Integer profileVersion,
            String sourceType,
            Integer targetBurnCalories,
            Integer plannedBurnCalories,
            Integer plannedDurationMin,
            String note,
            List<ExercisePlanItemView> items
    ) {}

    public record JointPlanView(
            LocalDate planDate,
            boolean deepSeekConfigured,
            DietPlanSection dietPlan,
            ExercisePlanSection exercisePlan,
            String generationProvider,
            String fallbackReason,
            List<String> appliedAllergens,
            List<String> appliedJointRestrictions,
            Integer llmEstimatedCalories,
            Integer verifiedCalories,
            Integer blockedInvalidCount
    ) {}

    public record ItemFeedbackRequest(
            String action
    ) {}
}

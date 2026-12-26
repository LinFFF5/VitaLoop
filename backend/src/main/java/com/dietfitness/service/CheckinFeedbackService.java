package com.dietfitness.service;

import com.dietfitness.common.BusinessException;
import com.dietfitness.dto.CheckinDtos.*;
import com.dietfitness.entity.*;
import com.dietfitness.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * 饮食打卡、运动打卡与近7天执行趋势统计服务
 */
@Service
public class CheckinFeedbackService {

    private final DietCheckinLogRepository dietCheckinRepo;
    private final ExerciseCheckinLogRepository exerciseCheckinRepo;
    private final FoodItemRepository foodRepo;
    private final ExerciseItemRepository exerciseRepo;
    private final DietPlanRepository dietPlanRepo;
    private final ExercisePlanRepository exercisePlanRepo;
    private final DietPlanItemRepository dietPlanItemRepo;
    private final ExercisePlanItemRepository exercisePlanItemRepo;
    private final UserFoodFeedbackRepository feedbackRepo;
    private final UserHealthProfileRepository profileRepo;
    private final BodyMetricLogRepository bodyMetricRepo;
    private final HealthProfileService healthProfileService;

    public CheckinFeedbackService(
            DietCheckinLogRepository dietCheckinRepo,
            ExerciseCheckinLogRepository exerciseCheckinRepo,
            FoodItemRepository foodRepo,
            ExerciseItemRepository exerciseRepo,
            DietPlanRepository dietPlanRepo,
            ExercisePlanRepository exercisePlanRepo,
            DietPlanItemRepository dietPlanItemRepo,
            ExercisePlanItemRepository exercisePlanItemRepo,
            UserFoodFeedbackRepository feedbackRepo,
            UserHealthProfileRepository profileRepo,
            BodyMetricLogRepository bodyMetricRepo,
            HealthProfileService healthProfileService
    ) {
        this.dietCheckinRepo = dietCheckinRepo;
        this.exerciseCheckinRepo = exerciseCheckinRepo;
        this.foodRepo = foodRepo;
        this.exerciseRepo = exerciseRepo;
        this.dietPlanRepo = dietPlanRepo;
        this.exercisePlanRepo = exercisePlanRepo;
        this.dietPlanItemRepo = dietPlanItemRepo;
        this.exercisePlanItemRepo = exercisePlanItemRepo;
        this.feedbackRepo = feedbackRepo;
        this.profileRepo = profileRepo;
        this.bodyMetricRepo = bodyMetricRepo;
        this.healthProfileService = healthProfileService;
    }

    public Map<String, Object> getDailyCheckins(Long userId, LocalDate date) {
        LocalDate d = date != null ? date : LocalDate.now();
        List<DietCheckinLog> dietLogs = dietCheckinRepo.findByUserIdAndCheckinDateOrderByCreatedAtAsc(userId, d);
        List<ExerciseCheckinLog> exLogs = exerciseCheckinRepo.findByUserIdAndCheckinDateOrderByCreatedAtAsc(userId, d);
        return Map.of(
                "date", d,
                "dietLogs", dietLogs,
                "exerciseLogs", exLogs
        );
    }

    @Transactional
    public DietCheckinLog recordDietCheckin(Long userId, DietCheckinRequest req) {
        LocalDate date = req.checkinDate() != null ? req.checkinDate() : LocalDate.now();
        DietCheckinLog log = new DietCheckinLog();
        log.setUserId(userId);
        log.setCheckinDate(date);
        log.setMealType(req.mealType().toUpperCase());
        log.setPortionG(req.portionG());
        log.setSatietyScore(req.satietyScore());
        log.setFromPlanItemId(req.fromPlanItemId());

        if (req.foodId() != null) {
            FoodItem f = foodRepo.findById(req.foodId())
                    .orElseThrow(() -> new BusinessException("食物不存在"));
            double ratio = req.portionG() / 100.0;
            log.setFoodId(f.getId());
            log.setFoodName(f.getName());
            log.setCalories(BigDecimal.valueOf(f.getCaloriesPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
            log.setCarbsG(BigDecimal.valueOf(f.getCarbsPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
            log.setProteinG(BigDecimal.valueOf(f.getProteinPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
            log.setFatG(BigDecimal.valueOf(f.getFatPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));

            // 正向反馈更新食物偏好权重
            UserFoodFeedback fb = feedbackRepo.findByUserIdAndFoodId(userId, f.getId()).orElseGet(() -> {
                UserFoodFeedback created = new UserFoodFeedback();
                created.setUserId(userId);
                created.setFoodId(f.getId());
                return created;
            });
            fb.setLikeCount(fb.getLikeCount() + 1);
            fb.setLastEatenDate(date);
            fb.setPreferenceScore(BigDecimal.valueOf(Math.min(3.0, fb.getPreferenceScore().doubleValue() + 0.15))
                    .setScale(2, RoundingMode.HALF_UP));
            feedbackRepo.save(fb);
        } else {
            if (req.foodName() == null || req.foodName().isBlank() || req.customCalories() == null) {
                throw new BusinessException("自定义食物请填写名称与热量");
            }
            log.setFoodName(req.foodName().trim());
            log.setCalories(req.customCalories());
            log.setCarbsG(req.customCarbsG() != null ? req.customCarbsG() : BigDecimal.ZERO);
            log.setProteinG(req.customProteinG() != null ? req.customProteinG() : BigDecimal.ZERO);
            log.setFatG(req.customFatG() != null ? req.customFatG() : BigDecimal.ZERO);
        }

        if (req.fromPlanItemId() != null) {
            DietPlanItem item = dietPlanItemRepo.findById(req.fromPlanItemId())
                    .orElseThrow(() -> new BusinessException(404, "关联饮食方案明细不存在"));
            DietPlan plan = dietPlanRepo.findById(item.getPlanId())
                    .orElseThrow(() -> new BusinessException(404, "关联饮食方案不存在"));
            if (!Objects.equals(plan.getUserId(), userId)) {
                throw new BusinessException(403, "无权打卡他人的饮食方案明细");
            }
            item.setFeedbackStatus("CHECKED_IN");
            dietPlanItemRepo.save(item);
        }

        return dietCheckinRepo.save(log);
    }

    @Transactional
    public ExerciseCheckinLog recordExerciseCheckin(Long userId, ExerciseCheckinRequest req) {
        LocalDate date = req.checkinDate() != null ? req.checkinDate() : LocalDate.now();
        UserHealthProfile profile = profileRepo.findByUserId(userId).orElse(null);
        BigDecimal weightKg = profile != null ? profile.getWeightKg() : BigDecimal.valueOf(65.0);

        ExerciseCheckinLog log = new ExerciseCheckinLog();
        log.setUserId(userId);
        log.setCheckinDate(date);
        log.setDurationMin(req.durationMin());
        log.setFatigueLevel(req.fatigueLevel() != null ? req.fatigueLevel().toUpperCase() : "MODERATE");
        log.setRpeScore(req.rpeScore() != null ? req.rpeScore() : 3);
        log.setDiscomfortPart(req.discomfortPart() != null && !req.discomfortPart().isBlank() ? req.discomfortPart().trim() : "无");
        log.setFromPlanItemId(req.fromPlanItemId());

        if (req.exerciseId() != null) {
            ExerciseItem ex = exerciseRepo.findById(req.exerciseId())
                    .orElseThrow(() -> new BusinessException("运动项目不存在"));
            log.setExerciseId(ex.getId());
            log.setExerciseName(ex.getName());
            log.setCaloriesBurned(PlanGenerationService.computeMetCalories(ex.getMetValue(), weightKg, req.durationMin()));
        } else {
            if (req.exerciseName() == null || req.exerciseName().isBlank()) {
                throw new BusinessException("自定义运动请填写运动名称");
            }
            BigDecimal met = req.customMet() != null ? req.customMet() : BigDecimal.valueOf(4.0);
            log.setExerciseName(req.exerciseName().trim());
            log.setCaloriesBurned(PlanGenerationService.computeMetCalories(met, weightKg, req.durationMin()));
        }

        if (req.fromPlanItemId() != null) {
            ExercisePlanItem item = exercisePlanItemRepo.findById(req.fromPlanItemId())
                    .orElseThrow(() -> new BusinessException(404, "关联运动方案明细不存在"));
            ExercisePlan plan = exercisePlanRepo.findById(item.getPlanId())
                    .orElseThrow(() -> new BusinessException(404, "关联运动方案不存在"));
            if (!Objects.equals(plan.getUserId(), userId)) {
                throw new BusinessException(403, "无权打卡他人的运动方案明细");
            }
            item.setFeedbackStatus("CHECKED_IN");
            exercisePlanItemRepo.save(item);
        }

        ExerciseCheckinLog saved = exerciseCheckinRepo.save(log);
        if (saved.getDiscomfortPart() != null && !saved.getDiscomfortPart().isBlank() && !"无".equals(saved.getDiscomfortPart())) {
            healthProfileService.appendJointRestrictionImmediate(userId, saved.getDiscomfortPart());
        }
        return saved;
    }

    public WeeklySummaryView getWeeklySummary(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);

        UserHealthProfile profile = profileRepo.findByUserId(userId).orElse(null);
        int targetDiet = profile != null ? profile.getDailyCalorieTarget() : 1800;
        int targetBurn = profile != null ? profile.getDailyExerciseBurnTarget() : 250;

        List<DietCheckinLog> dietLogs = dietCheckinRepo.findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(userId, start);
        List<ExerciseCheckinLog> exLogs = exerciseCheckinRepo.findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(userId, start);
        List<BodyMetricLog> metrics = bodyMetricRepo.findByUserIdAndRecordDateGreaterThanEqualOrderByRecordDateAsc(userId, start);

        Map<LocalDate, Double> intakeMap = new HashMap<>();
        for (DietCheckinLog d : dietLogs) {
            intakeMap.merge(d.getCheckinDate(), d.getCalories().doubleValue(), Double::sum);
        }
        Map<LocalDate, Double> burnMap = new HashMap<>();
        for (ExerciseCheckinLog e : exLogs) {
            burnMap.merge(e.getCheckinDate(), e.getCaloriesBurned().doubleValue(), Double::sum);
        }
        Map<LocalDate, Double> weightMap = new HashMap<>();
        for (BodyMetricLog m : metrics) {
            weightMap.put(m.getRecordDate(), m.getWeightKg().doubleValue());
        }

        List<DailyEnergyPoint> points = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            double intake = Math.round(intakeMap.getOrDefault(d, 0.0) * 10.0) / 10.0;
            double burn = Math.round(burnMap.getOrDefault(d, 0.0) * 10.0) / 10.0;
            double net = Math.round((intake - burn) * 10.0) / 10.0;
            points.add(new DailyEnergyPoint(d, intake, burn, net, targetDiet, targetBurn, weightMap.get(d)));
        }

        double avgIntake = intakeMap.isEmpty() ? 0 : intakeMap.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double avgBurn = burnMap.isEmpty() ? 0 : burnMap.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double dietAdherence = Math.round((intakeMap.size() / 7.0) * 1000.0) / 10.0;
        double exAdherence = Math.round((burnMap.size() / 7.0) * 1000.0) / 10.0;

        return new WeeklySummaryView(
                Math.round(avgIntake * 10.0) / 10.0,
                Math.round(avgBurn * 10.0) / 10.0,
                dietAdherence,
                exAdherence,
                dietLogs.size(),
                exLogs.size(),
                points
        );
    }
}

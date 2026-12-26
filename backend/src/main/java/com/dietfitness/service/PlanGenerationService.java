package com.dietfitness.service;

import com.dietfitness.common.BusinessException;
import com.dietfitness.common.JsonUtil;
import com.dietfitness.dto.PlanDtos.*;
import com.dietfitness.entity.*;
import com.dietfitness.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 个性化运动饮食联合方案生成服务（前置结构化检索 + DeepSeek 协同编排 + 本地规则回退 + 后置确定性二次校验）
 */
@Service
public class PlanGenerationService {

    private final UserHealthProfileRepository profileRepo;
    private final FoodItemRepository foodRepo;
    private final ExerciseItemRepository exerciseRepo;
    private final DietPlanRepository dietPlanRepo;
    private final DietPlanItemRepository dietPlanItemRepo;
    private final ExercisePlanRepository exercisePlanRepo;
    private final ExercisePlanItemRepository exercisePlanItemRepo;
    private final UserFoodFeedbackRepository feedbackRepo;
    private final ExerciseCheckinLogRepository exerciseCheckinRepo;
    private final AiGenerationLogRepository aiLogRepo;
    private final DeepSeekClient deepSeekClient;
    private final HealthProfileService healthProfileService;
    private final JsonUtil jsonUtil;

    public PlanGenerationService(
            UserHealthProfileRepository profileRepo,
            FoodItemRepository foodRepo,
            ExerciseItemRepository exerciseRepo,
            DietPlanRepository dietPlanRepo,
            DietPlanItemRepository dietPlanItemRepo,
            ExercisePlanRepository exercisePlanRepo,
            ExercisePlanItemRepository exercisePlanItemRepo,
            UserFoodFeedbackRepository feedbackRepo,
            ExerciseCheckinLogRepository exerciseCheckinRepo,
            AiGenerationLogRepository aiLogRepo,
            DeepSeekClient deepSeekClient,
            HealthProfileService healthProfileService,
            JsonUtil jsonUtil
    ) {
        this.profileRepo = profileRepo;
        this.foodRepo = foodRepo;
        this.exerciseRepo = exerciseRepo;
        this.dietPlanRepo = dietPlanRepo;
        this.dietPlanItemRepo = dietPlanItemRepo;
        this.exercisePlanRepo = exercisePlanRepo;
        this.exercisePlanItemRepo = exercisePlanItemRepo;
        this.feedbackRepo = feedbackRepo;
        this.exerciseCheckinRepo = exerciseCheckinRepo;
        this.aiLogRepo = aiLogRepo;
        this.deepSeekClient = deepSeekClient;
        this.healthProfileService = healthProfileService;
        this.jsonUtil = jsonUtil;
    }

    public JointPlanView getPlan(Long userId, LocalDate planDate) {
        LocalDate date = planDate != null ? planDate : LocalDate.now();
        DietPlan dietPlan = dietPlanRepo.findByUserIdAndPlanDate(userId, date).orElse(null);
        ExercisePlan exercisePlan = exercisePlanRepo.findByUserIdAndPlanDate(userId, date).orElse(null);
        UserHealthProfile profile = profileRepo.findByUserId(userId).orElse(null);
        AiGenerationLog latestLog = aiLogRepo.findTopByUserIdAndPlanDateOrderByCreatedAtDesc(userId, date).orElse(null);
        return buildJointView(date, dietPlan, exercisePlan, profile, latestLog);
    }

    @Transactional
    public JointPlanView generateJointPlan(Long userId, GeneratePlanRequest req) {
        LocalDate date = req != null && req.planDate() != null ? req.planDate() : LocalDate.now();
        boolean tryDeepSeek = req == null || req.useDeepSeek() == null || req.useDeepSeek();
        String customNote = req != null ? req.customPreferenceNote() : null;

        UserHealthProfile profile = profileRepo.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("请先填写并保存个人健康档案，再生成方案"));

        List<String> allergens = jsonUtil.readStringList(profile.getAllergensJson());
        List<String> joints = jsonUtil.readStringList(profile.getJointRestrictionsJson());
        Map<String, Double> tagWeights = jsonUtil.readDoubleMap(profile.getTagWeightsJson());
        Map<Long, UserFoodFeedback> feedbackMap = feedbackRepo.findByUserId(userId).stream()
                .collect(Collectors.toMap(UserFoodFeedback::getFoodId, Function.identity(), (a, b) -> a));

        List<FoodItem> safeFoods = foodRepo.findByEnabledOrderByIdAsc(1).stream()
                .filter(f -> Collections.disjoint(allergens, jsonUtil.readStringList(f.getAllergensJson())))
                .toList();
        List<ExerciseItem> safeExercises = exerciseRepo.findByEnabledOrderByIdAsc(1).stream()
                .filter(e -> Collections.disjoint(joints, jsonUtil.readStringList(e.getContraindicationsJson())))
                .toList();

        if (safeFoods.isEmpty() || safeExercises.isEmpty()) {
            throw new BusinessException("过滤禁忌条件后可用食物或运动项目不足，请联系管理员补充资源库");
        }

        // 排序候选集
        List<ScoredFood> scoredFoods = safeFoods.stream()
                .map(f -> new ScoredFood(f, scoreFood(f, profile, tagWeights, feedbackMap.get(f.getId()), date)))
                .sorted(Comparator.comparingDouble(ScoredFood::score).reversed())
                .toList();

        List<ScoredExercise> scoredExercises = safeExercises.stream()
                .map(e -> new ScoredExercise(e, scoreExercise(e, profile, joints)))
                .sorted(Comparator.comparingDouble(ScoredExercise::score).reversed())
                .toList();

        int validDays = healthProfileService.countValidCheckinDays(userId);
        boolean inColdStart = validDays < HealthProfileService.COLD_START_DAYS;

        String sourceType = "LOCAL_RULE";
        String provider = "LOCAL_FALLBACK";
        String modelName = null;
        int latencyMs = 0;
        boolean logSuccess = true;
        String fallbackReason = null;
        Integer llmEstimatedCalories = null;
        int blockedInvalidCount = 0;
        GeneratedDraft draft = null;

        if (inColdStart) {
            fallbackReason = String.format("处于5天冷启动观察期（有效打卡 %d/%d 天），采用本地基准方案",
                    validDays, HealthProfileService.COLD_START_DAYS);
        } else if (!tryDeepSeek) {
            fallbackReason = "用户主动选择本地规则引擎";
        } else if (!deepSeekClient.isConfigured()) {
            fallbackReason = "未配置 DEEPSEEK_API_KEY，自动切换至本地规则引擎";
        } else {
            DeepSeekAttempt attempt = tryGenerateWithDeepSeek(userId, date, profile, scoredFoods, scoredExercises, customNote);
            modelName = deepSeekClient.getModelName();
            latencyMs = attempt.latencyMs();
            llmEstimatedCalories = attempt.llmEstimatedCalories();
            blockedInvalidCount = attempt.blockedInvalidCount();
            if (attempt.draft() != null) {
                draft = attempt.draft();
                sourceType = "DEEPSEEK";
                provider = "DEEPSEEK";
                logSuccess = true;
                fallbackReason = null;
            } else {
                logSuccess = false;
                fallbackReason = attempt.errorReason();
            }
        }
        if (draft == null) {
            draft = generateLocalFallback(profile, scoredFoods, scoredExercises);
        }

        // 持久化 DietPlan + DietPlanItem
        DietPlan dietPlan = dietPlanRepo.findByUserIdAndPlanDate(userId, date).orElseGet(DietPlan::new);
        boolean existedDiet = dietPlan.getId() != null;
        dietPlan.setUserId(userId);
        dietPlan.setPlanDate(date);
        dietPlan.setProfileVersion(profile.getVersion());
        dietPlan.setSourceType(sourceType);
        dietPlan.setTargetCalories(profile.getDailyCalorieTarget());
        dietPlan.setPlannedCalories(draft.totalDietCalories());
        dietPlan.setDietitianNote(draft.dietNote());
        dietPlan = dietPlanRepo.save(dietPlan);
        if (existedDiet) {
            dietPlanItemRepo.deleteByPlanId(dietPlan.getId());
        }
        for (DietPlanItem item : draft.dietItems()) {
            item.setPlanId(dietPlan.getId());
            dietPlanItemRepo.save(item);
            markFoodRecommended(userId, item.getFoodId(), date);
        }

        // 持久化 ExercisePlan + ExercisePlanItem
        ExercisePlan exPlan = exercisePlanRepo.findByUserIdAndPlanDate(userId, date).orElseGet(ExercisePlan::new);
        boolean existedEx = exPlan.getId() != null;
        exPlan.setUserId(userId);
        exPlan.setPlanDate(date);
        exPlan.setProfileVersion(profile.getVersion());
        exPlan.setSourceType(sourceType);
        exPlan.setTargetBurnCalories(profile.getDailyExerciseBurnTarget());
        exPlan.setPlannedBurnCalories(draft.totalBurnCalories());
        exPlan.setPlannedDurationMin(draft.totalExerciseMin());
        exPlan.setPlanNote(draft.exerciseNote());
        exPlan = exercisePlanRepo.save(exPlan);
        if (existedEx) {
            exercisePlanItemRepo.deleteByPlanId(exPlan.getId());
        }
        for (ExercisePlanItem item : draft.exerciseItems()) {
            item.setPlanId(exPlan.getId());
            exercisePlanItemRepo.save(item);
        }

        AiGenerationLog savedLog = logAi(
                userId, date, provider, modelName, latencyMs, logSuccess, fallbackReason,
                profile, llmEstimatedCalories, draft.totalDietCalories(), blockedInvalidCount
        );
        return buildJointView(date, dietPlan, exPlan, profile, savedLog);
    }

    @Transactional
    public JointPlanView feedbackDietItem(Long userId, Long itemId, String actionRaw) {
        DietPlanItem item = dietPlanItemRepo.findById(itemId)
                .orElseThrow(() -> new BusinessException("推荐饮食条目不存在"));
        DietPlan plan = dietPlanRepo.findById(item.getPlanId())
                .orElseThrow(() -> new BusinessException("饮食方案不存在"));
        if (!plan.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作他人方案");
        }

        String action = actionRaw != null ? actionRaw.toUpperCase() : "LIKED";
        UserFoodFeedback fb = feedbackRepo.findByUserIdAndFoodId(userId, item.getFoodId()).orElseGet(() -> {
            UserFoodFeedback created = new UserFoodFeedback();
            created.setUserId(userId);
            created.setFoodId(item.getFoodId());
            return created;
        });

        double curScore = fb.getPreferenceScore().doubleValue();
        switch (action) {
            case "LIKED" -> {
                fb.setLikeCount(fb.getLikeCount() + 1);
                fb.setPreferenceScore(BigDecimal.valueOf(Math.min(3.0, curScore + 0.30)).setScale(2, RoundingMode.HALF_UP));
                item.setFeedbackStatus("LIKED");
                dietPlanItemRepo.save(item);
                feedbackRepo.save(fb);
            }
            case "DISLIKED" -> {
                fb.setSkipCount(fb.getSkipCount() + 1);
                fb.setPreferenceScore(BigDecimal.valueOf(Math.max(-3.0, curScore - 0.60)).setScale(2, RoundingMode.HALF_UP));
                item.setFeedbackStatus("DISLIKED");
                dietPlanItemRepo.save(item);
                feedbackRepo.save(fb);
            }
            case "REPLACED" -> {
                fb.setSkipCount(fb.getSkipCount() + 1);
                fb.setPreferenceScore(BigDecimal.valueOf(Math.max(-3.0, curScore - 0.20)).setScale(2, RoundingMode.HALF_UP));
                feedbackRepo.save(fb);
                replaceSingleDietItem(userId, plan, item);
            }
            case "DISLIKE_AND_REPLACE" -> {
                fb.setSkipCount(fb.getSkipCount() + 1);
                fb.setPreferenceScore(BigDecimal.valueOf(Math.max(-3.0, curScore - 0.60)).setScale(2, RoundingMode.HALF_UP));
                feedbackRepo.save(fb);
                replaceSingleDietItem(userId, plan, item);
            }
            default -> throw new BusinessException("不支持的反馈类型: " + action);
        }
        return getPlan(userId, plan.getPlanDate());
    }

    @Transactional
    public JointPlanView replaceExerciseItem(Long userId, Long itemId) {
        ExercisePlanItem item = exercisePlanItemRepo.findById(itemId)
                .orElseThrow(() -> new BusinessException("运动条目不存在"));
        ExercisePlan plan = exercisePlanRepo.findById(item.getPlanId())
                .orElseThrow(() -> new BusinessException("运动方案不存在"));
        if (!plan.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作他人方案");
        }

        UserHealthProfile profile = profileRepo.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("请先建立健康画像"));
        List<String> joints = jsonUtil.readStringList(profile.getJointRestrictionsJson());
        Set<Long> usedIds = exercisePlanItemRepo.findByPlanIdOrderByIdAsc(plan.getId()).stream()
                .map(ExercisePlanItem::getExerciseId)
                .collect(Collectors.toSet());

        List<ExerciseItem> candidates = exerciseRepo.findByEnabledOrderByIdAsc(1).stream()
                .filter(e -> !usedIds.contains(e.getId()))
                .filter(e -> Collections.disjoint(joints, jsonUtil.readStringList(e.getContraindicationsJson())))
                .sorted(Comparator.comparingInt((ExerciseItem e) -> Integer.valueOf(1).equals(e.getLowImpact()) ? 0 : 1))
                .toList();

        if (candidates.isEmpty()) {
            throw new BusinessException("暂无更多可替换的安全运动项目");
        }
        ExerciseItem alt = candidates.get(0);
        double origBurn = item.getEstimatedCalories() != null ? item.getEstimatedCalories().doubleValue() : 0.0;
        double burnPerMin = alt.getMetValue().doubleValue() * profile.getWeightKg().doubleValue() / 60.0;
        int duration;
        if (origBurn > 0 && burnPerMin > 0.1) {
            duration = roundDurationMin(origBurn / burnPerMin);
        } else {
            duration = roundDurationMin(alt.getDefaultDurationMin());
        }
        BigDecimal estCal = computeMetCalories(alt.getMetValue(), profile.getWeightKg(), duration);

        item.setExerciseId(alt.getId());
        item.setDurationMin(duration);
        item.setEstimatedCalories(estCal);
        item.setRecommendReason("已为你替换为低冲击替代运动，兼顾燃脂与安全");
        item.setFeedbackStatus("NONE");
        exercisePlanItemRepo.save(item);

        List<ExercisePlanItem> all = exercisePlanItemRepo.findByPlanIdOrderByIdAsc(plan.getId());
        int totalBurn = (int) Math.round(all.stream().mapToDouble(i -> i.getEstimatedCalories().doubleValue()).sum());
        plan.setPlannedBurnCalories(totalBurn);
        plan.setPlannedDurationMin(all.stream().mapToInt(ExercisePlanItem::getDurationMin).sum());
        plan.setPlanNote(String.format("按 MET 公式匹配约 %dkcal 消耗，已避开不适禁忌部位。", totalBurn));
        exercisePlanRepo.save(plan);

        return getPlan(userId, plan.getPlanDate());
    }

    private void replaceSingleDietItem(Long userId, DietPlan plan, DietPlanItem item) {
        UserHealthProfile profile = profileRepo.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("请先完善健康档案"));
        List<String> allergens = jsonUtil.readStringList(profile.getAllergensJson());
        Map<String, Double> tagWeights = jsonUtil.readDoubleMap(profile.getTagWeightsJson());
        Map<Long, UserFoodFeedback> fbMap = feedbackRepo.findByUserId(userId).stream()
                .collect(Collectors.toMap(UserFoodFeedback::getFoodId, Function.identity(), (a, b) -> a));

        List<DietPlanItem> planItems = dietPlanItemRepo.findByPlanIdOrderByIdAsc(plan.getId());
        Set<Long> existingFoodIds = planItems.stream()
                .map(DietPlanItem::getFoodId)
                .collect(Collectors.toSet());

        Set<Long> otherMealFoodIds = planItems.stream()
                .filter(i -> !i.getId().equals(item.getId()) && item.getMealType().equals(i.getMealType()))
                .map(DietPlanItem::getFoodId)
                .collect(Collectors.toSet());
        boolean mealHasOtherStaple = !otherMealFoodIds.isEmpty() && foodRepo.findAllById(otherMealFoodIds).stream()
                .anyMatch(f -> "主食".equals(f.getCategory()));

        List<ScoredFood> allCandidates = foodRepo.findByEnabledOrderByIdAsc(1).stream()
                .filter(f -> !existingFoodIds.contains(f.getId()))
                .filter(f -> f.getMealTypes() != null && f.getMealTypes().contains(item.getMealType()))
                .filter(f -> Collections.disjoint(allergens, jsonUtil.readStringList(f.getAllergensJson())))
                .map(f -> new ScoredFood(f, scoreFood(f, profile, tagWeights, fbMap.get(f.getId()), plan.getPlanDate())))
                .sorted(Comparator.comparingDouble(ScoredFood::score).reversed())
                .toList();

        List<ScoredFood> candidates = allCandidates;
        if (mealHasOtherStaple) {
            List<ScoredFood> nonStapleCandidates = allCandidates.stream()
                    .filter(sf -> !"主食".equals(sf.food().getCategory()))
                    .toList();
            if (!nonStapleCandidates.isEmpty()) {
                candidates = nonStapleCandidates;
            }
        }

        if (candidates.isEmpty()) {
            throw new BusinessException("该餐次暂无更多可替换的合规菜品");
        }
        double origCal = item.getCalories() != null ? item.getCalories().doubleValue() : 0.0;
        FoodItem alt = candidates.get(0).food();
        double calPer100g = alt.getCaloriesPer100g() != null ? alt.getCaloriesPer100g().doubleValue() : 0.0;
        int portion;
        if (origCal > 0 && calPer100g > 5.0) {
            double raw = origCal / (calPer100g / 100.0);
            portion = Math.max(30, Math.min(400, (int) Math.round(raw / 5.0) * 5));
        } else {
            portion = alt.getDefaultPortionG();
        }
        fillDietItemNutrition(item, alt, portion, candidates.get(0).score(), "用户换一换动态重排推荐");
        item.setFeedbackStatus("NONE");
        dietPlanItemRepo.save(item);

        List<DietPlanItem> all = dietPlanItemRepo.findByPlanIdOrderByIdAsc(plan.getId());
        plan.setPlannedCalories((int) Math.round(all.stream().mapToDouble(i -> i.getCalories().doubleValue()).sum()));
        dietPlanRepo.save(plan);
    }

    private DeepSeekAttempt tryGenerateWithDeepSeek(
            Long userId,
            LocalDate date,
            UserHealthProfile profile,
            List<ScoredFood> scoredFoods,
            List<ScoredExercise> scoredExercises,
            String customNote
    ) {
        List<ScoredFood> topFoods = scoredFoods.stream().limit(30).toList();
        List<ScoredExercise> topEx = scoredExercises.stream().limit(15).toList();
        Map<Long, FoodItem> foodById = topFoods.stream().collect(Collectors.toMap(sf -> sf.food().getId(), ScoredFood::food));
        Map<Long, ExerciseItem> exById = topEx.stream().collect(Collectors.toMap(se -> se.exercise().getId(), ScoredExercise::exercise));

        List<ExerciseCheckinLog> recentEx = exerciseCheckinRepo
                .findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(userId, date.minusDays(6));

        String systemPrompt = """
                你是一名专业的运动营养协同规划专家。请严格从给定的候选食物ID与候选运动ID中挑选组合，生成每日运动饮食协同方案，并以纯 JSON 返回：
                {
                  "dietNote": "不超过120字的饮食与运动协同说明",
                  "exerciseNote": "不超过120字的运动安排说明",
                  "estimatedTotalCalories": 1800,
                  "meals": [
                    {"mealType": "BREAKFAST|LUNCH|DINNER|SNACK", "foodId": 1, "portionG": 150, "reason": "简短理由"}
                  ],
                  "exercises": [
                    {"exerciseId": 2, "timeSlot": "MORNING|AFTERNOON|EVENING", "durationMin": 30, "reason": "简短理由"}
                  ]
                }
                要求：estimatedTotalCalories 为你自估的全天饮食总热量(kcal，整数)；早中晚餐每餐2~3道菜品+加餐1道；每餐最多包含1道主食类食物；运动安排1~2项，总预计消耗接近目标消耗。绝对不能使用候选列表之外的ID。
                """;

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append(String.format(
                "用户画像(v%d): 目标=%s, 体能=%s, 体重=%.1fkg, 饮食目标=%dkcal(碳水%d%%/蛋白%d%%/脂%d%%), 建议运动消耗=%dkcal。\n",
                profile.getVersion(), profile.getGoalType(), profile.getFitnessLevel(), profile.getWeightKg(),
                profile.getDailyCalorieTarget(), profile.getCarbRatio(), profile.getProteinRatio(), profile.getFatRatio(),
                profile.getDailyExerciseBurnTarget()
        ));
        if (!recentEx.isEmpty()) {
            String exSummary = recentEx.stream()
                    .map(e -> e.getExerciseName() + "(" + e.getDurationMin() + "min,体感" + e.getFatigueLevel() + ")")
                    .collect(Collectors.joining(", "));
            userPrompt.append("近7天运动反馈: ").append(exSummary).append("\n");
        }
        if (customNote != null && !customNote.isBlank()) {
            userPrompt.append("用户本次额外偏好: ").append(customNote).append("\n");
        }
        userPrompt.append("候选食物(id|名称|餐次|每100g热量|默认克重|GI):\n");
        for (ScoredFood sf : topFoods) {
            FoodItem f = sf.food();
            userPrompt.append(String.format("- %d|%s|%s|%.0fkcal|%dg|%s\n",
                    f.getId(), f.getName(), f.getMealTypes(), f.getCaloriesPer100g(), f.getDefaultPortionG(), f.getGiLevel()));
        }
        userPrompt.append("候选运动(id|名称|类型|MET|默认分钟|低冲击):\n");
        for (ScoredExercise se : topEx) {
            ExerciseItem e = se.exercise();
            userPrompt.append(String.format("- %d|%s|%s|%.1f|%dmin|lowImpact=%d\n",
                    e.getId(), e.getName(), e.getCategory(), e.getMetValue(), e.getDefaultDurationMin(), e.getLowImpact()));
        }

        DeepSeekClient.DeepSeekResult res = deepSeekClient.generateJsonPlan(systemPrompt, userPrompt.toString());
        if (!res.success()) {
            return new DeepSeekAttempt(null, null, 0, (int) res.latencyMs(), res.errorReason());
        }

        Integer llmEstimatedCalories = null;
        int blockedInvalidCount = 0;
        try {
            JsonNode root = jsonUtil.mapper().readTree(res.jsonContent());
            llmEstimatedCalories = parseOptionalInt(root.get("estimatedTotalCalories"));

            List<DietPlanItem> dietItems = new ArrayList<>();
            for (JsonNode n : root.path("meals")) {
                long fid = n.path("foodId").asLong(-1);
                FoodItem f = foodById.get(fid);
                if (f == null) {
                    blockedInvalidCount++;
                    continue;
                }
                int portion = Math.max(20, Math.min(500, n.path("portionG").asInt(f.getDefaultPortionG())));
                String mealType = normalizeMealType(n.path("mealType").asText("LUNCH"));
                DietPlanItem item = new DietPlanItem();
                item.setMealType(mealType);
                fillDietItemNutrition(item, f, portion, 0.90, n.path("reason").asText("DeepSeek 协同推荐"));
                dietItems.add(item);
            }

            List<ExercisePlanItem> exItems = new ArrayList<>();
            for (JsonNode n : root.path("exercises")) {
                long eid = n.path("exerciseId").asLong(-1);
                ExerciseItem e = exById.get(eid);
                if (e == null) {
                    blockedInvalidCount++;
                    continue;
                }
                int dur = Math.max(10, Math.min(90, n.path("durationMin").asInt(e.getDefaultDurationMin())));
                ExercisePlanItem item = new ExercisePlanItem();
                item.setExerciseId(e.getId());
                item.setTimeSlot(normalizeTimeSlot(n.path("timeSlot").asText("EVENING")));
                item.setDurationMin(dur);
                item.setEstimatedCalories(computeMetCalories(e.getMetValue(), profile.getWeightKg(), dur));
                item.setRecommendReason(n.path("reason").asText("DeepSeek 匹配运动处方"));
                exItems.add(item);
            }

            if (dietItems.size() < 4 || exItems.isEmpty()) {
                return new DeepSeekAttempt(
                        null, llmEstimatedCalories, blockedInvalidCount, (int) res.latencyMs(),
                        "DeepSeek 返回条目后置校验不足，自动切换至本地规则引擎"
                );
            }

            Map<Long, FoodItem> allSafeFoodMap = scoredFoods.stream()
                    .collect(Collectors.toMap(sf -> sf.food().getId(), ScoredFood::food, (a, b) -> a));
            Map<Long, ExerciseItem> allSafeExMap = scoredExercises.stream()
                    .collect(Collectors.toMap(se -> se.exercise().getId(), ScoredExercise::exercise, (a, b) -> a));

            deduplicateMealStaples(dietItems, allSafeFoodMap, scoredFoods);
            adjustDietCaloriesToTarget(dietItems, profile, scoredFoods, allSafeFoodMap);
            adjustExerciseDurationsToTarget(exItems, profile, allSafeExMap);

            String dNote = root.path("dietNote").asText("DeepSeek 基于当前健康画像与执行反馈协同生成。");
            String eNote = root.path("exerciseNote").asText("DeepSeek 根据体能基础与关节保护约束生成运动方案。");
            return new DeepSeekAttempt(
                    buildDraft(dietItems, exItems, dNote, eNote),
                    llmEstimatedCalories,
                    blockedInvalidCount,
                    (int) res.latencyMs(),
                    null
            );
        } catch (Exception ex) {
            return new DeepSeekAttempt(
                    null, llmEstimatedCalories, blockedInvalidCount, (int) res.latencyMs(),
                    "DeepSeek JSON 解析失败: " + ex.getMessage()
            );
        }
    }

    private Integer parseOptionalInt(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.asInt();
        }
        if (node.isTextual()) {
            try {
                return (int) Math.round(Double.parseDouble(node.asText().trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private GeneratedDraft generateLocalFallback(
            UserHealthProfile profile,
            List<ScoredFood> scoredFoods,
            List<ScoredExercise> scoredExercises
    ) {
        List<DietPlanItem> dietItems = new ArrayList<>();
        Set<Long> chosenFoodIds = new HashSet<>();

        pickMealFoods("BREAKFAST", 2, scoredFoods, chosenFoodIds, dietItems, 1.0);
        pickMealFoods("LUNCH", 3, scoredFoods, chosenFoodIds, dietItems, 1.15);
        pickMealFoods("DINNER", 3, scoredFoods, chosenFoodIds, dietItems, 1.0);
        pickMealFoods("SNACK", 1, scoredFoods, chosenFoodIds, dietItems, 1.0);

        Map<Long, FoodItem> foodMap = scoredFoods.stream()
                .collect(Collectors.toMap(sf -> sf.food().getId(), ScoredFood::food, (a, b) -> a));
        Map<Long, ExerciseItem> exMap = scoredExercises.stream()
                .collect(Collectors.toMap(se -> se.exercise().getId(), ScoredExercise::exercise, (a, b) -> a));

        deduplicateMealStaples(dietItems, foodMap, scoredFoods);
        adjustDietCaloriesToTarget(dietItems, profile, scoredFoods, foodMap);

        List<ExercisePlanItem> exItems = new ArrayList<>();
        int targetBurn = profile.getDailyExerciseBurnTarget();
        double accumulated = 0.0;

        for (ScoredExercise se : scoredExercises) {
            if (exItems.size() >= 1 && accumulated >= targetBurn * 0.85) break;
            ExerciseItem e = se.exercise();
            int dur = roundDurationMin(e.getDefaultDurationMin());
            BigDecimal cal = computeMetCalories(e.getMetValue(), profile.getWeightKg(), dur);
            ExercisePlanItem item = new ExercisePlanItem();
            item.setExerciseId(e.getId());
            item.setTimeSlot("FLEXIBILITY".equals(e.getCategory()) ? "EVENING" : "AFTERNOON");
            item.setDurationMin(dur);
            item.setEstimatedCalories(cal);
            item.setRecommendReason(buildExerciseReason(e, profile));
            exItems.add(item);
            accumulated += cal.doubleValue();
            if (exItems.size() >= 3) break;
        }

        adjustExerciseDurationsToTarget(exItems, profile, exMap);

        String dNote = String.format("本地规则引擎基于画像 v%d（%s）生成，已严格过滤过敏原并按历史偏好排序。",
                profile.getVersion(), goalLabel(profile.getGoalType()));
        GeneratedDraft draft = buildDraft(dietItems, exItems, dNote, "");
        String eNote = String.format("按 MET 公式匹配约 %dkcal 消耗，已避开不适禁忌部位。", draft.totalBurnCalories());
        return new GeneratedDraft(
                draft.dietItems(), draft.exerciseItems(), draft.totalDietCalories(),
                draft.totalBurnCalories(), draft.totalExerciseMin(), draft.dietNote(), eNote
        );
    }

    private void pickMealFoods(
            String mealType,
            int count,
            List<ScoredFood> scoredFoods,
            Set<Long> chosenIds,
            List<DietPlanItem> out,
            double portionScale
    ) {
        List<Set<String>> slotQuotas = mealCategoryQuotas(mealType);
        int added = 0;
        boolean hasStaple = false;

        // 1) 优先按餐次分类配额选菜（保证主食 + 优质蛋白/主菜 + 蔬果的均衡结构）
        for (Set<String> allowedCategories : slotQuotas) {
            if (added >= count) break;
            ScoredFood picked = findBestFoodForMeal(mealType, scoredFoods, chosenIds, allowedCategories, hasStaple);
            if (picked != null) {
                addPickedDietItem(mealType, picked, portionScale, chosenIds, out);
                if ("主食".equals(picked.food().getCategory())) {
                    hasStaple = true;
                }
                added++;
            }
        }

        // 2) 若因忌口/过敏原过滤导致某分类无候选，按打分补足剩余槽位（仍严守同餐次最多1道主食）
        while (added < count) {
            ScoredFood picked = findBestFoodForMeal(mealType, scoredFoods, chosenIds, null, hasStaple);
            if (picked == null) break;
            addPickedDietItem(mealType, picked, portionScale, chosenIds, out);
            if ("主食".equals(picked.food().getCategory())) {
                hasStaple = true;
            }
            added++;
        }
    }

    private List<Set<String>> mealCategoryQuotas(String mealType) {
        return switch (mealType) {
            case "BREAKFAST" -> List.of(
                    Set.of("主食"),
                    Set.of("肉蛋奶", "豆制品坚果")
            );
            case "LUNCH", "DINNER" -> List.of(
                    Set.of("主食"),
                    Set.of("肉蛋奶", "复合菜肴", "豆制品坚果"),
                    Set.of("蔬菜水果")
            );
            case "SNACK" -> List.of(
                    Set.of("蔬菜水果", "肉蛋奶", "豆制品坚果")
            );
            default -> List.of();
        };
    }

    private ScoredFood findBestFoodForMeal(
            String mealType,
            List<ScoredFood> scoredFoods,
            Set<Long> chosenIds,
            Set<String> allowedCategories,
            boolean hasStaple
    ) {
        for (ScoredFood sf : scoredFoods) {
            FoodItem f = sf.food();
            if (chosenIds.contains(f.getId())) continue;
            if (f.getMealTypes() == null || !f.getMealTypes().contains(mealType)) continue;
            boolean isStaple = "主食".equals(f.getCategory());
            if (isStaple && hasStaple) continue;
            if (allowedCategories != null && !allowedCategories.contains(f.getCategory())) continue;
            return sf;
        }
        return null;
    }

    private void addPickedDietItem(
            String mealType,
            ScoredFood sf,
            double portionScale,
            Set<Long> chosenIds,
            List<DietPlanItem> out
    ) {
        FoodItem f = sf.food();
        int portion = roundPortionG(f.getDefaultPortionG() * portionScale);
        DietPlanItem item = new DietPlanItem();
        item.setMealType(mealType);
        fillDietItemNutrition(item, f, portion, sf.score(), "匹配健康目标标签与个人偏好");
        out.add(item);
        chosenIds.add(f.getId());
    }

    private void deduplicateMealStaples(
            List<DietPlanItem> dietItems,
            Map<Long, FoodItem> foodMap,
            List<ScoredFood> scoredFoods
    ) {
        Set<Long> usedIds = dietItems.stream()
                .map(DietPlanItem::getFoodId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<String> stapleMeals = new HashSet<>();
        List<DietPlanItem> toRemove = new ArrayList<>();

        for (DietPlanItem item : dietItems) {
            FoodItem f = foodMap.get(item.getFoodId());
            if (f == null || !"主食".equals(f.getCategory())) continue;
            String mealType = item.getMealType();
            if (stapleMeals.add(mealType)) {
                continue;
            }
            // 同餐次出现多余主食，优先替换为未使用的非主食合规菜品
            ScoredFood replacement = scoredFoods.stream()
                    .filter(sf -> !usedIds.contains(sf.food().getId()))
                    .filter(sf -> !"主食".equals(sf.food().getCategory()))
                    .filter(sf -> sf.food().getMealTypes() != null && sf.food().getMealTypes().contains(mealType))
                    .findFirst()
                    .orElse(null);
            if (replacement != null) {
                FoodItem alt = replacement.food();
                int portion = roundPortionG(alt.getDefaultPortionG());
                fillDietItemNutrition(item, alt, portion, replacement.score(), "同餐主食去重替换为均衡配菜");
                usedIds.add(alt.getId());
            } else {
                toRemove.add(item);
            }
        }
        if (!toRemove.isEmpty()) {
            dietItems.removeAll(toRemove);
        }
    }

    private void adjustDietCaloriesToTarget(
            List<DietPlanItem> dietItems,
            UserHealthProfile profile,
            List<ScoredFood> scoredFoods,
            Map<Long, FoodItem> foodMap
    ) {
        if (dietItems.isEmpty() || profile.getDailyCalorieTarget() == null || profile.getDailyCalorieTarget() <= 0) {
            return;
        }
        int target = profile.getDailyCalorieTarget();
        int bmr = profile.getBmr() != null ? profile.getBmr() : 0;
        int minCal = Math.max(bmr, (int) Math.round(target * 0.90));
        int maxCal = Math.max(minCal, (int) Math.round(target * 1.05));

        double cur = sumDietCalories(dietItems);
        for (int round = 0; round < 4 && (cur < minCal || cur > maxCal); round++) {
            double goal = cur < minCal ? Math.max(target, minCal) : Math.min(target, maxCal);
            double baseRatio = goal / Math.max(1.0, cur);
            double lightWeight = round < 2 ? 0.35 : 0.55;
            boolean changed = false;

            for (DietPlanItem item : dietItems) {
                FoodItem f = foodMap.get(item.getFoodId());
                if (f == null) continue;
                double weight = isLightScalableFood(f) ? lightWeight : 1.0;
                double itemRatio = 1.0 + (baseRatio - 1.0) * weight;
                int newPortion = roundPortionG(item.getPortionG() * itemRatio);
                if (newPortion != item.getPortionG()) {
                    fillDietItemNutrition(item, f, newPortion,
                            item.getRecommendScore() != null ? item.getRecommendScore().doubleValue() : 0.8,
                            item.getRecommendReason());
                    changed = true;
                }
            }
            cur = sumDietCalories(dietItems);
            if (!changed) break;
        }

        // 若放大后仍缺口大于 150 kcal 或低于最低热量下界，自动补 1 道合规加餐
        if ((target - cur) > 150.0 || cur < minCal) {
            Set<Long> usedIds = dietItems.stream().map(DietPlanItem::getFoodId).collect(Collectors.toSet());
            ScoredFood snackPick = scoredFoods.stream()
                    .filter(sf -> !usedIds.contains(sf.food().getId()))
                    .filter(sf -> sf.food().getCaloriesPer100g() != null && sf.food().getCaloriesPer100g().doubleValue() >= 40.0)
                    .sorted(Comparator.comparingInt((ScoredFood sf) -> snackPriority(sf.food()))
                            .thenComparing(Comparator.comparingDouble(ScoredFood::score).reversed()))
                    .findFirst()
                    .orElse(null);

            if (snackPick != null && snackPriority(snackPick.food()) <= 2) {
                FoodItem sf = snackPick.food();
                double gap = Math.max(target - cur, minCal - cur);
                double maxAdd = Math.max(0.0, maxCal - cur);
                double desiredCal = Math.min(gap, maxAdd);
                if (desiredCal >= 40.0) {
                    double calPer100g = sf.getCaloriesPer100g().doubleValue();
                    int rawPortion = (int) Math.round((desiredCal / (calPer100g / 100.0)) / 5.0) * 5;
                    int portion = Math.max(20, Math.min(300, rawPortion));
                    double addedCal = calPer100g * (portion / 100.0);
                    while (portion > 20 && cur + addedCal > maxCal) {
                        portion -= 5;
                        addedCal = calPer100g * (portion / 100.0);
                    }
                    if (cur + addedCal <= maxCal || cur < minCal) {
                        DietPlanItem extra = new DietPlanItem();
                        extra.setMealType("SNACK");
                        fillDietItemNutrition(extra, sf, portion, snackPick.score(), "能量缺口自动补足合规加餐");
                        dietItems.add(extra);
                    }
                }
            }
        }
    }

    private boolean isLightScalableFood(FoodItem f) {
        String cat = f.getCategory();
        return "蔬菜水果".equals(cat) || "饮品汤品".equals(cat);
    }

    private int snackPriority(FoodItem f) {
        boolean isSnackMeal = f.getMealTypes() != null && f.getMealTypes().contains("SNACK");
        boolean isSnackCat = "豆制品坚果".equals(f.getCategory())
                || "肉蛋奶".equals(f.getCategory())
                || "蔬菜水果".equals(f.getCategory());
        if (isSnackMeal && isSnackCat) return 0;
        if (isSnackMeal) return 1;
        if (isSnackCat) return 2;
        return 3;
    }

    private int roundPortionG(double raw) {
        double clamped = Math.max(20.0, Math.min(500.0, raw));
        int step = clamped >= 100.0 ? 10 : 5;
        int rounded = (int) Math.round(clamped / step) * step;
        return Math.max(20, Math.min(500, rounded));
    }

    private double sumDietCalories(List<DietPlanItem> items) {
        return items.stream()
                .mapToDouble(i -> i.getCalories() != null ? i.getCalories().doubleValue() : 0.0)
                .sum();
    }

    private void adjustExerciseDurationsToTarget(
            List<ExercisePlanItem> exItems,
            UserHealthProfile profile,
            Map<Long, ExerciseItem> exMap
    ) {
        if (exItems.isEmpty() || profile.getDailyExerciseBurnTarget() == null || profile.getDailyExerciseBurnTarget() <= 0) {
            return;
        }
        int targetBurn = profile.getDailyExerciseBurnTarget();
        double minBurn = targetBurn * 0.85;
        double maxBurn = targetBurn * 1.15;

        double curBurn = sumExerciseCalories(exItems);
        if (curBurn < minBurn || curBurn > maxBurn) {
            double ratio = targetBurn / Math.max(1.0, curBurn);
            for (ExercisePlanItem item : exItems) {
                ExerciseItem e = exMap.get(item.getExerciseId());
                if (e == null) continue;
                int newDur = roundDurationMin(item.getDurationMin() * ratio);
                item.setDurationMin(newDur);
                item.setEstimatedCalories(computeMetCalories(e.getMetValue(), profile.getWeightKg(), newDur));
            }
        }

        // 精细 5 分钟步长调整（必要时裁剪多余项目）
        for (int iter = 0; iter < 12; iter++) {
            curBurn = sumExerciseCalories(exItems);
            if (curBurn >= minBurn && curBurn <= maxBurn) break;

            if (curBurn > maxBurn) {
                ExercisePlanItem longest = exItems.stream()
                        .filter(i -> i.getDurationMin() > 15)
                        .max(Comparator.comparingInt(ExercisePlanItem::getDurationMin))
                        .orElse(null);
                if (longest != null) {
                    ExerciseItem e = exMap.get(longest.getExerciseId());
                    int newDur = Math.max(15, longest.getDurationMin() - 5);
                    longest.setDurationMin(newDur);
                    if (e != null) {
                        longest.setEstimatedCalories(computeMetCalories(e.getMetValue(), profile.getWeightKg(), newDur));
                    }
                } else if (exItems.size() > 1) {
                    ExercisePlanItem last = exItems.get(exItems.size() - 1);
                    double withoutLast = curBurn - last.getEstimatedCalories().doubleValue();
                    if (Math.abs(withoutLast - targetBurn) < Math.abs(curBurn - targetBurn)) {
                        exItems.remove(exItems.size() - 1);
                        double newCur = sumExerciseCalories(exItems);
                        double ratio = targetBurn / Math.max(1.0, newCur);
                        for (ExercisePlanItem item : exItems) {
                            ExerciseItem e = exMap.get(item.getExerciseId());
                            if (e == null) continue;
                            int newDur = roundDurationMin(item.getDurationMin() * ratio);
                            item.setDurationMin(newDur);
                            item.setEstimatedCalories(computeMetCalories(e.getMetValue(), profile.getWeightKg(), newDur));
                        }
                    } else {
                        break;
                    }
                } else {
                    break;
                }
            } else {
                ExercisePlanItem shortest = exItems.stream()
                        .filter(i -> i.getDurationMin() < 60)
                        .min(Comparator.comparingInt(ExercisePlanItem::getDurationMin))
                        .orElse(null);
                if (shortest != null) {
                    ExerciseItem e = exMap.get(shortest.getExerciseId());
                    int newDur = Math.min(60, shortest.getDurationMin() + 5);
                    shortest.setDurationMin(newDur);
                    if (e != null) {
                        shortest.setEstimatedCalories(computeMetCalories(e.getMetValue(), profile.getWeightKg(), newDur));
                    }
                } else {
                    break;
                }
            }
        }
    }

    private int roundDurationMin(double raw) {
        int rounded = (int) Math.round(raw / 5.0) * 5;
        return Math.max(15, Math.min(60, rounded));
    }

    private double sumExerciseCalories(List<ExercisePlanItem> items) {
        return items.stream()
                .mapToDouble(i -> i.getEstimatedCalories() != null ? i.getEstimatedCalories().doubleValue() : 0.0)
                .sum();
    }

    private double scoreFood(
            FoodItem f,
            UserHealthProfile profile,
            Map<String, Double> tagWeights,
            UserFoodFeedback fb,
            LocalDate planDate
    ) {
        double score = 0.5;
        List<String> tags = jsonUtil.readStringList(f.getTagsJson());
        for (String tag : tags) {
            score += tagWeights.getOrDefault(tag, 0.0) * 0.15;
        }
        if ("BLOOD_SUGAR_CONTROL".equals(profile.getGoalType()) && "LOW".equalsIgnoreCase(f.getGiLevel())) {
            score += 0.45;
        }
        if ("FAT_LOSS".equals(profile.getGoalType()) && f.getCaloriesPer100g().doubleValue() <= 140) {
            score += 0.25;
        }
        if ("MUSCLE_GAIN".equals(profile.getGoalType()) && f.getProteinPer100g().doubleValue() >= 15) {
            score += 0.35;
        }
        if (fb != null) {
            score += fb.getPreferenceScore().doubleValue() * 0.25;
            if (fb.getLastEatenDate() != null) {
                long days = Math.abs(ChronoUnit.DAYS.between(fb.getLastEatenDate(), planDate));
                if (days <= 1) score -= 0.40;
                else if (days == 2) score -= 0.20;
            }
        }
        return Math.max(0.1, Math.min(0.99, score));
    }

    private double scoreExercise(ExerciseItem e, UserHealthProfile profile, List<String> joints) {
        double score = 0.5;
        List<String> prefTypes = jsonUtil.readStringList(profile.getPreferredExerciseTypesJson());
        if (prefTypes.contains(e.getCategory())) {
            score += 0.30;
        }
        if (!joints.isEmpty() && Integer.valueOf(1).equals(e.getLowImpact())) {
            score += 0.35;
        }
        if ("BEGINNER".equals(profile.getFitnessLevel()) && !"HIGH".equals(e.getIntensity())) {
            score += 0.25;
        }
        if ("FAT_LOSS".equals(profile.getGoalType()) && "CARDIO".equals(e.getCategory())) {
            score += 0.20;
        }
        if ("MUSCLE_GAIN".equals(profile.getGoalType()) && "STRENGTH".equals(e.getCategory())) {
            score += 0.30;
        }
        return score;
    }

    private String buildExerciseReason(ExerciseItem e, UserHealthProfile profile) {
        if (Integer.valueOf(1).equals(e.getLowImpact()) && !jsonUtil.readStringList(profile.getJointRestrictionsJson()).isEmpty()) {
            return "低冲击护关节优选，贴合当前安全约束";
        }
        return "MET=" + e.getMetValue() + "，匹配当前体能等级(" + fitnessLabel(profile.getFitnessLevel()) + ")";
    }

    private String goalLabel(String goalType) {
        if (goalType == null) return "均衡维持";
        return switch (goalType) {
            case "FAT_LOSS" -> "科学减脂";
            case "MUSCLE_GAIN" -> "增肌塑形";
            case "BLOOD_SUGAR_CONTROL" -> "低GI控糖";
            case "BALANCED" -> "均衡维持";
            default -> goalType;
        };
    }

    private String fitnessLabel(String fitnessLevel) {
        if (fitnessLevel == null) return "新手";
        return switch (fitnessLevel) {
            case "BEGINNER" -> "新手";
            case "INTERMEDIATE" -> "中级";
            case "ADVANCED" -> "进阶";
            default -> fitnessLevel;
        };
    }

    private void fillDietItemNutrition(DietPlanItem item, FoodItem f, int portionG, double score, String reason) {
        double ratio = portionG / 100.0;
        item.setFoodId(f.getId());
        item.setPortionG(portionG);
        item.setCalories(BigDecimal.valueOf(f.getCaloriesPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
        item.setCarbsG(BigDecimal.valueOf(f.getCarbsPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
        item.setProteinG(BigDecimal.valueOf(f.getProteinPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
        item.setFatG(BigDecimal.valueOf(f.getFatPer100g().doubleValue() * ratio).setScale(1, RoundingMode.HALF_UP));
        item.setRecommendScore(BigDecimal.valueOf(score).setScale(3, RoundingMode.HALF_UP));
        item.setRecommendReason(reason);
    }

    public static BigDecimal computeMetCalories(BigDecimal met, BigDecimal weightKg, int durationMin) {
        double val = met.doubleValue() * weightKg.doubleValue() * (durationMin / 60.0);
        return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP);
    }

    private void markFoodRecommended(Long userId, Long foodId, LocalDate date) {
        UserFoodFeedback fb = feedbackRepo.findByUserIdAndFoodId(userId, foodId).orElseGet(() -> {
            UserFoodFeedback created = new UserFoodFeedback();
            created.setUserId(userId);
            created.setFoodId(foodId);
            return created;
        });
        fb.setLastRecommendedDate(date);
        feedbackRepo.save(fb);
    }

    private AiGenerationLog logAi(
            Long userId,
            LocalDate date,
            String provider,
            String modelName,
            int latencyMs,
            boolean success,
            String fallbackReason,
            UserHealthProfile profile,
            Integer llmEstimatedCalories,
            Integer verifiedCalories,
            int blockedInvalidCount
    ) {
        AiGenerationLog log = new AiGenerationLog();
        log.setUserId(userId);
        log.setPlanDate(date);
        log.setProvider(provider);
        log.setModelName(modelName);
        log.setLatencyMs(latencyMs);
        log.setSuccess(success ? 1 : 0);
        log.setFallbackReason(fallbackReason);
        log.setPromptSummary(String.format("userId=%d, goal=%s, version=%d, burnTarget=%dkcal",
                userId, profile.getGoalType(), profile.getVersion(), profile.getDailyExerciseBurnTarget()));
        log.setLlmEstimatedCalories(llmEstimatedCalories);
        log.setVerifiedCalories(verifiedCalories);
        log.setBlockedInvalidCount(blockedInvalidCount);
        return aiLogRepo.save(log);
    }

    private GeneratedDraft buildDraft(
            List<DietPlanItem> dietItems,
            List<ExercisePlanItem> exItems,
            String dietNote,
            String exerciseNote
    ) {
        int totalDietCal = (int) Math.round(dietItems.stream().mapToDouble(i -> i.getCalories().doubleValue()).sum());
        int totalBurn = (int) Math.round(exItems.stream().mapToDouble(i -> i.getEstimatedCalories().doubleValue()).sum());
        int totalMin = exItems.stream().mapToInt(ExercisePlanItem::getDurationMin).sum();
        return new GeneratedDraft(dietItems, exItems, totalDietCal, totalBurn, totalMin, dietNote, exerciseNote);
    }

    private JointPlanView buildJointView(
            LocalDate date,
            DietPlan dietPlan,
            ExercisePlan exercisePlan,
            UserHealthProfile profile,
            AiGenerationLog latestLog
    ) {
        DietPlanSection dietSection = null;
        if (dietPlan != null) {
            List<DietPlanItem> items = dietPlanItemRepo.findByPlanIdOrderByIdAsc(dietPlan.getId());
            Map<Long, FoodItem> foodMap = foodRepo.findAllById(
                    items.stream().map(DietPlanItem::getFoodId).collect(Collectors.toSet())
            ).stream().collect(Collectors.toMap(FoodItem::getId, Function.identity()));

            List<DietPlanItemView> views = items.stream().map(i -> {
                FoodItem f = foodMap.get(i.getFoodId());
                return new DietPlanItemView(
                        i.getId(), i.getMealType(), i.getFoodId(),
                        f != null ? f.getName() : "未知食物",
                        f != null ? f.getCategory() : "",
                        f != null ? f.getGiLevel() : "MEDIUM",
                        i.getPortionG(), i.getCalories(), i.getCarbsG(), i.getProteinG(), i.getFatG(),
                        i.getRecommendScore(), i.getRecommendReason(), i.getFeedbackStatus()
                );
            }).toList();
            dietSection = new DietPlanSection(
                    dietPlan.getId(), dietPlan.getProfileVersion(), dietPlan.getSourceType(),
                    dietPlan.getTargetCalories(), dietPlan.getPlannedCalories(), dietPlan.getDietitianNote(), views
            );
        }

        ExercisePlanSection exSection = null;
        if (exercisePlan != null) {
            List<ExercisePlanItem> items = exercisePlanItemRepo.findByPlanIdOrderByIdAsc(exercisePlan.getId());
            Map<Long, ExerciseItem> exMap = exerciseRepo.findAllById(
                    items.stream().map(ExercisePlanItem::getExerciseId).collect(Collectors.toSet())
            ).stream().collect(Collectors.toMap(ExerciseItem::getId, Function.identity()));

            List<ExercisePlanItemView> views = items.stream().map(i -> {
                ExerciseItem e = exMap.get(i.getExerciseId());
                return new ExercisePlanItemView(
                        i.getId(), i.getExerciseId(),
                        e != null ? e.getName() : "未知运动",
                        e != null ? e.getCategory() : "",
                        e != null ? e.getIntensity() : "MEDIUM",
                        e != null ? e.getMetValue() : BigDecimal.valueOf(3.5),
                        e != null && Integer.valueOf(1).equals(e.getLowImpact()),
                        i.getTimeSlot(), i.getDurationMin(), i.getEstimatedCalories(),
                        e != null ? e.getGuideTips() : "",
                        i.getRecommendReason(), i.getFeedbackStatus()
                );
            }).toList();
            exSection = new ExercisePlanSection(
                    exercisePlan.getId(), exercisePlan.getProfileVersion(), exercisePlan.getSourceType(),
                    exercisePlan.getTargetBurnCalories(), exercisePlan.getPlannedBurnCalories(),
                    exercisePlan.getPlannedDurationMin(), exercisePlan.getPlanNote(), views
            );
        }

        String generationProvider = latestLog != null
                ? latestLog.getProvider()
                : (dietPlan != null ? ("DEEPSEEK".equals(dietPlan.getSourceType()) ? "DEEPSEEK" : "LOCAL_FALLBACK") : null);
        String fallbackReason = latestLog != null ? latestLog.getFallbackReason() : null;
        List<String> appliedAllergens = profile != null ? jsonUtil.readStringList(profile.getAllergensJson()) : List.of();
        List<String> appliedJoints = profile != null ? jsonUtil.readStringList(profile.getJointRestrictionsJson()) : List.of();
        Integer llmEst = latestLog != null ? latestLog.getLlmEstimatedCalories() : null;
        Integer verifiedCal = latestLog != null && latestLog.getVerifiedCalories() != null
                ? latestLog.getVerifiedCalories()
                : (dietPlan != null ? dietPlan.getPlannedCalories() : null);
        Integer blockedCount = latestLog != null && latestLog.getBlockedInvalidCount() != null
                ? latestLog.getBlockedInvalidCount()
                : 0;

        return new JointPlanView(
                date, deepSeekClient.isConfigured(), dietSection, exSection,
                generationProvider, fallbackReason, appliedAllergens, appliedJoints,
                llmEst, verifiedCal, blockedCount
        );
    }

    private String normalizeMealType(String raw) {
        String up = raw.toUpperCase();
        return switch (up) {
            case "BREAKFAST", "LUNCH", "DINNER", "SNACK" -> up;
            default -> "LUNCH";
        };
    }

    private String normalizeTimeSlot(String raw) {
        String up = raw.toUpperCase();
        return switch (up) {
            case "MORNING", "AFTERNOON", "EVENING" -> up;
            default -> "EVENING";
        };
    }

    private record ScoredFood(FoodItem food, double score) {}
    private record ScoredExercise(ExerciseItem exercise, double score) {}
    private record DeepSeekAttempt(
            GeneratedDraft draft,
            Integer llmEstimatedCalories,
            int blockedInvalidCount,
            int latencyMs,
            String errorReason
    ) {}
    private record GeneratedDraft(
            List<DietPlanItem> dietItems,
            List<ExercisePlanItem> exerciseItems,
            int totalDietCalories,
            int totalBurnCalories,
            int totalExerciseMin,
            String dietNote,
            String exerciseNote
    ) {}
}

package com.dietfitness.service;

import com.dietfitness.common.BusinessException;
import com.dietfitness.common.JsonUtil;
import com.dietfitness.dto.ProfileDtos.*;
import com.dietfitness.entity.*;
import com.dietfitness.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.*;

/**
 * 用户健康画像建模与动态迭代引擎服务
 */
@Service
public class HealthProfileService {

    public static final int COLD_START_DAYS = 5;
    public static final long INTERVENTION_LOCK_HOURS = 168L;

    public record LockStatus(boolean locked, int remainingDays, LocalDateTime lockedUntil) {}

    public record BoundaryCheckResult(boolean extremeRiskFlag, boolean restoreMaintenance, List<String> warnings) {}

    private final UserHealthProfileRepository profileRepo;
    private final HealthProfileHistoryRepository historyRepo;
    private final BodyMetricLogRepository bodyMetricRepo;
    private final DietCheckinLogRepository dietCheckinRepo;
    private final ExerciseCheckinLogRepository exerciseCheckinRepo;
    private final JsonUtil jsonUtil;

    public HealthProfileService(
            UserHealthProfileRepository profileRepo,
            HealthProfileHistoryRepository historyRepo,
            BodyMetricLogRepository bodyMetricRepo,
            DietCheckinLogRepository dietCheckinRepo,
            ExerciseCheckinLogRepository exerciseCheckinRepo,
            JsonUtil jsonUtil
    ) {
        this.profileRepo = profileRepo;
        this.historyRepo = historyRepo;
        this.bodyMetricRepo = bodyMetricRepo;
        this.dietCheckinRepo = dietCheckinRepo;
        this.exerciseCheckinRepo = exerciseCheckinRepo;
        this.jsonUtil = jsonUtil;
    }

    public ProfileView getProfile(Long userId) {
        return profileRepo.findByUserId(userId).map(this::toView).orElse(null);
    }

    public List<HealthProfileHistory> getHistory(Long userId) {
        return historyRepo.findByUserIdOrderByVersionDesc(userId);
    }

    public List<BodyMetricLog> getBodyMetrics(Long userId) {
        return bodyMetricRepo.findByUserIdOrderByRecordDateAsc(userId);
    }

    @Transactional
    public ProfileView upsertProfile(Long userId, ProfileUpsertRequest req) {
        UserHealthProfile profile = profileRepo.findByUserId(userId).orElse(null);
        boolean isNew = (profile == null);
        Integer prevCal = isNew ? null : profile.getDailyCalorieTarget();
        Integer prevBurn = isNew ? null : profile.getDailyExerciseBurnTarget();
        String prevMacroJson = isNew ? null : buildMacroJson(profile);

        if (isNew) {
            profile = new UserHealthProfile();
            profile.setUserId(userId);
            profile.setVersion(1);
        } else {
            profile.setVersion(profile.getVersion() + 1);
        }

        profile.setGender(req.gender().toUpperCase());
        profile.setBirthDate(req.birthDate());
        profile.setHeightCm(req.heightCm());
        profile.setWeightKg(req.weightKg());
        profile.setTargetWeightKg(req.targetWeightKg());
        profile.setActivityLevel(req.activityLevel().toUpperCase());
        profile.setFitnessLevel(req.fitnessLevel().toUpperCase());
        profile.setGoalType(req.goalType().toUpperCase());
        profile.setAllergensJson(jsonUtil.toJson(req.allergens() != null ? req.allergens() : List.of()));
        profile.setJointRestrictionsJson(jsonUtil.toJson(normalizeJointList(req.jointRestrictions())));
        profile.setPreferredExerciseTypesJson(jsonUtil.toJson(
                req.preferredExerciseTypes() != null && !req.preferredExerciseTypes().isEmpty()
                        ? req.preferredExerciseTypes()
                        : List.of("CARDIO", "STRENGTH")
        ));
        if (req.boundDietitianId() != null) {
            profile.setBoundDietitianId(req.boundDietitianId());
        }

        BoundaryCheckResult boundary = recalculateBaseline(profile, isNew || profile.getTagWeightsJson() == null);
        profile.setLastIteratedAt(LocalDateTime.now());
        profile = profileRepo.save(profile);

        String reason = isNew
                ? String.format("首次建立健康画像：BMI=%.2f，BMR=%dkcal，TDEE=%dkcal，设定初始饮食目标%dkcal与每日运动消耗%dkcal。",
                profile.getBmi(), profile.getBmr(), profile.getTdee(),
                profile.getDailyCalorieTarget(), profile.getDailyExerciseBurnTarget())
                : String.format("用户主动更新基础健康参数并重算基线（v%d）。", profile.getVersion());
        if (boundary.extremeRiskFlag()) {
            reason += " 触发极端体征医疗边界拦截：" + String.join("；", boundary.warnings());
        }

        saveHistory(profile, isNew ? "INIT" : "USER_UPDATE", reason, prevCal, prevBurn, prevMacroJson, userId);
        return toView(profile);
    }

    @Transactional
    public BodyMetricView recordBodyMetric(Long userId, BodyMetricRequest req) {
        LocalDate date = req.recordDate() != null ? req.recordDate() : LocalDate.now();
        Optional<BodyMetricLog> latestMetricBefore = bodyMetricRepo.findTopByUserIdOrderByRecordDateDesc(userId);
        BodyMetricLog log = bodyMetricRepo.findByUserIdAndRecordDate(userId, date).orElseGet(BodyMetricLog::new);
        log.setUserId(userId);
        log.setRecordDate(date);
        log.setWeightKg(req.weightKg());
        log.setWaistCm(req.waistCm());
        log.setFastingGlucose(req.fastingGlucose());
        log.setMoodNote(req.moodNote());
        BodyMetricLog saved = bodyMetricRepo.save(log);

        boolean isLatestDate = latestMetricBefore.isEmpty() || !latestMetricBefore.get().getRecordDate().isAfter(date);
        BigDecimal effectiveGlucose = req.fastingGlucose() != null ? req.fastingGlucose() : getLatestFastingGlucose(userId);

        UserHealthProfile profile = profileRepo.findByUserId(userId).orElse(null);
        BoundaryCheckResult boundary = profile != null
                ? evaluateExtremeBoundary(
                        isLatestDate ? computeBmi(req.weightKg(), profile.getHeightCm()) : profile.getBmi(),
                        profile.getGoalType(),
                        effectiveGlucose
                )
                : evaluateExtremeBoundary(null, null, effectiveGlucose);

        if (profile != null) {
            boolean profileChanged = false;
            if (isLatestDate) {
                profile.setWeightKg(req.weightKg());
                profile.setBmi(computeBmi(req.weightKg(), profile.getHeightCm()));
                profileChanged = true;
            }
            int maintenance = Math.max(profile.getBmr(), profile.getTdee());
            if (boundary.restoreMaintenance() && profile.getDailyCalorieTarget() < maintenance) {
                Integer prevCal = profile.getDailyCalorieTarget();
                Integer prevBurn = profile.getDailyExerciseBurnTarget();
                String prevMacroJson = buildMacroJson(profile);

                profile.setDailyCalorieTarget(maintenance);
                recomputeMacroGrams(profile);
                profile.setVersion(profile.getVersion() + 1);
                profile.setLastIteratedAt(LocalDateTime.now());
                profileRepo.save(profile);

                String reason = "体征记录触发极端体征医疗边界保护，已阻断热量缺口并回调至维持基线："
                        + String.join("；", boundary.warnings());
                saveHistory(profile, "FEEDBACK_UPDATE", reason, prevCal, prevBurn, prevMacroJson, userId);
            } else if (profileChanged) {
                profileRepo.save(profile);
            }
        }

        return new BodyMetricView(
                saved.getId(),
                saved.getUserId(),
                saved.getRecordDate(),
                saved.getWeightKg(),
                saved.getWaistCm(),
                saved.getFastingGlucose(),
                saved.getMoodNote(),
                saved.getCreatedAt(),
                boundary.extremeRiskFlag(),
                boundary.warnings()
        );
    }

    /**
     * 核心动态迭代引擎：综合近14天饮食执行、运动打卡与疲劳/关节反馈、体重变化斜率，自动校准画像。
     */
    @Transactional
    public ProfileView runDynamicCalibration(Long userId) {
        UserHealthProfile profile = profileRepo.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("请先完善个人健康档案"));

        // 仲裁优先级 1：7 天人工干预锁定期（168 小时）
        LockStatus lock = getInterventionLockStatus(userId);
        if (lock.locked()) {
            throw new BusinessException(409,
                    "当前处于营养师人工干预7天保护锁定期，剩余 " + lock.remainingDays() + " 天，已冻结自动校准。");
        }

        // 仲裁优先级 2：5 天冷启动观察期（饮食与运动打卡去重日期并集）
        int validDays = countValidCheckinDays(userId);
        if (validDays < COLD_START_DAYS) {
            throw new BusinessException(409,
                    String.format("当前处于冷启动观察期（有效打卡 %d/%d 天），暂不触发参数自动校准。",
                            validDays, COLD_START_DAYS));
        }

        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(13);

        List<DietCheckinLog> dietLogs = dietCheckinRepo
                .findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(userId, start, today);
        List<ExerciseCheckinLog> exLogs = exerciseCheckinRepo
                .findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(userId, start, today);
        List<BodyMetricLog> metrics = bodyMetricRepo
                .findByUserIdAndRecordDateBetweenOrderByRecordDateAsc(userId, start, today);

        Integer prevCal = profile.getDailyCalorieTarget();
        Integer prevBurn = profile.getDailyExerciseBurnTarget();
        String prevMacroJson = buildMacroJson(profile);

        int newCal = prevCal;
        int newBurn = prevBurn;
        int carbRatio = profile.getCarbRatio();
        int proteinRatio = profile.getProteinRatio();
        int fatRatio = profile.getFatRatio();
        List<String> joints = new ArrayList<>(jsonUtil.readStringList(profile.getJointRestrictionsJson()));
        Map<String, Double> tagWeights = new LinkedHashMap<>(jsonUtil.readDoubleMap(profile.getTagWeightsJson()));
        List<String> reasons = new ArrayList<>();

        // 1. 分析运动执行疲劳度（含 RPE >= 4）与关节不适反馈
        long highLoadCount = exLogs.stream()
                .filter(l -> "HARD".equalsIgnoreCase(l.getFatigueLevel())
                        || (l.getRpeScore() != null && l.getRpeScore() >= 4))
                .count();
        long easyCount = exLogs.stream()
                .filter(l -> "EASY".equalsIgnoreCase(l.getFatigueLevel()))
                .count();
        for (ExerciseCheckinLog ex : exLogs) {
            String tag = normalizeDiscomfortTag(ex.getDiscomfortPart());
            if (tag != null && !joints.contains(tag)) {
                joints.add(tag);
                tagWeights.put("护关节", Math.min(3.0, tagWeights.getOrDefault("护关节", 1.0) + 0.5));
                reasons.add("检测到运动不适反馈(" + tag + ")，已加入安全禁忌并屏蔽高冲击运动");
            }
        }

        // R1 与 R2 互斥：R2 仅在未命中 R1 时触发
        if (highLoadCount >= 2 && exLogs.size() >= 3) {
            newBurn = Math.max(150, (int) Math.round(newBurn * 0.85));
            reasons.add("近期多次出现高负荷运动反馈(HARD/RPE≥4)，将每日运动消耗目标温和下调至 " + newBurn + "kcal 以提升坚持度");
        } else if (easyCount >= 3 && exLogs.size() >= 3) {
            newBurn = Math.min(550, (int) Math.round(newBurn * 1.10));
            reasons.add("近期运动完成度佳且体感轻松，渐进上调每日运动目标至 " + newBurn + "kcal");
        }

        // 2. 聚合饮食记录，计算依从率与高碳水天数
        Map<LocalDate, Double> dailyIntakeMap = new HashMap<>();
        Map<LocalDate, Double> dailyCarbCalMap = new HashMap<>();
        for (DietCheckinLog d : dietLogs) {
            dailyIntakeMap.merge(d.getCheckinDate(), d.getCalories().doubleValue(), Double::sum);
            dailyCarbCalMap.merge(d.getCheckinDate(), d.getCarbsG().doubleValue() * 4.0, Double::sum);
        }
        double adherenceRatio = Math.min(1.0, dailyIntakeMap.size() / 7.0);

        // R3/R4/R5：独立判断窗口内体重记录数 >= 2（不再依赖饮食记录非空）
        if (metrics.size() >= 2) {
            double weightDelta = metrics.get(metrics.size() - 1).getWeightKg().doubleValue()
                    - metrics.get(0).getWeightKg().doubleValue();
            if ("FAT_LOSS".equals(profile.getGoalType()) && adherenceRatio >= 0.4 && weightDelta > -0.2) {
                int candidate = (int) Math.round(newCal * 0.95);
                newCal = Math.max(profile.getBmr(), candidate);
                if (proteinRatio < 40 && carbRatio > 32) {
                    proteinRatio += 2;
                    carbRatio -= 2;
                }
                reasons.add(String.format("减脂期体重变化平缓(%.2fkg)，将饮食目标校准为%dkcal并提高蛋白比至%d%%以增强饱腹感",
                        weightDelta, newCal, proteinRatio));
            } else if ("FAT_LOSS".equals(profile.getGoalType()) && weightDelta < -1.5) {
                newCal = Math.min(profile.getTdee(), (int) Math.round(newCal * 1.05));
                reasons.add("近期体重降幅偏快，温和回调饮食目标至 " + newCal + "kcal 保护基础代谢");
            } else if ("MUSCLE_GAIN".equals(profile.getGoalType()) && weightDelta <= 0.0) {
                newCal = newCal + 150;
                reasons.add("增肌期体重增长平缓，上调每日热量供给 +150kcal");
            }
        }

        if (!dailyIntakeMap.isEmpty()) {
            double avgIntake = dailyIntakeMap.values().stream().mapToDouble(Double::doubleValue).average().orElse(prevCal);
            // R6：检查碳水是否偏高
            final int effectiveCarbRatio = carbRatio;
            long highCarbDays = dailyIntakeMap.entrySet().stream()
                    .filter(e -> dailyCarbCalMap.getOrDefault(e.getKey(), 0.0) > e.getValue() * (effectiveCarbRatio / 100.0) * 1.15)
                    .count();
            if (highCarbDays >= 2) {
                tagWeights.put("低GI", Math.min(3.0, tagWeights.getOrDefault("低GI", 1.0) + 0.3));
                reasons.add("近期碳水占比偏高，已提升低GI食材推荐权重");
            }

            if (avgIntake > prevCal * 1.15 && exLogs.stream().mapToDouble(e -> e.getCaloriesBurned().doubleValue()).sum() > newBurn * 3) {
                reasons.add("结合近期额外运动消耗核算净能量平衡，暂不做大幅热量削减");
            }
        }

        // R7：未命中任何调整规则
        if (reasons.isEmpty()) {
            tagWeights.put("均衡", Math.min(3.0, tagWeights.getOrDefault("均衡", 1.0) + 0.1));
            reasons.add("近阶段饮食与运动执行平稳，维持核心能量区间并微调多样性标签权重");
        }

        // 强制守住 >= BMR 下限并重算三大营养素克数
        newCal = Math.max(profile.getBmr(), newCal);
        profile.setDailyCalorieTarget(newCal);
        profile.setDailyExerciseBurnTarget(newBurn);
        profile.setCarbRatio(carbRatio);
        profile.setProteinRatio(proteinRatio);
        profile.setFatRatio(fatRatio);
        recomputeMacroGrams(profile);
        profile.setJointRestrictionsJson(jsonUtil.toJson(joints));
        profile.setTagWeightsJson(jsonUtil.toJson(tagWeights));
        profile.setVersion(profile.getVersion() + 1);
        profile.setLastIteratedAt(LocalDateTime.now());
        profile = profileRepo.save(profile);

        saveHistory(profile, "AUTO_CALIBRATION", String.join("；", reasons), prevCal, prevBurn, prevMacroJson, null);
        return toView(profile);
    }

    /**
     * 运动打卡上报关节不适时，立即归一化标签写入禁忌、提高护关节权重并生成 FEEDBACK_UPDATE 快照（不受 7 天锁定期阻断）。
     */
    @Transactional
    public void appendJointRestrictionImmediate(Long userId, String rawDiscomfort) {
        String tag = normalizeDiscomfortTag(rawDiscomfort);
        if (tag == null) {
            return;
        }
        UserHealthProfile profile = profileRepo.findByUserId(userId).orElse(null);
        if (profile == null) {
            return;
        }
        List<String> joints = new ArrayList<>(jsonUtil.readStringList(profile.getJointRestrictionsJson()));
        if (joints.contains(tag)) {
            return;
        }

        Integer prevCal = profile.getDailyCalorieTarget();
        Integer prevBurn = profile.getDailyExerciseBurnTarget();
        String prevMacroJson = buildMacroJson(profile);

        joints.add(tag);
        Map<String, Double> tagWeights = new LinkedHashMap<>(jsonUtil.readDoubleMap(profile.getTagWeightsJson()));
        tagWeights.put("护关节", Math.min(3.0, tagWeights.getOrDefault("护关节", 1.0) + 0.5));

        profile.setJointRestrictionsJson(jsonUtil.toJson(joints));
        profile.setTagWeightsJson(jsonUtil.toJson(tagWeights));
        profile.setVersion(profile.getVersion() + 1);
        profile.setLastIteratedAt(LocalDateTime.now());
        profile = profileRepo.save(profile);

        String reason = "运动打卡上报不适部位(" + tag + ")，已即时写入安全禁忌并提高护关节权重，屏蔽高冲击动作。";
        saveHistory(profile, "FEEDBACK_UPDATE", reason, prevCal, prevBurn, prevMacroJson, userId);
    }

    @Transactional
    public ProfileView applyDietitianIntervention(Long operatorId, boolean isAdmin, DietitianInterventionRequest req) {
        if (req.carbRatio() + req.proteinRatio() + req.fatRatio() != 100) {
            throw new BusinessException("碳水、蛋白质、脂肪供能比之和必须等于 100%");
        }
        UserHealthProfile profile = profileRepo.findByUserId(req.userId())
                .orElseThrow(() -> new BusinessException("该用户尚未建立健康画像"));

        if (!isAdmin && !Objects.equals(profile.getBoundDietitianId(), operatorId)) {
            throw new BusinessException(403, "无权干预未绑定给当前营养师的学员");
        }

        if (req.dailyCalorieTarget() != null && req.dailyCalorieTarget() < profile.getBmr()) {
            throw new BusinessException(400,
                    String.format("每日热量目标不得低于该学员当前基础代谢率 %d kcal", profile.getBmr()));
        }

        Integer prevCal = profile.getDailyCalorieTarget();
        Integer prevBurn = profile.getDailyExerciseBurnTarget();
        String prevMacroJson = buildMacroJson(profile);

        profile.setDailyCalorieTarget(req.dailyCalorieTarget());
        profile.setDailyExerciseBurnTarget(req.dailyExerciseBurnTarget());
        profile.setCarbRatio(req.carbRatio());
        profile.setProteinRatio(req.proteinRatio());
        profile.setFatRatio(req.fatRatio());
        if (req.jointRestrictions() != null) {
            profile.setJointRestrictionsJson(jsonUtil.toJson(normalizeJointList(req.jointRestrictions())));
        }
        recomputeMacroGrams(profile);
        profile.setVersion(profile.getVersion() + 1);
        profile.setLastIteratedAt(LocalDateTime.now());
        profile = profileRepo.save(profile);

        saveHistory(profile, "DIETITIAN_INTERVENTION", "营养师人工干预：" + req.reason(),
                prevCal, prevBurn, prevMacroJson, operatorId);
        return toView(profile);
    }

    public int countValidCheckinDays(Long userId) {
        Set<LocalDate> dates = new HashSet<>();
        List<LocalDate> dietDates = dietCheckinRepo.findDistinctCheckinDatesByUserId(userId);
        if (dietDates != null) {
            dates.addAll(dietDates);
        }
        List<LocalDate> exDates = exerciseCheckinRepo.findDistinctCheckinDatesByUserId(userId);
        if (exDates != null) {
            dates.addAll(exDates);
        }
        return dates.size();
    }

    public LockStatus getInterventionLockStatus(Long userId) {
        Optional<HealthProfileHistory> latestOpt = historyRepo
                .findTopByUserIdAndTriggerTypeOrderByCreatedAtDesc(userId, "DIETITIAN_INTERVENTION");
        if (latestOpt.isEmpty() || latestOpt.get().getCreatedAt() == null) {
            return new LockStatus(false, 0, null);
        }
        LocalDateTime createdAt = latestOpt.get().getCreatedAt();
        long elapsedSeconds = Duration.between(createdAt, LocalDateTime.now()).getSeconds();
        long lockSeconds = INTERVENTION_LOCK_HOURS * 3600L;
        if (elapsedSeconds < lockSeconds) {
            int remainDays = Math.max(1, (int) Math.ceil((lockSeconds - Math.max(0L, elapsedSeconds)) / 86400.0));
            return new LockStatus(true, remainDays, createdAt.plusHours(INTERVENTION_LOCK_HOURS));
        }
        return new LockStatus(false, 0, null);
    }

    public BoundaryCheckResult evaluateExtremeBoundary(BigDecimal bmi, String goalType, BigDecimal latestGlucose) {
        List<String> warnings = new ArrayList<>();
        boolean restoreMaintenance = false;

        if (bmi != null && bmi.doubleValue() < 18.5
                && ("FAT_LOSS".equalsIgnoreCase(goalType) || "BLOOD_SUGAR_CONTROL".equalsIgnoreCase(goalType))) {
            restoreMaintenance = true;
            warnings.add("当前BMI低于18.5（偏瘦），已阻断热量缺口并回调至维持基线；本系统非医疗诊断工具，建议及时就医评估。");
        }
        if (latestGlucose != null && (latestGlucose.doubleValue() < 3.9 || latestGlucose.doubleValue() >= 7.0)) {
            restoreMaintenance = true;
            warnings.add(String.format("检测到空腹血糖异常（%.2f mmol/L），已阻断激进热量缺口并切换保护性基线；本系统非医疗诊断工具，请及时咨询执业医师就医评估。",
                    latestGlucose.doubleValue()));
        }
        return new BoundaryCheckResult(!warnings.isEmpty(), restoreMaintenance, warnings);
    }

    public static String normalizeDiscomfortTag(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || "无".equals(trimmed)) {
            return null;
        }
        return switch (trimmed) {
            case "膝", "膝盖", "膝关节", "膝关节不适" -> "膝关节不适";
            case "踝", "脚踝", "踝关节", "踝关节不适" -> "踝关节不适";
            case "腰", "腰部", "腰椎", "腰部不适", "腰部劳损" -> "腰部劳损";
            case "肩", "肩部", "肩膀", "肩关节", "肩部不适", "肩袖损伤" -> "肩袖损伤";
            default -> (trimmed.endsWith("不适") || trimmed.endsWith("劳损") || trimmed.endsWith("损伤"))
                    ? trimmed
                    : trimmed + "不适";
        };
    }

    private List<String> normalizeJointList(List<String> rawList) {
        if (rawList == null || rawList.isEmpty()) {
            return List.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String item : rawList) {
            String tag = normalizeDiscomfortTag(item);
            if (tag != null) {
                normalized.add(tag);
            }
        }
        return new ArrayList<>(normalized);
    }

    public BigDecimal getLatestFastingGlucose(Long userId) {
        if (userId == null) {
            return null;
        }
        return bodyMetricRepo.findTopByUserIdAndFastingGlucoseIsNotNullOrderByRecordDateDesc(userId)
                .map(BodyMetricLog::getFastingGlucose)
                .orElse(null);
    }

    public BoundaryCheckResult recalculateBaseline(UserHealthProfile p, boolean initTags) {
        BigDecimal bmi = computeBmi(p.getWeightKg(), p.getHeightCm());
        p.setBmi(bmi);

        int age = Math.max(14, Math.min(95, Period.between(p.getBirthDate(), LocalDate.now()).getYears()));
        double w = p.getWeightKg().doubleValue();
        double h = p.getHeightCm().doubleValue();
        double bmrRaw = "FEMALE".equalsIgnoreCase(p.getGender())
                ? (10 * w + 6.25 * h - 5 * age - 161)
                : (10 * w + 6.25 * h - 5 * age + 5);
        int bmr = (int) Math.round(Math.max(900, bmrRaw));
        p.setBmr(bmr);

        double factor = switch (p.getActivityLevel()) {
            case "SEDENTARY" -> 1.2;
            case "MODERATE" -> 1.55;
            case "ACTIVE" -> 1.725;
            default -> 1.375;
        };
        int tdee = (int) Math.round(bmr * factor);
        p.setTdee(tdee);

        int calTarget;
        int burnTarget;
        int carbR;
        int proR;
        int fatR;
        switch (p.getGoalType()) {
            case "FAT_LOSS" -> {
                calTarget = Math.max(bmr, tdee - 350);
                burnTarget = switch (p.getFitnessLevel()) {
                    case "ADVANCED" -> 350;
                    case "INTERMEDIATE" -> 300;
                    default -> 250;
                };
                carbR = 40;
                proR = 35;
                fatR = 25;
            }
            case "MUSCLE_GAIN" -> {
                calTarget = tdee + 300;
                burnTarget = switch (p.getFitnessLevel()) {
                    case "ADVANCED" -> 300;
                    case "INTERMEDIATE" -> 250;
                    default -> 200;
                };
                carbR = 50;
                proR = 30;
                fatR = 20;
            }
            case "BLOOD_SUGAR_CONTROL" -> {
                calTarget = Math.max(bmr, tdee - 200);
                burnTarget = switch (p.getFitnessLevel()) {
                    case "ADVANCED" -> 280;
                    case "INTERMEDIATE" -> 240;
                    default -> 200;
                };
                carbR = 35;
                proR = 30;
                fatR = 35;
            }
            default -> {
                calTarget = tdee;
                burnTarget = switch (p.getFitnessLevel()) {
                    case "ADVANCED" -> 250;
                    case "INTERMEDIATE" -> 200;
                    default -> 150;
                };
                carbR = 50;
                proR = 20;
                fatR = 30;
            }
        }

        BigDecimal latestGlucose = getLatestFastingGlucose(p.getUserId());
        BoundaryCheckResult boundary = evaluateExtremeBoundary(bmi, p.getGoalType(), latestGlucose);
        int maintenance = Math.max(bmr, tdee);
        if (boundary.restoreMaintenance() && calTarget < maintenance) {
            calTarget = maintenance;
        }
        calTarget = Math.max(bmr, calTarget);

        p.setDailyCalorieTarget(calTarget);
        p.setDailyExerciseBurnTarget(burnTarget);
        p.setCarbRatio(carbR);
        p.setProteinRatio(proR);
        p.setFatRatio(fatR);
        recomputeMacroGrams(p);

        if (initTags) {
            Map<String, Double> tags = new LinkedHashMap<>();
            switch (p.getGoalType()) {
                case "FAT_LOSS" -> {
                    tags.put("高蛋白", 1.4);
                    tags.put("低脂", 1.4);
                    tags.put("减脂", 1.3);
                }
                case "MUSCLE_GAIN" -> {
                    tags.put("增肌", 1.5);
                    tags.put("高蛋白", 1.5);
                }
                case "BLOOD_SUGAR_CONTROL" -> {
                    tags.put("低GI", 1.7);
                    tags.put("控糖", 1.6);
                    tags.put("高纤维", 1.4);
                }
                default -> {
                    tags.put("均衡", 1.3);
                    tags.put("家常", 1.2);
                }
            }
            if (!jsonUtil.readStringList(p.getJointRestrictionsJson()).isEmpty()) {
                tags.put("护关节", 1.5);
            }
            p.setTagWeightsJson(jsonUtil.toJson(tags));
        }
        return boundary;
    }

    private void recomputeMacroGrams(UserHealthProfile p) {
        double cal = p.getDailyCalorieTarget();
        p.setCarbTargetG(BigDecimal.valueOf(cal * p.getCarbRatio() / 100.0 / 4.0).setScale(1, RoundingMode.HALF_UP));
        p.setProteinTargetG(BigDecimal.valueOf(cal * p.getProteinRatio() / 100.0 / 4.0).setScale(1, RoundingMode.HALF_UP));
        p.setFatTargetG(BigDecimal.valueOf(cal * p.getFatRatio() / 100.0 / 9.0).setScale(1, RoundingMode.HALF_UP));
    }

    public void saveHistory(
            UserHealthProfile profile,
            String triggerType,
            String reason,
            Integer prevCal,
            Integer prevBurn,
            String prevMacroJson,
            Long operatorId
    ) {
        HealthProfileHistory h = new HealthProfileHistory();
        h.setUserId(profile.getUserId());
        h.setVersion(profile.getVersion());
        h.setTriggerType(triggerType);
        h.setTriggerReason(reason);
        h.setPrevCalorieTarget(prevCal);
        h.setNewCalorieTarget(profile.getDailyCalorieTarget());
        h.setPrevExerciseBurnTarget(prevBurn);
        h.setNewExerciseBurnTarget(profile.getDailyExerciseBurnTarget());
        h.setPrevMacroJson(prevMacroJson);
        h.setNewMacroJson(buildMacroJson(profile));

        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("weightKg", profile.getWeightKg());
        snap.put("bmi", profile.getBmi());
        snap.put("bmr", profile.getBmr());
        snap.put("tdee", profile.getTdee());
        snap.put("goalType", profile.getGoalType());
        snap.put("fitnessLevel", profile.getFitnessLevel());
        snap.put("jointRestrictions", jsonUtil.readStringList(profile.getJointRestrictionsJson()));
        snap.put("tagWeights", jsonUtil.readDoubleMap(profile.getTagWeightsJson()));
        h.setSnapshotJson(jsonUtil.toJson(snap));
        h.setOperatorId(operatorId);
        historyRepo.save(h);
    }

    private String buildMacroJson(UserHealthProfile p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("carbRatio", p.getCarbRatio());
        map.put("proteinRatio", p.getProteinRatio());
        map.put("fatRatio", p.getFatRatio());
        map.put("carbTargetG", p.getCarbTargetG());
        map.put("proteinTargetG", p.getProteinTargetG());
        map.put("fatTargetG", p.getFatTargetG());
        return jsonUtil.toJson(map);
    }

    private BigDecimal computeBmi(BigDecimal weightKg, BigDecimal heightCm) {
        double hm = heightCm.doubleValue() / 100.0;
        double bmi = weightKg.doubleValue() / (hm * hm);
        return BigDecimal.valueOf(bmi).setScale(2, RoundingMode.HALF_UP);
    }

    public static String bmiLevelLabel(BigDecimal bmi) {
        double v = bmi.doubleValue();
        if (v < 18.5) return "偏瘦";
        if (v < 24.0) return "正常";
        if (v < 28.0) return "超重";
        return "肥胖";
    }

    public ProfileView toView(UserHealthProfile p) {
        BigDecimal latestGlucose = getLatestFastingGlucose(p.getUserId());
        BoundaryCheckResult boundary = evaluateExtremeBoundary(p.getBmi(), p.getGoalType(), latestGlucose);
        int validDays = countValidCheckinDays(p.getUserId());
        LockStatus lock = getInterventionLockStatus(p.getUserId());

        return new ProfileView(
                p.getId(),
                p.getUserId(),
                p.getGender(),
                p.getBirthDate(),
                p.getHeightCm(),
                p.getWeightKg(),
                p.getTargetWeightKg(),
                p.getActivityLevel(),
                p.getFitnessLevel(),
                p.getGoalType(),
                p.getBmi(),
                bmiLevelLabel(p.getBmi()),
                p.getBmr(),
                p.getTdee(),
                p.getDailyCalorieTarget(),
                p.getDailyExerciseBurnTarget(),
                p.getCarbRatio(),
                p.getProteinRatio(),
                p.getFatRatio(),
                p.getCarbTargetG(),
                p.getProteinTargetG(),
                p.getFatTargetG(),
                jsonUtil.readStringList(p.getAllergensJson()),
                jsonUtil.readStringList(p.getJointRestrictionsJson()),
                jsonUtil.readStringList(p.getPreferredExerciseTypesJson()),
                jsonUtil.readDoubleMap(p.getTagWeightsJson()),
                p.getBoundDietitianId(),
                p.getVersion(),
                p.getLastIteratedAt(),
                boundary.extremeRiskFlag(),
                boundary.warnings(),
                validDays < COLD_START_DAYS,
                validDays,
                COLD_START_DAYS,
                lock.locked(),
                lock.remainingDays(),
                lock.lockedUntil()
        );
    }
}

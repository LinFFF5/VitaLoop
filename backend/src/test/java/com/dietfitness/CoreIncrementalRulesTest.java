package com.dietfitness;

import com.dietfitness.common.BusinessException;
import com.dietfitness.common.JsonUtil;
import com.dietfitness.config.DeepSeekProperties;
import com.dietfitness.dto.CheckinDtos.DietCheckinRequest;
import com.dietfitness.dto.CheckinDtos.ExerciseCheckinRequest;
import com.dietfitness.dto.CheckinDtos.WeeklySummaryView;
import com.dietfitness.dto.PlanDtos.GeneratePlanRequest;
import com.dietfitness.dto.PlanDtos.JointPlanView;
import com.dietfitness.dto.ProfileDtos.BodyMetricRequest;
import com.dietfitness.dto.ProfileDtos.BodyMetricView;
import com.dietfitness.dto.ProfileDtos.DietitianInterventionRequest;
import com.dietfitness.dto.ProfileDtos.ProfileUpsertRequest;
import com.dietfitness.dto.ProfileDtos.ProfileView;
import com.dietfitness.entity.*;
import com.dietfitness.repository.*;
import com.dietfitness.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoreIncrementalRulesTest {

    @Mock private UserHealthProfileRepository profileRepo;
    @Mock private HealthProfileHistoryRepository historyRepo;
    @Mock private BodyMetricLogRepository bodyMetricRepo;
    @Mock private DietCheckinLogRepository dietCheckinRepo;
    @Mock private ExerciseCheckinLogRepository exerciseCheckinRepo;
    @Mock private FoodItemRepository foodRepo;
    @Mock private ExerciseItemRepository exerciseRepo;
    @Mock private DietPlanRepository dietPlanRepo;
    @Mock private DietPlanItemRepository dietPlanItemRepo;
    @Mock private ExercisePlanRepository exercisePlanRepo;
    @Mock private ExercisePlanItemRepository exercisePlanItemRepo;
    @Mock private UserFoodFeedbackRepository feedbackRepo;
    @Mock private AiGenerationLogRepository aiLogRepo;
    @Mock private DeepSeekClient deepSeekClient;
    @Mock private SysUserRepository userRepo;
    @Mock private DietitianProfileRepository dietitianProfileRepo;
    @Mock private DietitianConsultationRepository consultationRepo;

    private JsonUtil jsonUtil;
    private HealthProfileService healthProfileService;
    private CheckinFeedbackService checkinFeedbackService;
    private PlanGenerationService planGenerationService;
    private DietitianService dietitianService;
    private AdminService adminService;

    @BeforeEach
    void setUp() {
        jsonUtil = new JsonUtil(new ObjectMapper());
        healthProfileService = new HealthProfileService(
                profileRepo, historyRepo, bodyMetricRepo, dietCheckinRepo, exerciseCheckinRepo, jsonUtil
        );
        checkinFeedbackService = new CheckinFeedbackService(
                dietCheckinRepo, exerciseCheckinRepo, foodRepo, exerciseRepo,
                dietPlanRepo, exercisePlanRepo, dietPlanItemRepo, exercisePlanItemRepo,
                feedbackRepo, profileRepo, bodyMetricRepo, healthProfileService
        );
        planGenerationService = new PlanGenerationService(
                profileRepo, foodRepo, exerciseRepo, dietPlanRepo, dietPlanItemRepo,
                exercisePlanRepo, exercisePlanItemRepo, feedbackRepo, exerciseCheckinRepo,
                aiLogRepo, deepSeekClient, healthProfileService, jsonUtil
        );
        dietitianService = new DietitianService(
                userRepo, dietitianProfileRepo, profileRepo, consultationRepo,
                exerciseCheckinRepo, bodyMetricRepo, healthProfileService, checkinFeedbackService
        );
        adminService = new AdminService(
                userRepo, dietitianProfileRepo, foodRepo, exerciseRepo, aiLogRepo, historyRepo,
                dietCheckinRepo, exerciseCheckinRepo, dietPlanItemRepo, exercisePlanItemRepo, feedbackRepo
        );

        lenient().when(profileRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(bodyMetricRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(exerciseCheckinRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(aiLogRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(dietPlanRepo.save(any())).thenAnswer(inv -> {
            DietPlan p = inv.getArgument(0);
            if (p.getId() == null) p.setId(1L);
            return p;
        });
        lenient().when(exercisePlanRepo.save(any())).thenAnswer(inv -> {
            ExercisePlan p = inv.getArgument(0);
            if (p.getId() == null) p.setId(1L);
            return p;
        });
        lenient().when(dietPlanItemRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(exercisePlanItemRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(feedbackRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void testExerciseBurnGradientAndExtremeBoundaryOnUpsert() {
        when(profileRepo.findByUserId(1L)).thenReturn(Optional.empty());
        when(bodyMetricRepo.findTopByUserIdAndFastingGlucoseIsNotNullOrderByRecordDateDesc(1L)).thenReturn(Optional.empty());
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(1L)).thenReturn(List.of());
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(1L)).thenReturn(List.of());
        when(historyRepo.findTopByUserIdAndTriggerTypeOrderByCreatedAtDesc(1L, "DIETITIAN_INTERVENTION"))
                .thenReturn(Optional.empty());

        // 170cm, 50kg => BMI=17.30 < 18.5, 选减脂应触发边界拦截回调至 TDEE
        ProfileUpsertRequest req = new ProfileUpsertRequest(
                "FEMALE", LocalDate.now().minusYears(22),
                BigDecimal.valueOf(170), BigDecimal.valueOf(50), BigDecimal.valueOf(52),
                "LIGHT", "BEGINNER", "FAT_LOSS",
                List.of(), List.of("膝关节"), List.of("CARDIO"), 2L
        );

        ProfileView view = healthProfileService.upsertProfile(1L, req);
        assertTrue(view.extremeRiskFlag());
        assertFalse(view.medicalWarnings().isEmpty());
        assertTrue(view.medicalWarnings().get(0).contains("非医疗诊断"));
        assertEquals(Math.max(view.bmr(), view.tdee()), view.dailyCalorieTarget());
        assertEquals(250, view.dailyExerciseBurnTarget());
        assertEquals(List.of("膝关节不适"), view.jointRestrictions());

        // 校验全部三级运动消耗梯度（选项 A）
        UserHealthProfile p = new UserHealthProfile();
        p.setGender("MALE");
        p.setBirthDate(LocalDate.now().minusYears(25));
        p.setHeightCm(BigDecimal.valueOf(175));
        p.setWeightKg(BigDecimal.valueOf(76));
        p.setActivityLevel("LIGHT");
        p.setJointRestrictionsJson("[]");

        p.setGoalType("FAT_LOSS");
        p.setFitnessLevel("BEGINNER"); healthProfileService.recalculateBaseline(p, false); assertEquals(250, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("INTERMEDIATE"); healthProfileService.recalculateBaseline(p, false); assertEquals(300, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("ADVANCED"); healthProfileService.recalculateBaseline(p, false); assertEquals(350, p.getDailyExerciseBurnTarget());

        p.setGoalType("MUSCLE_GAIN");
        p.setFitnessLevel("BEGINNER"); healthProfileService.recalculateBaseline(p, false); assertEquals(200, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("INTERMEDIATE"); healthProfileService.recalculateBaseline(p, false); assertEquals(250, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("ADVANCED"); healthProfileService.recalculateBaseline(p, false); assertEquals(300, p.getDailyExerciseBurnTarget());

        p.setGoalType("BLOOD_SUGAR_CONTROL");
        p.setFitnessLevel("BEGINNER"); healthProfileService.recalculateBaseline(p, false); assertEquals(200, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("INTERMEDIATE"); healthProfileService.recalculateBaseline(p, false); assertEquals(240, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("ADVANCED"); healthProfileService.recalculateBaseline(p, false); assertEquals(280, p.getDailyExerciseBurnTarget());

        p.setGoalType("BALANCED");
        p.setFitnessLevel("BEGINNER"); healthProfileService.recalculateBaseline(p, false); assertEquals(150, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("INTERMEDIATE"); healthProfileService.recalculateBaseline(p, false); assertEquals(200, p.getDailyExerciseBurnTarget());
        p.setFitnessLevel("ADVANCED"); healthProfileService.recalculateBaseline(p, false); assertEquals(250, p.getDailyExerciseBurnTarget());
    }

    @Test
    void testBodyMetricAbnormalGlucoseRestoresMaintenance() {
        UserHealthProfile p = baseFatLossProfile(1L, 175, 76, 2000, 1729, 2377);
        when(profileRepo.findByUserId(1L)).thenReturn(Optional.of(p));
        when(bodyMetricRepo.findTopByUserIdOrderByRecordDateDesc(1L)).thenReturn(Optional.empty());
        when(bodyMetricRepo.findByUserIdAndRecordDate(eq(1L), any())).thenReturn(Optional.empty());

        BodyMetricView res = healthProfileService.recordBodyMetric(1L, new BodyMetricRequest(
                LocalDate.now(), BigDecimal.valueOf(75.5), BigDecimal.valueOf(84), BigDecimal.valueOf(7.8), "空腹测"
        ));
        assertTrue(res.extremeRiskFlag());
        assertEquals(2377, p.getDailyCalorieTarget());
        assertEquals(2, p.getVersion());

        ArgumentCaptor<HealthProfileHistory> histCap = ArgumentCaptor.forClass(HealthProfileHistory.class);
        verify(historyRepo).save(histCap.capture());
        assertEquals("FEEDBACK_UPDATE", histCap.getValue().getTriggerType());
    }

    @Test
    void testColdStartAndInterventionLockArbitration() {
        UserHealthProfile p = baseFatLossProfile(4L, 175, 76, 2027, 1729, 2377);
        when(profileRepo.findByUserId(4L)).thenReturn(Optional.of(p));

        // 1) 7 天锁定期优先于冷启动（即使只有 2 天打卡，也先返回锁定期 409）
        HealthProfileHistory lockHist = new HealthProfileHistory();
        lockHist.setTriggerType("DIETITIAN_INTERVENTION");
        lockHist.setCreatedAt(LocalDateTime.now().minusHours(72));
        when(historyRepo.findTopByUserIdAndTriggerTypeOrderByCreatedAtDesc(4L, "DIETITIAN_INTERVENTION"))
                .thenReturn(Optional.of(lockHist));

        BusinessException lockEx = assertThrows(BusinessException.class,
                () -> healthProfileService.runDynamicCalibration(4L));
        assertEquals(409, lockEx.getCode());
        assertTrue(lockEx.getMessage().contains("4 天"));

        // 2) 无锁定期，去重并集只有 4 天打卡 => 冷启动 409
        when(historyRepo.findTopByUserIdAndTriggerTypeOrderByCreatedAtDesc(4L, "DIETITIAN_INTERVENTION"))
                .thenReturn(Optional.empty());
        LocalDate today = LocalDate.now();
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(4L))
                .thenReturn(List.of(today, today.minusDays(1), today.minusDays(2)));
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(4L))
                .thenReturn(List.of(today.minusDays(1), today.minusDays(3)));

        BusinessException coldEx = assertThrows(BusinessException.class,
                () -> healthProfileService.runDynamicCalibration(4L));
        assertEquals(409, coldEx.getCode());
        assertTrue(coldEx.getMessage().contains("4/5"));
    }

    @Test
    void testCalibrationR1WithRpeAndIndependentMetrics() {
        UserHealthProfile p = baseFatLossProfile(4L, 175, 76, 1740, 1729, 2377);
        p.setDailyExerciseBurnTarget(250);
        when(profileRepo.findByUserId(4L)).thenReturn(Optional.of(p));
        when(historyRepo.findTopByUserIdAndTriggerTypeOrderByCreatedAtDesc(4L, "DIETITIAN_INTERVENTION"))
                .thenReturn(Optional.empty());

        LocalDate today = LocalDate.now();
        List<LocalDate> fiveDays = List.of(
                today, today.minusDays(1), today.minusDays(2), today.minusDays(3), today.minusDays(4)
        );
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(4L)).thenReturn(fiveDays);
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(4L)).thenReturn(List.of());
        // 饮食记录为空，但体重有 2 条骤降记录 => 独立触发 R4
        when(dietCheckinRepo.findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(4L, today.minusDays(13), today))
                .thenReturn(List.of());

        ExerciseCheckinLog e1 = exLog("MODERATE", 4, null);
        ExerciseCheckinLog e2 = exLog("MODERATE", 5, null);
        ExerciseCheckinLog e3 = exLog("EASY", 2, null);
        ExerciseCheckinLog e4 = exLog("EASY", 2, null);
        ExerciseCheckinLog e5 = exLog("EASY", 2, null);
        when(exerciseCheckinRepo.findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(4L, today.minusDays(13), today))
                .thenReturn(List.of(e1, e2, e3, e4, e5));

        BodyMetricLog m1 = new BodyMetricLog();
        m1.setRecordDate(today.minusDays(10));
        m1.setWeightKg(BigDecimal.valueOf(76.0));
        BodyMetricLog m2 = new BodyMetricLog();
        m2.setRecordDate(today);
        m2.setWeightKg(BigDecimal.valueOf(74.0));
        when(bodyMetricRepo.findByUserIdAndRecordDateBetweenOrderByRecordDateAsc(4L, today.minusDays(13), today))
                .thenReturn(List.of(m1, m2));

        ProfileView view = healthProfileService.runDynamicCalibration(4L);
        // R1 命中（2 次 RPE>=4 且共 5 次），R2 不得再触发
        assertEquals(213, view.dailyExerciseBurnTarget());
        // R4 命中（无饮食打卡时仍评估体重骤降）：round(1740 * 1.05) = 1827
        assertEquals(1827, view.dailyCalorieTarget());
        // 验证宏量克数已重算
        assertEquals(BigDecimal.valueOf(182.7), view.carbTargetG());
    }

    @Test
    void testJointDiscomfortNormalizationAndImmediateSnapshot() {
        assertEquals("膝关节不适", HealthProfileService.normalizeDiscomfortTag("膝关节"));
        assertEquals("踝关节不适", HealthProfileService.normalizeDiscomfortTag("踝关节"));
        assertEquals("腰部劳损", HealthProfileService.normalizeDiscomfortTag("腰部"));
        assertEquals("肩袖损伤", HealthProfileService.normalizeDiscomfortTag("肩部"));
        assertEquals("手腕不适", HealthProfileService.normalizeDiscomfortTag("手腕"));
        assertNull(HealthProfileService.normalizeDiscomfortTag("无"));

        UserHealthProfile p = baseFatLossProfile(4L, 175, 76, 2000, 1729, 2377);
        when(profileRepo.findByUserId(4L)).thenReturn(Optional.of(p));

        checkinFeedbackService.recordExerciseCheckin(4L, new ExerciseCheckinRequest(
                LocalDate.now(), null, "户外慢跑", 25, BigDecimal.valueOf(8.0), "HARD", 4, "膝关节", null
        ));

        assertEquals("[\"膝关节不适\"]", p.getJointRestrictionsJson());
        assertEquals(2, p.getVersion());
        ArgumentCaptor<HealthProfileHistory> cap = ArgumentCaptor.forClass(HealthProfileHistory.class);
        verify(historyRepo).save(cap.capture());
        assertEquals("FEEDBACK_UPDATE", cap.getValue().getTriggerType());
        assertTrue(cap.getValue().getTriggerReason().contains("膝关节不适"));
    }

    @Test
    void testPlanColdStartAuditAndDislikeAndReplace() {
        UserHealthProfile p = baseFatLossProfile(4L, 175, 76, 2000, 1729, 2377);
        when(profileRepo.findByUserId(4L)).thenReturn(Optional.of(p));
        when(foodRepo.findByEnabledOrderByIdAsc(1)).thenReturn(sampleFoods());
        when(exerciseRepo.findByEnabledOrderByIdAsc(1)).thenReturn(sampleExercises());
        when(feedbackRepo.findByUserId(4L)).thenReturn(List.of());
        when(feedbackRepo.findByUserIdAndFoodId(eq(4L), anyLong())).thenReturn(Optional.empty());
        when(dietPlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenReturn(List.of());
        when(exercisePlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenReturn(List.of());
        when(foodRepo.findAllById(any())).thenReturn(sampleFoods());
        when(exerciseRepo.findAllById(any())).thenReturn(sampleExercises());

        // 1) 冷启动 (<5 天) 直接走 LOCAL_FALLBACK，不调 DeepSeek
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(4L)).thenReturn(List.of(LocalDate.now()));
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(4L)).thenReturn(List.of());

        JointPlanView coldView = planGenerationService.generateJointPlan(4L, new GeneratePlanRequest(LocalDate.now(), true, null));
        assertEquals("LOCAL_FALLBACK", coldView.generationProvider());
        assertTrue(coldView.fallbackReason().contains("冷启动"));
        verify(deepSeekClient, never()).generateJsonPlan(anyString(), anyString());

        // 2) 满 5 天，DeepSeek 返回 1 个虚构/越界 foodId=999，校验拦截计数=1 并记录自估与真实总热量
        LocalDate t = LocalDate.now();
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(4L))
                .thenReturn(List.of(t, t.minusDays(1), t.minusDays(2), t.minusDays(3), t.minusDays(4)));
        when(deepSeekClient.isConfigured()).thenReturn(true);
        when(deepSeekClient.getModelName()).thenReturn("deepseek-chat");
        String mockJson = """
                {
                  "dietNote": "协同方案",
                  "exerciseNote": "低冲击",
                  "estimatedTotalCalories": 1560,
                  "meals": [
                    {"mealType": "BREAKFAST", "foodId": 1, "portionG": 200, "reason": "r1"},
                    {"mealType": "LUNCH", "foodId": 2, "portionG": 150, "reason": "r2"},
                    {"mealType": "DINNER", "foodId": 3, "portionG": 150, "reason": "r3"},
                    {"mealType": "SNACK", "foodId": 4, "portionG": 100, "reason": "r4"},
                    {"mealType": "DINNER", "foodId": 999, "portionG": 150, "reason": "invalid"}
                  ],
                  "exercises": [
                    {"exerciseId": 1, "timeSlot": "EVENING", "durationMin": 30, "reason": "ok"}
                  ]
                }
                """;
        when(deepSeekClient.generateJsonPlan(anyString(), anyString()))
                .thenReturn(new DeepSeekClient.DeepSeekResult(true, mockJson, 320, null));

        JointPlanView dsView = planGenerationService.generateJointPlan(4L, new GeneratePlanRequest(LocalDate.now(), true, null));
        assertEquals("DEEPSEEK", dsView.generationProvider());
        assertEquals(1560, dsView.llmEstimatedCalories());
        assertEquals(1, dsView.blockedInvalidCount());
        assertNotNull(dsView.verifiedCalories());
        assertEquals(dsView.dietPlan().plannedCalories(), dsView.verifiedCalories());

        // 3) DISLIKE_AND_REPLACE 同事务更新偏好分并替换菜品
        DietPlan plan = new DietPlan();
        plan.setId(10L);
        plan.setUserId(4L);
        plan.setPlanDate(t);
        DietPlanItem oldItem = new DietPlanItem();
        oldItem.setId(100L);
        oldItem.setPlanId(10L);
        oldItem.setMealType("LUNCH");
        oldItem.setFoodId(2L);
        oldItem.setPortionG(150);
        when(dietPlanItemRepo.findById(100L)).thenReturn(Optional.of(oldItem));
        when(dietPlanRepo.findById(10L)).thenReturn(Optional.of(plan));
        when(dietPlanItemRepo.findByPlanIdOrderByIdAsc(10L)).thenReturn(List.of(oldItem));

        planGenerationService.feedbackDietItem(4L, 100L, "DISLIKE_AND_REPLACE");
        ArgumentCaptor<UserFoodFeedback> fbCap = ArgumentCaptor.forClass(UserFoodFeedback.class);
        verify(feedbackRepo, atLeastOnce()).save(fbCap.capture());
        assertTrue(fbCap.getAllValues().stream().anyMatch(
                fb -> Long.valueOf(2L).equals(fb.getFoodId())
                        && fb.getSkipCount() == 1
                        && fb.getPreferenceScore().compareTo(BigDecimal.valueOf(-0.60)) == 0
        ));
        assertNotEquals(2L, oldItem.getFoodId());
    }

    @Test
    void testDietitianRbacBmrGuardAndRiskSorting() {
        // 模拟 dietitian2 (99/3) 已审核通过仅测归属隔离，dietitian1 (2) 已审核通过
        DietitianProfile approved = new DietitianProfile();
        approved.setAuditStatus("APPROVED");
        when(dietitianProfileRepo.findByUserId(99L)).thenReturn(Optional.of(approved));
        when(dietitianProfileRepo.findByUserId(3L)).thenReturn(Optional.of(approved));
        when(dietitianProfileRepo.findByUserId(2L)).thenReturn(Optional.of(approved));

        // 1) 无绑定学员时不再回退 findAll()
        when(profileRepo.findByBoundDietitianId(99L)).thenReturn(List.of());
        List<Map<String, Object>> empty = dietitianService.getDietitianPatients(99L, false);
        assertTrue(empty.isEmpty());
        verify(profileRepo, never()).findAll();

        // 2) 越权查看详情与干预均返回 403
        UserHealthProfile p4 = baseFatLossProfile(4L, 175, 76, 2000, 1729, 2377);
        p4.setBoundDietitianId(2L);
        SysUser u4 = new SysUser(); u4.setId(4L); u4.setUsername("user1"); u4.setNickname("张同学");
        when(profileRepo.findByUserId(4L)).thenReturn(Optional.of(p4));
        when(userRepo.findById(4L)).thenReturn(Optional.of(u4));

        BusinessException detail403 = assertThrows(BusinessException.class,
                () -> dietitianService.getPatientDetail(3L, false, 4L));
        assertEquals(403, detail403.getCode());

        BusinessException intervene403 = assertThrows(BusinessException.class,
                () -> dietitianService.interveneUserProfile(3L, false,
                        new DietitianInterventionRequest(4L, 1800, 250, 40, 35, 25, null, "test")));
        assertEquals(403, intervene403.getCode());

        // 3) 人工干预热量低于 BMR 返回 400 并带上 BMR 数值
        BusinessException bmrEx = assertThrows(BusinessException.class,
                () -> dietitianService.interveneUserProfile(2L, false,
                        new DietitianInterventionRequest(4L, 1500, 250, 40, 35, 25, null, "过低")));
        assertEquals(400, bmrEx.getCode());
        assertTrue(bmrEx.getMessage().contains("1729"));

        // 4) 高风险学员置顶排序
        UserHealthProfile p5 = baseFatLossProfile(5L, 170, 65, 1900, 1550, 2130);
        p5.setBoundDietitianId(2L);
        SysUser u5 = new SysUser(); u5.setId(5L); u5.setUsername("user2"); u5.setNickname("王同学");
        when(profileRepo.findByBoundDietitianId(2L)).thenReturn(List.of(p5, p4));
        when(userRepo.findById(5L)).thenReturn(Optional.of(u5));
        when(dietCheckinRepo.findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(anyLong(), any()))
                .thenReturn(buildFullWeekDietLogs());
        when(exerciseCheckinRepo.findByUserIdAndCheckinDateGreaterThanEqualOrderByCheckinDateAsc(anyLong(), any()))
                .thenReturn(buildFullWeekExLogs());
        when(bodyMetricRepo.findByUserIdAndRecordDateGreaterThanEqualOrderByRecordDateAsc(anyLong(), any()))
                .thenReturn(List.of());
        when(bodyMetricRepo.findByUserIdAndRecordDateBetweenOrderByRecordDateAsc(anyLong(), any(), any()))
                .thenReturn(List.of());
        when(exerciseCheckinRepo.findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(eq(5L), any(), any()))
                .thenReturn(List.of());
        when(exerciseCheckinRepo.findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(eq(4L), any(), any()))
                .thenReturn(List.of(exLog("HARD", 4, "膝关节")));

        List<Map<String, Object>> sorted = dietitianService.getDietitianPatients(2L, false);
        assertEquals(2, sorted.size());
        assertEquals(4L, sorted.get(0).get("userId"));
        assertTrue((Boolean) sorted.get(0).get("highRisk"));
        assertEquals("HIGH", sorted.get(0).get("riskLevel"));
        assertFalse((Boolean) sorted.get(1).get("highRisk"));
        assertEquals("NORMAL", sorted.get(1).get("riskLevel"));
    }

    @Test
    void testSecurityAndDeleteProtectionFixes() {
        // 1) DeepSeekProperties 默认空且排除占位符
        DeepSeekProperties props = new DeepSeekProperties();
        assertEquals("", props.getApiKey());
        assertFalse(props.isConfigured());
        props.setApiKey("your-deepseek-api-key");
        assertFalse(props.isConfigured());
        props.setApiKey("sk-valid-test-key");
        assertTrue(props.isConfigured());

        // 2) 未审核通过的营养师（PENDING）拦截所有工作台接口
        DietitianProfile pending = new DietitianProfile();
        pending.setAuditStatus("PENDING");
        when(dietitianProfileRepo.findByUserId(3L)).thenReturn(Optional.of(pending));
        BusinessException pendingEx = assertThrows(BusinessException.class,
                () -> dietitianService.getDietitianPatients(3L, false));
        assertEquals(403, pendingEx.getCode());
        BusinessException pendingConsultEx = assertThrows(BusinessException.class,
                () -> dietitianService.getDietitianConsultations(3L, false));
        assertEquals(403, pendingConsultEx.getCode());

        // 3) 打卡 fromPlanItemId 水平越权校验
        DietPlan otherDietPlan = new DietPlan();
        otherDietPlan.setId(10L);
        otherDietPlan.setUserId(4L);
        DietPlanItem otherDietItem = new DietPlanItem();
        otherDietItem.setId(100L);
        otherDietItem.setPlanId(10L);
        when(dietPlanItemRepo.findById(100L)).thenReturn(Optional.of(otherDietItem));
        when(dietPlanRepo.findById(10L)).thenReturn(Optional.of(otherDietPlan));
        BusinessException diet403 = assertThrows(BusinessException.class,
                () -> checkinFeedbackService.recordDietCheckin(5L, new DietCheckinRequest(
                        LocalDate.now(), "LUNCH", null, "自定义", 100, BigDecimal.valueOf(200),
                        null, null, null, 3, 100L
                )));
        assertEquals(403, diet403.getCode());

        ExercisePlan otherExPlan = new ExercisePlan();
        otherExPlan.setId(20L);
        otherExPlan.setUserId(4L);
        ExercisePlanItem otherExItem = new ExercisePlanItem();
        otherExItem.setId(200L);
        otherExItem.setPlanId(20L);
        when(exercisePlanItemRepo.findById(200L)).thenReturn(Optional.of(otherExItem));
        when(exercisePlanRepo.findById(20L)).thenReturn(Optional.of(otherExPlan));
        BusinessException ex403 = assertThrows(BusinessException.class,
                () -> checkinFeedbackService.recordExerciseCheckin(5L, new ExerciseCheckinRequest(
                        LocalDate.now(), null, "快走", 20, BigDecimal.valueOf(4.0), "EASY", 2, "无", 200L
                )));
        assertEquals(403, ex403.getCode());

        // 4) 管理员删除被引用食物/运动 => 自动软停用；无引用 => 物理删除
        FoodItem fRef = food(1L, "燕麦", "BREAKFAST", 88);
        when(foodRepo.findById(1L)).thenReturn(Optional.of(fRef));
        when(dietPlanItemRepo.existsByFoodId(1L)).thenReturn(true);
        when(foodRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        String fRefMsg = adminService.deleteFood(1L);
        assertEquals(0, fRef.getEnabled());
        assertTrue(fRefMsg.contains("安全停用"));
        verify(foodRepo, never()).delete(fRef);

        FoodItem fFree = food(9L, "临时食物", "SNACK", 50);
        when(foodRepo.findById(9L)).thenReturn(Optional.of(fFree));
        when(dietPlanItemRepo.existsByFoodId(9L)).thenReturn(false);
        when(feedbackRepo.existsByFoodId(9L)).thenReturn(false);
        String fFreeMsg = adminService.deleteFood(9L);
        assertEquals("已删除", fFreeMsg);
        verify(foodRepo).delete(fFree);

        ExerciseItem exRef = sampleExercises().get(0);
        when(exerciseRepo.findById(1L)).thenReturn(Optional.of(exRef));
        when(exercisePlanItemRepo.existsByExerciseId(1L)).thenReturn(true);
        when(exerciseRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        String exRefMsg = adminService.deleteExercise(1L);
        assertEquals(0, exRef.getEnabled());
        assertTrue(exRefMsg.contains("安全停用"));
        verify(exerciseRepo, never()).delete(exRef);
    }

    @Test
    void testAdminFiltersStatsConsistencyAndConsultApprovalCheck() {
        // 1) createConsultation 拦截未审核营养师
        DietitianProfile pending = new DietitianProfile();
        pending.setAuditStatus("PENDING");
        when(dietitianProfileRepo.findByUserId(3L)).thenReturn(Optional.of(pending));
        BusinessException consultEx = assertThrows(BusinessException.class,
                () -> dietitianService.createConsultation(4L, 3L, "咨询标题", "咨询内容"));
        assertEquals(400, consultEx.getCode());
        assertTrue(consultEx.getMessage().contains("尚未审核通过"));

        // 2) getDashboardStats 全表统计口径一致（即使 recentAiLogs 仅返回 1 条）
        AiGenerationLog l1 = new AiGenerationLog();
        l1.setProvider("DEEPSEEK");
        l1.setLlmEstimatedCalories(1500);
        l1.setVerifiedCalories(1400);
        l1.setBlockedInvalidCount(1);
        AiGenerationLog l2 = new AiGenerationLog();
        l2.setProvider("LOCAL_FALLBACK");
        l2.setVerifiedCalories(1350);
        l2.setBlockedInvalidCount(0);
        AiGenerationLog l3 = new AiGenerationLog();
        l3.setProvider("LOCAL_FALLBACK");
        l3.setVerifiedCalories(1420);
        l3.setBlockedInvalidCount(2);

        when(aiLogRepo.findTop30ByOrderByCreatedAtDesc()).thenReturn(List.of(l1));
        when(aiLogRepo.findAll()).thenReturn(List.of(l1, l2, l3));
        when(aiLogRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(l1, l2, l3));
        Map<String, Object> stats = adminService.getDashboardStats();
        assertEquals(1L, stats.get("deepSeekCount"));
        assertEquals(2L, stats.get("fallbackCount"));
        assertEquals(100.0, stats.get("avgCalorieCorrectionKcal"));
        assertEquals(3, stats.get("totalBlockedInvalidCount"));

        // 3) 日志/食物/运动筛选
        List<AiGenerationLog> filteredLogs = adminService.listAiLogs("LOCAL_FALLBACK", 1);
        assertEquals(1, filteredLogs.size());
        assertEquals("LOCAL_FALLBACK", filteredLogs.get(0).getProvider());

        FoodItem f1 = food(1L, "蒸杂粮米饭", "LUNCH", 116);
        f1.setCategory("主食"); f1.setEnabled(1);
        FoodItem f2 = food(2L, "鸡胸肉", "LUNCH", 133);
        f2.setCategory("肉蛋奶"); f2.setEnabled(0);
        when(foodRepo.findAll()).thenReturn(List.of(f2, f1));
        assertEquals(1, adminService.listAdminFoods("杂粮", "主食", 1).size());
        assertEquals(1, adminService.listAdminFoods(null, null, 0).size());

        ExerciseItem e1 = sampleExercises().get(0);
        when(exerciseRepo.findAll()).thenReturn(List.of(e1));
        assertEquals(1, adminService.listAdminExercises("快走", "CARDIO", "MEDIUM", 1).size());
        assertEquals(0, adminService.listAdminExercises(null, "CARDIO", "HIGH", 1).size());
    }

    @Test
    void testNoDuplicateStaplesAndDietCalorieScaling() {
        UserHealthProfile p = baseFatLossProfile(10L, 176, 75, 1900, 1700, 2350);
        when(profileRepo.findByUserId(10L)).thenReturn(Optional.of(p));
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(10L)).thenReturn(List.of());
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(10L)).thenReturn(List.of());
        when(feedbackRepo.findByUserId(10L)).thenReturn(List.of());
        when(feedbackRepo.findByUserIdAndFoodId(eq(10L), anyLong())).thenReturn(Optional.empty());
        List<DietPlanItem> savedDietItems = new ArrayList<>();
        List<ExercisePlanItem> savedExItems = new ArrayList<>();
        when(dietPlanItemRepo.save(any())).thenAnswer(inv -> {
            DietPlanItem it = inv.getArgument(0);
            savedDietItems.add(it);
            return it;
        });
        when(exercisePlanItemRepo.save(any())).thenAnswer(inv -> {
            ExercisePlanItem it = inv.getArgument(0);
            savedExItems.add(it);
            return it;
        });
        when(dietPlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenAnswer(inv -> new ArrayList<>(savedDietItems));
        when(exercisePlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenAnswer(inv -> new ArrayList<>(savedExItems));

        List<FoodItem> foods = List.of(
                foodWithCat(1L, "燕麦粥", "主食", "BREAKFAST", 88, 220, "[]"),
                foodWithCat(2L, "水煮蛋", "肉蛋奶", "BREAKFAST", 144, 100, "[]"),
                foodWithCat(3L, "蒸杂粮米饭", "主食", "LUNCH,DINNER", 116, 150, "[]"),
                foodWithCat(4L, "白米饭", "主食", "LUNCH,DINNER", 116, 150, "[]"),
                foodWithCat(5L, "香煎鸡胸肉", "肉蛋奶", "LUNCH,DINNER", 133, 150, "[]"),
                foodWithCat(6L, "西兰花", "蔬菜水果", "LUNCH,DINNER", 34, 180, "[]"),
                foodWithCat(7L, "清蒸鲈鱼", "肉蛋奶", "LUNCH,DINNER", 105, 150, "[]"),
                foodWithCat(8L, "凉拌黄瓜", "蔬菜水果", "LUNCH,DINNER", 16, 150, "[]"),
                foodWithCat(9L, "紫薯", "主食", "LUNCH,DINNER", 82, 150, "[]"),
                foodWithCat(10L, "无糖酸奶", "肉蛋奶", "SNACK", 72, 180, "[]")
        );
        when(foodRepo.findByEnabledOrderByIdAsc(1)).thenReturn(foods);
        when(foodRepo.findAllById(any())).thenReturn(foods);
        when(exerciseRepo.findByEnabledOrderByIdAsc(1)).thenReturn(sampleExercises());
        when(exerciseRepo.findAllById(any())).thenReturn(sampleExercises());

        JointPlanView view = planGenerationService.generateJointPlan(
                10L, new GeneratePlanRequest(LocalDate.now(), false, null));

        // 验证非空、同餐次无双主食且午晚餐包含主食+蛋白+蔬果均衡结构
        assertTrue(view.dietPlan().items().size() >= 6, "饮食条目数不应为空");
        Map<String, Long> stapleCountByMeal = new HashMap<>();
        Map<String, Set<String>> catsByMeal = new HashMap<>();
        for (var item : view.dietPlan().items()) {
            FoodItem f = foods.stream().filter(x -> x.getId().equals(item.foodId())).findFirst().orElseThrow();
            catsByMeal.computeIfAbsent(item.mealType(), k -> new HashSet<>()).add(f.getCategory());
            if ("主食".equals(f.getCategory())) {
                stapleCountByMeal.merge(item.mealType(), 1L, Long::sum);
            }
            assertTrue(item.portionG() >= 20 && item.portionG() <= 500, "克重越界: " + item.portionG());
            assertEquals(0, item.portionG() % 5, "克重应为 5g 的倍数: " + item.portionG());
        }
        for (var entry : stapleCountByMeal.entrySet()) {
            assertTrue(entry.getValue() <= 1, "餐次 " + entry.getKey() + " 存在多道主食");
        }
        assertTrue(catsByMeal.getOrDefault("LUNCH", Set.of()).containsAll(Set.of("主食", "肉蛋奶", "蔬菜水果")),
                "午餐应包含主食+蛋白+蔬果，实际=" + catsByMeal.get("LUNCH"));
        assertTrue(catsByMeal.getOrDefault("DINNER", Set.of()).containsAll(Set.of("主食", "肉蛋奶", "蔬菜水果")),
                "晚餐应包含主食+蛋白+蔬果，实际=" + catsByMeal.get("DINNER"));

        // 验证总热量落在 [max(bmr, 0.90*target), 1.05*target] 内
        int planned = view.dietPlan().plannedCalories();
        int minCal = Math.max(1700, (int) Math.round(1900 * 0.90));
        int maxCal = (int) Math.round(1900 * 1.05);
        assertTrue(planned >= minCal && planned <= maxCal,
                "饮食热量未落入目标区间: planned=" + planned + ", range=[" + minCal + "," + maxCal + "]");
        // 验证后端说明已中文化
        assertFalse(view.dietPlan().note().contains("FAT_LOSS"));
        assertTrue(view.dietPlan().note().contains("科学减脂"));
    }

    @Test
    void testAutoSnackSupplementsHighCalorieGapWithAllergenFilter() {
        UserHealthProfile p = baseFatLossProfile(11L, 180, 80, 2200, 1750, 2500);
        p.setAllergensJson("[\"花生\"]");
        when(profileRepo.findByUserId(11L)).thenReturn(Optional.of(p));
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(11L)).thenReturn(List.of());
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(11L)).thenReturn(List.of());
        when(feedbackRepo.findByUserId(11L)).thenReturn(List.of());
        when(feedbackRepo.findByUserIdAndFoodId(eq(11L), anyLong())).thenReturn(Optional.empty());
        List<DietPlanItem> savedDietItems = new ArrayList<>();
        List<ExercisePlanItem> savedExItems = new ArrayList<>();
        when(dietPlanItemRepo.save(any())).thenAnswer(inv -> {
            DietPlanItem it = inv.getArgument(0);
            savedDietItems.add(it);
            return it;
        });
        when(exercisePlanItemRepo.save(any())).thenAnswer(inv -> {
            ExercisePlanItem it = inv.getArgument(0);
            savedExItems.add(it);
            return it;
        });
        when(dietPlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenAnswer(inv -> new ArrayList<>(savedDietItems));
        when(exercisePlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenAnswer(inv -> new ArrayList<>(savedExItems));

        // 所有正餐菜品热量极低且默认克重小，即使放大至上限仍缺口 >150 kcal
        List<FoodItem> foods = List.of(
                foodWithCat(1L, "清粥", "主食", "BREAKFAST", 40, 150, "[]"),
                foodWithCat(2L, "蔬菜沙拉", "蔬菜水果", "LUNCH", 30, 150, "[]"),
                foodWithCat(3L, "冬瓜汤", "饮品汤品", "DINNER", 25, 180, "[]"),
                foodWithCat(4L, "花生酱", "豆制品坚果", "SNACK", 580, 40, "[\"花生\"]"),
                foodWithCat(5L, "原味核桃仁", "豆制品坚果", "SNACK", 620, 30, "[]"),
                foodWithCat(6L, "香蕉", "蔬菜水果", "SNACK", 93, 120, "[]")
        );
        when(foodRepo.findByEnabledOrderByIdAsc(1)).thenReturn(foods);
        when(foodRepo.findAllById(any())).thenReturn(foods);
        when(exerciseRepo.findByEnabledOrderByIdAsc(1)).thenReturn(sampleExercises());
        when(exerciseRepo.findAllById(any())).thenReturn(sampleExercises());

        JointPlanView view = planGenerationService.generateJointPlan(
                11L, new GeneratePlanRequest(LocalDate.now(), false, null));

        // 过敏原花生必须被硬过滤
        assertTrue(view.dietPlan().items().stream().noneMatch(i -> Long.valueOf(4L).equals(i.foodId())));
        // 触发自动补加餐
        assertTrue(view.dietPlan().items().stream()
                .anyMatch(i -> "SNACK".equals(i.mealType()) && i.recommendReason().contains("自动补足")));
    }

    @Test
    void testReplaceSingleDietItemMatchesCaloriesAndAvoidsDuplicateStaple() {
        UserHealthProfile p = baseFatLossProfile(12L, 175, 72, 1800, 1650, 2250);
        when(profileRepo.findByUserId(12L)).thenReturn(Optional.of(p));
        when(feedbackRepo.findByUserId(12L)).thenReturn(List.of());
        when(feedbackRepo.findByUserIdAndFoodId(eq(12L), anyLong())).thenReturn(Optional.empty());

        FoodItem staple = foodWithCat(1L, "蒸杂粮米饭", "主食", "LUNCH", 116, 150, "[]");
        FoodItem oldChicken = foodWithCat(2L, "香煎鸡胸肉", "肉蛋奶", "LUNCH", 133, 180, "[]");
        FoodItem altStaple = foodWithCat(3L, "白米饭", "主食", "LUNCH", 116, 150, "[]");
        FoodItem altFish = foodWithCat(4L, "清蒸鲈鱼", "肉蛋奶", "LUNCH", 105, 100, "[]");
        List<FoodItem> allFoods = List.of(staple, oldChicken, altStaple, altFish);
        when(foodRepo.findByEnabledOrderByIdAsc(1)).thenReturn(allFoods);
        when(foodRepo.findAllById(any())).thenReturn(allFoods);

        DietPlan plan = new DietPlan();
        plan.setId(50L);
        plan.setUserId(12L);
        plan.setPlanDate(LocalDate.now());
        plan.setTargetCalories(1800);

        DietPlanItem stapleItem = new DietPlanItem();
        stapleItem.setId(501L);
        stapleItem.setPlanId(50L);
        stapleItem.setMealType("LUNCH");
        stapleItem.setFoodId(1L);
        stapleItem.setPortionG(150);
        stapleItem.setCalories(BigDecimal.valueOf(174.0));

        DietPlanItem chickenItem = new DietPlanItem();
        chickenItem.setId(502L);
        chickenItem.setPlanId(50L);
        chickenItem.setMealType("LUNCH");
        chickenItem.setFoodId(2L);
        chickenItem.setPortionG(180);
        chickenItem.setCalories(BigDecimal.valueOf(239.4));

        when(dietPlanRepo.findById(50L)).thenReturn(Optional.of(plan));
        when(dietPlanItemRepo.findById(502L)).thenReturn(Optional.of(chickenItem));
        when(dietPlanItemRepo.findByPlanIdOrderByIdAsc(50L)).thenReturn(List.of(stapleItem, chickenItem));

        planGenerationService.feedbackDietItem(12L, 502L, "DISLIKE_AND_REPLACE");

        // 同餐次已有主食，换菜应避开 altStaple(3L) 选择 altFish(4L)
        assertEquals(4L, chickenItem.getFoodId());
        // 按 239.4 / 1.05 ≈ 228g -> 5g 步长 230g（而非默认 100g）
        assertEquals(230, chickenItem.getPortionG());
        assertTrue(Math.abs(chickenItem.getCalories().doubleValue() - 239.4) < 10.0);
    }

    @Test
    void testExerciseDurationScalingAndPlanNoteAlignment() {
        UserHealthProfile p = baseFatLossProfile(13L, 163, 50, 1700, 1300, 1750);
        p.setGoalType("BALANCED");
        p.setFitnessLevel("INTERMEDIATE");
        p.setDailyExerciseBurnTarget(200);

        when(profileRepo.findByUserId(13L)).thenReturn(Optional.of(p));
        when(dietCheckinRepo.findDistinctCheckinDatesByUserId(13L)).thenReturn(List.of());
        when(exerciseCheckinRepo.findDistinctCheckinDatesByUserId(13L)).thenReturn(List.of());
        when(feedbackRepo.findByUserId(13L)).thenReturn(List.of());
        when(feedbackRepo.findByUserIdAndFoodId(eq(13L), anyLong())).thenReturn(Optional.empty());
        List<DietPlanItem> savedDietItems = new ArrayList<>();
        List<ExercisePlanItem> savedExItems = new ArrayList<>();
        when(dietPlanItemRepo.save(any())).thenAnswer(inv -> {
            DietPlanItem it = inv.getArgument(0);
            savedDietItems.add(it);
            return it;
        });
        when(exercisePlanItemRepo.save(any())).thenAnswer(inv -> {
            ExercisePlanItem it = inv.getArgument(0);
            savedExItems.add(it);
            return it;
        });
        when(dietPlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenAnswer(inv -> new ArrayList<>(savedDietItems));
        when(exercisePlanItemRepo.findByPlanIdOrderByIdAsc(anyLong())).thenAnswer(inv -> new ArrayList<>(savedExItems));
        when(foodRepo.findByEnabledOrderByIdAsc(1)).thenReturn(sampleFoods());
        when(foodRepo.findAllById(any())).thenReturn(sampleFoods());

        ExerciseItem ex1 = new ExerciseItem();
        ex1.setId(1L); ex1.setName("快走"); ex1.setCategory("CARDIO");
        ex1.setMetValue(BigDecimal.valueOf(4.3)); ex1.setIntensity("MEDIUM");
        ex1.setDefaultDurationMin(35); ex1.setLowImpact(1);
        ex1.setContraindicationsJson("[]"); ex1.setTagsJson("[]"); ex1.setEnabled(1);

        ExerciseItem ex2 = new ExerciseItem();
        ex2.setId(2L); ex2.setName("户外骑行"); ex2.setCategory("CARDIO");
        ex2.setMetValue(BigDecimal.valueOf(6.8)); ex2.setIntensity("MEDIUM");
        ex2.setDefaultDurationMin(35); ex2.setLowImpact(1);
        ex2.setContraindicationsJson("[]"); ex2.setTagsJson("[]"); ex2.setEnabled(1);

        List<ExerciseItem> exList = List.of(ex1, ex2);
        when(exerciseRepo.findByEnabledOrderByIdAsc(1)).thenReturn(exList);
        when(exerciseRepo.findAllById(any())).thenReturn(exList);

        JointPlanView view = planGenerationService.generateJointPlan(
                13L, new GeneratePlanRequest(LocalDate.now(), false, null));

        int burn = view.exercisePlan().plannedBurnCalories();
        assertFalse(view.exercisePlan().items().isEmpty(), "运动条目不应为空");
        assertTrue(burn >= 170 && burn <= 230, "运动消耗未落入 [170, 230]: " + burn);
        for (var exItem : view.exercisePlan().items()) {
            assertTrue(exItem.durationMin() >= 15 && exItem.durationMin() <= 60);
            assertEquals(0, exItem.durationMin() % 5);
            assertFalse(exItem.recommendReason().contains("INTERMEDIATE"));
        }
        assertTrue(view.exercisePlan().note().contains(burn + "kcal"),
                "plan_note(" + view.exercisePlan().note() + ") 与 plannedBurnCalories(" + burn + ") 不一致");
    }

    private UserHealthProfile baseFatLossProfile(Long userId, int height, int weight, int cal, int bmr, int tdee) {
        UserHealthProfile p = new UserHealthProfile();
        p.setId(userId);
        p.setUserId(userId);
        p.setGender("MALE");
        p.setBirthDate(LocalDate.now().minusYears(25));
        p.setHeightCm(BigDecimal.valueOf(height));
        p.setWeightKg(BigDecimal.valueOf(weight));
        p.setActivityLevel("LIGHT");
        p.setFitnessLevel("BEGINNER");
        p.setGoalType("FAT_LOSS");
        p.setBmi(BigDecimal.valueOf(weight / Math.pow(height / 100.0, 2)).setScale(2, java.math.RoundingMode.HALF_UP));
        p.setBmr(bmr);
        p.setTdee(tdee);
        p.setDailyCalorieTarget(cal);
        p.setDailyExerciseBurnTarget(250);
        p.setCarbRatio(40);
        p.setProteinRatio(35);
        p.setFatRatio(25);
        p.setCarbTargetG(BigDecimal.valueOf(200.0));
        p.setProteinTargetG(BigDecimal.valueOf(175.0));
        p.setFatTargetG(BigDecimal.valueOf(55.6));
        p.setAllergensJson("[]");
        p.setJointRestrictionsJson("[]");
        p.setPreferredExerciseTypesJson("[\"CARDIO\"]");
        p.setTagWeightsJson("{}");
        p.setVersion(1);
        return p;
    }

    private ExerciseCheckinLog exLog(String fatigue, int rpe, String discomfort) {
        ExerciseCheckinLog e = new ExerciseCheckinLog();
        e.setCheckinDate(LocalDate.now());
        e.setCaloriesBurned(BigDecimal.valueOf(200));
        e.setFatigueLevel(fatigue);
        e.setRpeScore(rpe);
        e.setDiscomfortPart(discomfort);
        return e;
    }

    private List<FoodItem> sampleFoods() {
        return List.of(
                food(1L, "燕麦牛奶粥", "BREAKFAST", 88),
                food(2L, "香煎鸡胸肉", "LUNCH,DINNER", 133),
                food(3L, "蒸紫薯", "LUNCH,DINNER", 82),
                food(4L, "无糖希腊酸奶", "SNACK", 72),
                food(5L, "清蒸鲈鱼", "LUNCH,DINNER", 105)
        );
    }

    private FoodItem food(Long id, String name, String mealTypes, int kcal) {
        return foodWithCat(id, name, "主食", mealTypes, kcal, 150, "[]");
    }

    private FoodItem foodWithCat(Long id, String name, String category, String mealTypes, int kcal, int defaultPortionG, String allergensJson) {
        FoodItem f = new FoodItem();
        f.setId(id);
        f.setName(name);
        f.setCategory(category);
        f.setMealTypes(mealTypes);
        f.setCaloriesPer100g(BigDecimal.valueOf(kcal));
        f.setCarbsPer100g(BigDecimal.valueOf(10));
        f.setProteinPer100g(BigDecimal.valueOf(10));
        f.setFatPer100g(BigDecimal.valueOf(2));
        f.setGiLevel("LOW");
        f.setDefaultPortionG(defaultPortionG);
        f.setTagsJson("[]");
        f.setAllergensJson(allergensJson);
        f.setEnabled(1);
        return f;
    }

    private List<ExerciseItem> sampleExercises() {
        ExerciseItem e = new ExerciseItem();
        e.setId(1L);
        e.setName("快走(6km/h)");
        e.setCategory("CARDIO");
        e.setMetValue(BigDecimal.valueOf(4.3));
        e.setIntensity("MEDIUM");
        e.setDefaultDurationMin(35);
        e.setLowImpact(1);
        e.setContraindicationsJson("[]");
        e.setTagsJson("[]");
        e.setEnabled(1);
        return List.of(e);
    }

    private List<DietCheckinLog> buildFullWeekDietLogs() {
        List<DietCheckinLog> list = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            DietCheckinLog d = new DietCheckinLog();
            d.setCheckinDate(LocalDate.now().minusDays(i));
            d.setCalories(BigDecimal.valueOf(1800));
            list.add(d);
        }
        return list;
    }

    private List<ExerciseCheckinLog> buildFullWeekExLogs() {
        List<ExerciseCheckinLog> list = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            ExerciseCheckinLog e = new ExerciseCheckinLog();
            e.setCheckinDate(LocalDate.now().minusDays(i));
            e.setCaloriesBurned(BigDecimal.valueOf(250));
            list.add(e);
        }
        return list;
    }
}

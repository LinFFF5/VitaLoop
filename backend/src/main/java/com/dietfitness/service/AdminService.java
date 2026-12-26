package com.dietfitness.service;

import com.dietfitness.common.BusinessException;
import com.dietfitness.dto.AuthDtos.UserView;
import com.dietfitness.entity.*;
import com.dietfitness.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AdminService {

    private final SysUserRepository userRepo;
    private final DietitianProfileRepository dietitianRepo;
    private final FoodItemRepository foodRepo;
    private final ExerciseItemRepository exerciseRepo;
    private final AiGenerationLogRepository aiLogRepo;
    private final HealthProfileHistoryRepository historyRepo;
    private final DietCheckinLogRepository dietCheckinRepo;
    private final ExerciseCheckinLogRepository exerciseCheckinRepo;
    private final DietPlanItemRepository dietPlanItemRepo;
    private final ExercisePlanItemRepository exercisePlanItemRepo;
    private final UserFoodFeedbackRepository feedbackRepo;

    public AdminService(
            SysUserRepository userRepo,
            DietitianProfileRepository dietitianRepo,
            FoodItemRepository foodRepo,
            ExerciseItemRepository exerciseRepo,
            AiGenerationLogRepository aiLogRepo,
            HealthProfileHistoryRepository historyRepo,
            DietCheckinLogRepository dietCheckinRepo,
            ExerciseCheckinLogRepository exerciseCheckinRepo,
            DietPlanItemRepository dietPlanItemRepo,
            ExercisePlanItemRepository exercisePlanItemRepo,
            UserFoodFeedbackRepository feedbackRepo
    ) {
        this.userRepo = userRepo;
        this.dietitianRepo = dietitianRepo;
        this.foodRepo = foodRepo;
        this.exerciseRepo = exerciseRepo;
        this.aiLogRepo = aiLogRepo;
        this.historyRepo = historyRepo;
        this.dietCheckinRepo = dietCheckinRepo;
        this.exerciseCheckinRepo = exerciseCheckinRepo;
        this.dietPlanItemRepo = dietPlanItemRepo;
        this.exercisePlanItemRepo = exercisePlanItemRepo;
        this.feedbackRepo = feedbackRepo;
    }

    public Map<String, Object> getDashboardStats() {
        List<AiGenerationLog> logs = aiLogRepo.findTop30ByOrderByCreatedAtDesc();
        List<AiGenerationLog> allLogs = aiLogRepo.findAll();
        long deepSeekCount = allLogs.stream().filter(l -> "DEEPSEEK".equals(l.getProvider())).count();
        long fallbackCount = allLogs.stream().filter(l -> "LOCAL_FALLBACK".equals(l.getProvider())).count();

        double avgCalorieCorrection = allLogs.stream()
                .filter(l -> l.getLlmEstimatedCalories() != null && l.getVerifiedCalories() != null)
                .mapToInt(l -> Math.abs(l.getLlmEstimatedCalories() - l.getVerifiedCalories()))
                .average()
                .orElse(0.0);
        int totalBlockedInvalid = allLogs.stream()
                .mapToInt(l -> l.getBlockedInvalidCount() != null ? l.getBlockedInvalidCount() : 0)
                .sum();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("userCount", userRepo.count());
        stats.put("foodCount", foodRepo.count());
        stats.put("exerciseCount", exerciseRepo.count());
        stats.put("iterationCount", historyRepo.count());
        stats.put("dietCheckinCount", dietCheckinRepo.count());
        stats.put("exerciseCheckinCount", exerciseCheckinRepo.count());
        stats.put("deepSeekCount", deepSeekCount);
        stats.put("fallbackCount", fallbackCount);
        stats.put("avgCalorieCorrectionKcal", Math.round(avgCalorieCorrection * 10.0) / 10.0);
        stats.put("totalBlockedInvalidCount", totalBlockedInvalid);
        stats.put("recentAiLogs", logs);
        return stats;
    }

    public List<UserView> listAllUsers() {
        return userRepo.findAll().stream().map(AuthService::toView).toList();
    }

    @Transactional
    public UserView toggleUserStatus(Long userId, Integer status) {
        SysUser u = userRepo.findById(userId).orElseThrow(() -> new BusinessException("用户不存在"));
        u.setStatus(status);
        return AuthService.toView(userRepo.save(u));
    }

    public List<DietitianProfile> listAllDietitianProfiles() {
        return dietitianRepo.findAll();
    }

    @Transactional
    public DietitianProfile auditDietitian(Long profileId, String auditStatus, String remark) {
        DietitianProfile dp = dietitianRepo.findById(profileId)
                .orElseThrow(() -> new BusinessException("营养师记录不存在"));
        dp.setAuditStatus(auditStatus.toUpperCase());
        dp.setAuditRemark(remark);
        return dietitianRepo.save(dp);
    }

    public List<AiGenerationLog> listAiLogs(String provider, Integer limit) {
        int safeLimit = (limit == null || limit <= 0) ? 50 : Math.min(limit, 200);
        return aiLogRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(l -> provider == null || provider.isBlank()
                        || (l.getProvider() != null && l.getProvider().equalsIgnoreCase(provider.trim())))
                .limit(safeLimit)
                .toList();
    }

    public List<FoodItem> listAdminFoods(String keyword, String category, Integer enabled) {
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        String cat = category != null ? category.trim() : null;
        return foodRepo.findAll().stream()
                .filter(f -> kw == null || kw.isEmpty() || (f.getName() != null && f.getName().toLowerCase().contains(kw)))
                .filter(f -> cat == null || cat.isEmpty() || cat.equals(f.getCategory()))
                .filter(f -> enabled == null || Objects.equals(enabled, f.getEnabled()))
                .sorted(Comparator.comparing(FoodItem::getId))
                .toList();
    }

    public List<ExerciseItem> listAdminExercises(String keyword, String category, String intensity, Integer enabled) {
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        String cat = category != null ? category.trim() : null;
        String inten = intensity != null ? intensity.trim() : null;
        return exerciseRepo.findAll().stream()
                .filter(e -> kw == null || kw.isEmpty() || (e.getName() != null && e.getName().toLowerCase().contains(kw)))
                .filter(e -> cat == null || cat.isEmpty() || cat.equalsIgnoreCase(e.getCategory()))
                .filter(e -> inten == null || inten.isEmpty() || inten.equalsIgnoreCase(e.getIntensity()))
                .filter(e -> enabled == null || Objects.equals(enabled, e.getEnabled()))
                .sorted(Comparator.comparing(ExerciseItem::getId))
                .toList();
    }

    @Transactional
    public FoodItem saveFood(FoodItem item) {
        return foodRepo.save(item);
    }

    @Transactional
    public String deleteFood(Long id) {
        FoodItem food = foodRepo.findById(id)
                .orElseThrow(() -> new BusinessException(404, "食物不存在"));
        boolean referenced = dietPlanItemRepo.existsByFoodId(id) || feedbackRepo.existsByFoodId(id);
        if (referenced) {
            food.setEnabled(0);
            foodRepo.save(food);
            return "该食物已被方案或偏好记录引用，已自动安全停用";
        }
        foodRepo.delete(food);
        return "已删除";
    }

    @Transactional
    public ExerciseItem saveExercise(ExerciseItem item) {
        return exerciseRepo.save(item);
    }

    @Transactional
    public String deleteExercise(Long id) {
        ExerciseItem ex = exerciseRepo.findById(id)
                .orElseThrow(() -> new BusinessException(404, "运动项目不存在"));
        if (exercisePlanItemRepo.existsByExerciseId(id)) {
            ex.setEnabled(0);
            exerciseRepo.save(ex);
            return "该运动项目已被方案引用，已自动安全停用";
        }
        exerciseRepo.delete(ex);
        return "已删除";
    }
}

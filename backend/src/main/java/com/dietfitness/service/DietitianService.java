package com.dietfitness.service;

import com.dietfitness.common.BusinessException;
import com.dietfitness.dto.CheckinDtos.WeeklySummaryView;
import com.dietfitness.dto.ProfileDtos.DietitianInterventionRequest;
import com.dietfitness.dto.ProfileDtos.ProfileView;
import com.dietfitness.entity.*;
import com.dietfitness.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DietitianService {

    private final SysUserRepository userRepo;
    private final DietitianProfileRepository dietitianProfileRepo;
    private final UserHealthProfileRepository healthProfileRepo;
    private final DietitianConsultationRepository consultationRepo;
    private final ExerciseCheckinLogRepository exerciseCheckinRepo;
    private final BodyMetricLogRepository bodyMetricRepo;
    private final HealthProfileService healthProfileService;
    private final CheckinFeedbackService checkinFeedbackService;

    public DietitianService(
            SysUserRepository userRepo,
            DietitianProfileRepository dietitianProfileRepo,
            UserHealthProfileRepository healthProfileRepo,
            DietitianConsultationRepository consultationRepo,
            ExerciseCheckinLogRepository exerciseCheckinRepo,
            BodyMetricLogRepository bodyMetricRepo,
            HealthProfileService healthProfileService,
            CheckinFeedbackService checkinFeedbackService
    ) {
        this.userRepo = userRepo;
        this.dietitianProfileRepo = dietitianProfileRepo;
        this.healthProfileRepo = healthProfileRepo;
        this.consultationRepo = consultationRepo;
        this.exerciseCheckinRepo = exerciseCheckinRepo;
        this.bodyMetricRepo = bodyMetricRepo;
        this.healthProfileService = healthProfileService;
        this.checkinFeedbackService = checkinFeedbackService;
    }

    public List<Map<String, Object>> listApprovedDietitians() {
        List<DietitianProfile> approved = dietitianProfileRepo.findByAuditStatusOrderByIdAsc("APPROVED");
        List<Map<String, Object>> list = new ArrayList<>();
        for (DietitianProfile dp : approved) {
            userRepo.findById(dp.getUserId()).ifPresent(u -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", u.getId());
                m.put("nickname", u.getNickname());
                m.put("realName", dp.getRealName());
                m.put("certNo", dp.getCertNo());
                m.put("specialty", dp.getSpecialty());
                m.put("bio", dp.getBio());
                list.add(m);
            });
        }
        return list;
    }

    @Transactional
    public DietitianConsultation createConsultation(Long userId, Long dietitianId, String title, String content) {
        if (title == null || title.isBlank() || content == null || content.isBlank()) {
            throw new BusinessException("请填写咨询主题和具体内容");
        }
        if (dietitianId == null) {
            throw new BusinessException(400, "请选择要咨询的营养师");
        }
        DietitianProfile dp = dietitianProfileRepo.findByUserId(dietitianId).orElse(null);
        if (dp == null || !"APPROVED".equalsIgnoreCase(dp.getAuditStatus())) {
            throw new BusinessException(400, "所选营养师不存在或尚未审核通过");
        }
        DietitianConsultation c = new DietitianConsultation();
        c.setUserId(userId);
        c.setDietitianId(dietitianId);
        c.setQuestionTitle(title.trim());
        c.setQuestionContent(content.trim());
        c.setStatus("OPEN");
        return consultationRepo.save(c);
    }

    public List<DietitianConsultation> getUserConsultations(Long userId) {
        return consultationRepo.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Map<String, Object>> getDietitianPatients(Long dietitianId, boolean isAdmin) {
        ensureApprovedDietitian(dietitianId, isAdmin);
        // 严格 RBAC 隔离：管理员可查全量，营养师仅可查绑定给自己的学员
        List<UserHealthProfile> bound = isAdmin
                ? healthProfileRepo.findAll()
                : healthProfileRepo.findByBoundDietitianId(dietitianId);

        LocalDate today = LocalDate.now();
        LocalDate exStart = today.minusDays(6);
        LocalDate metricStart = today.minusDays(13);

        List<Map<String, Object>> result = new ArrayList<>();
        for (UserHealthProfile p : bound) {
            SysUser u = userRepo.findById(p.getUserId()).orElse(null);
            if (u == null) continue;

            WeeklySummaryView weekly = checkinFeedbackService.getWeeklySummary(u.getId());
            List<ExerciseCheckinLog> ex7d = exerciseCheckinRepo
                    .findByUserIdAndCheckinDateBetweenOrderByCheckinDateAsc(u.getId(), exStart, today);
            List<BodyMetricLog> m14d = bodyMetricRepo
                    .findByUserIdAndRecordDateBetweenOrderByRecordDateAsc(u.getId(), metricStart, today);
            BigDecimal latestGlucose = healthProfileService.getLatestFastingGlucose(u.getId());
            HealthProfileService.LockStatus lock = healthProfileService.getInterventionLockStatus(u.getId());

            int riskScore = 0;
            List<String> riskReasons = new ArrayList<>();

            // 1. 极端体征异常 (+40)
            boolean lowBmiRisk = p.getBmi() != null && p.getBmi().doubleValue() < 18.5
                    && ("FAT_LOSS".equalsIgnoreCase(p.getGoalType()) || "BLOOD_SUGAR_CONTROL".equalsIgnoreCase(p.getGoalType()));
            boolean glucoseRisk = isAbnormalGlucose(latestGlucose)
                    || m14d.stream().anyMatch(m -> isAbnormalGlucose(m.getFastingGlucose()));
            if (lowBmiRisk || glucoseRisk) {
                riskScore += 40;
                riskReasons.add("极端体征异常");
            }

            // 2. 近 7 天上报关节不适 (+30)
            boolean hasDiscomfort = ex7d.stream()
                    .anyMatch(e -> HealthProfileService.normalizeDiscomfortTag(e.getDiscomfortPart()) != null);
            if (hasDiscomfort) {
                riskScore += 30;
                riskReasons.add("近7天上报关节不适");
            }

            // 3. 近期体重骤降 (+20)
            if (m14d.size() >= 2) {
                double deltaW = m14d.get(m14d.size() - 1).getWeightKg().doubleValue()
                        - m14d.get(0).getWeightKg().doubleValue();
                if (deltaW < -1.5) {
                    riskScore += 20;
                    riskReasons.add("近期体重骤降");
                }
            }

            // 4. 近 7 天依从率低于 50% (+10)
            if (weekly.dietAdherencePercent() < 50.0 || weekly.exerciseAdherencePercent() < 50.0) {
                riskScore += 10;
                riskReasons.add("近7天依从率低于50%");
            }

            boolean highRisk = riskScore > 0;
            String riskLevel = riskScore >= 20 ? "HIGH" : (riskScore > 0 ? "MEDIUM" : "NORMAL");

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", u.getId());
            row.put("nickname", u.getNickname());
            row.put("username", u.getUsername());
            row.put("profile", healthProfileService.toView(p));
            row.put("weeklySummary", weekly);
            row.put("highRisk", highRisk);
            row.put("riskLevel", riskLevel);
            row.put("riskScore", riskScore);
            row.put("riskReasons", riskReasons);
            row.put("lockedByDietitian", lock.locked());
            row.put("lockRemainingDays", lock.remainingDays());
            result.add(row);
        }

        // 高风险置顶，同分按风险权重降序、再按最低依从率升序
        result.sort(Comparator
                .comparing((Map<String, Object> m) -> Boolean.TRUE.equals(m.get("highRisk"))).reversed()
                .thenComparing(Comparator.comparingInt((Map<String, Object> m) -> (Integer) m.get("riskScore")).reversed())
                .thenComparingDouble(m -> {
                    WeeklySummaryView w = (WeeklySummaryView) m.get("weeklySummary");
                    return Math.min(w.dietAdherencePercent(), w.exerciseAdherencePercent());
                }));
        return result;
    }

    public Map<String, Object> getPatientDetail(Long operatorId, boolean isAdmin, Long patientUserId) {
        ensureApprovedDietitian(operatorId, isAdmin);
        UserHealthProfile profile = healthProfileRepo.findByUserId(patientUserId)
                .orElseThrow(() -> new BusinessException(404, "该学员尚未建立健康画像"));
        SysUser user = userRepo.findById(patientUserId)
                .orElseThrow(() -> new BusinessException(404, "学员账号不存在"));

        if (!isAdmin && !Objects.equals(profile.getBoundDietitianId(), operatorId)) {
            throw new BusinessException(403, "无权查看未绑定给当前营养师的学员详情");
        }

        HealthProfileService.LockStatus lock = healthProfileService.getInterventionLockStatus(patientUserId);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("userId", user.getId());
        detail.put("nickname", user.getNickname());
        detail.put("username", user.getUsername());
        detail.put("profile", healthProfileService.toView(profile));
        detail.put("weeklySummary", checkinFeedbackService.getWeeklySummary(patientUserId));
        detail.put("bodyMetrics", healthProfileService.getBodyMetrics(patientUserId));
        detail.put("history", healthProfileService.getHistory(patientUserId));
        detail.put("lockedByDietitian", lock.locked());
        detail.put("lockRemainingDays", lock.remainingDays());
        return detail;
    }

    private boolean isAbnormalGlucose(BigDecimal glucose) {
        return glucose != null && (glucose.doubleValue() < 3.9 || glucose.doubleValue() >= 7.0);
    }

    public List<DietitianConsultation> getDietitianConsultations(Long dietitianId, boolean isAdmin) {
        ensureApprovedDietitian(dietitianId, isAdmin);
        return isAdmin
                ? consultationRepo.findAllByOrderByCreatedAtDesc()
                : consultationRepo.findByDietitianIdOrderByCreatedAtDesc(dietitianId);
    }

    @Transactional
    public DietitianConsultation replyConsultation(Long operatorId, boolean isAdmin, Long id, String replyContent, Integer triggeredVersion) {
        ensureApprovedDietitian(operatorId, isAdmin);
        DietitianConsultation c = consultationRepo.findById(id)
                .orElseThrow(() -> new BusinessException(404, "咨询记录不存在"));
        if (!isAdmin && !Objects.equals(c.getDietitianId(), operatorId)) {
            throw new BusinessException(403, "无权回复他人的咨询");
        }
        c.setReplyContent(replyContent);
        c.setStatus("REPLIED");
        c.setTriggeredProfileVersion(triggeredVersion);
        c.setRepliedAt(LocalDateTime.now());
        return consultationRepo.save(c);
    }

    public ProfileView interveneUserProfile(Long operatorId, boolean isAdmin, DietitianInterventionRequest req) {
        ensureApprovedDietitian(operatorId, isAdmin);
        return healthProfileService.applyDietitianIntervention(operatorId, isAdmin, req);
    }

    private void ensureApprovedDietitian(Long operatorId, boolean isAdmin) {
        if (isAdmin) {
            return;
        }
        DietitianProfile dp = dietitianProfileRepo.findByUserId(operatorId).orElse(null);
        if (dp == null || !"APPROVED".equalsIgnoreCase(dp.getAuditStatus())) {
            throw new BusinessException(403, "营养师资质待审核或未通过，暂不可使用工作台功能");
        }
    }
}

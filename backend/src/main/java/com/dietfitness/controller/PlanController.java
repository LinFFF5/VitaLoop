package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.config.SecurityUtils;
import com.dietfitness.dto.PlanDtos.*;
import com.dietfitness.service.PlanGenerationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/plans")
public class PlanController {

    private final PlanGenerationService planService;

    public PlanController(PlanGenerationService planService) {
        this.planService = planService;
    }

    @GetMapping
    public ApiResponse<JointPlanView> getPlan(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(planService.getPlan(SecurityUtils.currentUserId(), date));
    }

    @PostMapping("/generate")
    public ApiResponse<JointPlanView> generatePlan(@RequestBody(required = false) GeneratePlanRequest req) {
        return ApiResponse.ok("运动饮食联合方案已生成", planService.generateJointPlan(SecurityUtils.currentUserId(), req));
    }

    @PostMapping("/diet-items/{itemId}/feedback")
    public ApiResponse<JointPlanView> feedbackDietItem(
            @PathVariable Long itemId,
            @RequestBody ItemFeedbackRequest req
    ) {
        return ApiResponse.ok("反馈已记录并更新偏好权重",
                planService.feedbackDietItem(SecurityUtils.currentUserId(), itemId, req.action()));
    }

    @PostMapping("/exercise-items/{itemId}/replace")
    public ApiResponse<JointPlanView> replaceExerciseItem(@PathVariable Long itemId) {
        return ApiResponse.ok("已替换为替代运动项目",
                planService.replaceExerciseItem(SecurityUtils.currentUserId(), itemId));
    }
}

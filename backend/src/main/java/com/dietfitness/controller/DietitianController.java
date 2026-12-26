package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.config.SecurityUtils;
import com.dietfitness.dto.ProfileDtos.DietitianInterventionRequest;
import com.dietfitness.dto.ProfileDtos.ProfileView;
import com.dietfitness.entity.DietitianConsultation;
import com.dietfitness.service.DietitianService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DietitianController {

    private final DietitianService dietitianService;

    public DietitianController(DietitianService dietitianService) {
        this.dietitianService = dietitianService;
    }

    @GetMapping("/consultations/dietitians")
    public ApiResponse<List<Map<String, Object>>> listApprovedDietitians() {
        return ApiResponse.ok(dietitianService.listApprovedDietitians());
    }

    @GetMapping("/consultations/mine")
    public ApiResponse<List<DietitianConsultation>> myConsultations() {
        return ApiResponse.ok(dietitianService.getUserConsultations(SecurityUtils.currentUserId()));
    }

    @PostMapping("/consultations")
    public ApiResponse<DietitianConsultation> createConsultation(@RequestBody CreateConsultReq req) {
        return ApiResponse.ok("咨询已提交", dietitianService.createConsultation(
                SecurityUtils.currentUserId(), req.dietitianId(), req.questionTitle(), req.questionContent()));
    }

    @GetMapping("/dietitian/patients")
    public ApiResponse<List<Map<String, Object>>> patients() {
        return ApiResponse.ok(dietitianService.getDietitianPatients(
                SecurityUtils.currentUserId(), SecurityUtils.isAdmin()));
    }

    @GetMapping("/dietitian/patients/{userId}/detail")
    public ApiResponse<Map<String, Object>> patientDetail(@PathVariable Long userId) {
        return ApiResponse.ok(dietitianService.getPatientDetail(
                SecurityUtils.currentUserId(), SecurityUtils.isAdmin(), userId));
    }

    @GetMapping("/dietitian/consultations")
    public ApiResponse<List<DietitianConsultation>> dietitianConsultations() {
        return ApiResponse.ok(dietitianService.getDietitianConsultations(
                SecurityUtils.currentUserId(), SecurityUtils.isAdmin()));
    }

    @PostMapping("/dietitian/consultations/{id}/reply")
    public ApiResponse<DietitianConsultation> reply(
            @PathVariable Long id,
            @RequestBody ReplyConsultReq req
    ) {
        return ApiResponse.ok("回复成功", dietitianService.replyConsultation(
                SecurityUtils.currentUserId(), SecurityUtils.isAdmin(), id, req.replyContent(), req.triggeredProfileVersion()));
    }

    @PostMapping("/dietitian/intervene")
    public ApiResponse<ProfileView> intervene(@Valid @RequestBody DietitianInterventionRequest req) {
        return ApiResponse.ok("已下发营养师干预并生成新版本画像",
                dietitianService.interveneUserProfile(SecurityUtils.currentUserId(), SecurityUtils.isAdmin(), req));
    }

    public record CreateConsultReq(Long dietitianId, String questionTitle, String questionContent) {}
    public record ReplyConsultReq(String replyContent, Integer triggeredProfileVersion) {}
}

package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.config.SecurityUtils;
import com.dietfitness.dto.ProfileDtos.*;
import com.dietfitness.entity.BodyMetricLog;
import com.dietfitness.entity.HealthProfileHistory;
import com.dietfitness.service.HealthProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final HealthProfileService profileService;

    public ProfileController(HealthProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ApiResponse<ProfileView> getMyProfile() {
        return ApiResponse.ok(profileService.getProfile(SecurityUtils.currentUserId()));
    }

    @PutMapping
    public ApiResponse<ProfileView> upsertMyProfile(@Valid @RequestBody ProfileUpsertRequest req) {
        return ApiResponse.ok("健康画像已保存", profileService.upsertProfile(SecurityUtils.currentUserId(), req));
    }

    @GetMapping("/history")
    public ApiResponse<List<HealthProfileHistory>> getHistory() {
        return ApiResponse.ok(profileService.getHistory(SecurityUtils.currentUserId()));
    }

    @PostMapping("/calibrate")
    public ApiResponse<ProfileView> calibrate() {
        return ApiResponse.ok("动态迭代校准完成", profileService.runDynamicCalibration(SecurityUtils.currentUserId()));
    }

    @GetMapping("/metrics")
    public ApiResponse<List<BodyMetricLog>> getBodyMetrics() {
        return ApiResponse.ok(profileService.getBodyMetrics(SecurityUtils.currentUserId()));
    }

    @PostMapping("/metrics")
    public ApiResponse<BodyMetricView> recordBodyMetric(@Valid @RequestBody BodyMetricRequest req) {
        return ApiResponse.ok("身体指标已记录", profileService.recordBodyMetric(SecurityUtils.currentUserId(), req));
    }
}

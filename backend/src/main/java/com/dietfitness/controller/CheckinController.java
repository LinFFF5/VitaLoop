package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.config.SecurityUtils;
import com.dietfitness.dto.CheckinDtos.*;
import com.dietfitness.entity.DietCheckinLog;
import com.dietfitness.entity.ExerciseCheckinLog;
import com.dietfitness.service.CheckinFeedbackService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/checkins")
public class CheckinController {

    private final CheckinFeedbackService checkinService;

    public CheckinController(CheckinFeedbackService checkinService) {
        this.checkinService = checkinService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> getDaily(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(checkinService.getDailyCheckins(SecurityUtils.currentUserId(), date));
    }

    @PostMapping("/diet")
    public ApiResponse<DietCheckinLog> dietCheckin(@Valid @RequestBody DietCheckinRequest req) {
        return ApiResponse.ok("饮食打卡成功", checkinService.recordDietCheckin(SecurityUtils.currentUserId(), req));
    }

    @PostMapping("/exercise")
    public ApiResponse<ExerciseCheckinLog> exerciseCheckin(@Valid @RequestBody ExerciseCheckinRequest req) {
        return ApiResponse.ok("运动打卡成功", checkinService.recordExerciseCheckin(SecurityUtils.currentUserId(), req));
    }

    @GetMapping("/weekly-summary")
    public ApiResponse<WeeklySummaryView> weeklySummary() {
        return ApiResponse.ok(checkinService.getWeeklySummary(SecurityUtils.currentUserId()));
    }
}

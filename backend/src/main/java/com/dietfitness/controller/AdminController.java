package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.dto.AuthDtos.UserView;
import com.dietfitness.entity.AiGenerationLog;
import com.dietfitness.entity.DietitianProfile;
import com.dietfitness.entity.ExerciseItem;
import com.dietfitness.entity.FoodItem;
import com.dietfitness.service.AdminService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.ok(adminService.getDashboardStats());
    }

    @GetMapping("/ai-logs")
    public ApiResponse<List<AiGenerationLog>> aiLogs(
            @RequestParam(required = false) String provider,
            @RequestParam(required = false, defaultValue = "50") Integer limit
    ) {
        return ApiResponse.ok(adminService.listAiLogs(provider, limit));
    }

    @GetMapping("/foods")
    public ApiResponse<List<FoodItem>> foods(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Integer enabled
    ) {
        return ApiResponse.ok(adminService.listAdminFoods(keyword, category, enabled));
    }

    @GetMapping("/exercises")
    public ApiResponse<List<ExerciseItem>> exercises(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String intensity,
            @RequestParam(required = false) Integer enabled
    ) {
        return ApiResponse.ok(adminService.listAdminExercises(keyword, category, intensity, enabled));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserView>> users() {
        return ApiResponse.ok(adminService.listAllUsers());
    }

    @PatchMapping("/users/{id}/status")
    public ApiResponse<UserView> toggleUserStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        return ApiResponse.ok(adminService.toggleUserStatus(id, body.getOrDefault("status", 1)));
    }

    @GetMapping("/dietitians")
    public ApiResponse<List<DietitianProfile>> dietitians() {
        return ApiResponse.ok(adminService.listAllDietitianProfiles());
    }

    @PatchMapping("/dietitians/{id}/audit")
    public ApiResponse<DietitianProfile> auditDietitian(@PathVariable Long id, @RequestBody AuditReq req) {
        return ApiResponse.ok("审核状态已更新", adminService.auditDietitian(id, req.auditStatus(), req.auditRemark()));
    }

    @PostMapping("/foods")
    public ApiResponse<FoodItem> saveFood(@RequestBody FoodItem food) {
        return ApiResponse.ok("食物保存成功", adminService.saveFood(food));
    }

    @DeleteMapping("/foods/{id}")
    public ApiResponse<Void> deleteFood(@PathVariable Long id) {
        return ApiResponse.ok(adminService.deleteFood(id), null);
    }

    @PostMapping("/exercises")
    public ApiResponse<ExerciseItem> saveExercise(@RequestBody ExerciseItem exercise) {
        return ApiResponse.ok("运动项目保存成功", adminService.saveExercise(exercise));
    }

    @DeleteMapping("/exercises/{id}")
    public ApiResponse<Void> deleteExercise(@PathVariable Long id) {
        return ApiResponse.ok(adminService.deleteExercise(id), null);
    }

    public record AuditReq(String auditStatus, String auditRemark) {}
}

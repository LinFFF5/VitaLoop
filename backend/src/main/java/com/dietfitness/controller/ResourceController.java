package com.dietfitness.controller;

import com.dietfitness.common.ApiResponse;
import com.dietfitness.entity.ExerciseItem;
import com.dietfitness.entity.FoodItem;
import com.dietfitness.repository.ExerciseItemRepository;
import com.dietfitness.repository.FoodItemRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/resources")
public class ResourceController {

    private final FoodItemRepository foodRepo;
    private final ExerciseItemRepository exerciseRepo;

    public ResourceController(FoodItemRepository foodRepo, ExerciseItemRepository exerciseRepo) {
        this.foodRepo = foodRepo;
        this.exerciseRepo = exerciseRepo;
    }

    @GetMapping("/foods")
    public ApiResponse<List<FoodItem>> listFoods(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category
    ) {
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        String cat = category != null ? category.trim() : null;
        List<FoodItem> list = foodRepo.findByEnabledOrderByIdAsc(1).stream()
                .filter(f -> kw == null || kw.isEmpty() || (f.getName() != null && f.getName().toLowerCase().contains(kw)))
                .filter(f -> cat == null || cat.isEmpty() || cat.equals(f.getCategory()))
                .toList();
        return ApiResponse.ok(list);
    }

    @GetMapping("/exercises")
    public ApiResponse<List<ExerciseItem>> listExercises(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String intensity
    ) {
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        String cat = category != null ? category.trim() : null;
        String inten = intensity != null ? intensity.trim() : null;
        List<ExerciseItem> list = exerciseRepo.findByEnabledOrderByIdAsc(1).stream()
                .filter(e -> kw == null || kw.isEmpty() || (e.getName() != null && e.getName().toLowerCase().contains(kw)))
                .filter(e -> cat == null || cat.isEmpty() || cat.equalsIgnoreCase(e.getCategory()))
                .filter(e -> inten == null || inten.isEmpty() || inten.equalsIgnoreCase(e.getIntensity()))
                .toList();
        return ApiResponse.ok(list);
    }
}

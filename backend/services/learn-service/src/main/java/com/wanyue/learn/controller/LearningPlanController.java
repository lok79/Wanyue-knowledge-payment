package com.wanyue.learn.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos;
import com.wanyue.common.dto.PlanDtos;
import com.wanyue.common.service.LearningPlanService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/learn/v1/plan")
public class LearningPlanController {
    private final LearningPlanService learningPlanService;

    public LearningPlanController(LearningPlanService learningPlanService) {
        this.learningPlanService = learningPlanService;
    }

    @GetMapping
    public ApiResponse<PlanDtos.LearningPlanOverviewResponse> overview() {
        return ApiResponse.ok(learningPlanService.getOverview(AuthContext.currentUserId()));
    }

    @PutMapping("/settings")
    public ApiResponse<PlanDtos.LearningPlanOverviewResponse> updateSettings(@Valid @RequestBody PlanDtos.PlanSettingsUpdateRequest request) {
        return ApiResponse.ok(learningPlanService.updateSettings(AuthContext.currentUserId(), request));
    }

    @GetMapping("/queue/{courseId}/status")
    public ApiResponse<InteractionDtos.ToggleResponse> queueStatus(@PathVariable long courseId) {
        return ApiResponse.ok(new InteractionDtos.ToggleResponse(
                learningPlanService.isQueued(AuthContext.currentUserId(), courseId)
        ));
    }

    @PostMapping("/queue/{courseId}")
    public ApiResponse<InteractionDtos.ToggleResponse> addQueue(@PathVariable long courseId) {
        return ApiResponse.ok(new InteractionDtos.ToggleResponse(
                learningPlanService.addQueue(AuthContext.currentUserId(), courseId)
        ));
    }

    @DeleteMapping("/queue/{courseId}")
    public ApiResponse<InteractionDtos.ToggleResponse> removeQueue(@PathVariable long courseId) {
        return ApiResponse.ok(new InteractionDtos.ToggleResponse(
                learningPlanService.removeQueue(AuthContext.currentUserId(), courseId)
        ));
    }

    @PostMapping("/queue/{courseId}/pin")
    public ApiResponse<InteractionDtos.ActionResponse> pinQueue(@PathVariable long courseId) {
        learningPlanService.pinQueue(AuthContext.currentUserId(), courseId);
        return ApiResponse.ok(new InteractionDtos.ActionResponse(true));
    }
}

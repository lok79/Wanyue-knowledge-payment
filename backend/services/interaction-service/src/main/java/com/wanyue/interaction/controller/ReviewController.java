package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos;
import com.wanyue.common.service.InteractionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/review/v1")
public class ReviewController {
    private final InteractionService interactionService;

    public ReviewController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/create")
    public ApiResponse<InteractionDtos.ReviewItem> create(@Valid @RequestBody InteractionDtos.ReviewCreateRequest request) {
        return ApiResponse.ok(interactionService.createReview(AuthContext.currentUserId(), request));
    }

    @GetMapping("/my-status")
    public ApiResponse<InteractionDtos.MyReviewStatus> myStatus(@RequestParam long courseId) {
        return ApiResponse.ok(interactionService.getMyReviewStatus(AuthContext.currentUserId(), courseId));
    }

    @GetMapping("/list")
    public ApiResponse<InteractionDtos.ReviewListResponse> list(
            @RequestParam long courseId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getReviewList(courseId, page, pageSize));
    }
}

package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.FeedbackCreateRequest;
import com.wanyue.common.dto.InteractionDtos.FeedbackCreateResponse;
import com.wanyue.common.service.InteractionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feedback/v1")
public class FeedbackController {
    private final InteractionService interactionService;

    public FeedbackController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/create")
    public ApiResponse<FeedbackCreateResponse> create(@Valid @RequestBody FeedbackCreateRequest request) {
        return ApiResponse.ok(interactionService.createFeedback(AuthContext.currentUserId(), request));
    }
}

package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.FollowToggleRequest;
import com.wanyue.common.dto.InteractionDtos.ToggleResponse;
import com.wanyue.common.service.InteractionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/follow/v1")
public class FollowController {
    private final InteractionService interactionService;

    public FollowController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/toggle")
    public ApiResponse<ToggleResponse> toggle(@Valid @RequestBody FollowToggleRequest request) {
        return ApiResponse.ok(interactionService.toggleFollow(AuthContext.currentUserId(), request));
    }

    @GetMapping("/status")
    public ApiResponse<ToggleResponse> status(@RequestParam long targetUserId) {
        return ApiResponse.ok(interactionService.getFollowStatus(AuthContext.currentUserId(), targetUserId));
    }
}

package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.FavoriteListResponse;
import com.wanyue.common.dto.InteractionDtos.FavoriteToggleRequest;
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
@RequestMapping("/api/favorite/v1")
public class FavoriteController {
    private final InteractionService interactionService;

    public FavoriteController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/toggle")
    public ApiResponse<ToggleResponse> toggle(@Valid @RequestBody FavoriteToggleRequest request) {
        return ApiResponse.ok(interactionService.toggleFavorite(AuthContext.currentUserId(), request));
    }

    @GetMapping("/list")
    public ApiResponse<FavoriteListResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getFavoriteList(AuthContext.currentUserId(), page, pageSize));
    }

    @GetMapping("/status")
    public ApiResponse<ToggleResponse> status(@RequestParam long courseId) {
        return ApiResponse.ok(interactionService.getFavoriteStatus(AuthContext.currentUserId(), courseId));
    }
}

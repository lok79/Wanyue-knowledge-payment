package com.wanyue.user.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.UserDtos.AiAvatarGenerateRequest;
import com.wanyue.common.dto.UserDtos.AiAvatarGenerateResponse;
import com.wanyue.common.dto.UserDtos.AiAvatarPolicyResponse;
import com.wanyue.common.dto.UserDtos.AiAvatarPromptPreviewResponse;
import com.wanyue.common.service.AiAvatarService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/v1/ai-avatar")
public class UserAiAvatarController {
    private final AiAvatarService aiAvatarService;

    public UserAiAvatarController(AiAvatarService aiAvatarService) {
        this.aiAvatarService = aiAvatarService;
    }

    @GetMapping("/policy")
    public ApiResponse<AiAvatarPolicyResponse> getPolicy() {
        return ApiResponse.ok(aiAvatarService.getPolicy(AuthContext.currentUserId()));
    }

    @PostMapping("/preview")
    public ApiResponse<AiAvatarPromptPreviewResponse> preview(@Valid @RequestBody(required = false) AiAvatarGenerateRequest request) {
        AiAvatarGenerateRequest safeRequest = request == null ? new AiAvatarGenerateRequest(null, null, null, null, null) : request;
        return ApiResponse.ok(aiAvatarService.previewPrompt(AuthContext.currentUserId(), safeRequest));
    }

    @PostMapping("/generate")
    public ApiResponse<AiAvatarGenerateResponse> generate(@Valid @RequestBody(required = false) AiAvatarGenerateRequest request) {
        AiAvatarGenerateRequest safeRequest = request == null ? new AiAvatarGenerateRequest(null, null, null, null, null) : request;
        return ApiResponse.ok(aiAvatarService.consumeGenerate(AuthContext.currentUserId(), safeRequest));
    }
}

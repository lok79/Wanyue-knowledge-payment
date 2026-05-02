package com.wanyue.live.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.LiveDtos.LiveChatMessagePageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMessageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatNoticeResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatSendRequest;
import com.wanyue.common.service.LiveChatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/live/v1")
public class LiveChatQueryController {
    private final LiveChatService liveChatService;

    public LiveChatQueryController(LiveChatService liveChatService) {
        this.liveChatService = liveChatService;
    }

    @GetMapping("/room/{id}/chat/messages")
    public ApiResponse<LiveChatMessagePageResponse> messages(
            @PathVariable long id,
            @RequestParam(defaultValue = "0") long beforeId,
            @RequestParam(defaultValue = "50") int limit
    ) {
        return ApiResponse.ok(liveChatService.getMessages(requireCurrentUserId(), id, beforeId, limit));
    }

    @PostMapping("/room/{id}/chat/messages")
    public ApiResponse<LiveChatMessageResponse> sendMessage(@PathVariable long id, @Valid @RequestBody LiveChatSendRequest request) {
        return ApiResponse.ok(liveChatService.sendMessage(requireCurrentUserId(), id, request));
    }

    @GetMapping("/room/{id}/chat/notice")
    public ApiResponse<LiveChatNoticeResponse> notice(@PathVariable long id) {
        return ApiResponse.ok(liveChatService.getNotice(requireCurrentUserId(), id));
    }

    private long requireCurrentUserId() {
        Long userId = AuthContext.currentUserIdOrNull();
        if (userId == null) {
            throw AppException.unauthorized(ErrorCodes.AUTH_REQUIRED, "请先登录后访问聊天室");
        }
        return userId;
    }
}

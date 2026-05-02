package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.ActionResponse;
import com.wanyue.common.dto.InteractionDtos.MessageListResponse;
import com.wanyue.common.dto.InteractionDtos.MessageReadRequest;
import com.wanyue.common.service.InteractionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/message/v1")
public class MessageController {
    private final InteractionService interactionService;

    public MessageController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping("/list")
    public ApiResponse<MessageListResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getMessages(AuthContext.currentUserId(), page, pageSize));
    }

    @PostMapping("/read")
    public ApiResponse<ActionResponse> read(@RequestBody MessageReadRequest request) {
        return ApiResponse.ok(interactionService.readMessages(AuthContext.currentUserId(), request));
    }
}

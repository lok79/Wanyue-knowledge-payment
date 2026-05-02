package com.wanyue.live.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteListResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatNoticeResponse;
import com.wanyue.common.dto.LiveDtos.TeacherLiveChatMuteRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveChatNoticeRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveChatUnmuteRequest;
import com.wanyue.common.service.LiveChatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@RequestMapping("/api/teacher/v1/live")
public class TeacherLiveChatController {
    private final LiveChatService liveChatService;

    public TeacherLiveChatController(LiveChatService liveChatService) {
        this.liveChatService = liveChatService;
    }

    @GetMapping("/{id}/chat/mutes")
    public ApiResponse<LiveChatMuteListResponse> activeMutes(@PathVariable long id) {
        return ApiResponse.ok(liveChatService.getActiveMutes(AuthContext.currentUserId(), AuthContext.current().roleType(), id));
    }

    @DeleteMapping("/{id}/chat/messages/{messageId}")
    public ApiResponse<Void> deleteMessage(@PathVariable long id, @PathVariable long messageId) {
        liveChatService.deleteMessage(AuthContext.currentUserId(), AuthContext.current().roleType(), id, messageId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/chat/mute")
    public ApiResponse<LiveChatMuteResponse> mute(@PathVariable long id, @Valid @RequestBody TeacherLiveChatMuteRequest request) {
        return ApiResponse.ok(liveChatService.muteUser(AuthContext.currentUserId(), AuthContext.current().roleType(), id, request));
    }

    @PostMapping("/{id}/chat/unmute")
    public ApiResponse<Void> unmute(@PathVariable long id, @Valid @RequestBody TeacherLiveChatUnmuteRequest request) {
        liveChatService.unmuteUser(AuthContext.currentUserId(), AuthContext.current().roleType(), id, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{id}/chat/notice")
    public ApiResponse<LiveChatNoticeResponse> updateNotice(@PathVariable long id, @Valid @RequestBody TeacherLiveChatNoticeRequest request) {
        return ApiResponse.ok(liveChatService.updateNotice(AuthContext.currentUserId(), AuthContext.current().roleType(), id, request));
    }
}

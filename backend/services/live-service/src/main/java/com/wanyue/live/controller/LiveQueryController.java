package com.wanyue.live.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.LiveDtos.LiveMockChatItem;
import com.wanyue.common.dto.LiveDtos.LiveMockReplayResponse;
import com.wanyue.common.dto.LiveDtos.LiveReservationResponse;
import com.wanyue.common.dto.LiveDtos.LiveRoomResponse;
import com.wanyue.common.dto.LiveDtos.LiveSquarePageResponse;
import com.wanyue.common.service.LiveService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/live/v1")
public class LiveQueryController {
    private final LiveService liveService;

    public LiveQueryController(LiveService liveService) {
        this.liveService = liveService;
    }

    @GetMapping("/square")
    public ApiResponse<LiveSquarePageResponse> square(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(liveService.getSquare(AuthContext.currentUserIdOrNull(), page, pageSize));
    }

    @GetMapping("/room/{id}")
    public ApiResponse<LiveRoomResponse> room(@PathVariable long id) {
        return ApiResponse.ok(liveService.getRoom(id, AuthContext.currentUserIdOrNull()));
    }

    @GetMapping("/course/{courseId}/entry-room")
    public ApiResponse<LiveRoomResponse> courseEntryRoom(@PathVariable long courseId) {
        return ApiResponse.ok(liveService.getEntryRoomByCourseId(courseId, AuthContext.currentUserIdOrNull()));
    }

    @GetMapping("/room/{id}/mock-chat")
    public ApiResponse<List<LiveMockChatItem>> mockChat(@PathVariable long id) {
        return ApiResponse.ok(liveService.getMockChats(id, AuthContext.currentUserIdOrNull()));
    }

    @GetMapping("/room/{id}/mock-replay")
    public ApiResponse<LiveMockReplayResponse> mockReplay(@PathVariable long id) {
        return ApiResponse.ok(liveService.getMockReplay(id, AuthContext.currentUserIdOrNull()));
    }

    @PostMapping("/room/{id}/reserve")
    public ApiResponse<LiveReservationResponse> reserve(@PathVariable long id) {
        Long userId = AuthContext.currentUserIdOrNull();
        if (userId == null) {
            throw com.wanyue.common.api.AppException.unauthorized(com.wanyue.common.api.ErrorCodes.AUTH_REQUIRED, "请先登录后预约直播");
        }
        return ApiResponse.ok(liveService.reserveRoom(userId, id));
    }
}

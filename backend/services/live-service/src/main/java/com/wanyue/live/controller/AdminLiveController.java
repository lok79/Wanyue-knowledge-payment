package com.wanyue.live.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.LiveDtos.LiveRoomPageResponse;
import com.wanyue.common.service.LiveService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/live")
public class AdminLiveController {
    private final LiveService liveService;

    public AdminLiveController(LiveService liveService) {
        this.liveService = liveService;
    }

    @GetMapping("/rooms")
    public ApiResponse<LiveRoomPageResponse> rooms(
            @RequestParam(required = false) Integer liveStatus,
            @RequestParam(required = false) String accessType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(liveService.getAdminRooms(AuthContext.current().roleType(), liveStatus, accessType, page, pageSize));
    }
}

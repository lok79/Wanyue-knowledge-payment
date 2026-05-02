package com.wanyue.learn.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.CheckinDtos;
import com.wanyue.common.service.CheckinService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkin/v1")
public class CheckinController {
    private final CheckinService checkinService;

    public CheckinController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    @GetMapping("/status")
    public ApiResponse<CheckinDtos.CheckinStatus> status() {
        return ApiResponse.ok(checkinService.getStatus(AuthContext.currentUserId()));
    }

    @GetMapping("/calendar")
    public ApiResponse<CheckinDtos.CalendarResponse> calendar() {
        return ApiResponse.ok(checkinService.getCalendar(AuthContext.currentUserId()));
    }
}

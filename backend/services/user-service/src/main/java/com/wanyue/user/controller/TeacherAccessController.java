package com.wanyue.user.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.TeacherAuthDtos.AccessCheckResponse;
import com.wanyue.common.service.TeacherAuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher/v1")
public class TeacherAccessController {
    private final TeacherAuthService teacherAuthService;

    public TeacherAccessController(TeacherAuthService teacherAuthService) {
        this.teacherAuthService = teacherAuthService;
    }

    @GetMapping("/access-check")
    public ApiResponse<AccessCheckResponse> accessCheck() {
        return ApiResponse.ok(teacherAuthService.accessCheck(AuthContext.currentUserId()));
    }
}

package com.wanyue.user.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.TeacherAuthDtos.ApplyRequest;
import com.wanyue.common.dto.TeacherAuthDtos.StatusResponse;
import com.wanyue.common.service.TeacherAuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/v1/teacher-auth")
public class TeacherAuthUserController {
    private final TeacherAuthService teacherAuthService;

    public TeacherAuthUserController(TeacherAuthService teacherAuthService) {
        this.teacherAuthService = teacherAuthService;
    }

    @PostMapping("/apply")
    public ApiResponse<StatusResponse> apply(@Valid @RequestBody ApplyRequest request) {
        return ApiResponse.ok(teacherAuthService.apply(AuthContext.currentUserId(), request));
    }

    @GetMapping("/status")
    public ApiResponse<StatusResponse> status() {
        return ApiResponse.ok(teacherAuthService.getStatus(AuthContext.currentUserId()));
    }
}

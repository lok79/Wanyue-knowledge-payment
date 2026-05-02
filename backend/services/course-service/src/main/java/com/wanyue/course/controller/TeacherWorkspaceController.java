package com.wanyue.course.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.M09Dtos.TeacherIncomeStatsResponse;
import com.wanyue.common.dto.M09Dtos.TeacherProfileRequest;
import com.wanyue.common.dto.M09Dtos.TeacherProfileResponse;
import com.wanyue.common.dto.M09Dtos.TeacherStudentsResponse;
import com.wanyue.common.dto.TeacherAuthDtos.AccessCheckResponse;
import com.wanyue.common.service.M09Service;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher/v1")
public class TeacherWorkspaceController {
    private final M09Service m09Service;

    public TeacherWorkspaceController(M09Service m09Service) {
        this.m09Service = m09Service;
    }

    @GetMapping("/access-check")
    public ApiResponse<AccessCheckResponse> accessCheck() {
        return ApiResponse.ok(m09Service.teacherAccessCheck(AuthContext.currentUserId()));
    }

    @GetMapping("/students")
    public ApiResponse<TeacherStudentsResponse> students(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(m09Service.getTeacherStudents(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                keyword,
                page,
                pageSize
        ));
    }

    @GetMapping("/income/stats")
    public ApiResponse<TeacherIncomeStatsResponse> incomeStats() {
        return ApiResponse.ok(m09Service.getTeacherIncomeStats(
                AuthContext.currentUserId(),
                AuthContext.current().roleType()
        ));
    }

    @GetMapping("/profile")
    public ApiResponse<TeacherProfileResponse> profile() {
        return ApiResponse.ok(m09Service.getTeacherProfile(
                AuthContext.currentUserId(),
                AuthContext.current().roleType()
        ));
    }

    @PutMapping("/profile")
    public ApiResponse<TeacherProfileResponse> updateProfile(@Valid @RequestBody TeacherProfileRequest request) {
        return ApiResponse.ok(m09Service.updateTeacherProfile(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                request
        ));
    }
}

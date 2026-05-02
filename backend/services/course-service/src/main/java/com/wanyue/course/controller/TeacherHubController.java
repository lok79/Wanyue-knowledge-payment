package com.wanyue.course.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.TeacherHubDtos;
import com.wanyue.common.service.TeacherHubService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher/v1")
public class TeacherHubController {
    private final TeacherHubService teacherHubService;

    public TeacherHubController(TeacherHubService teacherHubService) {
        this.teacherHubService = teacherHubService;
    }

    @GetMapping("/showcase/{teacherId}")
    public ApiResponse<TeacherHubDtos.TeacherShowcaseResponse> showcase(@PathVariable long teacherId) {
        return ApiResponse.ok(teacherHubService.getShowcase(teacherId, AuthContext.currentUserIdOrNull()));
    }

    @GetMapping("/discovery")
    public ApiResponse<TeacherHubDtos.TeacherDiscoveryResponse> discovery() {
        return ApiResponse.ok(teacherHubService.getDiscovery(AuthContext.currentUserIdOrNull()));
    }
}

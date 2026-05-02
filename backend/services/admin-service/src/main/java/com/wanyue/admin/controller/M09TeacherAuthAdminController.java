package com.wanyue.admin.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.TeacherAuthDtos.AuditRequest;
import com.wanyue.common.dto.TeacherAuthDtos.PendingPageResponse;
import com.wanyue.common.dto.TeacherAuthDtos.StatusResponse;
import com.wanyue.common.service.TeacherAuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/teacher-auth")
public class M09TeacherAuthAdminController {
    private final TeacherAuthService teacherAuthService;

    public M09TeacherAuthAdminController(TeacherAuthService teacherAuthService) {
        this.teacherAuthService = teacherAuthService;
    }

    @GetMapping("/pending")
    public ApiResponse<PendingPageResponse> pending(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(teacherAuthService.getPendingPage(AuthContext.current().roleType(), page, pageSize));
    }

    @PostMapping("/{id}/audit")
    public ApiResponse<StatusResponse> audit(@PathVariable long id, @Valid @RequestBody AuditRequest request) {
        return ApiResponse.ok(teacherAuthService.audit(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }
}

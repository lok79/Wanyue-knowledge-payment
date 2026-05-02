package com.wanyue.user.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.FileDtos.OssPolicyRequest;
import com.wanyue.common.dto.FileDtos.OssPolicyResponse;
import com.wanyue.common.service.OssPolicyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/file/v1/oss")
public class FileUploadController {
    private final OssPolicyService ossPolicyService;

    public FileUploadController(OssPolicyService ossPolicyService) {
        this.ossPolicyService = ossPolicyService;
    }

    @PostMapping("/policy")
    public ApiResponse<OssPolicyResponse> policy(@Valid @RequestBody OssPolicyRequest request) {
        return ApiResponse.ok(ossPolicyService.createImagePolicy(AuthContext.currentUserId(), request));
    }
}

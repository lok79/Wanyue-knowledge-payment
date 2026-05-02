package com.wanyue.admin.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.ReportItem;
import com.wanyue.common.dto.InteractionDtos.ReportListResponse;
import com.wanyue.common.dto.InteractionDtos.ReportProcessRequest;
import com.wanyue.common.service.InteractionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/reports")
public class ReportAdminController {
    private final InteractionService interactionService;

    public ReportAdminController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping
    public ApiResponse<ReportListResponse> list(
            @RequestParam(required = false) String reportType,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getAdminReports(
                AuthContext.current().roleType(),
                reportType,
                status,
                keyword,
                page,
                pageSize
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<ReportItem> detail(@PathVariable long id) {
        return ApiResponse.ok(interactionService.getAdminReportDetail(AuthContext.current().roleType(), id));
    }

    @PostMapping("/{id}/process")
    public ApiResponse<ReportItem> process(@PathVariable long id, @Valid @RequestBody ReportProcessRequest request) {
        return ApiResponse.ok(interactionService.processReport(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }
}

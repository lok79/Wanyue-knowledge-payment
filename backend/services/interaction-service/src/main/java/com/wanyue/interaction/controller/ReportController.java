package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.ReportCreateRequest;
import com.wanyue.common.dto.InteractionDtos.ReportCreateResponse;
import com.wanyue.common.dto.InteractionDtos.ReportItem;
import com.wanyue.common.dto.InteractionDtos.ReportListResponse;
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
@RequestMapping("/api/report/v1")
public class ReportController {
    private final InteractionService interactionService;

    public ReportController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/create")
    public ApiResponse<ReportCreateResponse> create(@Valid @RequestBody ReportCreateRequest request) {
        return ApiResponse.ok(interactionService.createReport(AuthContext.currentUserId(), request));
    }

    @GetMapping("/mine")
    public ApiResponse<ReportListResponse> mine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getMyReports(AuthContext.currentUserId(), page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<ReportItem> detail(@PathVariable long id) {
        return ApiResponse.ok(interactionService.getMyReportDetail(AuthContext.currentUserId(), id));
    }
}

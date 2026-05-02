package com.wanyue.course.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.ReportAppealRequest;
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
@RequestMapping("/api/teacher/v1/reports")
public class TeacherReportController {
    private final InteractionService interactionService;

    public TeacherReportController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping
    public ApiResponse<ReportListResponse> list(
            @RequestParam(defaultValue = "SELF") String scope,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getTeacherReports(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                scope,
                page,
                pageSize
        ));
    }

    @PostMapping("/{id}/appeal")
    public ApiResponse<ReportItem> appeal(@PathVariable long id, @Valid @RequestBody ReportAppealRequest request) {
        return ApiResponse.ok(interactionService.submitTeacherReportAppeal(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }
}

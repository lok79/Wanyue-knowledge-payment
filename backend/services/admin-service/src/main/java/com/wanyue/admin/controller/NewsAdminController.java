package com.wanyue.admin.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.InteractionDtos.AdminNewsUpsertRequest;
import com.wanyue.common.dto.InteractionDtos.NewsDetailResponse;
import com.wanyue.common.dto.InteractionDtos.NewsListResponse;
import com.wanyue.common.service.InteractionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/v1/news")
public class NewsAdminController {
    private final InteractionService interactionService;

    public NewsAdminController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping("/list")
    public ApiResponse<NewsListResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getAdminNewsList(AuthContext.current().roleType(), page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<NewsDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(interactionService.getAdminNewsDetail(AuthContext.current().roleType(), id));
    }

    @PostMapping
    public ApiResponse<NewsDetailResponse> create(@Valid @RequestBody AdminNewsUpsertRequest request) {
        return ApiResponse.ok(interactionService.createAdminNews(AuthContext.currentUserId(), AuthContext.current().roleType(), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<NewsDetailResponse> update(@PathVariable long id, @Valid @RequestBody AdminNewsUpsertRequest request) {
        return ApiResponse.ok(interactionService.updateAdminNews(AuthContext.currentUserId(), AuthContext.current().roleType(), id, request));
    }
}

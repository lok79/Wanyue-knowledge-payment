package com.wanyue.interaction.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.dto.InteractionDtos.NewsDetailResponse;
import com.wanyue.common.dto.InteractionDtos.NewsListResponse;
import com.wanyue.common.service.InteractionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/news/v1")
public class NewsController {
    private final InteractionService interactionService;

    public NewsController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping("/list")
    public ApiResponse<NewsListResponse> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.ok(interactionService.getNewsList(keyword, page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<NewsDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(interactionService.getNewsDetail(id));
    }
}

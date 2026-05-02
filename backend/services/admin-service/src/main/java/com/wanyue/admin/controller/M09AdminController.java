package com.wanyue.admin.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.M09Dtos.AdminDashboardOverviewResponse;
import com.wanyue.common.dto.M09Dtos.HomeBannerConfigResponse;
import com.wanyue.common.dto.M09Dtos.HomeBannerUpdateRequest;
import com.wanyue.common.dto.M09Dtos.AdminOrderPageResponse;
import com.wanyue.common.dto.M09Dtos.AdminRefundAuditRequest;
import com.wanyue.common.dto.M09Dtos.AdminUserBanRequest;
import com.wanyue.common.dto.M09Dtos.AdminUserItem;
import com.wanyue.common.dto.M09Dtos.AdminUserPageResponse;
import com.wanyue.common.dto.M09Dtos.SystemConfigResponse;
import com.wanyue.common.dto.M09Dtos.SystemConfigUpdateRequest;
import com.wanyue.common.service.M09Service;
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
@RequestMapping("/api/admin/v1")
public class M09AdminController {
    private final M09Service m09Service;

    public M09AdminController(M09Service m09Service) {
        this.m09Service = m09Service;
    }

    @GetMapping("/users")
    public ApiResponse<AdminUserPageResponse> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String roleType,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(m09Service.getAdminUsers(
                AuthContext.current().roleType(),
                keyword,
                roleType,
                status,
                page,
                pageSize
        ));
    }

    @PostMapping("/users/{id}/ban")
    public ApiResponse<AdminUserItem> banUser(@PathVariable long id, @Valid @RequestBody AdminUserBanRequest request) {
        return ApiResponse.ok(m09Service.banUser(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        ));
    }

    @GetMapping("/orders")
    public ApiResponse<AdminOrderPageResponse> orders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer orderStatus,
            @RequestParam(required = false) Integer refundAuditStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(m09Service.getAdminOrders(
                AuthContext.current().roleType(),
                keyword,
                orderStatus,
                refundAuditStatus,
                page,
                pageSize
        ));
    }

    @PostMapping("/refund-applies/{id}/audit")
    public ApiResponse<Boolean> auditRefundApply(@PathVariable long id, @Valid @RequestBody AdminRefundAuditRequest request) {
        m09Service.auditRefundApply(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id,
                request
        );
        return ApiResponse.ok(true);
    }

    @PostMapping("/refund-applies/{id}/reconcile")
    public ApiResponse<Boolean> reconcileRefundApply(@PathVariable long id) {
        m09Service.reconcileRefundApply(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                id
        );
        return ApiResponse.ok(true);
    }

    @GetMapping("/system/config")
    public ApiResponse<SystemConfigResponse> getConfig() {
        return ApiResponse.ok(m09Service.getSystemConfig(AuthContext.current().roleType()));
    }

    @PutMapping("/system/config")
    public ApiResponse<SystemConfigResponse> updateConfig(@Valid @RequestBody SystemConfigUpdateRequest request) {
        return ApiResponse.ok(m09Service.updateSystemConfig(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                request
        ));
    }

    @GetMapping("/home/banners")
    public ApiResponse<HomeBannerConfigResponse> getHomeBanners() {
        return ApiResponse.ok(m09Service.getHomeBannerConfig(AuthContext.current().roleType()));
    }

    @PutMapping("/home/banners")
    public ApiResponse<HomeBannerConfigResponse> updateHomeBanners(@Valid @RequestBody HomeBannerUpdateRequest request) {
        return ApiResponse.ok(m09Service.updateHomeBannerConfig(
                AuthContext.currentUserId(),
                AuthContext.current().roleType(),
                request
        ));
    }

    @GetMapping("/dashboard/overview")
    public ApiResponse<AdminDashboardOverviewResponse> dashboardOverview() {
        return ApiResponse.ok(m09Service.getDashboardOverview(AuthContext.current().roleType()));
    }
}

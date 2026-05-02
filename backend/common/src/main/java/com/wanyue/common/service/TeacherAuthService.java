package com.wanyue.common.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.TeacherAuthApplyRecord;
import com.wanyue.common.db.TeacherAuthPendingRecord;
import com.wanyue.common.db.TeacherAuthRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.TeacherAuthDtos.AccessCheckResponse;
import com.wanyue.common.dto.TeacherAuthDtos.ApplyRequest;
import com.wanyue.common.dto.TeacherAuthDtos.AuditRequest;
import com.wanyue.common.dto.TeacherAuthDtos.PendingItem;
import com.wanyue.common.dto.TeacherAuthDtos.PendingPageResponse;
import com.wanyue.common.dto.TeacherAuthDtos.StatusResponse;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TeacherAuthService {
    private final TeacherAuthRepository teacherAuthRepository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final ObjectMapper objectMapper;

    public TeacherAuthService(
            TeacherAuthRepository teacherAuthRepository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            ObjectMapper objectMapper
    ) {
        this.teacherAuthRepository = teacherAuthRepository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public StatusResponse apply(long userId, ApplyRequest request) {
        UserRecord user = requireActiveUser(userId);
        if (teacherAuthRepository.findPendingByUserId(userId).isPresent() || user.teacherAuthStatus() == 1) {
            throw AppException.badRequest(ErrorCodes.TEACHER_AUTH_PENDING_EXISTS, "已有待审核申请，请耐心等待");
        }
        if (user.teacherAuthStatus() == 2) {
            throw AppException.badRequest(ErrorCodes.TEACHER_AUTH_ALREADY_APPROVED, "你已通过讲师认证，无需重复提交");
        }
        long applyId = teacherAuthRepository.create(
                userId,
                request.realName().trim(),
                request.intro().trim(),
                toJson(trimmedCertFiles(request.certFiles()))
        );
        userRepository.updateTeacherAuthStatus(userId, 1);
        auditRepository.record(
                userId,
                "TEACHER_AUTH_APPLY",
                "TEACHER_AUTH_APPLY",
                String.valueOf(applyId),
                null,
                safeJson(Map.of("userId", userId, "realName", request.realName().trim())),
                RequestIdHolder.get()
        );
        return getStatus(userId);
    }

    public StatusResponse getStatus(long userId) {
        UserRecord user = requireActiveUser(userId);
        TeacherAuthApplyRecord latest = teacherAuthRepository.findLatestByUserId(userId).orElse(null);
        if (latest == null) {
            return new StatusResponse(user.teacherAuthStatus(), null, user.roleType(), null, null, List.of(), null, null);
        }
        return toStatusResponse(user.roleType(), latest);
    }

    public PendingPageResponse getPendingPage(String operatorRole, int page, int pageSize) {
        ensureAdmin(operatorRole);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        List<PendingItem> list = teacherAuthRepository.findPendingPage(offset, safePageSize).stream()
                .map(this::toPendingItem)
                .toList();
        return new PendingPageResponse(list, teacherAuthRepository.countPending(), safePage, safePageSize);
    }

    @Transactional
    public StatusResponse audit(long operatorId, String operatorRole, long id, AuditRequest request) {
        ensureAdmin(operatorRole);
        TeacherAuthApplyRecord apply = teacherAuthRepository.findById(id)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.TEACHER_AUTH_NOT_FOUND, "认证申请不存在"));
        if (apply.status() != 1) {
            throw AppException.badRequest(ErrorCodes.TEACHER_AUTH_ALREADY_AUDITED, "该申请已审核，请刷新列表");
        }
        String action = request.action().trim();
        String remark = blankToNull(request.remark());
        UserRecord targetUser = requireActiveUser(apply.userId());
        int nextStatus;
        if ("PASS".equals(action)) {
            nextStatus = 2;
            if (remark == null) {
                remark = "通过";
            }
            userRepository.updateRoleAndTeacherAuthStatus(targetUser.id(), RoleConstants.TEACHER, 2);
        } else if ("REJECT".equals(action)) {
            if (remark == null) {
                throw AppException.badRequest(ErrorCodes.TEACHER_AUTH_INVALID_ACTION, "驳回时必须填写原因");
            }
            nextStatus = 3;
            userRepository.updateTeacherAuthStatus(targetUser.id(), 3);
        } else {
            throw AppException.badRequest(ErrorCodes.TEACHER_AUTH_INVALID_ACTION, "审核动作不合法");
        }
        LocalDateTime auditedAt = LocalDateTime.now();
        teacherAuthRepository.audit(id, nextStatus, remark, operatorId, auditedAt);
        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("status", apply.status());
        beforeState.put("auditRemark", apply.auditRemark());
        Map<String, Object> afterState = new LinkedHashMap<>();
        afterState.put("status", nextStatus);
        afterState.put("auditRemark", remark);
        afterState.put("userId", apply.userId());
        auditRepository.record(
                operatorId,
                "TEACHER_AUTH_AUDIT_" + action,
                "TEACHER_AUTH_APPLY",
                String.valueOf(id),
                safeJson(beforeState),
                safeJson(afterState),
                RequestIdHolder.get()
        );
        return toStatusResponse(
                nextStatus == 2 ? RoleConstants.TEACHER : targetUser.roleType(),
                teacherAuthRepository.findById(id).orElseThrow()
        );
    }

    public AccessCheckResponse accessCheck(long userId) {
        UserRecord user = requireActiveUser(userId);
        if (RoleConstants.TEACHER.equals(user.roleType()) && user.teacherAuthStatus() == 2) {
            return new AccessCheckResponse(true, 2, user.roleType(), "讲师认证已通过，可以访问教师端");
        }
        String message = switch (user.teacherAuthStatus()) {
            case 1 -> "讲师认证审核中，暂不可访问教师端";
            case 3 -> "讲师认证未通过，请补充资料后重新提交";
            default -> "尚未完成讲师认证，请先提交申请";
        };
        return new AccessCheckResponse(false, user.teacherAuthStatus(), user.roleType(), message);
    }

    private PendingItem toPendingItem(TeacherAuthPendingRecord record) {
        return new PendingItem(
                record.id(),
                record.userId(),
                record.mobile(),
                record.nickname(),
                record.realName(),
                record.intro(),
                parseCertFiles(record.certFiles()),
                record.createdAt()
        );
    }

    private StatusResponse toStatusResponse(String roleType, TeacherAuthApplyRecord latest) {
        return new StatusResponse(
                latest.status(),
                latest.auditRemark(),
                roleType,
                latest.realName(),
                latest.intro(),
                parseCertFiles(latest.certFiles()),
                latest.createdAt(),
                latest.auditedAt()
        );
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private void ensureAdmin(String roleType) {
        if (!RoleConstants.ADMIN.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅管理员可执行此操作");
        }
    }

    private List<String> trimmedCertFiles(List<String> certFiles) {
        return certFiles.stream()
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();
    }

    private List<String> parseCertFiles(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(value, new TypeReference<>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "认证材料格式不正确");
        }
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

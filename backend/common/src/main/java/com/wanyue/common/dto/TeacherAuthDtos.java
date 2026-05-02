package com.wanyue.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class TeacherAuthDtos {
    private TeacherAuthDtos() {
    }

    public record ApplyRequest(
            @NotBlank @Size(max = 64) String realName,
            @NotBlank @Size(max = 1000) String intro,
            @NotEmpty @Size(max = 9) List<@NotBlank @Size(max = 255) String> certFiles
    ) {
    }

    public record StatusResponse(
            int status,
            String remark,
            String roleType,
            String realName,
            String intro,
            List<String> certFiles,
            LocalDateTime submittedAt,
            LocalDateTime auditedAt
    ) {
    }

    public record PendingQuery(
            @Min(1) int page,
            @Min(1) @Max(50) int pageSize
    ) {
    }

    public record PendingItem(
            long id,
            long userId,
            String mobile,
            String nickname,
            String realName,
            String intro,
            List<String> certFiles,
            LocalDateTime createdAt
    ) {
    }

    public record PendingPageResponse(
            List<PendingItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record AuditRequest(
            @NotBlank @Pattern(regexp = "PASS|REJECT", message = "审核动作不合法") String action,
            @Size(max = 500) String remark
    ) {
    }

    public record AccessCheckResponse(
            boolean allowed,
            int status,
            String roleType,
            String message
    ) {
    }
}

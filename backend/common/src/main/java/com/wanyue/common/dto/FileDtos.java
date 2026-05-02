package com.wanyue.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class FileDtos {
    private FileDtos() {
    }

    public record OssPolicyRequest(
            @NotBlank @Size(max = 64) String scene,
            @NotBlank @Size(max = 255) String fileName,
            @Size(max = 100) String contentType
    ) {
    }

    public record OssPolicyResponse(
            String host,
            String bucket,
            String objectKey,
            String accessKeyId,
            String policy,
            String signature,
            String successActionStatus,
            long expireAt,
            long maxFileSizeBytes,
            String publicUrl
    ) {
    }
}

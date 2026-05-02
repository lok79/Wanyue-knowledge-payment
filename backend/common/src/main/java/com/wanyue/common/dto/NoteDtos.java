package com.wanyue.common.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class NoteDtos {
    private NoteDtos() {
    }

    public record NoteCreateRequest(
            @Min(1) long lessonId,
            @Min(1) long courseId,
            @Min(0) int timestampSec,
            @Size(max = 2000) String content,
            boolean isPublic
    ) {
    }

    public record NoteUpdateRequest(
            @Size(max = 2000) String content,
            Boolean isPublic
    ) {
    }

    public record NoteItem(
            long id,
            long userId,
            String nickname,
            String avatar,
            long courseId,
            long lessonId,
            String lessonTitle,
            int timestampSec,
            String content,
            boolean isPublic,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record NoteListResponse(
            List<NoteItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }
}

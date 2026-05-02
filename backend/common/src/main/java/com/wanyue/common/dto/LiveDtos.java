package com.wanyue.common.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class LiveDtos {
    public static final String ACCESS_TYPE_PUBLIC = "PUBLIC";
    public static final String ACCESS_TYPE_TEACHER_MEMBER = "TEACHER_MEMBER";

    private LiveDtos() {
    }

    public record LiveRoomResponse(
            long id,
            Long courseId,
            long teacherId,
            String title,
            String coverUrl,
            String summary,
            String accessType,
            boolean squareVisible,
            String courseTitle,
            String teacherName,
            String teacherAvatar,
            LocalDateTime startTime,
            LocalDateTime endTime,
            LocalDateTime actualStartTime,
            LocalDateTime actualEndTime,
            int liveStatus,
            String pushUrl,
            String playUrl,
            String replayUrl,
            long reservationCount,
            boolean viewerMember,
            boolean viewerFollowing,
            boolean reserved,
            boolean canReserve,
            boolean canEnter,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record LiveSquareItem(
            long id,
            long teacherId,
            String title,
            String coverUrl,
            String summary,
            String accessType,
            String teacherName,
            String teacherAvatar,
            LocalDateTime startTime,
            LocalDateTime endTime,
            int liveStatus,
            long reservationCount,
            boolean viewerMember,
            boolean reserved,
            boolean canReserve,
            boolean canEnter
    ) {
    }

    public record LiveRoomPageResponse(
            List<LiveRoomResponse> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record LiveSquarePageResponse(
            List<LiveSquareItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record LiveMockChatItem(
            long id,
            long roomId,
            String nickname,
            String content,
            int sort
    ) {
    }

    public record LiveMockReplayResponse(
            long id,
            long roomId,
            String replayTitle,
            String coverUrl,
            String jumpUrl
    ) {
    }

    public record TeacherLiveCreateRequest(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 255) String coverUrl,
            @Size(max = 500) String summary,
            @NotBlank @Size(max = 32) String accessType,
            boolean squareVisible,
            @NotNull LocalDateTime startTime,
            LocalDateTime endTime
    ) {
    }

    public record TeacherLiveUpdateRequest(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 255) String coverUrl,
            @Size(max = 500) String summary,
            @NotBlank @Size(max = 32) String accessType,
            boolean squareVisible,
            @NotNull LocalDateTime startTime,
            LocalDateTime endTime
    ) {
    }

    public record LiveReservationResponse(
            long roomId,
            boolean reserved,
            long reservationCount
    ) {
    }

    public record LiveChatMessageResponse(
            long id,
            long roomId,
            long senderUserId,
            String senderNickname,
            String senderAvatar,
            String content,
            String messageType,
            LocalDateTime createdAt
    ) {
    }

    public record LiveChatMessagePageResponse(
            List<LiveChatMessageResponse> list,
            long nextBeforeId,
            boolean hasMore
    ) {
    }

    public record LiveChatNoticeResponse(
            long roomId,
            String content,
            LocalDateTime updatedAt
    ) {
    }

    public record LiveChatSendRequest(
            @NotBlank @Size(max = 200) String content
    ) {
    }

    public record TeacherLiveChatMuteRequest(
            @NotNull @Min(1) Long userId,
            @NotNull @Min(1) Integer minutes,
            @Size(max = 255) String reason
    ) {
    }

    public record TeacherLiveChatUnmuteRequest(
            @NotNull @Min(1) Long userId
    ) {
    }

    public record TeacherLiveChatNoticeRequest(
            @NotBlank @Size(max = 500) String content
    ) {
    }

    public record LiveChatMuteResponse(
            long roomId,
            long userId,
            LocalDateTime mutedUntil,
            String reason
    ) {
    }

    public record LiveChatMuteListResponse(
            List<LiveChatMuteResponse> list
    ) {
    }
}

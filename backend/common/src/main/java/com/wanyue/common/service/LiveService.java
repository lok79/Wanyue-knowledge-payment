package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.LiveMockChatRecord;
import com.wanyue.common.db.LiveMockReplayRecord;
import com.wanyue.common.db.LiveRepository;
import com.wanyue.common.db.LiveRoomRecord;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.LiveDtos;
import com.wanyue.common.dto.LiveDtos.LiveMockChatItem;
import com.wanyue.common.dto.LiveDtos.LiveMockReplayResponse;
import com.wanyue.common.dto.LiveDtos.LiveReservationResponse;
import com.wanyue.common.dto.LiveDtos.LiveRoomPageResponse;
import com.wanyue.common.dto.LiveDtos.LiveRoomResponse;
import com.wanyue.common.dto.LiveDtos.LiveSquareItem;
import com.wanyue.common.dto.LiveDtos.LiveSquarePageResponse;
import com.wanyue.common.dto.LiveDtos.TeacherLiveCreateRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveUpdateRequest;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class LiveService {
    private final LiveRepository liveRepository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final UserMessageService userMessageService;
    private final ObjectMapper objectMapper;

    public LiveService(
            LiveRepository liveRepository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            UserMessageService userMessageService,
            ObjectMapper objectMapper
    ) {
        this.liveRepository = liveRepository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.userMessageService = userMessageService;
        this.objectMapper = objectMapper;
    }

    public LiveSquarePageResponse getSquare(Long viewerUserId, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        return new LiveSquarePageResponse(
                liveRepository.findSquareRooms(viewerUserId, offset, safePageSize).stream()
                        .map(room -> toSquareItem(room, viewerUserId))
                        .toList(),
                liveRepository.countSquareRooms(viewerUserId),
                safePage,
                safePageSize
        );
    }

    public LiveRoomResponse getRoom(long roomId, Long viewerUserId) {
        LiveRoomRecord room = requireRoom(roomId);
        ViewerState viewerState = resolveViewerState(room, viewerUserId);
        return toRoomResponse(room, viewerState);
    }

    public LiveRoomResponse getEntryRoomByCourseId(long courseId, Long viewerUserId) {
        return liveRepository.findEntryRoomByCourseId(courseId)
                .map(room -> toRoomResponse(room, resolveViewerState(room, viewerUserId)))
                .orElse(null);
    }

    public LiveRoomRecord requireEnterableRoom(long roomId, long viewerUserId) {
        LiveRoomRecord room = requireRoom(roomId);
        ViewerState viewerState = resolveViewerState(room, viewerUserId);
        ensureCanEnter(room, viewerUserId, viewerState);
        return room;
    }

    public LiveRoomRecord requireTeacherOwnedRoom(long teacherId, String roleType, long roomId) {
        ensureTeacher(roleType);
        return requireTeacherRoom(teacherId, roomId);
    }

    public List<LiveMockChatItem> getMockChats(long roomId, Long viewerUserId) {
        LiveRoomRecord room = requireRoom(roomId);
        ViewerState viewerState = resolveViewerState(room, viewerUserId);
        ensureCanEnter(room, viewerUserId, viewerState);
        return liveRepository.findMockChats(roomId).stream().map(this::toChatItem).toList();
    }

    public LiveMockReplayResponse getMockReplay(long roomId, Long viewerUserId) {
        LiveRoomRecord room = requireRoom(roomId);
        ViewerState viewerState = resolveViewerState(room, viewerUserId);
        ensureCanEnter(room, viewerUserId, viewerState);
        return liveRepository.findMockReplay(roomId)
                .map(this::toReplayResponse)
                .orElse(new LiveMockReplayResponse(0, roomId, "回放占位生成中", "", ""));
    }

    @Transactional
    public LiveRoomResponse createRoom(long operatorId, String roleType, TeacherLiveCreateRequest request) {
        ensureTeacher(roleType);
        UserRecord operator = requireActiveUser(operatorId);
        validateAccessType(request.accessType());
        if (request.startTime().isBefore(LocalDateTime.now())) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_TIME_INVALID, "开始时间不能早于当前时间");
        }
        if (request.endTime() != null && !request.endTime().isAfter(request.startTime())) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_TIME_INVALID, "结束时间必须晚于开始时间");
        }
        List<LiveRoomRecord> overlaps = liveRepository.findTeacherOverlappingRooms(operatorId, 0, request.startTime(), request.endTime());
        if (!overlaps.isEmpty()) {
            LiveRoomRecord conflict = overlaps.get(0);
            throw AppException.badRequest(
                    ErrorCodes.LIVE_ROOM_TIME_INVALID,
                    "直播时间与《" + conflict.title() + "》重叠，请调整开播时间"
            );
        }
        long roomId = liveRepository.createRoom(
                null,
                operatorId,
                request.title().trim(),
                trimToNull(request.coverUrl()),
                trimToNull(request.summary()),
                request.accessType().trim(),
                request.squareVisible(),
                request.startTime(),
                request.endTime()
        );
        seedMockContent(roomId, request.title().trim());
        auditRepository.record(
                operatorId,
                "LIVE_ROOM_CREATE",
                "LIVE_ROOM",
                String.valueOf(roomId),
                null,
                safeJson(Map.of(
                        "teacherId", operator.id(),
                        "title", request.title().trim(),
                        "accessType", request.accessType().trim(),
                        "squareVisible", request.squareVisible()
                )),
                RequestIdHolder.get()
        );
        return getRoom(roomId, operatorId);
    }

    @Transactional
    public LiveRoomResponse updateRoom(long operatorId, String roleType, long roomId, TeacherLiveUpdateRequest request) {
        ensureTeacher(roleType);
        LiveRoomRecord room = requireTeacherRoom(operatorId, roomId);
        validateAccessType(request.accessType());

        String title = request.title().trim();
        String coverUrl = trimToNull(request.coverUrl());
        String summary = trimToNull(request.summary());
        String accessType = request.accessType().trim();
        LocalDateTime startTime = room.startTime();
        LocalDateTime endTime = room.endTime();

        if (room.liveStatus() == 0) {
            if (request.startTime().isBefore(LocalDateTime.now())) {
                throw AppException.badRequest(ErrorCodes.LIVE_ROOM_TIME_INVALID, "开始时间不能早于当前时间");
            }
            if (request.endTime() != null && !request.endTime().isAfter(request.startTime())) {
                throw AppException.badRequest(ErrorCodes.LIVE_ROOM_TIME_INVALID, "结束时间必须晚于开始时间");
            }
            List<LiveRoomRecord> overlaps = liveRepository.findTeacherOverlappingRooms(operatorId, roomId, request.startTime(), request.endTime());
            if (!overlaps.isEmpty()) {
                LiveRoomRecord conflict = overlaps.get(0);
                throw AppException.badRequest(
                        ErrorCodes.LIVE_ROOM_TIME_INVALID,
                        "直播时间与《" + conflict.title() + "》重叠，请调整开播时间"
                );
            }
            startTime = request.startTime();
            endTime = request.endTime();
        } else if (
                !Objects.equals(room.accessType(), accessType)
                        || !Objects.equals(room.startTime(), request.startTime())
                        || !Objects.equals(room.endTime(), request.endTime())
        ) {
            throw AppException.badRequest(
                    ErrorCodes.LIVE_ROOM_STATUS_INVALID,
                    "直播已开始或已结束，仅可修改标题、封面、简介和广场展示"
            );
        }

        liveRepository.updateRoom(
                roomId,
                title,
                coverUrl,
                summary,
                room.liveStatus() == 0 ? accessType : room.accessType(),
                request.squareVisible(),
                startTime,
                endTime
        );
        liveRepository.createMockReplay(
                roomId,
                title + " 回放占位",
                coverUrl == null ? "" : coverUrl,
                room.replayUrl() == null || room.replayUrl().isBlank() ? "mock://live-replay/" + roomId : room.replayUrl()
        );
        auditRepository.record(
                operatorId,
                "LIVE_ROOM_UPDATE",
                "LIVE_ROOM",
                String.valueOf(roomId),
                safeJson(Map.of(
                        "title", room.title(),
                        "coverUrl", room.coverUrl() == null ? "" : room.coverUrl(),
                        "summary", room.summary() == null ? "" : room.summary(),
                        "accessType", room.accessType(),
                        "squareVisible", room.squareVisible(),
                        "startTime", room.startTime(),
                        "endTime", room.endTime() == null ? "" : room.endTime()
                )),
                safeJson(Map.of(
                        "title", title,
                        "coverUrl", coverUrl == null ? "" : coverUrl,
                        "summary", summary == null ? "" : summary,
                        "accessType", room.liveStatus() == 0 ? accessType : room.accessType(),
                        "squareVisible", request.squareVisible(),
                        "startTime", startTime,
                        "endTime", endTime == null ? "" : endTime
                )),
                RequestIdHolder.get()
        );
        return getRoom(roomId, operatorId);
    }

    @Transactional
    public LiveRoomResponse startRoom(long operatorId, String roleType, long roomId) {
        ensureTeacher(roleType);
        LiveRoomRecord room = requireTeacherRoom(operatorId, roomId);
        if (room.liveStatus() != 0) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_STATUS_INVALID, "只有未开始场次可以开播");
        }
        if (liveRepository.existsOtherLivingRoom(operatorId, roomId)) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_TEACHER_ACTIVE_EXISTS, "当前已有直播中的场次，请先下播后再开启新的直播");
        }
        LocalDateTime now = LocalDateTime.now();
        liveRepository.updateRoomStatus(roomId, 1, now, null);
        notifyLiveStarted(room);
        auditRepository.record(
                operatorId,
                "LIVE_ROOM_START",
                "LIVE_ROOM",
                String.valueOf(roomId),
                safeJson(Map.of("liveStatus", room.liveStatus())),
                safeJson(Map.of("liveStatus", 1, "actualStartTime", now)),
                RequestIdHolder.get()
        );
        return getRoom(roomId, operatorId);
    }

    @Transactional
    public LiveRoomResponse stopRoom(long operatorId, String roleType, long roomId) {
        ensureTeacher(roleType);
        LiveRoomRecord room = requireTeacherRoom(operatorId, roomId);
        if (room.liveStatus() != 1) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_STATUS_INVALID, "只有直播中场次可以下播");
        }
        LocalDateTime now = LocalDateTime.now();
        liveRepository.updateRoomStatus(roomId, 2, null, now);
        auditRepository.record(
                operatorId,
                "LIVE_ROOM_STOP",
                "LIVE_ROOM",
                String.valueOf(roomId),
                safeJson(Map.of("liveStatus", room.liveStatus())),
                safeJson(Map.of("liveStatus", 2, "actualEndTime", now)),
                RequestIdHolder.get()
        );
        return getRoom(roomId, operatorId);
    }

    @Transactional
    public void cancelRoom(long operatorId, String roleType, long roomId) {
        ensureTeacher(roleType);
        LiveRoomRecord room = requireTeacherRoom(operatorId, roomId);
        if (room.liveStatus() != 0) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_STATUS_INVALID, "只有未开始场次可以取消直播");
        }
        liveRepository.cancelRoom(roomId);
        auditRepository.record(
                operatorId,
                "LIVE_ROOM_CANCEL",
                "LIVE_ROOM",
                String.valueOf(roomId),
                safeJson(Map.of("liveStatus", room.liveStatus(), "deleted", false)),
                safeJson(Map.of("deleted", true)),
                RequestIdHolder.get()
        );
    }

    public LiveRoomPageResponse getTeacherRooms(long teacherId, String roleType, Integer liveStatus, int page, int pageSize) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        return pageRooms(liveStatus, null, teacherId, page, pageSize, teacherId);
    }

    public LiveRoomPageResponse getAdminRooms(String roleType, Integer liveStatus, String accessType, int page, int pageSize) {
        ensureAdmin(roleType);
        if (accessType != null && !accessType.isBlank()) {
            validateAccessType(accessType);
        }
        return pageRooms(liveStatus, trimToNull(accessType), null, page, pageSize, null);
    }

    @Transactional
    public LiveReservationResponse reserveRoom(long userId, long roomId) {
        LiveRoomRecord room = requireRoom(roomId);
        requireActiveUser(userId);
        ViewerState viewerState = resolveViewerState(room, userId);
        if (!viewerState.viewerMember()) {
            throw AppException.forbidden(ErrorCodes.LIVE_ROOM_RESERVE_FORBIDDEN, "非会员，无法预约");
        }
        if (!LiveDtos.ACCESS_TYPE_TEACHER_MEMBER.equals(room.accessType())) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_RESERVE_FORBIDDEN, "当前场次不支持会员预约");
        }
        liveRepository.createReservation(roomId, userId);
        userMessageService.sendLiveMessage(userId, roomId, "直播预约成功", "你已预约《" + room.title() + "》，开播后可在直播广场或消息中心进入。");
        return new LiveReservationResponse(roomId, true, requireRoom(roomId).reservationCount());
    }

    private LiveRoomPageResponse pageRooms(
            Integer liveStatus,
            String accessType,
            Long teacherId,
            int page,
            int pageSize,
            Long viewerUserId
    ) {
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        Integer normalizedStatus = liveStatus == null || liveStatus < 0 || liveStatus > 2 ? null : liveStatus;
        return new LiveRoomPageResponse(
                liveRepository.findRooms(normalizedStatus, accessType, teacherId, offset, safePageSize).stream()
                        .map(room -> toRoomResponse(room, resolveViewerState(room, viewerUserId)))
                        .toList(),
                liveRepository.countRooms(normalizedStatus, accessType, teacherId),
                safePage,
                safePageSize
        );
    }

    private LiveRoomRecord requireRoom(long roomId) {
        return liveRepository.findRoomById(roomId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.LIVE_ROOM_NOT_FOUND, "直播场次不存在"));
    }

    private LiveRoomRecord requireTeacherRoom(long teacherId, long roomId) {
        requireActiveUser(teacherId);
        LiveRoomRecord room = requireRoom(roomId);
        if (room.teacherId() != teacherId) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "只能操作自己的直播场次");
        }
        return room;
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private void ensureTeacher(String roleType) {
        if (!RoleConstants.TEACHER.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅讲师可执行此操作");
        }
    }

    private void ensureAdmin(String roleType) {
        if (!RoleConstants.ADMIN.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅管理员可执行此操作");
        }
    }

    private void validateAccessType(String accessType) {
        if (!LiveDtos.ACCESS_TYPE_PUBLIC.equals(accessType) && !LiveDtos.ACCESS_TYPE_TEACHER_MEMBER.equals(accessType)) {
            throw AppException.badRequest(ErrorCodes.LIVE_ROOM_ACCESS_TYPE_INVALID, "直播权限类型不合法");
        }
    }

    private void seedMockContent(long roomId, String title) {
        liveRepository.createMockChat(roomId, "班主任小月", "欢迎进入直播间，当前为独立直播流程演示。", 1);
        liveRepository.createMockChat(roomId, "学员阿宁", "老师好，我已经在直播广场看到这场直播了。", 2);
        liveRepository.createMockChat(roomId, "学员晨晨", "会员直播只允许会员预约和进入，公开直播则所有人都能看。", 3);
        liveRepository.createMockChat(roomId, "助教", "下播后会展示回放占位入口。", 4);
        liveRepository.createMockReplay(roomId, title + " 回放占位", "", "mock://live-replay/" + roomId);
    }

    private void notifyLiveStarted(LiveRoomRecord room) {
        String title = LiveDtos.ACCESS_TYPE_PUBLIC.equals(room.accessType()) ? "你关注的直播已开播" : "会员直播已开播";
        String content = "《" + room.title() + "》正在直播中，可前往直播广场或直播间查看。";
        for (Long userId : liveRepository.findPushTargetUserIds(room.teacherId(), room.accessType())) {
            userMessageService.sendLiveMessage(userId, room.id(), title, content);
        }
    }

    private ViewerState resolveViewerState(LiveRoomRecord room, Long viewerUserId) {
        if (viewerUserId == null) {
            boolean canEnter = LiveDtos.ACCESS_TYPE_PUBLIC.equals(room.accessType());
            return new ViewerState(false, false, false, false, canEnter);
        }
        if (viewerUserId == room.teacherId()) {
            boolean canReserve = LiveDtos.ACCESS_TYPE_TEACHER_MEMBER.equals(room.accessType());
            return new ViewerState(true, false, false, canReserve, true);
        }
        boolean viewerMember = liveRepository.isTeacherMember(viewerUserId, room.teacherId());
        boolean viewerFollowing = liveRepository.isFollowingTeacher(viewerUserId, room.teacherId());
        boolean reserved = liveRepository.isRoomReserved(room.id(), viewerUserId);
        boolean canReserve = LiveDtos.ACCESS_TYPE_TEACHER_MEMBER.equals(room.accessType()) && viewerMember;
        boolean canEnter = LiveDtos.ACCESS_TYPE_PUBLIC.equals(room.accessType()) || viewerMember;
        return new ViewerState(viewerMember, viewerFollowing, reserved, canReserve, canEnter);
    }

    private void ensureCanEnter(LiveRoomRecord room, Long viewerUserId, ViewerState viewerState) {
        if (viewerState.canEnter()) {
            return;
        }
        if (LiveDtos.ACCESS_TYPE_TEACHER_MEMBER.equals(room.accessType()) && viewerUserId == null) {
            throw AppException.unauthorized(ErrorCodes.AUTH_REQUIRED, "会员直播仅限会员进入，请先登录");
        }
        throw AppException.forbidden(ErrorCodes.LIVE_ROOM_ACCESS_DENIED, "当前直播仅限该讲师会员观看");
    }

    private LiveRoomResponse toRoomResponse(LiveRoomRecord record, ViewerState viewerState) {
        boolean exposeMediaUrl = viewerState.canEnter();
        return new LiveRoomResponse(
                record.id(),
                record.courseId(),
                record.teacherId(),
                record.title(),
                record.coverUrl(),
                record.summary(),
                record.accessType(),
                record.squareVisible(),
                record.courseTitle(),
                record.teacherName(),
                record.teacherAvatar(),
                record.startTime(),
                record.endTime(),
                record.actualStartTime(),
                record.actualEndTime(),
                record.liveStatus(),
                exposeMediaUrl ? record.pushUrl() : null,
                exposeMediaUrl ? record.playUrl() : null,
                exposeMediaUrl ? record.replayUrl() : null,
                record.reservationCount(),
                viewerState.viewerMember(),
                viewerState.viewerFollowing(),
                viewerState.reserved(),
                viewerState.canReserve(),
                viewerState.canEnter(),
                record.createdAt(),
                record.updatedAt()
        );
    }

    private LiveSquareItem toSquareItem(LiveRoomRecord record, Long viewerUserId) {
        ViewerState viewerState = resolveViewerState(record, viewerUserId);
        return new LiveSquareItem(
                record.id(),
                record.teacherId(),
                record.title(),
                record.coverUrl(),
                record.summary(),
                record.accessType(),
                record.teacherName(),
                record.teacherAvatar(),
                record.startTime(),
                record.endTime(),
                record.liveStatus(),
                record.reservationCount(),
                viewerState.viewerMember(),
                viewerState.reserved(),
                viewerState.canReserve(),
                viewerState.canEnter()
        );
    }

    private LiveMockChatItem toChatItem(LiveMockChatRecord record) {
        return new LiveMockChatItem(record.id(), record.roomId(), record.nickname(), record.content(), record.sort());
    }

    private LiveMockReplayResponse toReplayResponse(LiveMockReplayRecord record) {
        return new LiveMockReplayResponse(record.id(), record.roomId(), record.replayTitle(), record.coverUrl(), record.jumpUrl());
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private record ViewerState(
            boolean viewerMember,
            boolean viewerFollowing,
            boolean reserved,
            boolean canReserve,
            boolean canEnter
    ) {
    }
}

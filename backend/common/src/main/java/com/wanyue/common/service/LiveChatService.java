package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.LiveChatMessageRecord;
import com.wanyue.common.db.LiveChatMuteRecord;
import com.wanyue.common.db.LiveChatRepository;
import com.wanyue.common.db.LiveChatRoomNoticeRecord;
import com.wanyue.common.db.LiveRoomRecord;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.LiveDtos.LiveChatMessagePageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMessageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteListResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatNoticeResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatSendRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveChatMuteRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveChatNoticeRequest;
import com.wanyue.common.dto.LiveDtos.TeacherLiveChatUnmuteRequest;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LiveChatService {
    private static final String MESSAGE_TYPE_TEXT = "TEXT";

    private final LiveChatRepository liveChatRepository;
    private final LiveService liveService;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final SensitiveWordFilterService sensitiveWordFilterService;
    private final LiveChatEventPublisher liveChatEventPublisher;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<Long, RateLimitWindow> sendRateLimitWindows = new ConcurrentHashMap<>();

    public LiveChatService(
            LiveChatRepository liveChatRepository,
            LiveService liveService,
            UserRepository userRepository,
            AuditRepository auditRepository,
            SensitiveWordFilterService sensitiveWordFilterService,
            LiveChatEventPublisher liveChatEventPublisher,
            ObjectMapper objectMapper
    ) {
        this.liveChatRepository = liveChatRepository;
        this.liveService = liveService;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.sensitiveWordFilterService = sensitiveWordFilterService;
        this.liveChatEventPublisher = liveChatEventPublisher;
        this.objectMapper = objectMapper;
    }

    public LiveChatMessagePageResponse getMessages(long userId, long roomId, long beforeId, int limit) {
        requireActiveUser(userId);
        liveService.requireEnterableRoom(roomId, userId);
        int safeLimit = Math.min(Math.max(limit, 1), 50);
        List<LiveChatMessageRecord> rows = liveChatRepository.findMessages(roomId, Math.max(beforeId, 0), safeLimit + 1);
        boolean hasMore = rows.size() > safeLimit;
        List<LiveChatMessageResponse> list = rows.stream()
                .limit(safeLimit)
                .map(this::toMessageResponse)
                .toList();
        long nextBeforeId = hasMore && !list.isEmpty() ? list.get(list.size() - 1).id() : 0L;
        return new LiveChatMessagePageResponse(list, nextBeforeId, hasMore);
    }

    public LiveChatNoticeResponse getNotice(long userId, long roomId) {
        requireActiveUser(userId);
        liveService.requireEnterableRoom(roomId, userId);
        return liveChatRepository.findRoomNotice(roomId)
                .map(this::toNoticeResponse)
                .orElse(new LiveChatNoticeResponse(roomId, null, null));
    }

    public LiveChatMuteListResponse getActiveMutes(long operatorId, String roleType, long roomId) {
        liveService.requireTeacherOwnedRoom(operatorId, roleType, roomId);
        return new LiveChatMuteListResponse(
                liveChatRepository.findActiveMutes(roomId, LocalDateTime.now()).stream()
                        .map(record -> new LiveChatMuteResponse(record.roomId(), record.userId(), record.mutedUntil(), record.reason()))
                        .toList()
        );
    }

    @Transactional
    public LiveChatMessageResponse sendMessage(long userId, long roomId, LiveChatSendRequest request) {
        UserRecord sender = requireActiveUser(userId);
        LiveRoomRecord room = liveService.requireEnterableRoom(roomId, userId);
        ensureRoomIsLiving(room);
        ensureNotMuted(roomId, userId);
        String content = normalizeContent(request.content());
        if (sensitiveWordFilterService.containsSensitiveWord(content)) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_CONTENT_INVALID, "消息包含敏感词，请修改后再发送");
        }
        ensureRateLimit(userId);

        long messageId = liveChatRepository.createMessage(
                roomId,
                userId,
                sender.nickname(),
                trimToNull(sender.avatar()),
                content,
                MESSAGE_TYPE_TEXT
        );
        LiveChatMessageResponse response = liveChatRepository.findMessageById(messageId)
                .map(this::toMessageResponse)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.LIVE_CHAT_MESSAGE_NOT_FOUND, "消息发送后查询失败"));
        liveChatEventPublisher.publishMessageCreated(response);
        return response;
    }

    @Transactional
    public void deleteMessage(long operatorId, String roleType, long roomId, long messageId) {
        liveService.requireTeacherOwnedRoom(operatorId, roleType, roomId);
        LiveChatMessageRecord current = liveChatRepository.findMessageById(messageId)
                .filter(record -> record.roomId() == roomId && record.status() == 1)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.LIVE_CHAT_MESSAGE_NOT_FOUND, "聊天消息不存在或已删除"));
        int updated = liveChatRepository.softDeleteMessage(roomId, messageId);
        if (updated <= 0) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_MESSAGE_NOT_FOUND, "聊天消息不存在或已删除");
        }
        auditRepository.record(
                operatorId,
                "LIVE_CHAT_MESSAGE_DELETE",
                "LIVE_CHAT_MESSAGE",
                String.valueOf(messageId),
                safeJson(Map.of(
                        "roomId", current.roomId(),
                        "senderUserId", current.senderUserId(),
                        "content", current.content(),
                        "status", current.status()
                )),
                safeJson(Map.of("status", 2, "deleted", true)),
                RequestIdHolder.get()
        );
        liveChatEventPublisher.publishMessageDeleted(roomId, messageId);
    }

    @Transactional
    public LiveChatMuteResponse muteUser(long operatorId, String roleType, long roomId, TeacherLiveChatMuteRequest request) {
        liveService.requireTeacherOwnedRoom(operatorId, roleType, roomId);
        requireActiveUser(request.userId());
        String reason = trimToNull(request.reason());
        LocalDateTime mutedUntil = LocalDateTime.now().plusMinutes(request.minutes());
        liveChatRepository.upsertMute(roomId, request.userId(), mutedUntil, operatorId, reason);
        LiveChatMuteResponse response = new LiveChatMuteResponse(roomId, request.userId(), mutedUntil, reason);
        auditRepository.record(
                operatorId,
                "LIVE_CHAT_USER_MUTE",
                "LIVE_CHAT_MUTE",
                roomId + ":" + request.userId(),
                null,
                safeJson(Map.of(
                        "roomId", roomId,
                        "userId", request.userId(),
                        "minutes", request.minutes(),
                        "mutedUntil", mutedUntil,
                        "reason", reason == null ? "" : reason
                )),
                RequestIdHolder.get()
        );
        liveChatEventPublisher.publishUserMuted(response);
        return response;
    }

    @Transactional
    public void unmuteUser(long operatorId, String roleType, long roomId, TeacherLiveChatUnmuteRequest request) {
        liveService.requireTeacherOwnedRoom(operatorId, roleType, roomId);
        int updated = liveChatRepository.unmute(roomId, request.userId());
        auditRepository.record(
                operatorId,
                "LIVE_CHAT_USER_UNMUTE",
                "LIVE_CHAT_MUTE",
                roomId + ":" + request.userId(),
                null,
                safeJson(Map.of("roomId", roomId, "userId", request.userId(), "updated", updated > 0)),
                RequestIdHolder.get()
        );
    }

    @Transactional
    public LiveChatNoticeResponse updateNotice(long operatorId, String roleType, long roomId, TeacherLiveChatNoticeRequest request) {
        liveService.requireTeacherOwnedRoom(operatorId, roleType, roomId);
        String content = normalizeNotice(request.content());
        LiveChatNoticeResponse before = liveChatRepository.findRoomNotice(roomId)
                .map(this::toNoticeResponse)
                .orElse(new LiveChatNoticeResponse(roomId, null, null));
        liveChatRepository.upsertRoomNotice(roomId, content, operatorId);
        LiveChatNoticeResponse response = liveChatRepository.findRoomNotice(roomId)
                .map(this::toNoticeResponse)
                .orElse(new LiveChatNoticeResponse(roomId, content, LocalDateTime.now()));
        auditRepository.record(
                operatorId,
                "LIVE_CHAT_NOTICE_UPDATE",
                "LIVE_CHAT_NOTICE",
                String.valueOf(roomId),
                safeJson(Map.of("content", before.content() == null ? "" : before.content())),
                safeJson(Map.of("content", response.content() == null ? "" : response.content())),
                RequestIdHolder.get()
        );
        liveChatEventPublisher.publishNoticeUpdated(response);
        return response;
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private void ensureRoomIsLiving(LiveRoomRecord room) {
        if (room.liveStatus() != 1) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_NOT_LIVING, "当前直播未处于直播中，暂不支持发言");
        }
    }

    private void ensureNotMuted(long roomId, long userId) {
        LiveChatMuteRecord mute = liveChatRepository.findActiveMute(roomId, userId, LocalDateTime.now()).orElse(null);
        if (mute != null) {
            throw AppException.forbidden(ErrorCodes.LIVE_CHAT_MUTED, "你已被禁言，暂时无法发言");
        }
    }

    private void ensureRateLimit(long userId) {
        LocalDateTime now = LocalDateTime.now();
        RateLimitWindow window = sendRateLimitWindows.computeIfAbsent(userId, key -> new RateLimitWindow());
        synchronized (window) {
            while (!window.lastThreeSeconds.isEmpty() && window.lastThreeSeconds.peekFirst().isBefore(now.minusSeconds(3))) {
                window.lastThreeSeconds.pollFirst();
            }
            while (!window.lastMinute.isEmpty() && window.lastMinute.peekFirst().isBefore(now.minusMinutes(1))) {
                window.lastMinute.pollFirst();
            }
            if (!window.lastThreeSeconds.isEmpty()) {
                throw AppException.badRequest(ErrorCodes.LIVE_CHAT_RATE_LIMIT, "发言过于频繁，请稍后再试");
            }
            if (window.lastMinute.size() >= 20) {
                throw AppException.badRequest(ErrorCodes.LIVE_CHAT_RATE_LIMIT, "本分钟发言次数已达上限，请稍后再试");
            }
            window.lastThreeSeconds.addLast(now);
            window.lastMinute.addLast(now);
        }
    }

    private String normalizeContent(String value) {
        if (value == null || value.isBlank()) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_CONTENT_INVALID, "消息内容不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 200) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_CONTENT_INVALID, "消息长度不能超过 200 字");
        }
        if (!containsMeaningfulText(trimmed)) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_CONTENT_INVALID, "消息内容无效，请输入文字后再发送");
        }
        return trimmed;
    }

    private String normalizeNotice(String value) {
        if (value == null || value.isBlank()) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_CONTENT_INVALID, "公告内容不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 500) {
            throw AppException.badRequest(ErrorCodes.LIVE_CHAT_CONTENT_INVALID, "公告长度不能超过 500 字");
        }
        return trimmed;
    }

    private boolean containsMeaningfulText(String value) {
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            if (Character.isLetterOrDigit(current)) {
                return true;
            }
            Character.UnicodeScript script = Character.UnicodeScript.of(current);
            if (script == Character.UnicodeScript.HAN) {
                return true;
            }
        }
        return false;
    }

    private LiveChatMessageResponse toMessageResponse(LiveChatMessageRecord record) {
        return new LiveChatMessageResponse(
                record.id(),
                record.roomId(),
                record.senderUserId(),
                record.senderNicknameSnapshot(),
                record.senderAvatarSnapshot(),
                record.content(),
                record.messageType(),
                record.createdAt()
        );
    }

    private LiveChatNoticeResponse toNoticeResponse(LiveChatRoomNoticeRecord record) {
        return new LiveChatNoticeResponse(record.roomId(), record.content(), record.updatedAt());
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

    private static final class RateLimitWindow {
        private final Deque<LocalDateTime> lastThreeSeconds = new ArrayDeque<>();
        private final Deque<LocalDateTime> lastMinute = new ArrayDeque<>();
    }
}

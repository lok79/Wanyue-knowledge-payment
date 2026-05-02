package com.wanyue.live.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.dto.LiveDtos.LiveChatMessageResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatMuteResponse;
import com.wanyue.common.dto.LiveDtos.LiveChatNoticeResponse;
import com.wanyue.common.service.LiveChatEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.LinkedHashMap;
import java.util.Map;

@Primary
@Component
public class LiveChatWebSocketEventPublisher implements LiveChatEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(LiveChatWebSocketEventPublisher.class);

    private final LiveChatWebSocketHandler liveChatWebSocketHandler;
    private final ObjectMapper objectMapper;

    public LiveChatWebSocketEventPublisher(
            LiveChatWebSocketHandler liveChatWebSocketHandler,
            ObjectMapper objectMapper
    ) {
        this.liveChatWebSocketHandler = liveChatWebSocketHandler;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishMessageCreated(LiveChatMessageResponse message) {
        broadcast(
                message.roomId(),
                buildPacket("chat.message.created", message.roomId(), message)
        );
    }

    @Override
    public void publishMessageDeleted(long roomId, long messageId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("messageId", messageId);

        broadcast(
                roomId,
                buildPacket("chat.message.deleted", roomId, data)
        );
    }

    @Override
    public void publishUserMuted(LiveChatMuteResponse mute) {
        broadcast(
                mute.roomId(),
                buildPacket("chat.user.muted", mute.roomId(), mute)
        );
    }

    @Override
    public void publishNoticeUpdated(LiveChatNoticeResponse notice) {
        broadcast(
                notice.roomId(),
                buildPacket("chat.notice.updated", notice.roomId(), notice)
        );
    }

    private void broadcast(long roomId, Map<String, Object> packet) {
        String json;
        try {
            json = objectMapper.writeValueAsString(packet);
        } catch (Exception ex) {
            log.warn("live chat websocket serialize failed: roomId={}", roomId, ex);
            return;
        }

        for (WebSocketSession session : liveChatWebSocketHandler.getRoomSessions(roomId).values()) {
            if (session == null || !session.isOpen()) {
                continue;
            }
            try {
                session.sendMessage(new TextMessage(json));
            } catch (Exception ex) {
                log.warn("live chat websocket push failed: roomId={}, sessionId={}", roomId, session.getId(), ex);
            }
        }
    }

    private Map<String, Object> buildPacket(String event, long roomId, Object data) {
        Map<String, Object> packet = new LinkedHashMap<>();
        packet.put("event", event);
        packet.put("roomId", roomId);
        packet.put("timestamp", System.currentTimeMillis());
        packet.put("data", data);
        return packet;
    }
}

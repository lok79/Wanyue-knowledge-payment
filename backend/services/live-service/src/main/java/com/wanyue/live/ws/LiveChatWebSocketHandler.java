package com.wanyue.live.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.auth.JwtService;
import com.wanyue.common.auth.UserPrincipal;
import com.wanyue.common.db.TokenRepository;
import com.wanyue.common.service.LiveService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LiveChatWebSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(LiveChatWebSocketHandler.class);

    private final JwtService jwtService;
    private final TokenRepository tokenRepository;
    private final LiveService liveService;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, SessionContext> sessionContexts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, WebSocketSession>> roomSessions = new ConcurrentHashMap<>();

    public LiveChatWebSocketHandler(
            JwtService jwtService,
            TokenRepository tokenRepository,
            LiveService liveService,
            ObjectMapper objectMapper
    ) {
        this.jwtService = jwtService;
        this.tokenRepository = tokenRepository;
        this.liveService = liveService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String roomIdText = getQueryParam(session, "roomId");
        String token = getQueryParam(session, "token");

        if (roomIdText == null || roomIdText.isBlank() || token == null || token.isBlank()) {
            log.warn("live chat websocket rejected: missing roomId or token, sessionId={}", session.getId());
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        long roomId;
        try {
            roomId = Long.parseLong(roomIdText);
        } catch (NumberFormatException ex) {
            log.warn("live chat websocket rejected: invalid roomId={}, sessionId={}", roomIdText, session.getId());
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        UserPrincipal principal;
        try {
            principal = jwtService.verifyAccessToken(token);
            if (!tokenRepository.existsActiveAccessToken(principal.userId(), token)) {
                log.warn("live chat websocket rejected: inactive token, sessionId={}, userId={}", session.getId(), principal.userId());
                session.close(CloseStatus.POLICY_VIOLATION);
                return;
            }
            liveService.requireEnterableRoom(roomId, principal.userId());
        } catch (Exception ex) {
            log.warn("live chat websocket rejected: auth or room validation failed, sessionId={}, roomId={}", session.getId(), roomId, ex);
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        sessionContexts.put(session.getId(), new SessionContext(
                roomId,
                token,
                principal.userId(),
                principal.roleType()
        ));

        roomSessions
                .computeIfAbsent(roomId, key -> new ConcurrentHashMap<>())
                .put(session.getId(), session);

        log.info(
                "live chat websocket connected: sessionId={}, roomId={}, userId={}",
                session.getId(),
                roomId,
                principal.userId()
        );

        sendSystemMessage(session, roomId, "聊天室连接成功");
        broadcastViewerCount(roomId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        SessionContext context = sessionContexts.get(session.getId());
        log.info(
                "live chat websocket received message: sessionId={}, roomId={}, userId={}, payload={}",
                session.getId(),
                context == null ? null : context.roomId(),
                context == null ? null : context.userId(),
                message.getPayload()
        );
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        SessionContext context = sessionContexts.remove(session.getId());
        if (context != null) {
            removeSessionFromRoom(context.roomId(), session.getId());
            broadcastViewerCount(context.roomId());
        }
        log.info(
                "live chat websocket closed: sessionId={}, roomId={}, userId={}, status={}",
                session.getId(),
                context == null ? null : context.roomId(),
                context == null ? null : context.userId(),
                status
        );
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        SessionContext context = sessionContexts.get(session.getId());
        log.warn(
                "live chat websocket error: sessionId={}, roomId={}, userId={}",
                session.getId(),
                context == null ? null : context.roomId(),
                context == null ? null : context.userId(),
                exception
        );
    }

    public Map<String, WebSocketSession> getRoomSessions(long roomId) {
        return roomSessions.getOrDefault(roomId, new ConcurrentHashMap<>());
    }

    private void removeSessionFromRoom(long roomId, String sessionId) {
        ConcurrentHashMap<String, WebSocketSession> sessions = roomSessions.get(roomId);
        if (sessions == null) {
            return;
        }
        sessions.remove(sessionId);
        if (sessions.isEmpty()) {
            roomSessions.remove(roomId);
        }
    }

    private void sendSystemMessage(WebSocketSession session, long roomId, String message) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", message);

        sendPacketToSession(session, buildPacket("chat.system", roomId, data));
    }

    private void broadcastViewerCount(long roomId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("viewerCount", countAudienceConnections(roomId));

        String json;
        try {
            json = objectMapper.writeValueAsString(buildPacket("chat.room.viewer-count", roomId, data));
        } catch (Exception ex) {
            log.warn("live chat websocket viewer count serialize failed: roomId={}", roomId, ex);
            return;
        }

        for (WebSocketSession session : getRoomSessions(roomId).values()) {
            if (session == null || !session.isOpen()) {
                continue;
            }
            try {
                session.sendMessage(new TextMessage(json));
            } catch (Exception ex) {
                log.warn("live chat websocket viewer count push failed: roomId={}, sessionId={}", roomId, session.getId(), ex);
            }
        }
    }

    private void sendPacketToSession(WebSocketSession session, Map<String, Object> packet) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(packet);
            session.sendMessage(new TextMessage(json));
        } catch (Exception ex) {
            log.warn("live chat websocket send packet failed: sessionId={}", session.getId(), ex);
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

    private String getQueryParam(WebSocketSession session, String key) {
        if (session.getUri() == null || session.getUri().getQuery() == null) {
            return null;
        }
        String query = session.getUri().getQuery();
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            String[] parts = pair.split("=", 2);
            String currentKey = decode(parts[0]);
            if (!key.equals(currentKey)) {
                continue;
            }
            return parts.length > 1 ? decode(parts[1]) : "";
        }
        return null;
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private int countAudienceConnections(long roomId) {
        int count = 0;
        for (String sessionId : getRoomSessions(roomId).keySet()) {
            SessionContext context = sessionContexts.get(sessionId);
            if (context == null) {
                continue;
            }
            if (!"TEACHER".equalsIgnoreCase(context.roleType())) {
                count += 1;
            }
        }
        return count;
    }

    private record SessionContext(long roomId, String token, long userId, String roleType) {
    }
}

package kr.or.dev.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kr.or.dev.dto.chat.ChatEventDto;
import kr.or.dev.service.ChatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
@Slf4j
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final int SEND_TIME_LIMIT_MILLIS = 10_000;
    private static final int SEND_BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;

    private final ObjectMapper objectMapper;
    private final ChatService chatService;
    private final ConcurrentMap<Long, ConcurrentMap<String, Set<ConcurrentWebSocketSessionDecorator>>> rooms = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, SessionBinding> sessions = new ConcurrentHashMap<>();

    @Autowired
    public ChatWebSocketHandler(ObjectMapper objectMapper, ChatService chatService) {
        this.objectMapper = objectMapper;
        this.chatService = chatService;
    }

    ChatWebSocketHandler(ObjectMapper objectMapper) {
        this(objectMapper, null);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long chatNo = chatNo(session);
        String actorMemberId = actorMemberId(session);
        if (chatNo == null || actorMemberId == null) {
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }

        ConcurrentWebSocketSessionDecorator decorated = new ConcurrentWebSocketSessionDecorator(
                session,
                SEND_TIME_LIMIT_MILLIS,
                SEND_BUFFER_SIZE_LIMIT_BYTES
        );
        String sessionId = sessionId(session);
        SessionBinding binding = new SessionBinding(chatNo, actorMemberId, decorated);
        SessionBinding replaced = sessions.put(sessionId, binding);
        if (replaced != null) {
            removeBinding(sessionId, replaced);
        }
        rooms.computeIfAbsent(chatNo, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(actorMemberId, ignored -> ConcurrentHashMap.newKeySet())
                .add(decorated);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        session.close(CloseStatus.POLICY_VIOLATION.withReason("Chat events are created through authenticated HTTP requests"));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeBinding(sessionId(session), sessions.remove(sessionId(session)));
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    public void publish(Long chatNo, ChatEventDto event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            log.warn("Chat event serialization failed for room {}", chatNo);
            return;
        }
        TextMessage message = new TextMessage(payload);
        ConcurrentMap<String, Set<ConcurrentWebSocketSessionDecorator>> room = rooms.get(chatNo);
        if (room == null) {
            return;
        }
        room.forEach((actorMemberId, actorSessions) -> {
            if (!isCurrentMember(chatNo, actorMemberId)) {
                closeActorSessions(chatNo, actorMemberId);
                return;
            }
            for (ConcurrentWebSocketSessionDecorator session : Set.copyOf(actorSessions)) {
                if (!session.isOpen()) {
                    removeBinding(sessionId(session), sessions.remove(sessionId(session)));
                    continue;
                }
                try {
                    session.sendMessage(message);
                } catch (IOException | RuntimeException exception) {
                    removeBinding(sessionId(session), sessions.remove(sessionId(session)));
                    closeQuietly(session, CloseStatus.SERVER_ERROR);
                }
            }
        });
    }

    public void closeActorSessions(Long chatNo, String actorMemberId) {
        ConcurrentMap<String, Set<ConcurrentWebSocketSessionDecorator>> room = rooms.get(chatNo);
        if (room == null) {
            return;
        }
        Set<ConcurrentWebSocketSessionDecorator> actorSessions = room.remove(actorMemberId);
        if (actorSessions != null) {
            for (ConcurrentWebSocketSessionDecorator session : Set.copyOf(actorSessions)) {
                sessions.remove(sessionId(session));
                closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            }
        }
        if (room.isEmpty()) {
            rooms.remove(chatNo, room);
        }
    }

    private boolean isCurrentMember(Long chatNo, String actorMemberId) {
        if (chatService == null) {
            return true;
        }
        try {
            return chatService.isMember(chatNo, actorMemberId);
        } catch (RuntimeException exception) {
            log.warn("Chat membership validation failed for room {}", chatNo);
            return false;
        }
    }

    private void removeBinding(String sessionId, SessionBinding binding) {
        if (binding == null) {
            return;
        }
        ConcurrentMap<String, Set<ConcurrentWebSocketSessionDecorator>> room = rooms.get(binding.chatNo());
        if (room == null) {
            return;
        }
        Set<ConcurrentWebSocketSessionDecorator> actorSessions = room.get(binding.actorMemberId());
        if (actorSessions != null) {
            actorSessions.remove(binding.session());
            if (actorSessions.isEmpty()) {
                room.remove(binding.actorMemberId(), actorSessions);
            }
        }
        if (room.isEmpty()) {
            rooms.remove(binding.chatNo(), room);
        }
    }

    private Long chatNo(WebSocketSession session) {
        Object chatNo = session.getAttributes().get(ChatWebSocketHandshakeInterceptor.CHAT_NO_ATTRIBUTE);
        if (chatNo instanceof Long value) {
            return value;
        }
        return null;
    }

    private String actorMemberId(WebSocketSession session) {
        Object actorMemberId = session.getAttributes().get(ChatWebSocketHandshakeInterceptor.MEMBER_ID_ATTRIBUTE);
        if (actorMemberId instanceof String value && !value.isBlank()) {
            return value;
        }
        return null;
    }

    private String sessionId(WebSocketSession session) {
        String id = session.getId();
        return id == null ? "anonymous-" + System.identityHashCode(session) : id;
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException | RuntimeException ignored) {
        }
    }

    private record SessionBinding(Long chatNo, String actorMemberId, ConcurrentWebSocketSessionDecorator session) {
    }
}

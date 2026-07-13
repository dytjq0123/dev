package kr.or.dev.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import kr.or.dev.dto.chat.ChatEventDto;
import kr.or.dev.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class ChatWebSocketSecurityTest {

    @Test
    void handshakeRejectsAnonymousMalformedAndNonMemberConnections() {
        ChatService chatService = mock(ChatService.class);
        ChatWebSocketHandshakeInterceptor interceptor = new ChatWebSocketHandshakeInterceptor(chatService);
        WebSocketHandler handler = mock(WebSocketHandler.class);

        MockHttpServletRequest anonymous = request("/chat-ws", "chat_no=1", null);
        assertThat(interceptor.beforeHandshake(
                new ServletServerHttpRequest(anonymous),
                new ServletServerHttpResponse(new MockHttpServletResponse()),
                handler,
                new HashMap<>()
        )).isFalse();

        Principal principal = () -> "member@example.com";
        MockHttpServletRequest malformed = request("/chat-ws", "chat_no=not-a-number", principal);
        assertThat(interceptor.beforeHandshake(
                new ServletServerHttpRequest(malformed),
                new ServletServerHttpResponse(new MockHttpServletResponse()),
                handler,
                new HashMap<>()
        )).isFalse();

        when(chatService.isMember(2L, principal.getName())).thenReturn(false);
        MockHttpServletRequest outsider = request("/chat-ws", "chat_no=2", principal);
        assertThat(interceptor.beforeHandshake(
                new ServletServerHttpRequest(outsider),
                new ServletServerHttpResponse(new MockHttpServletResponse()),
                handler,
                new HashMap<>()
        )).isFalse();
    }

    @Test
    void authorizedHandshakeStoresServerValidatedRoomNumber() {
        ChatService chatService = mock(ChatService.class);
        ChatWebSocketHandshakeInterceptor interceptor = new ChatWebSocketHandshakeInterceptor(chatService);
        Principal principal = () -> "member@example.com";
        when(chatService.isMember(7L, principal.getName())).thenReturn(true);
        Map<String, Object> attributes = new HashMap<>();

        boolean accepted = interceptor.beforeHandshake(
                new ServletServerHttpRequest(request("/chat-ws", "chat_no=7", principal)),
                new ServletServerHttpResponse(new MockHttpServletResponse()),
                mock(WebSocketHandler.class),
                attributes
        );

        assertThat(accepted).isTrue();
        assertThat(attributes.get(ChatWebSocketHandshakeInterceptor.CHAT_NO_ATTRIBUTE)).isEqualTo(7L);
        assertThat(attributes.get("authorizedMemberId")).isEqualTo(principal.getName());
    }

    @Test
    void publishIsRoomScopedAndServerAuthorsJsonIdentity() throws Exception {
        ChatWebSocketHandler handler = new ChatWebSocketHandler(new ObjectMapper());
        WebSocketSession roomA = session(1L);
        WebSocketSession roomB = session(2L);
        handler.afterConnectionEstablished(roomA);
        handler.afterConnectionEstablished(roomB);

        handler.publish(1L, new ChatEventDto(
                "message", "server-member", "서버 닉네임", "쉼표,<b>문자열</b>", null, null, false, "now"
        ));

        ArgumentCaptor<TextMessage> message = forClass(TextMessage.class);
        verify(roomA).sendMessage(message.capture());
        assertThat(message.getValue().getPayload()).isEqualTo(
                "{\"kind\":\"message\",\"memberId\":\"server-member\",\"nickname\":\"서버 닉네임\","
                        + "\"content\":\"쉼표,<b>문자열</b>\",\"fileId\":null,\"fileName\":null,\"inlineImage\":false,\"time\":\"now\"}"
        );
        verify(roomB, never()).sendMessage(any());
    }

    @Test
    void inboundApplicationPayloadIsRejectedInsteadOfBroadcast() throws Exception {
        ChatWebSocketHandler handler = new ChatWebSocketHandler(new ObjectMapper());
        WebSocketSession session = session(1L, "member@example.com");
        handler.afterConnectionEstablished(session);

        handler.handleMessage(session, new TextMessage("forged nickname,<script>alert(1)</script>"));

        verify(session).close(any(CloseStatus.class));
        verify(session, never()).sendMessage(any());
    }

    @Test
    void connectionWithoutTrustedActorIsClosedInsteadOfBeingAddedToARoom() throws Exception {
        ChatWebSocketHandler handler = new ChatWebSocketHandler(new ObjectMapper());
        WebSocketSession session = session(1L, null);

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.POLICY_VIOLATION);
    }

    private static MockHttpServletRequest request(String path, String query, Principal principal) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setQueryString(query);
        request.setUserPrincipal(principal);
        return request;
    }

    private static WebSocketSession session(Long chatNo) {
        return session(chatNo, "member@example.com");
    }

    private static WebSocketSession session(Long chatNo, String actorId) {
        WebSocketSession session = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(ChatWebSocketHandshakeInterceptor.CHAT_NO_ATTRIBUTE, chatNo);
        if (actorId != null) {
            attributes.put("authorizedMemberId", actorId);
        }
        when(session.getAttributes()).thenReturn(attributes);
        when(session.isOpen()).thenReturn(true);
        return session;
    }
}

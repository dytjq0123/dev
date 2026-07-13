package kr.or.dev.config;

import kr.or.dev.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ChatWebSocketHandshakeInterceptor implements HandshakeInterceptor {

    static final String CHAT_NO_ATTRIBUTE = "authorizedChatNo";
    static final String MEMBER_ID_ATTRIBUTE = "authorizedMemberId";

    private final ChatService chatService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        Principal principal = request.getPrincipal();
        Long chatNo = parseChatNo(request);
        if (principal == null || chatNo == null || !chatService.isMember(chatNo, principal.getName())) {
            return false;
        }
        attributes.put(CHAT_NO_ATTRIBUTE, chatNo);
        attributes.put(MEMBER_ID_ATTRIBUTE, principal.getName());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                               ServerHttpResponse response,
                               WebSocketHandler wsHandler,
                               Exception exception) {
    }

    private Long parseChatNo(ServerHttpRequest request) {
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
        String value = query.getFirst("chat_no");
        try {
            return value == null ? null : Long.valueOf(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}

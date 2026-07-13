package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ChatClientSecurityTest {

    @Test
    void activeChatClientsUseSameOriginJsonAndTextOnlyDomRendering() throws IOException {
        String room = read("src/main/resources/templates/chat/chatRoom.html");
        String dropdown = read("src/main/resources/templates/fragments/top_chat_drop_box.html");

        assertThat(room)
                .contains("location.protocol === 'https:' ? 'wss:' : 'ws:'")
                .contains("location.host + '/chat-ws?chat_no='")
                .contains("JSON.parse(event.data)")
                .contains("textContent")
                .doesNotContain("wsocket.send", ".innerHTML", ".html(", "appendMessage(",
                        "opener.parent.search", "chat.chat_ip", "chat.chat_port");
        assertThat(dropdown)
                .contains("textContent")
                .doesNotContain(".innerHTML", ".html(", "/chat/pop", "mem_phone", "chat_ip");
    }

    @Test
    void chatMutationsDoNotAcceptCallerSuppliedActorOrGetRequests() throws IOException {
        String controller = read("src/main/java/kr/or/dev/controller/ChatController.java");
        String create = read("src/main/resources/templates/chat/createChat.html");

        assertThat(controller)
                .doesNotContain("@RequestParam(\"mem_id\")", "@GetMapping(\"/insert\")", "@GetMapping(\"/insertMulti\")")
                .contains("@AuthenticationPrincipal UserDetailsImpl userDetails");
        assertThat(create)
                .contains("th:action=\"@{/chat/insertMulti}\"")
                .contains("method=\"post\"")
                .doesNotContain("name=\"mem_id\"");
    }

    @Test
    void chatAndWebSocketAreNotPublicSecurityMatchers() throws IOException {
        String security = read("src/main/java/kr/or/dev/config/SecurityConfig.java");
        assertThat(security).doesNotContain("\"/chat/**\"").doesNotContain("\"/chat-ws\"");
    }

    private String read(String file) throws IOException {
        return Files.readString(Path.of(file));
    }
}

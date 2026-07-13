package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ChatDropBoxSecurityTest {

    @Test
    void unusedChatRefreshCannotInjectServerValuesAsHtml() throws IOException {
        Path fragment = Path.of("src/main/resources/templates/fragments/top_chat_drop_box.html");
        Path legacyScript = Path.of("src/main/resources/static/js/top_chat_drop_box.js");
        String source = Files.readString(fragment);

        assertThat(source).doesNotContain("function search()", ".chat-box-basic\").html(");
        assertThat(legacyScript).doesNotExist();
    }
}

package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAccessibilityTest {

    @Test
    void loginNavigationAndLogoAreKeyboardAccessibleWithReadableTabStyles() throws IOException {
        String template = read("src/main/resources/templates/login.html");
        String stylesheet = read("src/main/resources/static/css/style_login.css");

        assertThat(template)
                .contains("<a class=\"login-logo marbtm-30\" href=\"/login\"")
                .contains("alt=\"FLOWOLF 로그인\"")
                .contains("<button type=\"button\" class=\"sign-up-link default-back-color\" aria-controls=\"sign-up-form\">")
                .contains("<button type=\"button\" class=\"find-id-link\" aria-controls=\"find-id-form\">")
                .doesNotContain("<li class=\"sign-up-link", "<li class=\"find-id-link");
        assertThat(stylesheet)
                .contains("button.find-id-link {background-color:#087f5b}")
                .contains("button:focus-visible");
    }

    private String read(String file) throws IOException {
        return Files.readString(Path.of(file));
    }
}

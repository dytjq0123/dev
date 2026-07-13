package kr.or.dev.config;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.member.Member;
import kr.or.dev.service.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberService memberService;

    @Test
    void anonymousUserCannotOpenProjectMainThroughLoginProcessingUrl() throws Exception {
        mockMvc.perform(get("/pro/main"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login/view"));
    }

    @Test
    void loginViewRendersHiddenCsrfFieldForNativeLogin() throws Exception {
        mockMvc.perform(get("/login/view"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<input type=\"hidden\" name=\"_csrf\"")));
    }

    @Test
    void directPasswordResetPostIsUnavailableAndDoesNotInvokeMemberService() throws Exception {
        mockMvc.perform(post("/login/memPwSet")
                        .with(csrf())
                        .param("mem_id", "target@example.com")
                        .param("mem_pw", "replacement-password"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(memberService);
    }

    @Test
    void retiredOauthAuthorizationPathRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login/view"));
    }

    @Test
    void loginViewDoesNotExposeOauthAuthorizationLinks() throws Exception {
        mockMvc.perform(get("/login/view"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/oauth2/authorization"))));
    }

    @Test
    void loginLogoutGetIsRejectedSoLogoutCannotBeTriggeredByNavigation() throws Exception {
        mockMvc.perform(get("/login/logout")
                        .with(user(new UserDetailsImpl(Member.builder()
                                .mem_id("member@example.com")
                                .mem_nick("member")
                                .mem_pw("encoded-password")
                                .role(Role.USER)
                                .build()))))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void topNavigationUsesCsrfProtectedPostForLogout() throws IOException {
        String source = Files.readString(Path.of("src/main/resources/templates/fragments/common/top.html"));

        assertThat(source).contains(
                "th:action=\"@{/login/logout}\"",
                "method=\"post\"",
                "th:name=\"${_csrf.parameterName}\"",
                "th:value=\"${_csrf.token}\"");
    }

    @Test
    void memberWithdrawalEndsTheSessionAndReturnsToLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        UserDetailsImpl userDetails = new UserDetailsImpl(Member.builder()
                .mem_id("member@example.com")
                .mem_nick("member")
                .mem_pw("encoded-password")
                .role(Role.USER)
                .build());

        mockMvc.perform(post("/mem/memOut")
                        .session(session)
                        .with(user(userDetails))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("alertMessage"))
                .andExpect(model().attribute("searchUrl", "/login/view"));

        assertThat(session.isInvalid()).isTrue();
        verify(memberService).removeMember("member@example.com");
    }

    @Test
    void memberWithdrawalFormIncludesCsrfField() throws IOException {
        String source = Files.readString(Path.of("src/main/resources/templates/fragments/member/mem_edit_out.html"));

        assertThat(source).contains(
                "th:name=\"${_csrf.parameterName}\"",
                "th:value=\"${_csrf.token}\"");
    }

    @Test
    void authenticatedPasswordUpdateFormRendersHiddenCsrfField() throws Exception {
        UserDetailsImpl userDetails = new UserDetailsImpl(Member.builder()
                .mem_id("member@example.com")
                .mem_nick("member")
                .mem_pw("encoded-password")
                .role(Role.USER)
                .build());

        mockMvc.perform(get("/mem/memEdit").with(user(userDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern(
                        "(?s).*<form action=\"/mem/memPwUpdate\" method=\"post\" id=\"pwFrm\">\\s*"
                                + "<input type=\"hidden\" name=\"_csrf\"[^>]*>.*")));
    }

    @Test
    void securityConfigDoesNotPermitRetiredOauthPaths() throws IOException {
        String source = Files.readString(Path.of("src/main/java/kr/or/dev/config/SecurityConfig.java"));

        assertThat(source).doesNotContain("\"/oauth2/**\"");
    }
}

package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectInviteClientFlowTest {

    @Test
    void projectMemberCandidateButtonDoesNotSubmitBeforeItsAsyncMembershipCheck() throws IOException {
        String fragment = Files.readString(Path.of(
                "src/main/resources/templates/fragments/project/pop_invite_proMem.html"));
        String inviteScript = Files.readString(Path.of("src/main/resources/static/js/flowolf_custom.js"));

        assertThat(fragment).contains("<button type=\"button\" class=\"invite-add-btn\">");
        assertThat(inviteScript)
                .doesNotContain("/pro/chk")
                .contains("$('<strong>').addClass('float-left size-14 color-black').text(nick)")
                .contains("$('<input>').attr({type: 'hidden', name: 'mem_id'}).val(id)");
    }
}

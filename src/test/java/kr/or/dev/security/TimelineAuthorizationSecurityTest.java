package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.basic.Basic;
import kr.or.dev.entity.timeline.reply.Reply;
import kr.or.dev.repository.BasicRepository;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.ReplyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TimelineAuthorizationSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired EntityManager entityManager;
    @Autowired MemberRepository memberRepository;
    @Autowired KindRepository kindRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired BasicRepository basicRepository;
    @Autowired ReplyRepository replyRepository;

    private Member alice;
    private Member bob;
    private Member mallory;
    private Project project;
    private Project foreignProject;
    private Basic basic;

    @BeforeEach
    void setUp() {
        alice = memberRepository.save(member("alice@example.com"));
        bob = memberRepository.save(member("bob@example.com"));
        mallory = memberRepository.save(member("mallory@example.com"));
        Kind kind = kindRepository.save(Kind.builder().kind_name("work").build());
        project = projectRepository.save(Project.builder().pro_name("project").pro_cont("p").kind(kind).member(alice).build());
        project.addProjectMember(alice);
        project.addProjectMember(bob);
        foreignProject = projectRepository.save(Project.builder().pro_name("foreign").pro_cont("f").kind(kind).member(mallory).build());
        foreignProject.addProjectMember(mallory);
        basic = basicRepository.save(Basic.builder().basic_cont("original").project(project).member(bob).build());
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void outsiderCannotInsertBasicIntoForeignProject() throws Exception {
        mockMvc.perform(post("/basic/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("basic_cont", "attack"))
                .andExpect(status().isNotFound());
        assertThat(basicRepository.findAll()).extracting(Basic::getBasic_cont).doesNotContain("attack");
    }

    @Test
    void memberCannotUpdateOrDeleteAnotherAuthorsBasic() throws Exception {
        mockMvc.perform(post("/basic/update").with(authenticated(alice)).with(csrf())
                        .param("basic_no", basic.getBasic_no().toString()).param("basic_cont", "changed"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/basic/delete").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", basic.getBasic_no().toString()))
                .andExpect(status().isForbidden());
        assertThat(reloadBasic().getBasic_cont()).isEqualTo("original");
        assertThat(reloadBasic().getBasic_del_chk()).isEqualTo("n");
    }

    @Test
    void projectOwnerCanFixBasicButMemberCannot() throws Exception {
        mockMvc.perform(post("/basic/fix").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", basic.getBasic_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/basic/fix").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", basic.getBasic_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isOk());
        assertThat(reloadBasic().getBasic_fix_chk()).isEqualTo("y");
    }

    @Test
    void replyInsertRejectsMismatchedProjectAndTimeline() throws Exception {
        mockMvc.perform(post("/rep/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", foreignProject.getPro_no().toString())
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", basic.getBasic_no().toString())
                        .param("rep_cont", "cross project"))
                .andExpect(status().isNotFound());
        assertThat(replyRepository.findAll()).isEmpty();
    }

    @Test
    void replyAuthorOnlyCanUpdateAndDelete() throws Exception {
        TimeLine timeline = new TimeLine();
        timeline.setBasic(basicRepository.findById(basic.getBasic_no()).orElseThrow());
        Reply reply = replyRepository.save(Reply.builder().rep_cont("reply").member(bob).timeLine(timeline).build());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/rep/update").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("rep_no", reply.getRep_no().toString()).param("rep_cont", "attack"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/rep/delete").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("timeline_no", reply.getRep_no().toString()))
                .andExpect(status().isForbidden());
        assertThat(replyRepository.findById(reply.getRep_no()).orElseThrow().getRep_del_chk()).isEqualTo("n");
    }

    @Test
    void reactionMutationEndpointsAreRemoved() throws Exception {
        mockMvc.perform(post("/emo/insert").with(authenticated(mallory)).with(csrf())
                        .param("emo_no", "1").param("timeline_col", "basic_no").param("timeline_no", basic.getBasic_no().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/emo/insert").with(authenticated(bob)).with(csrf())
                        .param("emo_no", "1").param("timeline_col", "basic_no").param("timeline_no", basic.getBasic_no().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/emo/delete").with(authenticated(alice)).with(csrf())
                        .param("emo_no", "1").param("timeline_col", "basic_no")
                        .param("timeline_no", basic.getBasic_no().toString()).param("emo_user_no", bob.getMem_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void ambiguousLegacyReactionRowsCannotBeUsedToDeleteAnotherUsersTarget() throws Exception {
        mockMvc.perform(post("/emo/delete").with(authenticated(alice)).with(csrf())
                        .param("emo_no", "1")
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", basic.getBasic_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void legacyMutationGetsAreRejectedAndPostNeedsCsrf() throws Exception {
        mockMvc.perform(get("/basic/delete").with(authenticated(bob)).param("timeline_no", basic.getBasic_no().toString())).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/basic/fix").with(authenticated(alice)).param("timeline_no", basic.getBasic_no().toString()).param("fix_chk", "y")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/rep/delete").with(authenticated(bob)).param("pro_no", project.getPro_no().toString()).param("timeline_no", "1")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/emo/insert").with(authenticated(bob)).param("emo_no", "1").param("timeline_col", "basic_no").param("timeline_no", basic.getBasic_no().toString())).andExpect(status().isNotFound());
        mockMvc.perform(post("/basic/delete").with(authenticated(bob)).param("timeline_no", basic.getBasic_no().toString())).andExpect(status().isForbidden());
        assertThat(reloadBasic().getBasic_del_chk()).isEqualTo("n");
    }

    private Basic reloadBasic() {
        entityManager.flush();
        entityManager.clear();
        return basicRepository.findById(basic.getBasic_no()).orElseThrow();
    }

    private Member member(String id) {
        return Member.builder().mem_id(id).mem_name(id).mem_nick(id).mem_pw("pw").mem_chk("y")
                .mem_alim_kind("none").mem_pic_name("profile.png").mem_pic_path("").mem_pic_upload("profile.png")
                .mem_phone("010-0000-0000").mem_howjoin("test").role(Role.USER).build();
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}

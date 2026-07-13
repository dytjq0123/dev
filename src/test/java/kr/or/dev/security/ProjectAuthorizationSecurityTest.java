package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProjectAuthorizationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private KindRepository kindRepository;

    @Autowired
    private ProjectRepository projectRepository;

    private Member alice;
    private Member bob;
    private Member mallory;
    private Kind kind;
    private Project project;

    @BeforeEach
    void setUp() {
        alice = memberRepository.save(member("alice@example.com"));
        bob = memberRepository.save(member("bob@example.com"));
        mallory = memberRepository.save(member("mallory@example.com"));
        kind = kindRepository.save(Kind.builder().kind_name("업무").build());

        project = projectRepository.save(Project.builder()
                .pro_name("Alice project")
                .pro_cont("owner-only project")
                .kind(kind)
                .member(alice)
                .build());
        project.addProjectMember(alice);
        project.addProjectMember(bob);
        projectRepository.flush();
        entityManager.clear();
    }

    @Test
    void memberCanReadTheirProject() throws Exception {
        mockMvc.perform(get("/pro/detail/{proNo}", project.getPro_no())
                        .with(authenticated(bob)))
                .andExpect(status().isOk());
    }

    @Test
    void outsiderCannotReadAProjectByReplayingItsRawNumber() throws Exception {
        mockMvc.perform(get("/pro/detail/{proNo}", project.getPro_no())
                        .with(authenticated(mallory)))
                .andExpect(status().isNotFound());
    }

    @Test
    void outsiderCannotChangeColorEvenWhenForgingAnOwnerMemberId() throws Exception {
        mockMvc.perform(post("/pro/colorUpdate")
                        .with(authenticated(mallory))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_color", "back-color-red")
                        .param("mem_id", alice.getMem_id()))
                .andExpect(status().isNotFound());

        assertThat(reloadProject().getPro_color()).isNull();
    }

    @Test
    void projectMutationWithoutCsrfIsRejectedBeforeItCanChangeState() throws Exception {
        mockMvc.perform(post("/pro/colorUpdate")
                        .with(authenticated(alice))
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_color", "back-color-red"))
                .andExpect(status().isForbidden());

        assertThat(reloadProject().getPro_color()).isNull();
    }

    @Test
    void ownerCanUpdateProject() throws Exception {
        mockMvc.perform(post("/pro/update")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_name", "renamed project")
                        .param("pro_cont", "updated description")
                        .param("kind_no", kind.getKind_no().toString()))
                .andExpect(status().isOk());

        assertThat(reloadProject().getPro_name()).isEqualTo("renamed project");
    }

    @Test
    void memberCannotUpdateAnOwnersProject() throws Exception {
        mockMvc.perform(post("/pro/update")
                        .with(authenticated(bob))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_name", "mallory cannot rename")
                        .param("pro_cont", "blocked")
                        .param("kind_no", kind.getKind_no().toString()))
                .andExpect(status().isForbidden());

        assertThat(reloadProject().getPro_name()).isEqualTo("Alice project");
    }

    @Test
    void ownerCanDeleteProject() throws Exception {
        mockMvc.perform(post("/pro/delete")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isOk());

        assertThat(reloadProject().getPro_del_chk()).isEqualTo("y");
    }

    @Test
    void ownerCanInviteAProjectMember() throws Exception {
        mockMvc.perform(post("/pro/invite")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("mem_id", mallory.getMem_id()))
                .andExpect(status().isOk());

        assertThat(reloadProject().getMemberList())
                .extracting(Member::getMem_id)
                .contains(mallory.getMem_id());
    }

    @Test
    void ownerCannotInviteTheSameMemberTwice() throws Exception {
        mockMvc.perform(post("/pro/invite")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("mem_id", mallory.getMem_id()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/pro/invite")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("mem_id", mallory.getMem_id()))
                .andExpect(status().isOk());

        assertThat(reloadProject().getMemberList())
                .extracting(Member::getMem_id)
                .filteredOn(mallory.getMem_id()::equals)
                .hasSize(1);
    }

    @Test
    void memberCannotInviteAnotherProjectMember() throws Exception {
        mockMvc.perform(post("/pro/invite")
                        .with(authenticated(bob))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("mem_id", mallory.getMem_id()))
                .andExpect(status().isForbidden());

        assertThat(reloadProject().getMemberList())
                .extracting(Member::getMem_id)
                .doesNotContain(mallory.getMem_id());
    }

    @Test
    void ownerCanUpdateProjectColor() throws Exception {
        mockMvc.perform(post("/pro/colorUpdate")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_color", "back-color-blue-d"))
                .andExpect(status().isOk());

        assertThat(reloadProject().getPro_color()).isEqualTo("back-color-blue-d");
    }

    @Test
    void memberCannotUpdateAnOwnersProjectColor() throws Exception {
        mockMvc.perform(post("/pro/colorUpdate")
                        .with(authenticated(bob))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_color", "back-color-red"))
                .andExpect(status().isForbidden());

        assertThat(reloadProject().getPro_color()).isNull();
    }

    @Test
    void memberCanLeaveTheirOwnProject() throws Exception {
        mockMvc.perform(post("/pro/deleteProUser")
                        .with(authenticated(bob))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isOk());

        assertThat(reloadProject().getMemberList())
                .extracting(Member::getMem_id)
                .doesNotContain(bob.getMem_id());
    }

    @Test
    void ownerCannotLeaveTheirOnlyOwnedProject() throws Exception {
        mockMvc.perform(post("/pro/deleteProUser")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isForbidden());

        assertThat(reloadProject().getMemberList())
                .extracting(Member::getMem_id)
                .contains(alice.getMem_id());
    }

    @Test
    void deletedProjectCannotBeRead() throws Exception {
        markProjectDeleted();

        mockMvc.perform(get("/pro/detail/{proNo}", project.getPro_no())
                        .with(authenticated(alice)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletedProjectCannotBeMutated() throws Exception {
        markProjectDeleted();

        mockMvc.perform(post("/pro/colorUpdate")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_color", "back-color-red"))
                .andExpect(status().isNotFound());

        assertThat(reloadProject().getPro_color()).isNull();
    }

    @Test
    void deletedProjectIsExcludedFromProjectMainList() throws Exception {
        markProjectDeleted();

        MvcResult result = mockMvc.perform(get("/pro/main")
                        .with(authenticated(alice)))
                .andExpect(status().isOk())
                .andReturn();

        List<?> visibleProjects = (List<?>) result.getModelAndView()
                .getModel()
                .get("projectList");
        assertThat(visibleProjects)
                .extracting(value -> ((Project) value).getPro_no())
                .doesNotContain(project.getPro_no());
    }

    @Test
    void formerProjectMutationGetEndpointsAreMethodNotAllowed() throws Exception {
        mockMvc.perform(get("/pro/update")
                        .with(authenticated(alice))
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_name", "legacy get update")
                        .param("pro_cont", "must not persist")
                        .param("kind_no", kind.getKind_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/pro/deleteProUser")
                        .with(authenticated(bob))
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/pro/delete")
                        .with(authenticated(alice))
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/pro/colorUpdate")
                        .with(authenticated(mallory))
                        .param("pro_no", project.getPro_no().toString())
                        .param("pro_color", "back-color-red"))
                .andExpect(status().isMethodNotAllowed());

        assertThat(reloadProject().getPro_name()).isEqualTo("Alice project");
        assertThat(reloadProject().getPro_del_chk()).isEqualTo("n");
        assertThat(reloadProject().getPro_color()).isNull();
        assertThat(reloadProject().getMemberList())
                .extracting(Member::getMem_id)
                .contains(bob.getMem_id());
    }

    private Member member(String memberId) {
        return Member.builder()
                .mem_id(memberId)
                .mem_name(memberId)
                .mem_nick(memberId)
                .mem_pw("encoded-password")
                .mem_chk("y")
                .mem_alim_kind("none")
                .mem_pic_name("profile.png")
                .mem_pic_path("")
                .mem_pic_upload("profile.png")
                .mem_phone("010-0000-0000")
                .mem_howjoin("test")
                .role(Role.USER)
                .build();
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }

    private Project reloadProject() {
        entityManager.flush();
        entityManager.clear();
        return projectRepository.findById(project.getPro_no()).orElseThrow();
    }

    private void markProjectDeleted() {
        projectRepository.findById(project.getPro_no()).orElseThrow().deleteProject();
        projectRepository.flush();
        entityManager.clear();
    }
}

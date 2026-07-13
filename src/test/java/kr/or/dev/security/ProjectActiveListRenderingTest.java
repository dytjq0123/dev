package kr.or.dev.security;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.controller.ProjectController;
import kr.or.dev.dto.member.CurrentMemberView;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectActiveListRenderingTest {

    @Autowired
    private ProjectController projectController;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private KindRepository kindRepository;

    @Autowired
    private ProjectRepository projectRepository;

    private Member alice;
    private Long projectNo;

    @BeforeEach
    void setUp() {
        alice = new TransactionTemplate(transactionManager).execute(status -> {
            String fixtureId = UUID.randomUUID().toString();
            Member owner = memberRepository.save(member("alice-" + fixtureId + "@example.com"));
            Member bob = memberRepository.save(member("bob-" + fixtureId + "@example.com"));
            Kind kind = kindRepository.save(Kind.builder().kind_name("업무").build());
            Project project = projectRepository.save(Project.builder()
                    .pro_name("rendered project")
                    .pro_cont("rendered project description")
                    .kind(kind)
                    .member(owner)
                    .build());
            project.addProjectMember(owner);
            project.addProjectMember(bob);
            projectRepository.flush();
            projectNo = project.getPro_no();
            return owner;
        });
    }

    @Test
    void projectMainProvidesMembersThatCanRenderOutsideATestTransaction() {
        assertThat(TestTransaction.isActive()).isFalse();

        ConcurrentModel model = new ConcurrentModel();
        projectController.proMain(new UserDetailsImpl(alice), currentMember(alice), new MockHttpSession(), model);

        assertProjectMembersCanRender(model);
    }

    @Test
    void projectAllProvidesMembersThatCanRenderOutsideATestTransaction() {
        assertThat(TestTransaction.isActive()).isFalse();

        ConcurrentModel model = new ConcurrentModel();
        projectController.allPro(new UserDetailsImpl(alice), currentMember(alice), model);

        assertProjectMembersCanRender(model);
    }

    @Test
    void projectPagesRenderWithOsivDisabledAndDetachedAuthenticationPrincipal() throws Exception {
        assertThat(TestTransaction.isActive()).isFalse();

        mockMvc.perform(get("/pro/main").with(authenticated(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("rendered project")));

        mockMvc.perform(get("/pro/detail/{proNo}", projectNo).with(authenticated(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("rendered project")));
    }

    private void assertProjectMembersCanRender(ConcurrentModel model) {
        List<?> projects = (List<?>) model.getAttribute("projectList");

        assertThat(projects).singleElement().satisfies(value ->
                assertThat(((Project) value).getMemberList())
                        .extracting(Member::getMem_id)
                        .contains(alice.getMem_id())
        );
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

    private CurrentMemberView currentMember(Member member) {
        return new CurrentMemberView(
                member.getMem_no(),
                member.getMem_id(),
                member.getMem_nick(),
                List.of(),
                List.of(),
                Set.of(),
                List.of()
        );
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}

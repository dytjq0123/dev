package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.basic.Basic;
import kr.or.dev.entity.timeline.collection.Collection;
import kr.or.dev.repository.BasicRepository;
import kr.or.dev.repository.CollectionRepository;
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
class CollectionAuthorizationSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired EntityManager entityManager;
    @Autowired MemberRepository memberRepository;
    @Autowired KindRepository kindRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired BasicRepository basicRepository;
    @Autowired CollectionRepository collectionRepository;

    private Member alice;
    private Member bob;
    private Member mallory;
    private Basic visibleBasic;

    @BeforeEach
    void setUp() {
        alice = memberRepository.save(member("collection-alice@example.com"));
        bob = memberRepository.save(member("collection-bob@example.com"));
        mallory = memberRepository.save(member("collection-mallory@example.com"));
        attachCollection(alice);
        attachCollection(bob);
        attachCollection(mallory);

        Kind kind = kindRepository.save(Kind.builder().kind_name("collection-security").build());
        Project visibleProject = projectRepository.save(Project.builder()
                .pro_name("visible").pro_cont("visible").kind(kind).member(alice).build());
        visibleProject.addProjectMember(alice);
        visibleProject.addProjectMember(bob);
        Project foreignProject = projectRepository.save(Project.builder()
                .pro_name("foreign").pro_cont("foreign").kind(kind).member(mallory).build());
        foreignProject.addProjectMember(mallory);
        visibleBasic = basicRepository.save(Basic.builder()
                .basic_cont("visible basic").project(visibleProject).member(alice).build());
        basicRepository.save(Basic.builder()
                .basic_cont("foreign basic").project(foreignProject).member(mallory).build());
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void projectMemberCanCollectVisibleActiveTimeline() throws Exception {
        mockMvc.perform(post("/coll/insert").with(authenticated(bob)).with(csrf())
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isOk());

        assertThat(collectionOf(bob).getBasicList())
                .extracting(Basic::getBasic_no)
                .containsExactly(visibleBasic.getBasic_no());
    }

    @Test
    void outsiderCannotCollectTimelineFromAnotherProject() throws Exception {
        mockMvc.perform(post("/coll/insert").with(authenticated(mallory)).with(csrf())
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isNotFound());

        assertThat(collectionOf(mallory).getBasicList()).isEmpty();
    }

    @Test
    void deletedOrMismatchedTimelineCannotBeCollected() throws Exception {
        basicRepository.findById(visibleBasic.getBasic_no()).orElseThrow().deleteBasic();
        entityManager.flush();

        mockMvc.perform(post("/coll/insert").with(authenticated(alice)).with(csrf())
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/coll/insert").with(authenticated(alice)).with(csrf())
                        .param("timeline_col", "unknown_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isNotFound());

        assertThat(collectionOf(alice).getBasicList()).isEmpty();
    }

    @Test
    void deletingFromOwnCollectionDoesNotMutateAnotherUsersCollection() throws Exception {
        addToCollection(alice, visibleBasic);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/coll/delete").with(authenticated(bob)).with(csrf())
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isNotFound());

        assertThat(collectionOf(alice).getBasicList())
                .extracting(Basic::getBasic_no)
                .containsExactly(visibleBasic.getBasic_no());
    }

    @Test
    void collectionMutationsRequirePostAndCsrf() throws Exception {
        mockMvc.perform(get("/coll/insert").with(authenticated(alice))
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/coll/delete").with(authenticated(alice))
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/coll/insert").with(authenticated(alice))
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/coll/delete").with(authenticated(alice))
                        .param("timeline_col", "basic_no")
                        .param("timeline_no", visibleBasic.getBasic_no().toString()))
                .andExpect(status().isForbidden());
    }

    private void attachCollection(Member member) {
        Collection collection = collectionRepository.save(Collection.builder().member(member).build());
        member.setCollection(collection);
    }

    private void addToCollection(Member member, Basic basic) {
        collectionRepository.findByMemNo(member.getMem_no()).get(0).addCollBasic(basic);
    }

    private Collection collectionOf(Member member) {
        entityManager.flush();
        entityManager.clear();
        return collectionRepository.findByMemNo(member.getMem_no()).get(0);
    }

    private Member member(String id) {
        return Member.builder().mem_id(id).mem_name(id).mem_nick(id).mem_pw("encoded-password")
                .mem_chk("y").mem_alim_kind("none").mem_pic_name("profile.png").mem_pic_path("")
                .mem_pic_upload("profile.png").mem_phone("010-0000-0000").mem_howjoin("test").role(Role.USER).build();
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}

package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.box.Box;
import kr.or.dev.entity.group.important.Important;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.partner.Partner;
import kr.or.dev.repository.BoxRepository;
import kr.or.dev.repository.ImportantRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.PartnerRepository;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BoxMemberPrivacySecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PartnerRepository partnerRepository;

    @Autowired
    private BoxRepository boxRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ImportantRepository importantRepository;

    @Autowired
    private EntityManager entityManager;

    private Member alice;
    private Member bob;
    private Member mallory;
    private Box aliceBox;
    private Project aliceProject;
    private Project bobProject;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();
        alice = memberRepository.save(member("alice-" + suffix + "@example.com", "010-1111-1111"));
        bob = memberRepository.save(member("bob-" + suffix + "@example.com", "010-2222-2222"));
        mallory = memberRepository.save(member("mallory-" + suffix + "@example.com", "010-3333-3333"));

        Important important = importantRepository.save(Important.builder().member(alice).build());
        alice.setImportant(important);

        aliceProject = projectRepository.save(Project.builder()
                .pro_name("alice project")
                .pro_cont("visible")
                .member(alice)
                .build());
        aliceProject.addProjectMember(alice);

        bobProject = projectRepository.save(Project.builder()
                .pro_name("bob project")
                .pro_cont("private")
                .member(bob)
                .build());
        bobProject.addProjectMember(bob);

        aliceBox = boxRepository.save(Box.builder().box_name("alice box").member(alice).build());
        memberRepository.flush();
    }

    @Test
    void foreignBoxCannotBeReadUpdatedDeletedOrAttached() throws Exception {
        mockMvc.perform(get("/boxPro/list")
                        .with(authenticated(mallory))
                        .param("box_no", aliceBox.getBox_no().toString()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/box/update")
                        .with(authenticated(mallory))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("box_name", "stolen"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/box/delete")
                        .with(authenticated(mallory))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/boxPro/insert")
                        .with(authenticated(mallory))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", aliceProject.getPro_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void boxOwnerCanReadUpdateAndDeleteTheirBox() throws Exception {
        mockMvc.perform(get("/boxPro/list")
                        .with(authenticated(alice))
                        .param("box_no", aliceBox.getBox_no().toString()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/box/update")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("box_name", "renamed"))
                .andExpect(status().isOk());
        assertThat(boxRepository.findById(aliceBox.getBox_no()).orElseThrow().getBox_name())
                .isEqualTo("renamed");

        mockMvc.perform(post("/box/delete")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString()))
                .andExpect(status().isOk());
        assertThat(boxRepository.findById(aliceBox.getBox_no())).isEmpty();
    }

    @Test
    void boxOwnerCanAttachAndRemoveOnlyAProjectVisibleToThem() throws Exception {
        mockMvc.perform(post("/boxPro/insert")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", bobProject.getPro_no().toString()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/boxPro/insert")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", aliceProject.getPro_no().toString()))
                .andExpect(status().is3xxRedirection());

        entityManager.flush();
        entityManager.clear();
        assertThat(boxRepository.findById(aliceBox.getBox_no()).orElseThrow().getProjectList())
                .extracting(Project::getPro_no)
                .containsExactly(aliceProject.getPro_no());

        mockMvc.perform(post("/boxPro/delete")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", aliceProject.getPro_no().toString()))
                .andExpect(status().is3xxRedirection());

        entityManager.flush();
        entityManager.clear();
        assertThat(boxRepository.findById(aliceBox.getBox_no()).orElseThrow().getProjectList())
                .isEmpty();
    }

    @Test
    void boxListHidesProjectsThatBecameInvisibleAndOwnerCanDetachTheirStaleLinks() throws Exception {
        Project sharedProject = projectRepository.save(Project.builder()
                .pro_name("shared project")
                .pro_cont("visible before leaving")
                .member(bob)
                .build());
        sharedProject.addProjectMember(bob);
        sharedProject.addProjectMember(alice);

        aliceBox.addBoxProject(sharedProject);
        aliceBox.addBoxProject(bobProject);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/boxPro/list")
                        .with(authenticated(alice))
                        .param("box_no", aliceBox.getBox_no().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("shared project")));

        Project persistedShared = projectRepository.findWithMembersById(sharedProject.getPro_no()).orElseThrow();
        Member aliceParticipant = persistedShared.getMemberList().stream()
                .filter(member -> member.getMem_id().equals(alice.getMem_id()))
                .findFirst()
                .orElseThrow();
        persistedShared.remProjectMember(aliceParticipant);
        projectRepository.findById(bobProject.getPro_no()).orElseThrow().deleteProject();
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/boxPro/list")
                        .with(authenticated(alice))
                        .param("box_no", aliceBox.getBox_no().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("shared project"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("bob project"))));

        mockMvc.perform(post("/boxPro/delete")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", sharedProject.getPro_no().toString()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/boxPro/delete")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", bobProject.getPro_no().toString()))
                .andExpect(status().is3xxRedirection());

        entityManager.flush();
        entityManager.clear();
        assertThat(boxRepository.findById(aliceBox.getBox_no()).orElseThrow().getProjectList()).isEmpty();
    }

    @Test
    void boxMutationsRejectGetAndPostWithoutCsrf() throws Exception {
        mockMvc.perform(get("/box/insert")
                        .with(authenticated(alice))
                        .param("box_name", "new box"))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(get("/boxPro/insert")
                        .with(authenticated(alice))
                        .param("box_no", aliceBox.getBox_no().toString())
                        .param("pro_no", aliceProject.getPro_no().toString()))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(post("/box/insert")
                        .with(authenticated(alice))
                        .param("box_name", "new box"))
                .andExpect(status().isForbidden());
    }

    @Test
    void boxCreationIgnoresForgedMemberIdAndUsesPrincipal() throws Exception {
        mockMvc.perform(post("/box/insert")
                        .with(authenticated(alice))
                        .with(csrf())
                        .param("box_name", "principal box")
                        .param("mem_id", bob.getMem_id()))
                .andExpect(status().isOk());

        assertThat(boxRepository.findAll())
                .filteredOn(box -> box.getBox_name().equals("principal box"))
                .singleElement()
                .extracting(box -> box.getMember().getMem_id())
                .isEqualTo(alice.getMem_id());
    }

    @Test
    void phoneIsVisibleOnlyToSelfOrAcceptedPartner() throws Exception {
        Partner accepted = Partner.builder().ptn_apply(alice).ptn_accept(bob).build();
        accepted.updatePtn();
        partnerRepository.saveAndFlush(accepted);

        mockMvc.perform(get("/mem/ptnChk")
                        .with(authenticated(bob))
                        .param("mem_id", alice.getMem_id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNum").value("010-1111-1111"))
                .andExpect(jsonPath("$.ptnResult").value("true"));

        mockMvc.perform(get("/mem/ptnChk")
                        .with(authenticated(alice))
                        .param("mem_id", alice.getMem_id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNum").value("010-1111-1111"));

        mockMvc.perform(get("/mem/ptnChk")
                        .with(authenticated(mallory))
                        .param("mem_id", alice.getMem_id()))
                .andExpect(status().isNotFound());
    }

    @Test
    void arbitraryProjectMembershipProbeEndpointDoesNotExist() throws Exception {
        mockMvc.perform(get("/pro/chk")
                        .with(authenticated(alice))
                        .param("pro_no", aliceProject.getPro_no().toString())
                        .param("mem_id", bob.getMem_id()))
                .andExpect(status().isNotFound());
    }

    @Test
    void personalFileListDerivesOwnerFromPrincipal() throws Exception {
        mockMvc.perform(get("/files/fileBox")
                        .with(authenticated(alice))
                        .param("mem_id", bob.getMem_id()))
                .andExpect(status().isOk());
    }

    @Test
    void memberControlledProfileValuesAreRenderedAsText() throws Exception {
        String script = Files.readString(Path.of("src/main/resources/static/js/flowolf_custom.js"));

        assertThat(script).contains("profileNick.text(mem_nick)")
                .contains("profileId.text(mem_id)")
                .contains("profilePhone.text(data.phoneNum)")
                .doesNotContain("profileNick.html(mem_nick)")
                .doesNotContain("profileId.html(mem_id)")
                .doesNotContain("profilePhone.html(data.phoneNum)");
    }

    @Test
    void taskManagerSelectionBuildsMemberMarkupWithDomNodes() throws Exception {
        String script = Files.readString(Path.of("src/main/resources/static/js/flowolf_custom.js"));

        assertThat(script)
                .contains("var taskUser = $('<div>', {class: 'name-tag'})")
                .contains("taskUser.append($('<strong>', {class: 'marleft-10'}).text(name))")
                .contains(".val(id)")
                .doesNotContain("taskUserList.append(\n\t\t\t\"<div class=\\\"name-tag\\\"");
    }

    private Member member(String memberId, String phone) {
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
                .mem_phone(phone)
                .mem_howjoin("test")
                .role(Role.USER)
                .build();
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}

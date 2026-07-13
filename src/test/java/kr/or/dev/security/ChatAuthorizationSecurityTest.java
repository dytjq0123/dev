package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.partner.Partner;
import kr.or.dev.entity.talk.chat.Chat;
import kr.or.dev.entity.talk.chat_con.ChatCon;
import kr.or.dev.entity.talk.chat_con.ChatConFile;
import kr.or.dev.entity.talk.chat_file.ChatFile;
import kr.or.dev.repository.ChatConFileRepository;
import kr.or.dev.repository.ChatConRepository;
import kr.or.dev.repository.ChatFileRepository;
import kr.or.dev.repository.ChatRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.PartnerRepository;
import kr.or.dev.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ChatAuthorizationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private ChatRepository chatRepository;

    @Autowired
    private ChatConRepository chatConRepository;

    @Autowired
    private ChatConFileRepository chatConFileRepository;

    @Autowired
    private ChatFileRepository chatFileRepository;

    @Autowired
    private PartnerRepository partnerRepository;

    @Autowired
    private ProjectRepository projectRepository;

    private Member owner;
    private Member member;
    private Member outsider;
    private Chat chat;

    @BeforeEach
    void setUp() {
        owner = memberRepository.save(member("owner@example.com", "방장"));
        member = memberRepository.save(member("member@example.com", "참여자"));
        outsider = memberRepository.save(member("outsider@example.com", "외부인"));
        chat = chatRepository.save(Chat.builder()
                .chat_title("안전한 대화")
                .member(owner)
                .build());
        chat.addChatMember(member);
        Partner acceptedPartner = partnerRepository.save(Partner.builder()
                .ptn_apply(owner)
                .ptn_accept(member)
                .build());
        acceptedPartner.updatePtn();
        chatRepository.flush();
        entityManager.clear();
    }

    @Test
    void anonymousUserCannotOpenChat() throws Exception {
        mockMvc.perform(get("/chat/detail").param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login/view"));
    }

    @Test
    void mutationWithoutCsrfIsRejected() throws Exception {
        mockMvc.perform(post("/chat/insertChatCon")
                        .with(authenticated(member))
                        .param("chat_no", chat.getChat_no().toString())
                        .param("msg", "hello"))
                .andExpect(status().isForbidden());

        assertThat(chatConRepository.findByChatNo(chat.getChat_no())).isEmpty();
    }

    @Test
    void outsiderCannotReadRoomByRawNumber() throws Exception {
        mockMvc.perform(get("/chat/detail")
                        .with(authenticated(outsider))
                        .param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void memberCanReadRoomWithOsivDisabledAndStoredXssIsRenderedAsText() throws Exception {
        ChatCon message = chatConRepository.save(ChatCon.builder()
                .chat(chatRepository.findById(chat.getChat_no()).orElseThrow())
                .member(memberRepository.findById(owner.getMem_no()).orElseThrow())
                .chat_cont("안녕,<script>alert(1)</script>")
                .build());
        chatConFileRepository.save(ChatConFile.builder()
                .chat(chatRepository.findById(chat.getChat_no()).orElseThrow())
                .chatCon(message)
                .build());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/chat/detail")
                        .with(authenticated(member))
                        .param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("안녕,")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    @Test
    void createChatPageRendersRecipientDtosWithOsivDisabled() throws Exception {
        mockMvc.perform(get("/chat/createChat")
                        .with(authenticated(owner)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(member.getMem_id())))
                .andExpect(content().string(containsString(member.getMem_nick())));
    }

    @Test
    void outsiderCannotPostMessage() throws Exception {
        mockMvc.perform(post("/chat/insertChatCon")
                        .with(authenticated(outsider))
                        .with(csrf())
                        .param("chat_no", chat.getChat_no().toString())
                        .param("msg", "forged"))
                .andExpect(status().isNotFound());
    }

    @Test
    void leaveAlwaysUsesAuthenticatedActorInsteadOfForgedMemberId() throws Exception {
        mockMvc.perform(post("/chat/deleteChat")
                        .with(authenticated(member))
                        .with(csrf())
                        .param("chat_no", chat.getChat_no().toString())
                        .param("mem_id", owner.getMem_id()))
                .andExpect(status().isOk());

        Chat reloaded = chatRepository.findById(chat.getChat_no()).orElseThrow();
        assertThat(reloaded.getMemberList()).extracting(Member::getMem_id)
                .contains(owner.getMem_id())
                .doesNotContain(member.getMem_id());
    }

    @Test
    void creatorCannotLeaveWhileOtherMembersRemain() throws Exception {
        mockMvc.perform(post("/chat/deleteChat")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().isForbidden());

        entityManager.clear();
        Chat reloaded = chatRepository.findWithMembersById(chat.getChat_no()).orElseThrow();
        assertThat(reloaded.getMemberList()).extracting(Member::getMem_id)
                .contains(owner.getMem_id(), member.getMem_id());
    }

    @Test
    void onlyCreatorCanRenameRoom() throws Exception {
        mockMvc.perform(post("/chat/chatModify")
                        .with(authenticated(member))
                        .with(csrf())
                        .contentType("application/x-www-form-urlencoded")
                        .param("chat_no", chat.getChat_no().toString())
                        .param("chat_title", "탈취한 제목"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/chat/chatModify")
                        .with(authenticated(owner))
                        .with(csrf())
                        .contentType("application/x-www-form-urlencoded")
                        .param("chat_no", chat.getChat_no().toString())
                        .param("chat_title", "새 제목"))
                .andExpect(status().isOk());

        assertThat(chatRepository.findById(chat.getChat_no()).orElseThrow().getChat_title())
                .isEqualTo("새 제목");
    }

    @Test
    void outsiderCannotReadRoster() throws Exception {
        mockMvc.perform(post("/chat/chatUserList")
                        .with(authenticated(outsider))
                        .with(csrf())
                        .param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void directCreateIsPostCsrfProtectedAndUsesAuthenticatedCreator() throws Exception {
        mockMvc.perform(get("/chat/insert")
                        .with(authenticated(owner))
                        .param("ptn_id", member.getMem_id()))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(post("/chat/insert")
                        .with(authenticated(owner))
                        .param("ptn_id", member.getMem_id()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/chat/insert")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("ptn_id", member.getMem_id())
                        .param("mem_id", outsider.getMem_id())
                        .param("chat_title", "새 대화"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/chat/detail?chat_no=*"));

        Chat created = chatRepository.findAll().stream()
                .filter(candidate -> "새 대화".equals(candidate.getChat_title()))
                .findFirst().orElseThrow();
        assertThat(created.getMember().getMem_id()).isEqualTo(owner.getMem_id());
    }

    @Test
    void createRejectsSelfUnknownAndDuplicateRecipients() throws Exception {
        mockMvc.perform(post("/chat/insert")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("ptn_id", owner.getMem_id()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/chat/insert")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("ptn_id", "missing@example.com"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/chat/insertMulti")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("ptn", member.getMem_id(), member.getMem_id()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletedSharedProjectDoesNotAuthorizeChatCreation() throws Exception {
        Member projectOwner = memberRepository.findById(owner.getMem_no()).orElseThrow();
        Member projectOutsider = memberRepository.findById(outsider.getMem_no()).orElseThrow();
        Project deletedProject = projectRepository.save(Project.builder()
                .pro_name("삭제된 프로젝트")
                .pro_cont("shared access must not survive deletion")
                .member(projectOwner)
                .build());
        deletedProject.addProjectMember(projectOwner);
        deletedProject.addProjectMember(projectOutsider);
        deletedProject.deleteProject();
        projectRepository.flush();
        entityManager.clear();

        mockMvc.perform(post("/chat/insert")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("ptn_id", outsider.getMem_id()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unsafeInlineCapableFileIsRejected() throws Exception {
        MockMultipartFile svg = new MockMultipartFile(
                "sendFile", "attack.svg", "image/svg+xml", "<svg><script>alert(1)</script></svg>".getBytes()
        );

        mockMvc.perform(multipart("/chat/insertChatFile")
                        .file(svg)
                        .with(authenticated(member))
                        .with(csrf())
                        .param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().isBadRequest());

        assertThat(chatFileRepository.findByChatNo(chat.getChat_no())).isEmpty();
    }

    @Test
    void chatFileAccessIsRoomBoundAndUsesSafeHeaders() throws Exception {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        );
        MockMultipartFile image = new MockMultipartFile("sendFile", "쉼표,사진.png", "image/png", png);
        mockMvc.perform(multipart("/chat/insertChatFile")
                        .file(image)
                        .with(authenticated(member))
                        .with(csrf())
                        .param("chat_no", chat.getChat_no().toString()))
                .andExpect(status().isOk());
        Long fileNo = chatFileRepository.findByChatNo(chat.getChat_no()).getFirst().getChat_file_no();

        mockMvc.perform(get("/chat/fileDownload")
                        .with(authenticated(outsider))
                        .param("chat_file_no", fileNo.toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/chat/img")
                        .with(authenticated(outsider))
                        .param("chat_file_no", fileNo.toString()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/chat/fileDownload")
                        .with(authenticated(member))
                        .param("chat_file_no", fileNo.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(header().string("Content-Type", "application/octet-stream"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")));
        mockMvc.perform(get("/chat/img")
                        .with(authenticated(member))
                        .param("chat_file_no", fileNo.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(header().string("Content-Type", "image/png"));
    }

    @Test
    void legacyNonUuidChatStorageNameFailsClosed() throws Exception {
        ChatFile legacy = chatFileRepository.save(ChatFile.builder()
                .chat_file_name("legacy.txt")
                .chat_file_path("")
                .chat_file_upload("legacy-upload-name")
                .chat(chatRepository.findById(chat.getChat_no()).orElseThrow())
                .member(memberRepository.findById(member.getMem_no()).orElseThrow())
                .type("file")
                .build());

        mockMvc.perform(get("/chat/fileDownload")
                        .with(authenticated(member))
                        .param("chat_file_no", legacy.getChat_file_no().toString()))
                .andExpect(status().isNotFound());
    }

    private static Member member(String id, String nick) {
        return Member.builder()
                .mem_id(id)
                .mem_name(nick)
                .mem_nick(nick)
                .mem_pw("encoded-password")
                .mem_chk("y")
                .role(Role.USER)
                .build();
    }

    private static RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}

package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.member.MemberUpdateProfileDto;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.member.Member;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.service.MemberService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileStorageSecurityTest {

    private static final byte[] PNG_BYTES = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    private final Path profileRoot = Path.of("build/test-data/profile-images").toAbsolutePath().normalize();
    private final List<Path> profileFiles = new ArrayList<>();
    private Set<Path> initialProfileFiles;

    private Member owner;
    private Member attacker;

    @BeforeEach
    void setUp() throws IOException {
        java.nio.file.Files.createDirectories(profileRoot);
        initialProfileFiles = profileFilesOnDisk();
        String testSuffix = UUID.randomUUID().toString();
        owner = memberRepository.save(member("owner-" + testSuffix + "@example.com"));
        attacker = memberRepository.save(member("attacker-" + testSuffix + "@example.com"));
        memberRepository.flush();
        entityManager.clear();
    }

    @AfterEach
    void removeProfileFiles() throws IOException {
        for (Path profileFile : profileFiles) {
            java.nio.file.Files.deleteIfExists(profileFile);
        }
        if (owner != null) {
            memberRepository.findById(owner.getMem_no())
                    .map(Member::getMem_pic_upload)
                    .filter(this::isCanonicalUuid)
                    .map(profileRoot::resolve)
                    .ifPresent(profileFiles::add);
        }
        for (Path profileFile : profileFilesOnDisk()) {
            if (!initialProfileFiles.contains(profileFile) && profileFiles.contains(profileFile)) {
                java.nio.file.Files.deleteIfExists(profileFile);
            }
        }
    }

    @Test
    void attackerCannotUpdateAnotherMembersProfileBySupplyingTheirMemId() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/mem/memUpdate")
                        .file("mem_pic", new byte[0])
                        .with(authenticated(attacker))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .param("mem_id", owner.getMem_id())
                        .param("mem_name", "forged name")
                        .param("mem_nick", "forged nick"))
                .andExpect(status().isNotFound());

        assertThat(reload(owner).getMem_name()).isEqualTo(owner.getMem_id());
    }

    @Test
    void ownerCanReadTheirProfileOnlyFromTheConfiguredRoot() throws Exception {
        String storedName = UUID.randomUUID().toString();
        writeProfile(storedName, PNG_BYTES);
        persistProfile(owner, "avatar.png", storedName);

        mockMvc.perform(get("/mem/profile")
                        .with(authenticated(owner))
                        .param("mem_id", owner.getMem_id()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG_BYTES))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void authenticatedMemberCanReadAnotherMembersProfile() throws Exception {
        String storedName = UUID.randomUUID().toString();
        writeProfile(storedName, PNG_BYTES);
        persistProfile(owner, "avatar.png", storedName);

        mockMvc.perform(get("/mem/profile")
                        .with(authenticated(attacker))
                .param("mem_id", owner.getMem_id()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG_BYTES))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"));
    }

    @Test
    void unknownMemberProfileIsNotFound() throws Exception {
        mockMvc.perform(get("/mem/profile")
                        .with(authenticated(attacker))
                        .param("mem_id", "missing@example.com"))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingProfileBytesAreNotFound() throws Exception {
        persistProfile(owner, "missing.png", UUID.randomUUID().toString());

        mockMvc.perform(get("/mem/profile")
                        .with(authenticated(attacker))
                        .param("mem_id", owner.getMem_id()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rollbackRemovesNewProfileBytes() {
        Set<Path> before = profileFilesOnDisk();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        transaction.executeWithoutResult(status -> {
            changeProfile(
                    profileUpdate(owner),
                    new org.springframework.mock.web.MockMultipartFile("mem_pic", "avatar.png", "image/png", PNG_BYTES),
                    new UserDetailsImpl(owner)
            );
            status.setRollbackOnly();
        });

        assertThat(profileFilesOnDisk()).isEqualTo(before);
    }

    @Test
    void committedProfileReplacementDeletesTheOldGeneratedFile() throws IOException {
        String oldStoredName = UUID.randomUUID().toString();
        Path oldProfile = writeProfile(oldStoredName, PNG_BYTES);
        persistProfile(owner, "old.png", oldStoredName);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        transaction.executeWithoutResult(status -> changeProfile(
                profileUpdate(owner),
                new org.springframework.mock.web.MockMultipartFile("mem_pic", "new.png", "image/png", PNG_BYTES),
                new UserDetailsImpl(owner)
        ));

        assertThat(oldProfile).doesNotExist();
    }

    private MemberUpdateProfileDto profileUpdate(Member member) {
        return new MemberUpdateProfileDto(member.getMem_id(), member.getMem_name(), member.getMem_nick());
    }

    private void changeProfile(MemberUpdateProfileDto profile, org.springframework.mock.web.MockMultipartFile file, UserDetailsImpl userDetails) {
        try {
            memberService.changeProfile(profile, file, userDetails.getMember().getMem_id());
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void persistProfile(Member member, String originalName, String storedName) {
        member.updateProfile(member.getMem_name(), member.getMem_nick(), originalName, "", storedName);
        memberRepository.saveAndFlush(member);
        entityManager.clear();
        owner = memberRepository.findById(member.getMem_no()).orElseThrow();
    }

    private Path writeProfile(String storedName, byte[] content) throws IOException {
        Path profile = profileRoot.resolve(storedName);
        java.nio.file.Files.write(profile, content);
        profileFiles.add(profile);
        return profile;
    }

    private Set<Path> profileFilesOnDisk() {
        try (var stream = java.nio.file.Files.list(profileRoot)) {
            return stream.collect(java.util.stream.Collectors.toCollection(HashSet::new));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private Member reload(Member member) {
        entityManager.clear();
        return memberRepository.findById(member.getMem_no()).orElseThrow();
    }

    private boolean isCanonicalUuid(String value) {
        try {
            return UUID.fromString(value).toString().equals(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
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
}

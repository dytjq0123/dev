package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.files.Files;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.basic.Basic;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.reply.Reply;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.repository.BasicRepository;
import kr.or.dev.repository.FilesRepository;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.ReplyRepository;
import kr.or.dev.repository.TaskRepository;
import kr.or.dev.service.FilesService;
import kr.or.dev.service.StorageService;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FilesStorageSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilesService filesService;

    @Autowired
    private StorageService storageService;

    @Autowired
    private FilesRepository filesRepository;

    @Autowired
    private BasicRepository basicRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private KindRepository kindRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ReplyRepository replyRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final Path storageRoot = Path.of("build/test-data/uploads").toAbsolutePath().normalize();
    private final List<Path> storedTestFiles = new ArrayList<>();

    private Member owner;
    private Member outsider;
    private Project project;

    @BeforeEach
    void setUp() throws IOException {
        java.nio.file.Files.createDirectories(storageRoot);
        owner = memberRepository.save(member("owner@example.com"));
        outsider = memberRepository.save(member("outsider@example.com"));
        Kind kind = kindRepository.save(Kind.builder().kind_name("security-test").build());
        project = projectRepository.save(Project.builder()
                .pro_name("private project")
                .pro_cont("file authorization test")
                .kind(kind)
                .member(owner)
                .build());
        project.addProjectMember(owner);
        projectRepository.flush();
        entityManager.clear();
    }

    @AfterEach
    void deleteTraversalTarget() throws IOException {
        for (Path storedTestFile : storedTestFiles) {
            java.nio.file.Files.deleteIfExists(storedTestFile);
        }
        java.nio.file.Files.deleteIfExists(storageRoot.getParent().resolve("outside.txt"));
    }

    @Test
    void foreignBasicUpdateCannotDeleteAReplayedFilesNo() throws Exception {
        String storedName = UUID.randomUUID().toString();
        Path storedFile = storageRoot.resolve(storedName);
        Path outsideFile = storageRoot.getParent().resolve("outside.txt");
        writeStoredFile(storedFile, "stored");
        java.nio.file.Files.writeString(outsideFile, "must survive", UTF_8);
        Basic basic = basicRepository.save(Basic.builder()
                .basic_cont("owner post")
                .project(project)
                .member(owner)
                .build());
        Files stored = saveBasicFile("../outside.txt", storedName, basic, project, owner, "file");

        mockMvc.perform(post("/basic/update")
                        .with(authenticated(outsider))
                        .with(csrf())
                        .param("basic_no", basic.getBasic_no().toString())
                        .param("basic_cont", "forged update")
                        .param("del_files_no", stored.getFiles_no().toString()))
                .andExpect(status().isNotFound());

        assertThat(storedFile).exists();
        assertThat(outsideFile).exists();
    }

    @Test
    void foreignBasicUpdateCannotMutateOrUploadWithoutADeletionRequest() throws Exception {
        Basic basic = basicRepository.save(Basic.builder()
                .basic_cont("owner post")
                .project(project)
                .member(owner)
                .build());
        long filesBefore = filesRepository.count();

        mockMvc.perform(multipart("/basic/update")
                        .file("articleFile", "outsider upload".getBytes(UTF_8))
                        .with(authenticated(outsider))
                        .with(csrf())
                        .param("basic_no", basic.getBasic_no().toString())
                        .param("basic_cont", "forged update"))
                .andExpect(status().isNotFound());

        entityManager.clear();
        assertThat(basicRepository.findById(basic.getBasic_no()).orElseThrow().getBasic_cont()).isEqualTo("owner post");
        assertThat(filesRepository.count()).isEqualTo(filesBefore);
    }

    @Test
    void foreignTaskUpdateCannotMutateOrUploadWithoutADeletionRequest() throws Exception {
        Task task = taskRepository.save(Task.builder()
                .task_title("owner task")
                .task_state("open")
                .task_cont("owner content")
                .task_start_date("")
                .task_end_date("")
                .task_rate(0)
                .task_priority("normal")
                .project(project)
                .member(owner)
                .build());
        long filesBefore = filesRepository.count();

        mockMvc.perform(multipart("/task/update")
                        .file("articleFile", "outsider upload".getBytes(UTF_8))
                        .with(authenticated(outsider))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("task_no", task.getTask_no().toString())
                        .param("task_title", "forged task")
                        .param("task_state", "done")
                        .param("task_cont", "forged content")
                        .param("task_start_date", "")
                        .param("task_end_date", "")
                        .param("task_rate", "100")
                        .param("task_priority", "high"))
                .andExpect(status().isNotFound());

        entityManager.clear();
        assertThat(taskRepository.findById(task.getTask_no()).orElseThrow().getTask_title()).isEqualTo("owner task");
        assertThat(filesRepository.count()).isEqualTo(filesBefore);
    }

    @Test
    void foreignReplyUpdateCannotMutateOrUploadWithoutADeletionRequest() throws Exception {
        Basic basic = basicRepository.save(Basic.builder()
                .basic_cont("owner post")
                .project(project)
                .member(owner)
                .build());
        TimeLine timeLine = new TimeLine();
        timeLine.setBasic(basic);
        Reply reply = replyRepository.save(Reply.builder()
                .rep_cont("owner reply")
                .member(owner)
                .timeLine(timeLine)
                .build());
        long filesBefore = filesRepository.count();

        mockMvc.perform(multipart("/rep/update")
                        .file("articleFile", "outsider upload".getBytes(UTF_8))
                        .with(authenticated(outsider))
                        .with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("rep_no", reply.getRep_no().toString())
                        .param("rep_cont", "forged reply"))
                .andExpect(status().isNotFound());

        entityManager.clear();
        assertThat(replyRepository.findById(reply.getRep_no()).orElseThrow().getRep_cont()).isEqualTo("owner reply");
        assertThat(filesRepository.count()).isEqualTo(filesBefore);
    }

    @Test
    void deletionLeavesBytesInPlaceUntilTheDatabaseTransactionCommits() throws Exception {
        String storedName = UUID.randomUUID().toString();
        Path storedFile = storageRoot.resolve(storedName);
        writeStoredFile(storedFile, "stored");
        Basic basic = basicRepository.save(Basic.builder()
                .basic_cont("owner post")
                .project(project)
                .member(owner)
                .build());
        Files stored = saveBasicFile("report.txt", storedName, basic, project, owner, "file");

        mockMvc.perform(post("/basic/update")
                        .with(authenticated(owner))
                        .with(csrf())
                        .param("basic_no", basic.getBasic_no().toString())
                        .param("basic_cont", "owner update")
                        .param("del_files_no", stored.getFiles_no().toString()))
                .andExpect(status().isOk());

        assertThat(storedFile).exists();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void committedDeletionRemovesBytesOnlyAfterCommit() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Member committedOwner = memberRepository.save(member("commit-owner-" + suffix + "@example.com"));
        Kind committedKind = kindRepository.save(Kind.builder().kind_name("commit-" + suffix).build());
        Project committedProject = projectRepository.save(Project.builder()
                .pro_name("commit project")
                .pro_cont("commit deletion")
                .kind(committedKind)
                .member(committedOwner)
                .build());
        committedProject.addProjectMember(committedOwner);
        projectRepository.saveAndFlush(committedProject);
        Basic committedBasic = basicRepository.save(Basic.builder()
                .basic_cont("committed post")
                .project(committedProject)
                .member(committedOwner)
                .build());
        String storedName = UUID.randomUUID().toString();
        Path storedFile = storageRoot.resolve(storedName);
        writeStoredFile(storedFile, "stored");
        Files stored = saveBasicFile("report.txt", storedName, committedBasic, committedProject, committedOwner, "file");
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            filesService.deleteBasicFile(stored.getFiles_no(), committedBasic.getBasic_no(), committedOwner.getMem_id());
            assertThat(storedFile).exists();
        });

        assertThat(storedFile).doesNotExist();
        assertThat(filesRepository.findById(stored.getFiles_no())).isEmpty();
    }

    @Test
    void foreignCurrentUserCannotDownloadAReplayedFilesNo() throws Exception {
        String storedName = UUID.randomUUID().toString();
        writeStoredFile(storageRoot.resolve(storedName), "owner secret");
        Files stored = saveFile("report.txt", storedName);

        mockMvc.perform(get("/files/download")
                        .with(authenticated(outsider))
                        .param("files_no", stored.getFiles_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void downloadBuildsUtf8DispositionWithoutRawControlCharactersFromLegacyMetadata() throws Exception {
        String storedName = UUID.randomUUID().toString();
        writeStoredFile(storageRoot.resolve(storedName), "safe content");
        Files stored = saveFile("report.txt\r\nX-Injected: yes", storedName);

        mockMvc.perform(get("/files/download")
                        .with(authenticated(owner))
                        .param("files_no", stored.getFiles_no().toString()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("filename*=")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("\r"))))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void downloadUsesTheConfiguredRootWhenLegacyMetadataDoesNotContainOne() throws Exception {
        String storedName = UUID.randomUUID().toString();
        writeStoredFile(storageRoot.resolve(storedName), "configured root content");
        Files stored = saveFileWithPath("manual.pdf", "", storedName);

        mockMvc.perform(get("/files/download")
                        .with(authenticated(owner))
                        .param("files_no", stored.getFiles_no().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string("configured root content"));

    }

    @Test
    void filesMetadataCannotAuthorizeAccessToAnotherParentsProject() throws Exception {
        Project otherProject = projectRepository.save(Project.builder()
                .pro_name("other project")
                .pro_cont("actual parent project")
                .kind(kindRepository.findAll().getFirst())
                .member(outsider)
                .build());
        otherProject.addProjectMember(outsider);
        Basic otherBasic = basicRepository.save(Basic.builder()
                .basic_cont("outsider post")
                .project(otherProject)
                .member(outsider)
                .build());
        String storedName = UUID.randomUUID().toString();
        writeStoredFile(storageRoot.resolve(storedName), "other project secret");
        Files stored = saveBasicFile("report.txt", storedName, otherBasic, project, owner, "file");

        mockMvc.perform(get("/files/download")
                        .with(authenticated(owner))
                        .param("files_no", stored.getFiles_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void fakePngIsNeverRenderedInline() throws Exception {
        String storedName = UUID.randomUUID().toString();
        writeStoredFile(storageRoot.resolve(storedName), "not a png");
        Files stored = saveFileWithKind("avatar.png", storedName, "img");

        mockMvc.perform(get("/files/view")
                        .with(authenticated(owner))
                        .param("files_no", stored.getFiles_no().toString()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/octet-stream"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("attachment")));
    }

    @Test
    void pngSignatureFollowedByGarbageIsNeverRenderedInline() throws Exception {
        String storedName = UUID.randomUUID().toString();
        byte[] fakePng = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 1, 2, 3};
        Path path = storageRoot.resolve(storedName);
        java.nio.file.Files.write(path, fakePng);
        storedTestFiles.add(path);
        Files stored = saveFileWithKind("avatar.png", storedName, "img");

        mockMvc.perform(get("/files/view")
                        .with(authenticated(owner))
                        .param("files_no", stored.getFiles_no().toString()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/octet-stream"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("attachment")));
    }

    @Test
    void oversizedRasterUploadIsRejectedBeforeFullImageDecode() throws IOException {
        BufferedImage image = new BufferedImage(5_000, 5_000, BufferedImage.TYPE_BYTE_BINARY);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, "png", bytes)).isTrue();
        MockMultipartFile upload = new MockMultipartFile(
                "upload", "large.png", "image/png", bytes.toByteArray()
        );

        assertThatThrownBy(() -> storageService.validateUpload(upload, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("raster");
    }

    private void writeStoredFile(Path path, String content) throws IOException {
        java.nio.file.Files.writeString(path, content, UTF_8);
        storedTestFiles.add(path);
    }

    private Files saveFile(String originalName, String storedName) {
        return saveFileWithPath(originalName, storageRoot.toString(), storedName);
    }

    private Files saveFileWithPath(String originalName, String path, String storedName) {
        Basic basic = basicRepository.save(Basic.builder()
                .basic_cont("owner attachment")
                .project(project)
                .member(owner)
                .build());
        return saveBasicFileWithPath(originalName, path, storedName, basic, project, owner, "file");
    }

    private Files saveFileWithKind(String originalName, String storedName, String kind) {
        Basic basic = basicRepository.save(Basic.builder()
                .basic_cont("owner attachment")
                .project(project)
                .member(owner)
                .build());
        return saveBasicFileWithPath(originalName, storageRoot.toString(), storedName, basic, project, owner, kind);
    }

    private Files saveBasicFile(
            String originalName,
            String storedName,
            Basic basic,
            Project metadataProject,
            Member metadataMember,
            String kind
    ) {
        return saveBasicFileWithPath(
                originalName,
                storageRoot.toString(),
                storedName,
                basic,
                metadataProject,
                metadataMember,
                kind
        );
    }

    private Files saveBasicFileWithPath(
            String originalName,
            String path,
            String storedName,
            Basic basic,
            Project metadataProject,
            Member metadataMember,
            String kind
    ) {
        return saveFileWithKindAndRelation(
                originalName,
                path,
                storedName,
                kind,
                "basic_no",
                basic,
                metadataProject,
                metadataMember
        );
    }

    private Files saveFileWithKindAndRelation(
            String originalName,
            String path,
            String storedName,
            String kind,
            String relationName,
            Object relationValue,
            Project metadataProject,
            Member metadataMember
    ) {
        Map<String, Object> relation = new HashMap<>();
        relation.put("timeline_col", relationName);
        relation.put("timeline_col_val", relationValue);
        return filesRepository.save(Files.builder()
                .files_name(originalName)
                .files_path(path)
                .files_upload(storedName)
                .files_size("1 byte")
                .files_kind(kind)
                .paramMap(relation)
                .project(metadataProject)
                .member(metadataMember)
                .build());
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

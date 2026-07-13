package kr.or.dev.service;

import kr.or.dev.dto.files.FileAccessDto;
import kr.or.dev.entity.board.post.Post;
import kr.or.dev.entity.files.Files;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.basic.Basic;
import kr.or.dev.entity.timeline.reply.Reply;
import kr.or.dev.entity.timeline.schedule.Schedule;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.entity.timeline.todo.Todo;
import kr.or.dev.entity.timeline.vote.Vote;
import kr.or.dev.repository.FilesRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class FilesService {

    private final FilesRepository filesRepository;
    private final StorageService storageService;

    public long insertFiles(Files files, MultipartFile multipartFile) {
        boolean inlineImage = "img".equalsIgnoreCase(files.getFiles_kind());
        storageService.validateUpload(multipartFile, inlineImage);
        Files savedFile = filesRepository.save(files);
        storageService.store(savedFile.getFiles_upload(), multipartFile, inlineImage);
        deleteStoredFileIfTransactionRollsBack(savedFile.getFiles_upload());
        return savedFile.getFiles_no();
    }

    public void deleteBasicFile(Long filesNo, Long basicNo, String actorMemberId) {
        deleteFile(filesNo, ParentType.BASIC, basicNo, actorMemberId);
    }

    public void deleteTaskFile(Long filesNo, Long taskNo, String actorMemberId) {
        deleteFile(filesNo, ParentType.TASK, taskNo, actorMemberId);
    }

    public void deleteReplyFile(Long filesNo, Long replyNo, String actorMemberId) {
        deleteFile(filesNo, ParentType.REPLY, replyNo, actorMemberId);
    }

    @Transactional(readOnly = true)
    public FileAccessDto getReadableFile(Long filesNo, String memberId) {
        Files storedFile = filesRepository.findById(filesNo).orElseThrow(this::fileNotFound);
        ParentAuthority authority = authorityFor(storedFile);
        if (!canRead(authority, memberId)) {
            throw fileNotFound();
        }
        try {
            byte[] content = storageService.read(storedFile.getFiles_upload());
            Optional<String> rasterContentType = "img".equalsIgnoreCase(storedFile.getFiles_kind())
                    ? storageService.rasterContentType(content)
                    : Optional.empty();
            String contentType = rasterContentType.orElse("application/octet-stream");
            return new FileAccessDto(
                    storedFile,
                    content,
                    storageService.safeDownloadName(storedFile.getFiles_name()),
                    contentType,
                    rasterContentType.isPresent()
            );
        } catch (IllegalArgumentException exception) {
            throw fileNotFound();
        }
    }

    @Transactional(readOnly = true)
    public List<Files> getFilesOwnedBy(String requestedMemberId, String currentMemberId) {
        if (!requestedMemberId.equals(currentMemberId)) {
            throw fileNotFound();
        }
        return filesRepository.findAll().stream()
                .filter(this::hasResolvableAuthority)
                .filter(file -> authorityFor(file).owner().getMem_id().equals(currentMemberId))
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Files> getReadableProjectFiles(Long projectNo, String memberId) {
        return filesRepository.findAll().stream()
                .filter(this::hasResolvableAuthority)
                .filter(file -> belongsToProject(authorityFor(file), projectNo))
                .filter(file -> canRead(authorityFor(file), memberId))
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private void deleteFile(Long filesNo, ParentType expectedParentType, Long expectedParentNo, String actorMemberId) {
        Files storedFile = filesRepository.findById(filesNo).orElseThrow(this::fileNotFound);
        if (!storageService.hasCanonicalStoredName(storedFile.getFiles_upload())) {
            throw new IllegalStateException("Legacy file metadata must be quarantined before deletion");
        }
        ParentAuthority authority = authorityFor(storedFile);
        if (authority.type() != expectedParentType
                || !authority.parentNo().equals(expectedParentNo)
                || !authority.owner().getMem_id().equals(actorMemberId)) {
            throw fileNotFound();
        }
        filesRepository.delete(storedFile);
        deleteStoredFileAfterTransactionCommits(storedFile.getFiles_upload());
    }

    private boolean hasResolvableAuthority(Files file) {
        try {
            authorityFor(file);
            return true;
        } catch (NoSuchElementException exception) {
            return false;
        }
    }

    private ParentAuthority authorityFor(Files file) {
        int parentCount = countParents(file);
        if (parentCount != 1) {
            throw fileNotFound();
        }
        if (file.getBasic() != null) {
            return authority(ParentType.BASIC, file.getBasic().getBasic_no(), file.getBasic().getMember(), file.getBasic().getProject());
        }
        if (file.getTask() != null) {
            return authority(ParentType.TASK, file.getTask().getTask_no(), file.getTask().getMember(), file.getTask().getProject());
        }
        if (file.getReply() != null) {
            return replyAuthority(file.getReply());
        }
        Post post = file.getPost();
        return authority(ParentType.POST, post.getPost_no(), post.getMember(), null);
    }

    private ParentAuthority replyAuthority(Reply reply) {
        if (reply.getBasic() != null) {
            return authority(ParentType.REPLY, reply.getRep_no(), reply.getMember(), reply.getBasic().getProject());
        }
        if (reply.getTask() != null) {
            return authority(ParentType.REPLY, reply.getRep_no(), reply.getMember(), reply.getTask().getProject());
        }
        if (reply.getSchedule() != null) {
            return authority(ParentType.REPLY, reply.getRep_no(), reply.getMember(), reply.getSchedule().getProject());
        }
        if (reply.getTodo() != null) {
            return authority(ParentType.REPLY, reply.getRep_no(), reply.getMember(), reply.getTodo().getProject());
        }
        if (reply.getVote() != null) {
            return authority(ParentType.REPLY, reply.getRep_no(), reply.getMember(), reply.getVote().getProject());
        }
        throw fileNotFound();
    }

    private ParentAuthority authority(ParentType type, Long parentNo, Member owner, Project project) {
        if (parentNo == null || owner == null) {
            throw fileNotFound();
        }
        return new ParentAuthority(type, parentNo, owner, project);
    }

    private int countParents(Files file) {
        int count = 0;
        if (file.getBasic() != null) {
            count++;
        }
        if (file.getTask() != null) {
            count++;
        }
        if (file.getReply() != null) {
            count++;
        }
        if (file.getPost() != null) {
            count++;
        }
        return count;
    }

    private boolean belongsToProject(ParentAuthority authority, Long projectNo) {
        return authority.project() != null && authority.project().getPro_no().equals(projectNo);
    }

    private boolean canRead(ParentAuthority authority, String memberId) {
        if (authority.owner().getMem_id().equals(memberId)) {
            return true;
        }
        Project project = authority.project();
        return project != null && (project.isOwnedBy(memberId) || project.hasMember(memberId));
    }

    private void deleteStoredFileIfTransactionRollsBack(String storedName) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteStoredFile(storedName);
                }
            }
        });
    }

    private void deleteStoredFileAfterTransactionCommits(String storedName) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    deleteStoredFile(storedName);
                }
            }
        });
    }

    private void deleteStoredFile(String storedName) {
        try {
            storageService.delete(storedName);
        } catch (RuntimeException exception) {
            log.error("Storage cleanup failed for generated file {}", storedName, exception);
        }
    }

    private NoSuchElementException fileNotFound() {
        return new NoSuchElementException("Not Found File");
    }

    private enum ParentType {
        BASIC,
        TASK,
        REPLY,
        POST
    }

    private record ParentAuthority(ParentType type, Long parentNo, Member owner, Project project) {
    }
}

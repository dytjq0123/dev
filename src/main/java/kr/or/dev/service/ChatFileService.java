package kr.or.dev.service;

import kr.or.dev.dto.chat.ChatEventDto;
import kr.or.dev.dto.chat.ChatFileAccessDto;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.talk.chat.Chat;
import kr.or.dev.entity.talk.chat_con.ChatConFile;
import kr.or.dev.entity.talk.chat_file.ChatFile;
import kr.or.dev.repository.ChatConFileRepository;
import kr.or.dev.repository.ChatFileRepository;
import kr.or.dev.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class ChatFileService {

    private static final DateTimeFormatter EVENT_TIME = DateTimeFormatter.ofPattern("MM/dd a HH:mm");

    private final ChatFileRepository chatFileRepository;
    private final ChatConFileRepository chatConFileRepository;
    private final MemberRepository memberRepository;
    private final ChatService chatService;
    private final StorageService storageService;

    public ChatEventDto insertChatFile(MultipartFile sendFile, Long chatNo, String actorMemberId) {
        Chat chat = chatService.requireMember(chatNo, actorMemberId);
        Member actor = memberRepository.findByMemId(actorMemberId).orElseThrow(this::fileNotFound);
        storageService.validateUpload(sendFile, false);
        String storedName = UUID.randomUUID().toString();
        String originalName = storageService.safeDownloadName(sendFile.getOriginalFilename());
        ChatFile saved = chatFileRepository.save(ChatFile.builder()
                .chat_file_name(originalName)
                .chat_file_path("")
                .chat_file_upload(storedName)
                .chat(chat)
                .member(actor)
                .type("file")
                .build());
        ChatConFile event = chatConFileRepository.save(ChatConFile.builder()
                .chat(chat)
                .chatFile(saved)
                .build());
        storageService.store(storedName, sendFile, false);
        deleteStoredFileIfTransactionRollsBack(storedName);

        byte[] content = storageService.read(storedName);
        boolean inlineImage = storageService.rasterContentType(content).isPresent();
        saved.updateType(inlineImage ? "image" : "file");
        chat.setChatInfo(originalName, event.getTime().format(EVENT_TIME), chat.getMemberList().size());
        return new ChatEventDto(
                "file",
                actor.getMem_id(),
                actor.getMem_nick(),
                null,
                saved.getChat_file_no(),
                originalName,
                inlineImage,
                event.getTime().format(EVENT_TIME)
        );
    }

    @Transactional(readOnly = true)
    public ChatFileAccessDto getReadableFile(Long chatFileNo, String actorMemberId) {
        ChatFile file = chatFileRepository.findById(chatFileNo).orElseThrow(this::fileNotFound);
        chatService.requireMember(file.getChat().getChat_no(), actorMemberId);
        try {
            byte[] content = storageService.read(file.getChat_file_upload());
            Optional<String> rasterContentType = storageService.rasterContentType(content);
            return new ChatFileAccessDto(
                    content,
                    storageService.safeDownloadName(file.getChat_file_name()),
                    rasterContentType.orElse("application/octet-stream"),
                    rasterContentType.isPresent()
            );
        } catch (IllegalArgumentException exception) {
            throw fileNotFound();
        }
    }

    private void deleteStoredFileIfTransactionRollsBack(String storedName) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    try {
                        storageService.delete(storedName);
                    } catch (RuntimeException exception) {
                        log.error("Chat storage rollback cleanup failed for {}", storedName, exception);
                    }
                }
            }
        });
    }

    private NoSuchElementException fileNotFound() {
        return new NoSuchElementException("Chat file not found");
    }
}

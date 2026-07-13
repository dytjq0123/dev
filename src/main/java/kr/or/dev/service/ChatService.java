package kr.or.dev.service;

import kr.or.dev.dto.chat.ChatEventDto;
import kr.or.dev.dto.chat.ChatMemberDto;
import kr.or.dev.dto.chat.ChatRoomDto;
import kr.or.dev.dto.chat.ChatSummaryDto;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.talk.chat.Chat;
import kr.or.dev.entity.talk.chat_con.ChatConFile;
import kr.or.dev.entity.talk.chat_file.ChatFile;
import kr.or.dev.repository.ChatConFileRepository;
import kr.or.dev.repository.ChatRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.PartnerRepository;
import kr.or.dev.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
@RequiredArgsConstructor
public class ChatService {

    private static final DateTimeFormatter EVENT_TIME = DateTimeFormatter.ofPattern("MM/dd a HH:mm");

    private final ChatRepository chatRepository;
    private final MemberRepository memberRepository;
    private final PartnerRepository partnerRepository;
    private final ProjectRepository projectRepository;
    private final ChatConFileRepository chatConFileRepository;

    @Transactional(readOnly = true)
    public List<ChatSummaryDto> getChatList(String actorMemberId) {
        return chatRepository.findAllForMember(actorMemberId).stream()
                .map(chat -> new ChatSummaryDto(
                        chat.getChat_no(),
                        chat.getChat_title(),
                        chat.getMember().getMem_nick(),
                        chat.getMemberList().size(),
                        chat.getChat_cont(),
                        chat.getChat_con_time()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMemberDto> getChatCreationRecipients(String actorMemberId) {
        return partnerRepository.findAcceptedRecipients(actorMemberId);
    }

    @Transactional(readOnly = true)
    public ChatRoomDto getRoom(Long chatNo, String actorMemberId) {
        Chat chat = requireMember(chatNo, actorMemberId);
        List<ChatMemberDto> members = chat.getMemberList().stream()
                .map(member -> new ChatMemberDto(member.getMem_id(), member.getMem_nick()))
                .toList();
        List<ChatEventDto> events = chatConFileRepository.findRoomEvents(chatNo).stream()
                .map(this::toEvent)
                .toList();
        return new ChatRoomDto(
                chat.getChat_no(),
                chat.getChat_title(),
                chat.getMember().getMem_id(),
                members,
                events
        );
    }

    @Transactional(readOnly = true)
    public Chat requireMember(Long chatNo, String actorMemberId) {
        Chat chat = chatRepository.findWithMembersById(chatNo).orElseThrow(this::chatNotFound);
        boolean member = chat.getMemberList().stream()
                .anyMatch(candidate -> candidate.getMem_id().equals(actorMemberId));
        if (!member) {
            throw chatNotFound();
        }
        return chat;
    }

    @Transactional(readOnly = true)
    public boolean isMember(Long chatNo, String actorMemberId) {
        try {
            requireMember(chatNo, actorMemberId);
            return true;
        } catch (NoSuchElementException exception) {
            return false;
        }
    }

    public long createChat(String actorMemberId, String requestedTitle, List<String> recipientIds) {
        Member actor = memberRepository.findByMemId(actorMemberId).orElseThrow(this::chatNotFound);
        List<String> requestedRecipientIds = recipientIds == null ? List.of() : recipientIds;
        LinkedHashSet<String> uniqueRecipientIds = new LinkedHashSet<>(requestedRecipientIds);
        if (uniqueRecipientIds.isEmpty() || uniqueRecipientIds.contains(actorMemberId)) {
            throw new IllegalArgumentException("At least one different recipient is required");
        }
        if (uniqueRecipientIds.size() != requestedRecipientIds.size()) {
            throw new IllegalArgumentException("Duplicate chat recipients are not allowed");
        }

        List<Member> recipients = new ArrayList<>();
        for (String recipientId : uniqueRecipientIds) {
            Member recipient = memberRepository.findByMemId(recipientId).orElseThrow(this::chatNotFound);
            if (!eligibleRecipient(actor, recipient)) {
                throw new AccessDeniedException("Only partners or shared project members can be invited");
            }
            recipients.add(recipient);
        }

        String title = normalizeTitle(requestedTitle, recipients);
        Chat chat = chatRepository.save(Chat.builder()
                .chat_title(title)
                .member(actor)
                .build());
        recipients.forEach(chat::addChatMember);
        chat.setChatInfo(null, null, chat.getMemberList().size());
        return chat.getChat_no();
    }

    public void rename(Long chatNo, String title, String actorMemberId) {
        Chat chat = requireMember(chatNo, actorMemberId);
        if (!chat.getMember().getMem_id().equals(actorMemberId)) {
            throw new AccessDeniedException("Only the chat creator can rename the room");
        }
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty() || normalized.length() > 100) {
            throw new IllegalArgumentException("Chat title must contain 1 to 100 characters");
        }
        chat.updateChat(normalized);
    }

    public void leave(Long chatNo, String actorMemberId) {
        Chat chat = requireMember(chatNo, actorMemberId);
        if (chat.getMember().getMem_id().equals(actorMemberId) && chat.getMemberList().size() > 1) {
            throw new AccessDeniedException("The chat creator must remain while other members are present");
        }
        Member actor = chat.getMemberList().stream()
                .filter(candidate -> candidate.getMem_id().equals(actorMemberId))
                .findFirst()
                .orElseThrow(this::chatNotFound);
        chat.remChatMember(actor);
        chat.setChatInfo(chat.getChat_cont(), chat.getChat_con_time(), chat.getMemberList().size());
    }

    @Transactional(readOnly = true)
    public List<ChatMemberDto> memberList(Long chatNo, String actorMemberId) {
        return requireMember(chatNo, actorMemberId).getMemberList().stream()
                .map(member -> new ChatMemberDto(member.getMem_id(), member.getMem_nick()))
                .toList();
    }

    private boolean eligibleRecipient(Member actor, Member recipient) {
        return partnerRepository.existsAcceptedRelationship(actor.getMem_id(), recipient.getMem_id())
                || projectRepository.existsActiveSharedProject(actor.getMem_id(), recipient.getMem_id());
    }

    private String normalizeTitle(String requestedTitle, List<Member> recipients) {
        String normalized = requestedTitle == null ? "" : requestedTitle.trim();
        if (normalized.isEmpty()) {
            normalized = recipients.stream().map(Member::getMem_nick).reduce((left, right) -> left + ", " + right).orElse("대화");
        }
        if (normalized.length() > 100) {
            throw new IllegalArgumentException("Chat title must contain at most 100 characters");
        }
        return normalized;
    }

    private ChatEventDto toEvent(ChatConFile event) {
        if (event.getChatCon() != null) {
            return new ChatEventDto(
                    "message",
                    event.getChatCon().getMember().getMem_id(),
                    event.getChatCon().getMember().getMem_nick(),
                    event.getChatCon().getChat_cont(),
                    null,
                    null,
                    false,
                    event.getTime().format(EVENT_TIME)
            );
        }
        ChatFile file = event.getChatFile();
        return new ChatEventDto(
                "file",
                file.getMember().getMem_id(),
                file.getMember().getMem_nick(),
                null,
                file.getChat_file_no(),
                file.getChat_file_name(),
                "image".equals(file.getType()),
                event.getTime().format(EVENT_TIME)
        );
    }

    private NoSuchElementException chatNotFound() {
        return new NoSuchElementException("Chat not found");
    }
}

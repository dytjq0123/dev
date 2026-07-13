package kr.or.dev.service;

import kr.or.dev.dto.chat.ChatEventDto;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.talk.chat.Chat;
import kr.or.dev.entity.talk.chat_con.ChatCon;
import kr.or.dev.entity.talk.chat_con.ChatConFile;
import kr.or.dev.repository.ChatConFileRepository;
import kr.or.dev.repository.ChatConRepository;
import kr.or.dev.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;

@Service
@Transactional
@RequiredArgsConstructor
public class ChatConService {

    private static final DateTimeFormatter EVENT_TIME = DateTimeFormatter.ofPattern("MM/dd a HH:mm");

    private final ChatConRepository chatConRepository;
    private final ChatConFileRepository chatConFileRepository;
    private final MemberRepository memberRepository;
    private final ChatService chatService;

    public ChatEventDto insertChatCon(Long chatNo, String content, String actorMemberId) {
        String normalized = content == null ? "" : content.strip();
        if (normalized.isEmpty() || normalized.length() > 4000) {
            throw new IllegalArgumentException("Chat message must contain 1 to 4000 characters");
        }
        Chat chat = chatService.requireMember(chatNo, actorMemberId);
        Member actor = memberRepository.findByMemId(actorMemberId)
                .orElseThrow(() -> new NoSuchElementException("Member not found"));
        ChatCon saved = chatConRepository.save(ChatCon.builder()
                .chat_cont(normalized)
                .chat(chat)
                .member(actor)
                .build());
        ChatConFile event = chatConFileRepository.save(ChatConFile.builder()
                .chat(chat)
                .chatCon(saved)
                .build());
        chat.setChatInfo(saved.getChat_cont(), event.getTime().format(EVENT_TIME), chat.getMemberList().size());
        return new ChatEventDto(
                "message",
                actor.getMem_id(),
                actor.getMem_nick(),
                saved.getChat_cont(),
                null,
                null,
                false,
                event.getTime().format(EVENT_TIME)
        );
    }
}

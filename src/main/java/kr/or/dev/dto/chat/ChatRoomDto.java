package kr.or.dev.dto.chat;

import java.util.List;

public record ChatRoomDto(
        Long chatNo,
        String title,
        String creatorId,
        List<ChatMemberDto> members,
        List<ChatEventDto> events
) {
}

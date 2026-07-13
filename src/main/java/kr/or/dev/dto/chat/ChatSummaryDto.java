package kr.or.dev.dto.chat;

public record ChatSummaryDto(
        Long chatNo,
        String title,
        String creatorNickname,
        int memberCount,
        String latestContent,
        String latestTime
) {
}

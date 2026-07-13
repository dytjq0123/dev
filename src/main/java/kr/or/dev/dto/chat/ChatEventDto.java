package kr.or.dev.dto.chat;

public record ChatEventDto(
        String kind,
        String memberId,
        String nickname,
        String content,
        Long fileId,
        String fileName,
        boolean inlineImage,
        String time
) {
}

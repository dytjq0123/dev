package kr.or.dev.dto.chat;

public record ChatFileAccessDto(
        byte[] content,
        String downloadName,
        String contentType,
        boolean inlineAllowed
) {
}

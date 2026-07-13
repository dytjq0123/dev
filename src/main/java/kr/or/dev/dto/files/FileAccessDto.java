package kr.or.dev.dto.files;

import kr.or.dev.entity.files.Files;

public record FileAccessDto(
        Files file,
        byte[] content,
        String downloadName,
        String contentType,
        boolean inlineAllowed
) {
}

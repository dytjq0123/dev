package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class RemovedFaceChatFeatureTest {

    @Test
    void repositoryContainsNoUntrustedFaceChatFeature() {
        List<Path> unsafeFiles = Stream.of(
                        Path.of("src/main/java"),
                        Path.of("src/main/resources/templates"),
                        Path.of("src/main/resources/static/js")
                )
                .flatMap(this::regularFiles)
                .filter(this::containsRemovedFeature)
                .toList();

        assertThat(unsafeFiles)
                .as("legacy FaceChat trusted caller-controlled hosts and user IDs")
                .isEmpty();
    }

    private Stream<Path> regularFiles(Path root) {
        try {
            return Files.walk(root).filter(Files::isRegularFile);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot inspect source root: " + root, exception);
        }
    }

    private boolean containsRemovedFeature(Path path) {
        try {
            String content = Files.readString(path);
            return content.contains("/faceChat")
                    || content.contains("fc_ip")
                    || content.contains("FaceChat");
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot inspect source file: " + path, exception);
        }
    }
}

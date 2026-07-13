package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MapperQuerySafetyTest {

    @Test
    void mapperQueriesNeverInterpolateCallerControlledSqlFragments() throws IOException {
        Path mapperDirectory = Path.of("src/main/resources/mybatis/mapper");
        List<Path> unsafeMappers;

        try (var paths = Files.list(mapperDirectory)) {
            unsafeMappers = paths
                    .filter(path -> path.getFileName().toString().endsWith("Mapper.xml"))
                    .filter(this::containsSqlInterpolation)
                    .toList();
        }

        assertThat(unsafeMappers)
                .as("MyBatis ${...} performs raw SQL substitution")
                .isEmpty();
    }

    private boolean containsSqlInterpolation(Path path) {
        try {
            return Files.readString(path).contains("${");
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot inspect mapper: " + path, exception);
        }
    }
}

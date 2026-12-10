package io.github.kalpkj.chessinsights.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every page must link its CSS and JavaScript through Thymeleaf (th:href,
 * th:src), or the link misses its version and browsers keep a stale copy (#28).
 */
class StaticLinksTest {

    @Test
    void noPageLinksAStaticFileByAPlainAddress() throws IOException {
        List<String> plain;
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/templates"))) {
            plain = files.filter(f -> f.toString().endsWith(".html"))
                    .flatMap(StaticLinksTest::plainLinks)
                    .toList();
        }
        assertThat(plain).isEmpty();
    }

    private static Stream<String> plainLinks(Path file) {
        try {
            return Files.readAllLines(file).stream()
                    .filter(line -> line.matches(".*\\s(href|src)=\"/(css|js)/.*"))
                    .map(line -> file.getFileName() + ": " + line.strip());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

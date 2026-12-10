package io.github.kalpkj.chessinsights.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every colour and font comes from the variables declared in a :root block
 * (#28), so the dark theme, which only redeclares them, reaches everything.
 */
class StylesheetTokensTest {

    private static final Path CSS = Path.of("src/main/resources/static/css");
    private static final Pattern ROOT_BLOCK = Pattern.compile(":root\\s*\\{[^}]*}");
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LITERAL = Pattern.compile(
            "#[0-9a-fA-F]{3,8}\\b|\\b(rgb|rgba|hsl|hsla)\\(|font-family:(?!\\s*var\\()|var\\(--[\\w-]+,");

    @Test
    void namesNoColourOrFontOutsideTheVariables() throws IOException {
        List<String> found;
        try (Stream<Path> files = Files.list(CSS)) {
            found = files.filter(f -> f.toString().endsWith(".css"))
                    .flatMap(StylesheetTokensTest::literals)
                    .toList();
        }
        assertThat(found).isEmpty();
    }

    @Test
    void hasADarkTheme() throws IOException {
        assertThat(Files.readString(CSS.resolve("app.css")))
                .contains("@media (prefers-color-scheme: dark)")
                .contains("color-scheme: light dark");
    }

    private static Stream<String> literals(Path file) {
        try {
            String css = ROOT_BLOCK.matcher(COMMENT.matcher(Files.readString(file)).replaceAll(""))
                    .replaceAll("");
            Matcher m = LITERAL.matcher(css);
            Stream.Builder<String> out = Stream.builder();
            while (m.find()) {
                out.add(file.getFileName() + ": " + m.group());
            }
            return out.build();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

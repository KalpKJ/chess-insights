package io.github.kalpkj.chessinsights.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Browsers ask every site for /favicon.ico by themselves. Without one, each
 * page logs a 404 in the console, which Lighthouse counts against the site.
 */
@WebMvcTest(PingController.class)  // any one controller: the favicon is a static file
class FaviconTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesAFavicon() throws Exception {
        mvc.perform(get("/favicon.ico")).andExpect(status().isOk());
    }

    /**
     * Without a link, browsers fall back to /favicon.ico on their own and
     * may keep remembering that there was none. A versioned link in every
     * page makes them fetch the icon.
     */
    @Test
    void everyPageLinksItThroughItsVersionedAddress() throws IOException {
        try (Stream<Path> templates = Files.list(Path.of("src/main/resources/templates"))) {
            assertThat(templates.filter(t -> t.toString().endsWith(".html")))
                    .isNotEmpty()
                    .allSatisfy(template -> assertThat(Files.readString(template))
                            .as(template.getFileName().toString())
                            .contains("<link rel=\"icon\" th:href=\"@{/favicon.ico}\""));
        }
    }
}

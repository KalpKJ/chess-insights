package io.github.kalpkj.chessinsights.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
}

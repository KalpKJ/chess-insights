package io.github.kalpkj.chessinsights.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The keep-awake address (#32). A slice test with no database at all: if
 * /ping ever reached for one, this test couldn't start it.
 */
@WebMvcTest(PingController.class)
class PingTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void answersWithoutTheDatabase() throws Exception {
        mvc.perform(get("/ping"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }
}

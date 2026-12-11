package io.github.kalpkj.chessinsights.importing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.web.OwnerPassword;

/** The import page online, with an owner set (#32): visitors are told to sign in. */
@WebMvcTest(ImportController.class)
@Import(ImportPageTest.Stubs.class)
class ImportVisitorPageTest {

    @DynamicPropertySource
    static void anOwner(DynamicPropertyRegistry registry) {
        OwnerPassword.set(registry);
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void offersAVisitorASignInInsteadOfTheForm() throws Exception {
        mvc.perform(get("/import"))
                .andExpect(content().string(containsString("Only the owner can import games here.")))
                .andExpect(content().string(containsString("href=\"/login\"")))
                .andExpect(content().string(not(containsString("class=\"import-form\""))));
    }
}

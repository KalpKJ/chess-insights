package io.github.kalpkj.chessinsights.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.importing.GameImporter;

/** The whole app with an owner set, as online (#32): visitors read, only the owner writes. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OwnerSignInTest {

    @DynamicPropertySource
    static void anOwner(DynamicPropertyRegistry registry) {
        OwnerPassword.set(registry);
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private GameImporter importer;  // never Chess.com from a test

    @Test
    void letsVisitorsReadEveryPage() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/import")).andExpect(status().isOk());
    }

    @Test
    void sendsAVisitorWhoImportsToSignIn() throws Exception {
        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void letsTheOwnerImport() throws Exception {
        mvc.perform(post("/import").with(csrf()).with(user(OwnerPassword.USERNAME).roles("OWNER"))
                        .param("username", "alice_test"))
                .andExpect(redirectedUrl("/import?username=alice_test"));
    }

    @Test
    void signsTheOwnerInWithTheRightPasswordOnly() throws Exception {
        mvc.perform(formLogin("/login").user(OwnerPassword.USERNAME).password(OwnerPassword.PASSWORD))
                .andExpect(authenticated().withRoles("OWNER"));
        mvc.perform(formLogin("/login").user(OwnerPassword.USERNAME).password("wrong"))
                .andExpect(unauthenticated());
    }

    @Test
    void hasASignInPageInTheAppsOwnLook() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign in")))
                .andExpect(content().string(containsString("/css/app")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void refusesAFormWithoutItsToken() throws Exception {
        mvc.perform(post("/import").with(user(OwnerPassword.USERNAME).roles("OWNER")).param("username", "alice_test"))
                .andExpect(status().isForbidden());
    }
}

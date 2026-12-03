package io.github.kalpkj.chessinsights.home;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A slice test: starts only the web part of the app (this controller, the
 * templates, MockMvc), sends a pretend browser request to "/", and checks
 * the HTML that comes back. The repository is still a stub, so no database
 * is needed.
 */
@WebMvcTest(HomeController.class)
@Import(HomePageTest.StubRepository.class)
class HomePageTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void showsTheDatabaseFactsOnThePage() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("test_db")))
                .andExpect(content().string(containsString("PostgreSQL 17.0")))
                .andExpect(content().string(containsString("2026-11-27 09:30:00")));
    }

    @Test
    void linksToTheImportPage() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"/import\"")));
    }

    /** Hands Spring the stub, in place of the real repository. */
    @TestConfiguration
    static class StubRepository {

        @Bean
        DatabaseInfoRepository databaseInfoRepository() {
            return new StubDatabaseInfoRepository(
                    new DatabaseInfo("test_db", "PostgreSQL 17.0", LocalDateTime.of(2026, 11, 27, 9, 30)));
        }
    }
}

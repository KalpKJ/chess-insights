package io.github.kalpkj.chessinsights;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * A smoke test: starts the whole app, against the test database. If any
 * class is wired wrongly (a constructor asks for something nobody provides,
 * say), the app fails to start and this test fails.
 */
@SpringBootTest
@ActiveProfiles("test")
class ChessInsightsApplicationTest {

    @Test
    void starts() {
        // Nothing to check: getting here means the app started.
    }
}

package io.github.kalpkj.chessinsights;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * The settings Render runs with (#32). Every secret must come from the
 * host's settings, as a ${...} placeholder with no default, so a missing one
 * stops the app instead of running with a guess, and none is ever in Git.
 */
class ProductionSettingsTest {

    @Test
    void takesEverySecretFromTheHostAndGuessesNone() throws IOException {
        Properties prod = load();

        assertThat(prod.getProperty("spring.datasource.url")).isEqualTo("${SPRING_DATASOURCE_URL}");
        assertThat(prod.getProperty("spring.datasource.username")).isEqualTo("${SPRING_DATASOURCE_USERNAME}");
        assertThat(prod.getProperty("spring.datasource.password")).isEqualTo("${SPRING_DATASOURCE_PASSWORD}");
        assertThat(prod.getProperty("chess-insights.owner.password-hash")).isEqualTo("${CHESS_INSIGHTS_OWNER_PASSWORD_HASH}");
    }

    @Test
    void listensWhereTheHostSaysAndFindsStockfishInTheImage() throws IOException {
        Properties prod = load();

        assertThat(prod.getProperty("server.port")).isEqualTo("${PORT:8080}");
        assertThat(prod.getProperty("stockfish.path")).isEqualTo("/usr/games/stockfish");
    }

    private static Properties load() throws IOException {
        Properties prod = new Properties();
        try (InputStream in = ProductionSettingsTest.class.getResourceAsStream("/application-prod.properties")) {
            assertThat(in).as("application-prod.properties").isNotNull();
            prod.load(in);
        }
        return prod;
    }
}

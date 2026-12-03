package io.github.kalpkj.chessinsights.games;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/**
 * The totals' SQL against the real test database. Each test runs in a
 * transaction that's rolled back, so emptying the games table first only
 * lasts for that test.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcGameTotalsRepositoryTest {

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private GameTotalsRepository repository;

    @BeforeEach
    void startFromNoGames() {
        data = new TestData(jdbc);
        repository = new JdbcGameTotalsRepository(jdbc);
        jdbc.update("DELETE FROM games");
    }

    @Test
    void reportsNoGamesWhenThereAreNone() {
        assertThat(repository.fetch()).isEqualTo(new GameTotals(0, null));
    }

    @Test
    void countsEveryGame() {
        data.insertGame();
        data.insertGame();
        data.insertGame();

        assertThat(repository.fetch().games()).isEqualTo(3);
    }

    @Test
    void findsWhenTheLatestGameEnded() {
        // Stored out of order: the latest game is not the last one inserted.
        insertGameEndedAt("2026-10-02T22:05:06Z");
        insertGameEndedAt("2026-11-15T09:00:00Z");
        insertGameEndedAt("2026-09-30T23:59:59Z");

        assertThat(repository.fetch().latestEndedAt()).isEqualTo(Instant.parse("2026-11-15T09:00:00Z"));
    }

    private void insertGameEndedAt(String endedAt) {
        Map<String, Object> game = TestData.aGame(data.insertPlayer("white"), data.insertPlayer("black"));
        game.put("ended_at", OffsetDateTime.parse(endedAt));
        data.insertGame(game);
    }
}

package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/** The rules V18 puts on drill cards. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class DrillCardsSchemaTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private long alice;
    private long position;

    @BeforeEach
    void aPlayerAndAPosition() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        jdbc.update("DELETE FROM positions");
        data = new TestData(jdbc);
        alice = data.insertPlayer("Alice_Test");
        position = data.insertPosition(AFTER_E4_E5);
    }

    @Test
    void keepsOneCardPerPlayerColourAndPosition() {
        card(alice, "white", position);
        card(alice, "black", position);

        assertThatThrownBy(() -> card(alice, "white", position)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void acceptsOnlyWhiteOrBlack() {
        assertThatThrownBy(() -> card(alice, "red", position)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void survivesTheGamesBeingImportedAgain() {
        data.insertGame();
        card(alice, "white", position);

        jdbc.update("DELETE FROM games");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM drill_cards", Integer.class)).isEqualTo(1);
    }

    private void card(long player, String color, long positionId) {
        jdbc.update("INSERT INTO drill_cards (player_id, color, position_id, created_at) VALUES (?, ?, ?, now())",
                player, color, positionId);
    }
}

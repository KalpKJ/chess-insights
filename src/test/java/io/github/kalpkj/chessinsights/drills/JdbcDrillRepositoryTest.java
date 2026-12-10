package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.importing.TestMoves;
import io.github.kalpkj.chessinsights.insights.TreeStep;
import io.github.kalpkj.chessinsights.testsupport.TestData;

/** What a card's page needs, read from the real test database. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcDrillRepositoryTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";
    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private DrillRepository drills;
    private long alice;
    private long bob;
    private long card;

    @BeforeEach
    void aliceHasACardAfter1e4e5() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        drills = new JdbcDrillRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        // As White, Alice usually plays 2.Qh5 (lost all 3) and sometimes 2.Nf3 (won 1 of 2).
        games(3, alice, bob, "0-1", "1. e4 e5 2. Qh5");
        games(1, alice, bob, "1-0", "1. e4 e5 2. Nf3");
        games(1, alice, bob, "1/2-1/2", "1. e4 e5 2. Nf3");
        long position = jdbc.queryForObject("SELECT id FROM positions WHERE fen = ?", Long.class, AFTER_E4_E5);
        new JdbcCardRepository(jdbc).add(alice, "white", position, 1.0, NOON);
        card = jdbc.queryForObject("SELECT id FROM drill_cards", Long.class);
    }

    @Test
    void findsACardsPositionTheLineToItAndItsOpening() {
        Drill drill = drills.drill("alice_test", card).orElseThrow();

        assertThat(drill.id()).isEqualTo(card);
        assertThat(drill.color()).isEqualTo("white");
        assertThat(drill.line().fen()).isEqualTo(AFTER_E4_E5);
        assertThat(drill.line().opening()).isEqualTo("King's Pawn Game");
        assertThat(drill.line().steps()).extracting(TreeStep::san).containsExactly("e4", "e5");
    }

    @Test
    void saysHowTheUsualMoveScoredInThePlayersGames() {
        UsualResult usual = drills.drill("Alice_Test", card).orElseThrow().usual();

        assertThat(usual.san()).isEqualTo("Qh5");
        assertThat(usual.uci()).isEqualTo("d1h5");
        assertThat(usual.games()).isEqualTo(3);
        assertThat(usual.score()).isCloseTo(0.0, within(0.001));
    }

    @Test
    void findsNoCardOfAnotherPlayers() {
        assertThat(drills.drill("bob_test", card)).isEmpty();
        assertThat(drills.drill("Alice_Test", card + 1000)).isEmpty();
    }

    @Test
    void listsAPlayersCards() {
        assertThat(drills.drillsOf("Alice_Test")).extracting(Drill::id).containsExactly(card);
        assertThat(drills.drillsOf("bob_test")).isEmpty();
    }

    private void games(int count, long white, long black, String result, String moves) {
        for (int i = 0; i < count; i++) {
            Map<String, Object> game = TestData.aGame(white, black);
            game.put("result", result);
            if (result.equals("1/2-1/2")) {
                game.put("ended_by", "agreement");
            }
            data.insertMoves(data.insertGame(game), TestMoves.of(moves));
        }
    }
}

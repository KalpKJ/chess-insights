package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.importing.GamesImported;
import io.github.kalpkj.chessinsights.importing.TestMoves;
import io.github.kalpkj.chessinsights.testsupport.TestData;

/**
 * position_results (V15): for each imported player, colour and position with
 * that player to move, how many of their games reached it and the points they
 * scored. A materialized view: a saved query result, brought up to date by
 * {@link PositionResultsRefresher} after an import.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class PositionResultsTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";
    private static final String AFTER_E4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private PositionResultsRefresher refresher;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        refresher = new PositionResultsRefresher(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void countsGamesAndPointsInEachPositionWithThePlayerToMove() {
        game(alice, bob, "1-0", "1. e4 e5 2. Nf3");
        game(alice, bob, "1/2-1/2", "1. e4 e5 2. Bc4");

        refresher.refresh();

        assertThat(row(alice, "white", AFTER_E4_E5)).containsEntry("games", 2L)
                .containsEntry("points", new BigDecimal("1.5"));
    }

    @Test
    void leavesOutPositionsWithTheOpponentToMove() {
        game(alice, bob, "1-0", "1. e4 e5");

        refresher.refresh();

        assertThat(rows(alice, "white", AFTER_E4)).isEmpty();
    }

    @Test
    void countsAGameOnceWhenItComesBackToAPosition() {
        // The knights go out and back: Alice is to move after 1...e5 twice.
        game(alice, bob, "1-0", "1. e4 e5 2. Nf3 Nf6 3. Ng1 Ng8");

        refresher.refresh();

        assertThat(row(alice, "white", AFTER_E4_E5)).containsEntry("games", 1L);
    }

    @Test
    void holdsOnlyImportedPlayersGames() {
        game(alice, bob, "1-0", "1. e4 e5");

        refresher.refresh();

        assertThat(rows(bob, "black", AFTER_E4)).isEmpty();
    }

    @Test
    void isRefreshedWhenAnImportAddsGames() {
        refresher.refresh();
        game(alice, bob, "1-0", "1. e4 e5");
        assertThat(rows(alice, "white", AFTER_E4_E5)).as("a saved result, until it's refreshed").isEmpty();

        refresher.gamesImported(new GamesImported("Alice_Test", 1));

        assertThat(rows(alice, "white", AFTER_E4_E5)).hasSize(1);
    }

    @Test
    void keepsARowForEachTimeControlAndOneForThemAll() {
        game(alice, bob, "1-0", "1. e4 e5");                     // blitz
        Map<String, Object> rapid = TestData.aGame(alice, bob);
        rapid.put("time_class", "rapid");
        rapid.put("result", "0-1");
        data.insertMoves(data.insertGame(rapid), TestMoves.of("1. e4 e5"));

        refresher.refresh();

        assertThat(jdbc.queryForList("""
                SELECT pr.time_class, pr.games, pr.points
                FROM position_results pr
                JOIN positions p ON p.id = pr.position_id
                WHERE pr.player_id = ? AND pr.color = 'white' AND p.fen = ?
                ORDER BY pr.time_class
                """, alice, AFTER_E4_E5)).containsExactly(
                Map.of("time_class", "any", "games", 2L, "points", new BigDecimal("1.0")),
                Map.of("time_class", "blitz", "games", 1L, "points", new BigDecimal("1.0")),
                Map.of("time_class", "rapid", "games", 1L, "points", new BigDecimal("0.0")));
    }

    private Map<String, Object> row(long player, String color, String fen) {
        List<Map<String, Object>> rows = rows(player, color, fen);
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private List<Map<String, Object>> rows(long player, String color, String fen) {
        return jdbc.queryForList("""
                SELECT pr.games, pr.points
                FROM position_results pr
                JOIN positions p ON p.id = pr.position_id
                WHERE pr.player_id = ? AND pr.color = ? AND p.fen = ? AND pr.time_class = 'any'
                """, player, color, fen);
    }

    private void game(long white, long black, String result, String moves) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("result", result);
        game.put("ended_by", "1/2-1/2".equals(result) ? "agreement" : "resignation");
        data.insertMoves(data.insertGame(game), TestMoves.of(moves));
    }
}

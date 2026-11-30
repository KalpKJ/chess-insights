package io.github.kalpkj.chessinsights.games;

import static org.assertj.core.api.Assertions.assertThat;
import static io.github.kalpkj.chessinsights.testsupport.TestData.aGame;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/**
 * Tests the players and games tables themselves: that the database accepts
 * a good game and refuses bad data on its own, whatever code writes to it.
 *
 * Each test runs in a transaction that is rolled back, so nothing is left
 * behind in the test database.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class GamesSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
    }

    // --- players ---

    @Test
    void storesAPlayer() {
        long id = data.insertPlayer("Hikaru");

        String username = jdbc.queryForObject("SELECT username FROM players WHERE id = ?", String.class, id);

        assertThat(username).isEqualTo("Hikaru");
    }

    @Test
    void storesTheSameChessComPlayerOnlyOnce() {
        UUID chessComId = UUID.randomUUID();
        data.insertPlayer(chessComId, "kalp");

        assertThatThrownBy(() -> data.insertPlayer(chessComId, "kalp_renamed"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    // --- games: what's accepted ---

    @Test
    void storesAGameBetweenTwoPlayers() {
        long white = data.insertPlayer("white_player");
        long black = data.insertPlayer("black_player");

        data.insertGame(aGame(white, black));

        Integer games = jdbc.queryForObject("SELECT count(*) FROM games", Integer.class);
        assertThat(games).isEqualTo(1);
    }

    // --- games: what's refused ---

    @Test
    void storesTheSameGameOnlyOnce() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        data.insertGame(game);

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesAResultThatIsNotWhiteWinsBlackWinsOrDraw() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("result", "2-0");

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesARatingBelowZero() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("white_rating", -1);

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAGameWithoutABlackPlayer() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("black_player_id", null);

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAPlayerThatDoesNotExist() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("black_player_id", -42L);

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAPlayerPlayingThemselves() {
        long player = data.insertPlayer("lonely");

        assertThatThrownBy(() -> data.insertGame(aGame(player, player)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAnUnknownTimeClass() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("time_class", "hyperbullet");

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesADrawEndedByCheckmate() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("result", "1/2-1/2");
        game.put("ended_by", "checkmate");

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAWinEndedByAgreement() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("result", "1-0");
        game.put("ended_by", "agreement");

        assertThatThrownBy(() -> data.insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- the player_games view ---

    @Test
    void showsEachGameOnceFromEachPlayersSide() {
        long white = data.insertPlayer("winner");
        long black = data.insertPlayer("loser");
        Map<String, Object> game = aGame(white, black);
        game.put("white_rating", 1500);
        game.put("black_rating", 1400);
        data.insertGame(game);

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT player_id, color, rating, opponent_id, opponent_rating, outcome
                FROM player_games
                ORDER BY color DESC
                """);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsEntry("player_id", white).containsEntry("color", "white")
                .containsEntry("rating", 1500).containsEntry("opponent_id", black)
                .containsEntry("opponent_rating", 1400).containsEntry("outcome", "win");
        assertThat(rows.get(1)).containsEntry("player_id", black).containsEntry("color", "black")
                .containsEntry("rating", 1400).containsEntry("opponent_id", white)
                .containsEntry("opponent_rating", 1500).containsEntry("outcome", "loss");
    }

    @Test
    void showsADrawAsADrawForBothPlayers() {
        Map<String, Object> game = aGame(data.insertPlayer("a"), data.insertPlayer("b"));
        game.put("result", "1/2-1/2");
        game.put("ended_by", "repetition");
        data.insertGame(game);

        List<String> outcomes = jdbc.queryForList("SELECT outcome FROM player_games", String.class);

        assertThat(outcomes).containsExactly("draw", "draw");
    }
}

package io.github.kalpkj.chessinsights.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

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

    // --- players ---

    @Test
    void storesAPlayer() {
        long id = insertPlayer("Hikaru");

        String username = jdbc.queryForObject("SELECT username FROM players WHERE id = ?", String.class, id);

        assertThat(username).isEqualTo("Hikaru");
    }

    @Test
    void storesTheSameChessComPlayerOnlyOnce() {
        UUID chessComId = UUID.randomUUID();
        insertPlayer(chessComId, "kalp");

        assertThatThrownBy(() -> insertPlayer(chessComId, "kalp_renamed"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    // --- games: what's accepted ---

    @Test
    void storesAGameBetweenTwoPlayers() {
        long white = insertPlayer("white_player");
        long black = insertPlayer("black_player");

        insertGame(aGame(white, black));

        Integer games = jdbc.queryForObject("SELECT count(*) FROM games", Integer.class);
        assertThat(games).isEqualTo(1);
    }

    // --- games: what's refused ---

    @Test
    void storesTheSameGameOnlyOnce() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        insertGame(game);

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesAResultThatIsNotWhiteWinsBlackWinsOrDraw() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("result", "2-0");

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesARatingBelowZero() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("white_rating", -1);

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAGameWithoutABlackPlayer() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("black_player_id", null);

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAPlayerThatDoesNotExist() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("black_player_id", -42L);

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAPlayerPlayingThemselves() {
        long player = insertPlayer("lonely");

        assertThatThrownBy(() -> insertGame(aGame(player, player)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAnUnknownTimeClass() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("time_class", "hyperbullet");

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesADrawEndedByCheckmate() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("result", "1/2-1/2");
        game.put("ended_by", "checkmate");

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAWinEndedByAgreement() {
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("result", "1-0");
        game.put("ended_by", "agreement");

        assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- the player_games view ---

    @Test
    void showsEachGameOnceFromEachPlayersSide() {
        long white = insertPlayer("winner");
        long black = insertPlayer("loser");
        Map<String, Object> game = aGame(white, black);
        game.put("white_rating", 1500);
        game.put("black_rating", 1400);
        insertGame(game);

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
        Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
        game.put("result", "1/2-1/2");
        game.put("ended_by", "repetition");
        insertGame(game);

        List<String> outcomes = jdbc.queryForList("SELECT outcome FROM player_games", String.class);

        assertThat(outcomes).containsExactly("draw", "draw");
    }

    // --- helpers: build test data in one place (DRY) ---

    private long insertPlayer(String username) {
        return insertPlayer(UUID.randomUUID(), username);
    }

    private long insertPlayer(UUID chessComId, String username) {
        return jdbc.queryForObject(
                "INSERT INTO players (chess_com_uuid, username) VALUES (?, ?) RETURNING id",
                Long.class, chessComId, username);
    }

    /** A valid game: white wins by resignation in a rated blitz game. Tests change one thing. */
    private static Map<String, Object> aGame(long whitePlayerId, long blackPlayerId) {
        // A HashMap, because Map.of doesn't allow null values and one test needs a null.
        Map<String, Object> game = new HashMap<>();
        game.put("chess_com_uuid", UUID.randomUUID());
        game.put("url", "https://www.chess.com/game/live/" + Math.abs(UUID.randomUUID().getMostSignificantBits()));
        game.put("white_player_id", whitePlayerId);
        game.put("black_player_id", blackPlayerId);
        game.put("white_rating", 1500);
        game.put("black_rating", 1480);
        game.put("result", "1-0");
        game.put("ended_by", "resignation");
        game.put("time_class", "blitz");
        game.put("time_control", "180+2");
        game.put("rated", true);
        game.put("ended_at", OffsetDateTime.parse("2026-10-02T22:05:06Z"));
        game.put("pgn", "1. e4 e5 2. Nf3 Nc6 1-0");
        return game;
    }

    private void insertGame(Map<String, Object> game) {
        jdbc.update("""
                INSERT INTO games (chess_com_uuid, url, white_player_id, black_player_id,
                                   white_rating, black_rating, result, ended_by,
                                   time_class, time_control, rated, ended_at, pgn)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                game.get("chess_com_uuid"), game.get("url"), game.get("white_player_id"),
                game.get("black_player_id"), game.get("white_rating"), game.get("black_rating"),
                game.get("result"), game.get("ended_by"), game.get("time_class"),
                game.get("time_control"), game.get("rated"), game.get("ended_at"), game.get("pgn"));
    }
}

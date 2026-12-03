package io.github.kalpkj.chessinsights.testsupport;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

import io.github.kalpkj.chessinsights.games.PlayedMove;

/**
 * Puts rows into the test database for schema tests, written once so every
 * test class builds its data the same way (DRY).
 *
 * Each insert returns the new row's id, so tests can link rows together.
 */
public final class TestData {

    private final JdbcTemplate jdbc;

    public TestData(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // --- players ---

    public long insertPlayer(String username) {
        return insertPlayer(UUID.randomUUID(), username);
    }

    public long insertPlayer(UUID chessComId, String username) {
        return jdbc.queryForObject(
                "INSERT INTO players (chess_com_uuid, username) VALUES (?, ?) RETURNING id",
                Long.class, chessComId, username);
    }

    // --- games ---

    /** A valid game: White wins by resignation in a rated blitz game. Tests change one thing. */
    public static Map<String, Object> aGame(long whitePlayerId, long blackPlayerId) {
        // A HashMap, because Map.of doesn't allow null values and some tests need a null.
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

    public long insertGame(Map<String, Object> game) {
        return jdbc.queryForObject("""
                INSERT INTO games (chess_com_uuid, url, white_player_id, black_player_id,
                                   white_rating, black_rating, result, ended_by,
                                   time_class, time_control, rated, ended_at, pgn)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                game.get("chess_com_uuid"), game.get("url"), game.get("white_player_id"),
                game.get("black_player_id"), game.get("white_rating"), game.get("black_rating"),
                game.get("result"), game.get("ended_by"), game.get("time_class"),
                game.get("time_control"), game.get("rated"), game.get("ended_at"), game.get("pgn"));
    }

    /** A valid game between two new players, for tests that only need some game. */
    public long insertGame() {
        return insertGame(aGame(insertPlayer("white"), insertPlayer("black")));
    }

    // --- positions and moves ---

    public long insertPosition(String fen) {
        return jdbc.queryForObject("INSERT INTO positions (fen) VALUES (?) RETURNING id", Long.class, fen);
    }

    public long insertMove(long fromPositionId, long toPositionId, String uci, String san) {
        return jdbc.queryForObject("""
                INSERT INTO moves (from_position_id, to_position_id, uci, san)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """, Long.class, fromPositionId, toPositionId, uci, san);
    }

    public void insertGameMove(long gameId, int ply, long moveId) {
        jdbc.update("INSERT INTO game_moves (game_id, ply, move_id) VALUES (?, ?, ?)", gameId, ply, moveId);
    }

    /**
     * Stores a game's moves the way an import does: each position and move
     * once (reusing any already stored), then the game's numbered list.
     */
    public void insertMoves(long gameId, List<PlayedMove> moves) {
        for (PlayedMove move : moves) {
            long from = positionId(move.fenBefore());
            long to = positionId(move.fenAfter());
            List<Long> existing = jdbc.queryForList(
                    "SELECT id FROM moves WHERE from_position_id = ? AND uci = ?", Long.class, from, move.uci());
            long moveId = existing.isEmpty() ? insertMove(from, to, move.uci(), move.san()) : existing.get(0);
            insertGameMove(gameId, move.ply(), moveId);
        }
    }

    private long positionId(String fen) {
        List<Long> existing = jdbc.queryForList("SELECT id FROM positions WHERE fen = ?", Long.class, fen);
        return existing.isEmpty() ? insertPosition(fen) : existing.get(0);
    }

    // --- openings ---

    public long insertOpening(String eco, String name, String pgn, String fen) {
        return jdbc.queryForObject("""
                INSERT INTO openings (eco, name, pgn, fen)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """, Long.class, eco, name, pgn, fen);
    }
}

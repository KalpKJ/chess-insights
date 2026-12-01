package io.github.kalpkj.chessinsights.games;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saves games with SQL.
 *
 * One game takes about seven statements, whatever its length: positions,
 * moves and game_moves are each sent as arrays and unpacked by PostgreSQL's
 * unnest(), instead of one INSERT per row. Everything runs in one
 * transaction, so a failure anywhere saves nothing.
 */
@Repository
class JdbcGameRepository implements GameRepository {

    private final JdbcTemplate jdbc;

    JdbcGameRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public boolean save(NewGame game) {
        long whiteId = savePlayer(game.white());
        long blackId = savePlayer(game.black());

        List<Long> gameIds = jdbc.query("""
                INSERT INTO games (chess_com_uuid, url, white_player_id, black_player_id,
                                   white_rating, black_rating, result, ended_by,
                                   time_class, time_control, rated, ended_at, pgn)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                RETURNING id
                """,
                (row, i) -> row.getLong("id"),
                game.chessComUuid(), game.url(), whiteId, blackId,
                game.whiteRating(), game.blackRating(), game.result(), game.endedBy(),
                game.timeClass(), game.timeControl(), game.rated(),
                OffsetDateTime.ofInstant(game.endedAt(), ZoneOffset.UTC), game.pgn());
        if (gameIds.isEmpty()) {
            return false; // already stored: ON CONFLICT DO NOTHING inserted no row
        }
        long gameId = gameIds.get(0);

        if (!game.moves().isEmpty()) {
            Map<String, Long> positionIds = savePositions(game.moves());
            Map<MoveKey, Long> moveIds = saveMoves(game.moves(), positionIds);
            saveGameMoves(gameId, game.moves(), positionIds, moveIds);
        }
        return true;
    }

    /** Inserts the player, or updates their username if they're already stored. Returns their id. */
    private long savePlayer(NewPlayer player) {
        return jdbc.queryForObject("""
                INSERT INTO players (chess_com_uuid, username)
                VALUES (?, ?)
                ON CONFLICT (chess_com_uuid) DO UPDATE SET username = EXCLUDED.username
                RETURNING id
                """, Long.class, player.chessComUuid(), player.username());
    }

    /** Stores every position the game passes through, once. Returns each FEN's id. */
    private Map<String, Long> savePositions(List<PlayedMove> moves) {
        Set<String> fens = new LinkedHashSet<>();
        fens.add(moves.get(0).fenBefore());
        moves.forEach(m -> fens.add(m.fenAfter()));
        String[] fenArray = fens.toArray(String[]::new);

        jdbc.update("""
                INSERT INTO positions (fen)
                SELECT unnest(?::text[])
                ON CONFLICT (fen) DO NOTHING
                """, (Object) fenArray);

        Map<String, Long> ids = new HashMap<>();
        jdbc.query("SELECT id, fen FROM positions WHERE fen = ANY (?::text[])",
                row -> {
                    ids.put(row.getString("fen"), row.getLong("id"));
                },
                (Object) fenArray);
        return ids;
    }

    /** Stores every distinct move of the game, once. Returns each move's id. */
    private Map<MoveKey, Long> saveMoves(List<PlayedMove> moves, Map<String, Long> positionIds) {
        Map<MoveKey, PlayedMove> distinct = new LinkedHashMap<>();
        for (PlayedMove move : moves) {
            distinct.putIfAbsent(new MoveKey(positionIds.get(move.fenBefore()), move.uci()), move);
        }
        Long[] from = new Long[distinct.size()];
        Long[] to = new Long[distinct.size()];
        String[] uci = new String[distinct.size()];
        String[] san = new String[distinct.size()];
        int i = 0;
        for (Map.Entry<MoveKey, PlayedMove> entry : distinct.entrySet()) {
            from[i] = entry.getKey().fromPositionId();
            to[i] = positionIds.get(entry.getValue().fenAfter());
            uci[i] = entry.getKey().uci();
            san[i] = entry.getValue().san();
            i++;
        }

        jdbc.update("""
                INSERT INTO moves (from_position_id, to_position_id, uci, san)
                SELECT * FROM unnest(?::bigint[], ?::bigint[], ?::text[], ?::text[])
                ON CONFLICT (from_position_id, uci) DO NOTHING
                """, from, to, uci, san);

        Map<MoveKey, Long> ids = new HashMap<>();
        jdbc.query("""
                SELECT m.id, m.from_position_id, m.uci
                FROM moves m
                JOIN unnest(?::bigint[], ?::text[]) AS wanted (from_position_id, uci)
                  ON m.from_position_id = wanted.from_position_id AND m.uci = wanted.uci
                """,
                row -> {
                    ids.put(new MoveKey(row.getLong("from_position_id"), row.getString("uci")), row.getLong("id"));
                },
                from, uci);
        return ids;
    }

    /** Stores the game as a numbered list of moves. */
    private void saveGameMoves(long gameId, List<PlayedMove> moves,
                               Map<String, Long> positionIds, Map<MoveKey, Long> moveIds) {
        Integer[] plies = new Integer[moves.size()];
        Long[] moveIdArray = new Long[moves.size()];
        for (int i = 0; i < moves.size(); i++) {
            PlayedMove move = moves.get(i);
            plies[i] = move.ply();
            moveIdArray[i] = moveIds.get(new MoveKey(positionIds.get(move.fenBefore()), move.uci()));
        }
        jdbc.update("""
                INSERT INTO game_moves (game_id, ply, move_id)
                SELECT ?, ply, move_id
                FROM unnest(?::smallint[], ?::bigint[]) AS t (ply, move_id)
                """, gameId, plies, moveIdArray);
    }

    /** What identifies a move: where it starts, and what it does. */
    private record MoveKey(long fromPositionId, String uci) {
    }
}

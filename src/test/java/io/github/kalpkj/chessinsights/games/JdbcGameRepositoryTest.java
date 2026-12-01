package io.github.kalpkj.chessinsights.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import io.github.kalpkj.chessinsights.importing.TestMoves;

/**
 * Integration tests: saving whole games into the real test database.
 *
 * Counts are compared before and after each save, so the tests don't depend
 * on what else happens to be in the database.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcGameRepository.class)
class JdbcGameRepositoryTest {

    private static final NewPlayer ALICE = new NewPlayer(UUID.randomUUID(), "alice_test");
    private static final NewPlayer BOB = new NewPlayer(UUID.randomUUID(), "bob_test");

    @Autowired
    private GameRepository games;

    @Autowired
    private JdbcTemplate jdbc;

    // --- saving ---

    @Test
    void savesAGameWithItsPlayersPositionsAndMoves() {
        Counts before = counts();

        boolean saved = games.save(game(ALICE, BOB, "1. e4 e5 2. Nf3"));

        assertThat(saved).isTrue();
        assertThat(counts().minus(before)).isEqualTo(new Counts(2, 1, 4, 3, 3));
    }

    @Test
    void savesTheGamesFactsAsGiven() {
        NewGame game = game(ALICE, BOB, "1. e4 e5 2. Nf3");

        games.save(game);

        var row = jdbc.queryForMap("""
                SELECT g.url, w.username AS white, b.username AS black, g.white_rating, g.black_rating,
                       g.result, g.ended_by, g.time_class, g.time_control, g.rated, g.ended_at, g.pgn
                FROM games g
                JOIN players w ON w.id = g.white_player_id
                JOIN players b ON b.id = g.black_player_id
                WHERE g.chess_com_uuid = ?
                """, game.chessComUuid());
        assertThat(row).containsEntry("url", game.url())
                .containsEntry("white", "alice_test").containsEntry("black", "bob_test")
                .containsEntry("white_rating", 1500).containsEntry("black_rating", 1480)
                .containsEntry("result", "1-0").containsEntry("ended_by", "resignation")
                .containsEntry("time_class", "blitz").containsEntry("time_control", "180+2")
                .containsEntry("rated", true).containsEntry("pgn", game.pgn());
        assertThat(((java.sql.Timestamp) row.get("ended_at")).toInstant()).isEqualTo(game.endedAt());
    }

    @Test
    void storesTheMovesInOrder() {
        NewGame game = game(ALICE, BOB, "1. e4 e5 2. Nf3 Nc6");

        games.save(game);

        List<String> moves = jdbc.queryForList("""
                SELECT m.san
                FROM games g
                JOIN game_moves gm ON gm.game_id = g.id
                JOIN moves m ON m.id = gm.move_id
                WHERE g.chess_com_uuid = ?
                ORDER BY gm.ply
                """, String.class, game.chessComUuid());
        assertThat(moves).containsExactly("e4", "e5", "Nf3", "Nc6");
    }

    @Test
    void savesAGameWithNoMoves() {
        Counts before = counts();

        games.save(game(ALICE, BOB, ""));

        assertThat(counts().minus(before)).isEqualTo(new Counts(2, 1, 0, 0, 0));
    }

    // --- the same things only once ---

    @Test
    void savingTheSameGameAgainChangesNothing() {
        NewGame game = game(ALICE, BOB, "1. e4 e5");
        games.save(game);
        Counts before = counts();

        boolean savedAgain = games.save(game);

        assertThat(savedAgain).isFalse();
        assertThat(counts()).isEqualTo(before);
    }

    @Test
    void reusesPositionsAndMovesThatEarlierGamesAlreadyStored() {
        Counts before = counts();

        games.save(game(ALICE, BOB, "1. e4 e5"));
        games.save(game(BOB, ALICE, "1. e4 c5"));

        // Positions: start, after 1.e4, after 1...e5, after 1...c5. Moves: e4 (shared), e5, c5.
        assertThat(counts().minus(before)).isEqualTo(new Counts(2, 2, 4, 3, 4));
    }

    @Test
    void storesATranspositionsPositionOnceForBothGames() {
        games.save(game(ALICE, BOB, "1. Nf3 d5 2. d4"));
        games.save(game(BOB, ALICE, "1. d4 d5 2. Nf3"));

        Integer gamesReachingIt = jdbc.queryForObject("""
                SELECT count(DISTINCT gm.game_id)
                FROM positions p
                JOIN moves m ON m.to_position_id = p.id
                JOIN game_moves gm ON gm.move_id = m.id
                WHERE p.fen = 'rnbqkbnr/ppp1pppp/8/3p4/3P4/5N2/PPP1PPPP/RNBQKB1R b KQkq -'
                """, Integer.class);
        assertThat(gamesReachingIt).isEqualTo(2);
    }

    @Test
    void keepsOneRowPerPlayerAndUpdatesARenamedUsername() {
        games.save(game(ALICE, BOB, "1. e4"));
        Counts before = counts();

        games.save(game(new NewPlayer(ALICE.chessComUuid(), "alice_renamed"), BOB, "1. d4"));

        assertThat(counts().minus(before).players()).isZero();
        String username = jdbc.queryForObject(
                "SELECT username FROM players WHERE chess_com_uuid = ?", String.class, ALICE.chessComUuid());
        assertThat(username).isEqualTo("alice_renamed");
    }

    // --- all or nothing ---

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED) // no test transaction: see what really gets committed
    void savesNothingAtAllIfAnyPartFails() {
        NewPlayer carol = new NewPlayer(UUID.randomUUID(), "carol_test");
        NewPlayer dave = new NewPlayer(UUID.randomUUID(), "dave_test");
        List<PlayedMove> moves = new ArrayList<>(TestMoves.of("1. e4 e5"));
        PlayedMove last = moves.remove(1);
        // A move the database must refuse (its SAN breaks the moves table's CHECK).
        moves.add(new PlayedMove(last.ply(), last.fenBefore(), last.uci(), "not-a-move", last.fenAfter()));
        NewGame broken = game(carol, dave, moves);
        try {
            assertThatThrownBy(() -> games.save(broken)).isInstanceOf(DataIntegrityViolationException.class);

            assertThat(jdbc.queryForObject("SELECT count(*) FROM games WHERE chess_com_uuid = ?",
                    Integer.class, broken.chessComUuid())).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM players WHERE chess_com_uuid IN (?, ?)",
                    Integer.class, carol.chessComUuid(), dave.chessComUuid())).isZero();
        } finally {
            // Only needed if the save wasn't all-or-nothing; keeps the test database clean either way.
            jdbc.update("DELETE FROM games WHERE chess_com_uuid = ?", broken.chessComUuid());
            jdbc.update("DELETE FROM players WHERE chess_com_uuid IN (?, ?)", carol.chessComUuid(), dave.chessComUuid());
            jdbc.update("DELETE FROM moves WHERE NOT EXISTS (SELECT 1 FROM game_moves gm WHERE gm.move_id = moves.id)");
            jdbc.update("""
                    DELETE FROM positions p
                    WHERE NOT EXISTS (SELECT 1 FROM moves m WHERE m.from_position_id = p.id OR m.to_position_id = p.id)
                    """);
        }
    }

    // --- helpers ---

    private static NewGame game(NewPlayer white, NewPlayer black, String moves) {
        return game(white, black, moves.isEmpty() ? List.of() : TestMoves.of(moves));
    }

    private static NewGame game(NewPlayer white, NewPlayer black, List<PlayedMove> moves) {
        UUID id = UUID.randomUUID();
        return new NewGame(id, "https://www.chess.com/game/live/" + id, white, black, 1500, 1480,
                "1-0", "resignation", "blitz", "180+2", true, Instant.parse("2026-10-02T22:05:06Z"),
                "[Event \"Live Chess\"]\n\n1. e4 e5 1-0", moves);
    }

    private Counts counts() {
        return new Counts(count("players"), count("games"), count("positions"), count("moves"), count("game_moves"));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private record Counts(int players, int games, int positions, int moves, int gameMoves) {
        Counts minus(Counts other) {
            return new Counts(players - other.players, games - other.games, positions - other.positions,
                    moves - other.moves, gameMoves - other.gameMoves);
        }
    }
}

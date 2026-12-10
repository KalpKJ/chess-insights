package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.importing.TestMoves;
import io.github.kalpkj.chessinsights.testsupport.TestData;

/** The games-reaching-a-position query against the real test database, rolled back after each test. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcGamesRepositoryTest {

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private GamesRepository repository;
    private OpeningTreeRepository tree;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcGamesRepository(jdbc);
        tree = new JdbcOpeningTreeRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void listsThePlayersGamesThatReachedAPositionNewestFirst() {
        game(alice, bob, "1-0", "1. e4 e5 2. Nf3", "2026-10-01T10:00:00Z", "https://www.chess.com/game/live/1");
        game(alice, bob, "0-1", "1. e4 e5 2. Bc4", "2026-10-03T10:00:00Z", "https://www.chess.com/game/live/2");
        game(alice, bob, "1-0", "1. d4 d5", "2026-10-02T10:00:00Z", "https://www.chess.com/game/live/3");

        GamesList list = repository.gamesReaching("Alice_Test", "white", afterE4E5(), 50);

        assertThat(list.total()).isEqualTo(2);
        assertThat(list.games()).usingRecursiveFieldByFieldElementComparatorIgnoringFields("id").containsExactly(
                new GameSummary(0, 2, "https://www.chess.com/game/live/2", Instant.parse("2026-10-03T10:00:00Z"),
                        "blitz", "bob_test", 1480, "loss"),
                new GameSummary(0, 2, "https://www.chess.com/game/live/1", Instant.parse("2026-10-01T10:00:00Z"),
                        "blitz", "bob_test", 1480, "win"));
    }

    @Test
    void givesEachGameItsIdForTheReplayLink() {
        long id = game(alice, bob, "1-0", "1. e4 e5", "2026-10-01T10:00:00Z", "https://www.chess.com/game/live/1");

        assertThat(repository.gamesReaching("Alice_Test", "white", afterE4E5(), 50).games())
                .extracting(GameSummary::id).containsExactly(id);
    }

    @Test
    void givesTheMoveAtWhichEachGameReachedThePosition() {
        // The knights go out and back first: the position after 1.e4 e5 comes at ply 6.
        game(alice, bob, "1-0", "1. Nf3 Nf6 2. Ng1 Ng8 3. e4 e5", "2026-10-01T10:00:00Z",
                "https://www.chess.com/game/live/1");

        assertThat(repository.gamesReaching("Alice_Test", "white", afterE4E5(), 50).games())
                .extracting(GameSummary::ply).containsExactly(6);
    }

    @Test
    void listsOnlyGamesWithTheChosenColour() {
        game(alice, bob, "1-0", "1. e4 e5", "2026-10-01T10:00:00Z", "https://www.chess.com/game/live/1");
        game(bob, alice, "1-0", "1. e4 e5", "2026-10-02T10:00:00Z", "https://www.chess.com/game/live/2");

        assertThat(repository.gamesReaching("Alice_Test", "black", afterE4E5(), 50).games())
                .extracting(GameSummary::url).containsExactly("https://www.chess.com/game/live/2");
    }

    @Test
    void listsAGameOnceWhenItComesBackToThePosition() {
        game(alice, bob, "1-0", "1. e4 e5 2. Nf3 Nf6 3. Ng1 Ng8", "2026-10-01T10:00:00Z",
                "https://www.chess.com/game/live/1");

        assertThat(repository.gamesReaching("Alice_Test", "white", afterE4E5(), 50).games()).hasSize(1);
    }

    @Test
    void countsEveryGameButListsOnlyTheNewest() {
        game(alice, bob, "1-0", "1. e4 e5", "2026-10-01T10:00:00Z", "https://www.chess.com/game/live/1");
        game(alice, bob, "1-0", "1. e4 e5", "2026-10-02T10:00:00Z", "https://www.chess.com/game/live/2");

        GamesList list = repository.gamesReaching("Alice_Test", "white", afterE4E5(), 1);

        assertThat(list.total()).isEqualTo(2);
        assertThat(list.games()).extracting(GameSummary::url).containsExactly("https://www.chess.com/game/live/2");
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheirName() {
        game(alice, bob, "1-0", "1. e4 e5", "2026-10-01T10:00:00Z", "https://www.chess.com/game/live/1");

        assertThat(repository.gamesReaching("alice_test", "white", afterE4E5(), 50).total()).isEqualTo(1);
    }

    // --- filters (#27) ---

    @Test
    void listsOnlyGamesBetweenTheDates() {
        game(alice, bob, "1-0", "1. e4 e5", "2026-09-15T10:00:00Z", "https://www.chess.com/game/live/1");
        game(alice, bob, "1-0", "1. e4 e5", "2026-10-15T10:00:00Z", "https://www.chess.com/game/live/2");

        Filters october = new Filters(null, null, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        assertThat(repository.gamesReaching("Alice_Test", "white", afterE4E5(), 50, october).games())
                .extracting(GameSummary::url).containsExactly("https://www.chess.com/game/live/2");
    }

    private long afterE4E5() {
        return tree.line(List.of("e2e4", "e7e5")).orElseThrow().positionId();
    }

    private long game(long white, long black, String result, String moves, String endedAt, String url) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("result", result);
        game.put("ended_at", OffsetDateTime.parse(endedAt));
        game.put("url", url);
        long id = data.insertGame(game);
        data.insertMoves(id, TestMoves.of(moves));
        return id;
    }
}

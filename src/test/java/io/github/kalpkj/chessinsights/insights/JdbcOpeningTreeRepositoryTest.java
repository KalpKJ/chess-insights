package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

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

/** The opening tree's queries against the real test database, rolled back after each test. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcOpeningTreeRepositoryTest {

    private static final String AFTER_NF3 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private OpeningTreeRepository repository;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcOpeningTreeRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    // --- walking a line ---

    @Test
    void walksTheMovesToThePositionTheyReach() {
        game(alice, bob, "1-0", "1. e4 e5 2. Nf3 Nc6");

        Line line = repository.line(List.of("e2e4", "e7e5", "g1f3")).orElseThrow();

        assertThat(line.fen()).isEqualTo(AFTER_NF3);
        assertThat(line.opening()).isEqualTo("King's Knight Opening");
        assertThat(line.steps()).extracting(TreeStep::san).containsExactly("e4", "e5", "Nf3");
        assertThat(line.steps()).extracting(TreeStep::ply).containsExactly(1, 2, 3);
    }

    @Test
    void startsAtTheStartingPosition() {
        game(alice, bob, "1-0", "1. e4");

        Line line = repository.line(List.of()).orElseThrow();

        assertThat(line.fen()).isEqualTo(Line.START);
        assertThat(line.opening()).isNull();
        assertThat(line.steps()).isEmpty();
    }

    @Test
    void findsNoLineThroughAMoveNeverPlayedThere() {
        game(alice, bob, "1-0", "1. e4 e5");

        assertThat(repository.line(List.of("e2e4", "d7d5"))).isEmpty();
    }

    // --- the moves from a position ---

    @Test
    void countsEachMovePlayedFromAPositionMostPlayedFirst() {
        game(alice, bob, "1-0", "1. e4 e5");
        game(alice, bob, "1/2-1/2", "1. e4 c5");
        game(alice, bob, "0-1", "1. d4");

        assertThat(repository.movesFrom("Alice_Test", "white", start())).containsExactly(
                new TreeMove("e4", "e2e4", 2, 1, 1, 0),
                new TreeMove("d4", "d2d4", 1, 0, 0, 1));
    }

    @Test
    void breaksTiesAToZ() {
        game(alice, bob, "1-0", "1. e4");
        game(alice, bob, "1-0", "1. d4");

        assertThat(repository.movesFrom("Alice_Test", "white", start())).extracting(TreeMove::san)
                .containsExactly("d4", "e4");
    }

    @Test
    void countsOnlyGamesWithTheChosenColour() {
        game(alice, bob, "1-0", "1. d4");  // Alice White
        game(bob, alice, "1-0", "1. e4");  // Alice Black: Bob's move, from Alice's side

        assertThat(repository.movesFrom("Alice_Test", "white", start())).extracting(TreeMove::san)
                .containsExactly("d4");
        assertThat(repository.movesFrom("Alice_Test", "black", start())).containsExactly(
                new TreeMove("e4", "e2e4", 1, 0, 0, 1));
    }

    @Test
    void countsOnlyTheImportedPlayersGames() {
        long carol = data.insertPlayer("carol_test");
        game(alice, bob, "1-0", "1. e4");
        game(bob, carol, "1-0", "1. d4");  // not Alice's game

        assertThat(repository.movesFrom("Alice_Test", "white", start())).extracting(TreeMove::san)
                .containsExactly("e4");
    }

    @Test
    void countsAGameOnceWhenItPlaysTheSameMoveFromARepeatedPosition() {
        // The knights go out and back: the starting position comes round
        // again, and 3.Nf3 is played from it a second time.
        game(alice, bob, "1-0", "1. Nf3 Nf6 2. Ng1 Ng8 3. Nf3");

        assertThat(repository.movesFrom("Alice_Test", "white", start())).containsExactly(
                new TreeMove("Nf3", "g1f3", 1, 1, 0, 0));
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheirName() {
        game(alice, bob, "1-0", "1. e4");

        assertThat(repository.movesFrom("alice_test", "white", start())).hasSize(1);
    }

    // --- filters (#27) ---

    @Test
    void countsOnlyGamesOfTheChosenTimeControl() {
        game(alice, bob, "1-0", "1. e4");  // blitz, as every test game is
        Map<String, Object> rapid = TestData.aGame(alice, bob);
        rapid.put("time_class", "rapid");
        data.insertMoves(data.insertGame(rapid), TestMoves.of("1. d4"));

        assertThat(repository.movesFrom("Alice_Test", "white", start(), new Filters("rapid", null, null, null)))
                .extracting(TreeMove::san).containsExactly("d4");
    }

    private long start() {
        return repository.line(List.of()).orElseThrow().positionId();
    }

    private void game(long white, long black, String result, String moves) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("result", result);
        game.put("ended_by", "1/2-1/2".equals(result) ? "agreement" : "resignation");
        data.insertMoves(data.insertGame(game), TestMoves.of(moves));
    }
}

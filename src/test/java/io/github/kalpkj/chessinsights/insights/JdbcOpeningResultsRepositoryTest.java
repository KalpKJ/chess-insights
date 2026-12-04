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

/**
 * The results-by-opening query against the real test database, rolled back
 * after each test. The openings are the real Lichess list, loaded by V9.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcOpeningResultsRepositoryTest {

    private static final String RUY_LOPEZ = "1. e4 e5 2. Nf3 Nc6 3. Bb5";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private OpeningResultsRepository repository;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcOpeningResultsRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void namesAGameAfterTheDeepestNamedPositionItReached() {
        // Every move up to 3.Bb5 reaches a named position (King's Pawn Game,
        // King's Knight Opening...); 3...Qh4 4.Nxh4 leave the list.
        game(alice, bob, "1-0", RUY_LOPEZ + " Qh4 4. Nxh4");

        assertThat(repository.openingResultsOf("Alice_Test")).containsExactly(
                new OpeningRow("Ruy Lopez", "white", 1, 1, 0, 0));
    }

    @Test
    void countsWinsDrawsAndLossesForEachOpeningAndColour() {
        game(alice, bob, "1-0", RUY_LOPEZ);      // White, wins
        game(alice, bob, "1/2-1/2", RUY_LOPEZ);  // White, draws
        game(bob, alice, "1-0", RUY_LOPEZ);      // Black, loses
        game(alice, bob, "0-1", "1. d4");        // White, loses

        assertThat(repository.openingResultsOf("Alice_Test")).containsExactly(
                new OpeningRow("Queen's Pawn Game", "white", 1, 0, 0, 1),
                new OpeningRow("Ruy Lopez", "white", 2, 1, 1, 0),
                new OpeningRow("Ruy Lopez", "black", 1, 0, 0, 1));
    }

    @Test
    void leavesOutGamesThatReachedNoNamedPosition() {
        game(alice, bob, "1-0", "");  // no moves: aborted at once

        assertThat(repository.openingResultsOf("Alice_Test")).isEmpty();
    }

    @Test
    void countsOnlyTheImportedPlayersGames() {
        long carol = data.insertPlayer("carol_test");
        game(alice, bob, "1-0", RUY_LOPEZ);
        game(bob, carol, "1-0", "1. d4");  // not Alice's game

        assertThat(repository.openingResultsOf("Alice_Test")).extracting(OpeningRow::opening)
                .containsExactly("Ruy Lopez");
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheirName() {
        game(alice, bob, "1-0", RUY_LOPEZ);

        assertThat(repository.openingResultsOf("alice_test")).hasSize(1);
    }

    @Test
    void hasNoResultsForSomeoneNeverImported() {
        game(alice, bob, "1-0", RUY_LOPEZ);  // Bob played, but was never imported

        assertThat(repository.openingResultsOf("bob_test")).isEmpty();
    }

    @Test
    void keepsOnlyTheChosenColour() {
        game(alice, bob, "1-0", RUY_LOPEZ);
        game(bob, alice, "1-0", RUY_LOPEZ);

        assertThat(repository.openingResultsOf("Alice_Test", new Filters(null, "black", null, null)))
                .containsExactly(new OpeningRow("Ruy Lopez", "black", 1, 0, 0, 1));
    }

    private void game(long white, long black, String result, String moves) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("result", result);
        game.put("ended_by", "1/2-1/2".equals(result) ? "agreement" : "resignation");
        long id = data.insertGame(game);
        data.insertMoves(id, moves.isEmpty() ? List.of() : TestMoves.of(moves));
    }
}

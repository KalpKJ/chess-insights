package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Reading one game to replay, against the real test database, rolled back after each test. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcGameReplayRepositoryTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private GameReplayRepository repository;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcGameReplayRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void readsTheGameAndEveryMoveInOrder() {
        long id = game(bob, alice, "0-1", "1. e4 e5 2. Nf3");

        Replay replay = repository.replay("Alice_Test", id).orElseThrow();

        assertThat(replay.white()).isEqualTo("bob_test");
        assertThat(replay.black()).isEqualTo("Alice_Test");
        assertThat(replay.whiteRating()).isEqualTo(1500);
        assertThat(replay.blackRating()).isEqualTo(1480);
        assertThat(replay.result()).isEqualTo("0-1");
        assertThat(replay.color()).isEqualTo("black");
        assertThat(replay.outcome()).isEqualTo("win");
        assertThat(replay.moves()).extracting(ReplayMove::san).containsExactly("e4", "e5", "Nf3");
        assertThat(replay.fenAt(2)).isEqualTo(AFTER_E4_E5);
    }

    @Test
    void findsNothingForAGameThePlayerDidNotPlay() {
        long carol = data.insertPlayer("carol_test");
        long id = game(bob, carol, "1-0", "1. e4");

        assertThat(repository.replay("Alice_Test", id)).isEmpty();
    }

    @Test
    void findsNothingForSomeoneNeverImported() {
        long id = game(alice, bob, "1-0", "1. e4");

        assertThat(repository.replay("bob_test", id)).isEmpty();
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheirName() {
        long id = game(alice, bob, "1-0", "1. e4");

        assertThat(repository.replay("alice_test", id)).isPresent();
    }

    private long game(long white, long black, String result, String moves) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("result", result);
        long id = data.insertGame(game);
        data.insertMoves(id, TestMoves.of(moves));
        return id;
    }
}

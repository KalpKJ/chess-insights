package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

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

/** The leaks query against the real test database, rolled back after each test. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcLeaksRepositoryTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private LeaksRepository repository;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcLeaksRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void findsAPositionWhereThePlayerScoresBelowTheirOverallScore() {
        // As White: after 1.e4 e5, 1 win in 5 games; after 1.e4 c5, 5 wins
        // in 5; after 1.d4 d5, 0 in 4 (too few games to count).
        // Overall: 6 points in 14 games.
        games(1, alice, bob, "1-0", "1. e4 e5 2. Nf3");
        games(2, alice, bob, "0-1", "1. e4 e5 2. Nf3");
        games(2, alice, bob, "0-1", "1. e4 e5 2. Bc4");
        games(5, alice, bob, "1-0", "1. e4 c5");
        games(4, alice, bob, "0-1", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();

        Leaks leaks = repository.leaksOf("Alice_Test", 20);

        assertThat(leaks.total()).isEqualTo(1);
        Leak leak = leaks.shown().get(0);
        assertThat(leak.color()).isEqualTo("white");
        assertThat(leak.line().steps()).extracting(TreeStep::san).containsExactly("e4", "e5");
        assertThat(leak.line().opening()).isEqualTo("King's Pawn Game");
        assertThat(leak.games()).isEqualTo(5);
        assertThat(leak.score()).isCloseTo(20.0, within(0.001));
        assertThat(leak.overallScore()).isCloseTo(600.0 / 14, within(0.001));
        assertThat(leak.usualMove()).isEqualTo(new UsualMove("Nf3", "g1f3", 3));
    }

    @Test
    void listsEveryImportedPlayersLeakPositionsWithTheirUsualMoves() {
        // Alice as White: 1.e4 e5 costs 3 points (0 in 5), 1.d4 d5 costs 1
        // (2 in 5), against 12 points in 20 overall. Bob, never imported,
        // has leaks of his own as Black, which don't count.
        games(5, alice, bob, "0-1", "1. e4 e5 2. Nf3");
        games(2, alice, bob, "1-0", "1. d4 d5 2. c4");
        games(3, alice, bob, "0-1", "1. d4 d5 2. Bf4");
        games(10, alice, bob, "1-0", "1. c4");
        new PositionResultsRefresher(jdbc).refresh();

        List<LeakPosition> positions = new JdbcLeaksRepository(jdbc).everyLeak();

        assertThat(positions).extracting(LeakPosition::usualUci).containsExactly("g1f3", "c1f4");
        assertThat(positions).extracting(LeakPosition::playerId).containsOnly(alice);
        assertThat(positions).extracting(LeakPosition::color).containsOnly("white");
        assertThat(positions.get(0).fen()).isEqualTo(AFTER_E4_E5);
        assertThat(positions).extracting(LeakPosition::usualLoss).containsOnlyNulls(); // nothing analysed
    }

    // --- the engine's judgement of the usual move (#29) ---

    @Test
    void saysHowMuchTheUsualMoveLosesAgainstTheEnginesBest() {
        games(5, alice, bob, "0-1", "1. e4 e5 2. Qh5");
        games(5, alice, bob, "1-0", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();
        long position = positionOf(AFTER_E4_E5);
        analysed(position, "g1f3", "Nf3", 1, 45);
        analysed(position, "d1h5", "Qh5", null, -20);

        assertThat(repository.leaksOf("Alice_Test", 20).shown().get(0).usualMove())
                .isEqualTo(new UsualMove("Qh5", "d1h5", 5, 65));
        assertThat(new JdbcLeaksRepository(jdbc).everyLeak()).extracting(LeakPosition::usualLoss).containsExactly(65);
    }

    @Test
    void saysTheUsualMoveLosesNothingWhenItIsTheBest() {
        games(5, alice, bob, "0-1", "1. e4 e5 2. Nf3");
        games(5, alice, bob, "1-0", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();
        analysed(positionOf(AFTER_E4_E5), "g1f3", "Nf3", 1, 45);

        assertThat(repository.leaksOf("Alice_Test", 20).shown().get(0).usualMove().loss()).isZero();
    }

    private long positionOf(String fen) {
        return jdbc.queryForObject("SELECT id FROM positions WHERE fen = ?", Long.class, fen);
    }

    private void analysed(long position, String uci, String san, Integer rank, int centipawns) {
        jdbc.update("INSERT INTO position_analyses VALUES (?, 'Stockfish 19', 18, now()) ON CONFLICT DO NOTHING",
                position);
        jdbc.update("INSERT INTO analysed_moves VALUES (?, ?, ?, ?, ?, NULL)", position, uci, san, rank, centipawns);
    }

    @Test
    void namesTheNewestGameThatReachedTheLeakForItsReplay() {
        games(4, alice, bob, "0-1", "1. e4 e5");
        Map<String, Object> newest = TestData.aGame(alice, bob);
        newest.put("result", "0-1");
        newest.put("ended_at", java.time.OffsetDateTime.parse("2026-11-30T12:00:00Z"));
        long newestId = data.insertGame(newest);
        data.insertMoves(newestId, TestMoves.of("1. e4 e5"));
        games(5, alice, bob, "1-0", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();

        Leak leak = repository.leaksOf("Alice_Test", 20).shown().get(0);

        assertThat(leak.gameId()).isEqualTo(newestId);
        assertThat(leak.ply()).isEqualTo(2);
    }

    @Test
    void putsTheMostCostlyFirst() {
        // Overall 12 points in 20. After 1.e4 e5: 0 in 5, costing 3 points.
        // After 1.d4 d5: 2 in 5, costing 1.
        games(5, alice, bob, "0-1", "1. e4 e5");
        games(2, alice, bob, "1-0", "1. d4 d5");
        games(3, alice, bob, "0-1", "1. d4 d5");
        games(10, alice, bob, "1-0", "1. c4 c5");
        new PositionResultsRefresher(jdbc).refresh();

        Leaks leaks = repository.leaksOf("Alice_Test", 20);

        assertThat(leaks.shown()).extracting(leak -> leak.line().steps().get(0).san()).containsExactly("e4", "d4");
        assertThat(leaks.shown()).extracting(Leak::cost)
                .satisfiesExactly(cost -> assertThat(cost).isCloseTo(3.0, within(0.001)),
                                  cost -> assertThat(cost).isCloseTo(1.0, within(0.001)));
    }

    @Test
    void comparesWithTheOverallScoreWithThatColour() {
        // As Black, Alice scores 0 everywhere: nothing is below her usual.
        // As White, 1.e4 e5 scores 0 against 50% overall.
        games(5, bob, alice, "1-0", "1. e4 e5");
        games(5, alice, bob, "0-1", "1. e4 e5");
        games(5, alice, bob, "1-0", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();

        assertThat(repository.leaksOf("Alice_Test", 20).shown()).extracting(Leak::color).containsExactly("white");
    }

    @Test
    void countsEveryLeakButReturnsOnlyTheMostCostly() {
        games(5, alice, bob, "0-1", "1. e4 e5");
        games(5, alice, bob, "0-1", "1. d4 d5");
        games(10, alice, bob, "1-0", "1. c4 c5");
        new PositionResultsRefresher(jdbc).refresh();

        Leaks leaks = repository.leaksOf("Alice_Test", 1);

        assertThat(leaks.total()).isEqualTo(2);
        assertThat(leaks.shown()).hasSize(1);
    }

    @Test
    void hasNoUsualMoveWhereEveryGameEnded() {
        games(5, alice, bob, "0-1", "1. e4 e5");  // Alice resigned each time, before her second move
        games(5, alice, bob, "1-0", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();

        assertThat(repository.leaksOf("Alice_Test", 20).shown().get(0).usualMove()).isNull();
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheirName() {
        games(5, alice, bob, "0-1", "1. e4 e5");
        games(5, alice, bob, "1-0", "1. d4 d5");
        new PositionResultsRefresher(jdbc).refresh();

        assertThat(repository.leaksOf("alice_test", 20).total()).isEqualTo(1);
    }

    @Test
    void hasNoLeaksForSomeoneNeverImported() {
        games(5, alice, bob, "0-1", "1. e4 e5");
        new PositionResultsRefresher(jdbc).refresh();

        assertThat(repository.leaksOf("bob_test", 20).shown()).isEmpty();
    }

    // --- filters (#27) ---

    @Test
    void findsLeaksWithinTheChosenTimeControlAgainstThatTimeControlsScore() {
        // Blitz: lost every 1.e4 e5, won every 1.d4 d5 (50% overall).
        // Rapid: the other way round. Across both, each line scores 50%: no leak.
        games(5, alice, bob, "0-1", "1. e4 e5", "blitz");
        games(5, alice, bob, "1-0", "1. d4 d5", "blitz");
        games(5, alice, bob, "1-0", "1. e4 e5", "rapid");
        games(5, alice, bob, "0-1", "1. d4 d5", "rapid");
        new PositionResultsRefresher(jdbc).refresh();

        assertThat(repository.leaksOf("Alice_Test", 20).total()).isZero();
        assertThat(repository.leaksOf("Alice_Test", 20, new Filters("blitz", null, null, null)).shown())
                .extracting(leak -> leak.line().steps().get(0).san()).containsExactly("e4");
        assertThat(repository.leaksOf("Alice_Test", 20, new Filters("rapid", null, null, null)).shown())
                .extracting(leak -> leak.line().steps().get(0).san()).containsExactly("d4");
    }

    @Test
    void findsLeaksWithJustTheChosenColour() {
        games(5, alice, bob, "0-1", "1. e4 e5");  // a leak as White
        games(5, alice, bob, "1-0", "1. d4 d5");

        new PositionResultsRefresher(jdbc).refresh();

        assertThat(repository.leaksOf("Alice_Test", 20, new Filters(null, "white", null, null)).total()).isEqualTo(1);
        assertThat(repository.leaksOf("Alice_Test", 20, new Filters(null, "black", null, null)).total()).isZero();
    }

    private void games(int count, long white, long black, String result, String moves, String timeClass) {
        for (int i = 0; i < count; i++) {
            Map<String, Object> game = TestData.aGame(white, black);
            game.put("result", result);
            game.put("time_class", timeClass);
            data.insertMoves(data.insertGame(game), TestMoves.of(moves));
        }
    }

    private void games(int count, long white, long black, String result, String moves) {
        for (int i = 0; i < count; i++) {
            Map<String, Object> game = TestData.aGame(white, black);
            game.put("result", result);
            data.insertMoves(data.insertGame(game), TestMoves.of(moves));
        }
    }
}

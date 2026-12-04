package io.github.kalpkj.chessinsights.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.kalpkj.chessinsights.chesscom.ChessComGame;
import io.github.kalpkj.chessinsights.chesscom.ChessComPlayer;
import io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException;
import io.github.kalpkj.chessinsights.games.NewGame;
import io.github.kalpkj.chessinsights.games.NewPlayer;

/**
 * Unit tests for the import service: a stub Chess.com, the real PGN reader,
 * and a fake repository. No network, no database.
 */
class GameImportServiceTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OCTOBER = YearMonth.of(2026, 10);
    private static final ChessComPlayer ALICE = player("aaaaaaaa-0000-4000-8000-000000000001", "alice_test", 1510);
    private static final ChessComPlayer BOB = player("bbbbbbbb-0000-4000-8000-000000000002", "bob_test", 1490);
    private static final String SCHOLARS_MATE = "[Event \"Live Chess\"]\n\n1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0";

    private static final Instant NOW = Instant.parse("2026-12-02T20:30:00Z");

    private final FakeGameRepository repository = new FakeGameRepository();
    private final FakeImportedPlayerRepository importedPlayers = new FakeImportedPlayerRepository();
    private final RecordingEventPublisher events = new RecordingEventPublisher();

    // --- importing ---

    @Test
    void importsEveryGameFromEveryMonth() {
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(SEPTEMBER, game(1, "win", "resigned"))
                .with(OCTOBER, game(2, "resigned", "win"), game(3, "agreed", "agreed"));

        ImportSummary summary = service(chessCom).importGames("alice_test");

        assertThat(summary.added()).isEqualTo(3);
        assertThat(repository.saved()).hasSize(3);
    }

    @Test
    void copiesTheGamesFactsAndMoves() {
        ChessComGame game = game(1, "win", "checkmated");
        StubChessComClient chessCom = new StubChessComClient("alice_test").with(OCTOBER, game);

        service(chessCom).importGames("alice_test");

        NewGame saved = repository.saved(game.uuid());
        assertThat(saved.url()).isEqualTo(game.url());
        assertThat(saved.white()).isEqualTo(new NewPlayer(ALICE.uuid(), "alice_test"));
        assertThat(saved.black()).isEqualTo(new NewPlayer(BOB.uuid(), "bob_test"));
        assertThat(saved.whiteRating()).isEqualTo(1510);
        assertThat(saved.blackRating()).isEqualTo(1490);
        assertThat(saved.timeClass()).isEqualTo("blitz");
        assertThat(saved.timeControl()).isEqualTo("180+2");
        assertThat(saved.rated()).isTrue();
        assertThat(saved.endedAt()).isEqualTo(game.endedAt());
        assertThat(saved.pgn()).isEqualTo(SCHOLARS_MATE);
        assertThat(saved.moves()).extracting(m -> m.san())
                .containsExactly("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#");
    }

    @ParameterizedTest(name = "White {0}, Black {1} -> {2} by {3}")
    @CsvSource({
            "win,        checkmated,         1-0,     checkmate",
            "win,        resigned,           1-0,     resignation",
            "win,        timeout,            1-0,     timeout",
            "win,        abandoned,          1-0,     abandonment",
            "checkmated, win,                0-1,     checkmate",
            "resigned,   win,                0-1,     resignation",
            "agreed,     agreed,             1/2-1/2, agreement",
            "repetition, repetition,         1/2-1/2, repetition",
            "stalemate,  stalemate,          1/2-1/2, stalemate",
            "insufficient, insufficient,     1/2-1/2, insufficient_material",
            "50move,     50move,             1/2-1/2, fifty_move_rule",
            "timevsinsufficient, timevsinsufficient, 1/2-1/2, timeout_vs_insufficient_material",
    })
    void translatesChessComsResultCodesIntoTheDatabasesTerms(String white, String black, String result, String endedBy) {
        ChessComGame game = game(1, white, black);
        StubChessComClient chessCom = new StubChessComClient("alice_test").with(OCTOBER, game);

        service(chessCom).importGames("alice_test");

        NewGame saved = repository.saved(game.uuid());
        assertThat(saved.result()).isEqualTo(result);
        assertThat(saved.endedBy()).isEqualTo(endedBy);
    }

    // --- what's skipped ---

    @Test
    void skipsAbortedGames() {
        // Chess.com's PGN calls an aborted game a draw; only the result codes say "aborted".
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(OCTOBER, game(1, "aborted", "aborted"), game(2, "win", "resigned"));

        ImportSummary summary = service(chessCom).importGames("alice_test");

        assertThat(summary.skipped()).isEqualTo(1);
        assertThat(summary.added()).isEqualTo(1);
    }

    @Test
    void skipsChessVariants() {
        ChessComGame chess960 = withRules(game(1, "win", "resigned"), "chess960");
        StubChessComClient chessCom = new StubChessComClient("alice_test").with(OCTOBER, chess960);

        ImportSummary summary = service(chessCom).importGames("alice_test");

        assertThat(summary.skipped()).isEqualTo(1);
        assertThat(repository.saved()).isEmpty();
    }

    // --- what fails, without stopping the import ---

    @Test
    void keepsGoingAfterAGameItCannotRead() {
        ChessComGame broken = withPgn(game(2, "win", "resigned"), "1. e4 e5 2. Ke3 1-0");
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(OCTOBER, game(1, "win", "resigned"), broken, game(3, "agreed", "agreed"));

        ImportSummary summary = service(chessCom).importGames("alice_test");

        assertThat(summary.added()).isEqualTo(2);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.failures()).singleElement().satisfies(f -> {
            assertThat(f.url()).isEqualTo(broken.url());
            assertThat(f.reason()).contains("Ke3");
        });
    }

    @Test
    void countsAGameWithAResultItDoesNotKnowAsFailed() {
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(OCTOBER, game(1, "win", "something-new"));

        ImportSummary summary = service(chessCom).importGames("alice_test");

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.failures().get(0).reason()).contains("something-new");
        assertThat(repository.saved()).isEmpty();
    }

    // --- importing again ---

    @Test
    void importingAgainAddsOnlyNewGames() {
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(OCTOBER, game(1, "win", "resigned"), game(2, "agreed", "agreed"));
        GameImportService service = service(chessCom);
        service.importGames("alice_test");

        chessCom.with(OCTOBER, game(3, "resigned", "win"));
        ImportSummary again = service.importGames("alice_test");

        assertThat(again.added()).isEqualTo(1);
        assertThat(again.alreadyStored()).isEqualTo(2);
        assertThat(repository.saved()).hasSize(3);
    }

    // --- remembering whose games were imported ---

    @Test
    void remembersWhoseGamesWereImportedAndWhen() {
        StubChessComClient chessCom = new StubChessComClient("alice_test").with(OCTOBER, game(1, "win", "resigned"));

        service(chessCom).importGames("alice_test");

        // Alice, not her opponent Bob, at the time the (fixed) clock says.
        assertThat(importedPlayers.imports()).containsOnlyKeys(ALICE.uuid());
        assertThat(importedPlayers.imports().get(ALICE.uuid())).containsExactly(NOW, NOW);
    }

    @Test
    void recognisesThePlayerWhateverTheCaseTheirNameWasTypedIn() {
        StubChessComClient chessCom = new StubChessComClient("alice_test").with(OCTOBER, game(1, "win", "resigned"));

        service(chessCom).importGames("ALICE_TEST");

        assertThat(importedPlayers.imports()).containsOnlyKeys(ALICE.uuid());
    }

    @Test
    void remembersAPlayerWhoseGamesWereAllStoredBefore() {
        StubChessComClient chessCom = new StubChessComClient("alice_test").with(OCTOBER, game(1, "win", "resigned"));
        service(chessCom).importGames("alice_test");

        ImportSummary again = service(chessCom).importGames("alice_test");

        assertThat(again.added()).isZero();
        assertThat(importedPlayers.imports()).containsOnlyKeys(ALICE.uuid());
    }

    @Test
    void remembersNobodyWhenThereAreNoGames() {
        service(new StubChessComClient("alice_test")).importGames("alice_test");

        assertThat(importedPlayers.imports()).isEmpty();
    }

    // --- players ---

    @Test
    void importsNothingForAPlayerWithNoGames() {
        ImportSummary summary = service(new StubChessComClient("alice_test")).importGames("alice_test");

        assertThat(summary).isEqualTo(new ImportSummary(0, 0, 0, java.util.List.of()));
    }

    @Test
    void announcesThatGamesWereAddedOnceTheyAreSaved() {
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(OCTOBER, game(1, "win", "resigned"), game(2, "resigned", "win"));

        service(chessCom).importGames("alice_test");

        assertThat(events.published()).containsExactly(new GamesImported("alice_test", 2));
    }

    @Test
    void announcesNothingWhenNoGameWasAdded() {
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(OCTOBER, game(1, "win", "resigned"));
        service(chessCom).importGames("alice_test");
        events.clear();

        service(chessCom).importGames("alice_test");  // the same game again

        assertThat(events.published()).isEmpty();
    }

    @Test
    void tellsItsListenerEachMonthAndEachGameAsItGoes() {
        StubChessComClient chessCom = new StubChessComClient("alice_test")
                .with(SEPTEMBER, game(1, "win", "resigned"))
                .with(OCTOBER, game(2, "resigned", "win"));
        service(chessCom).importGames("alice_test");          // both stored now
        chessCom.with(OCTOBER, game(3, "agreed", "agreed"));  // one new game in October
        List<String> heard = new ArrayList<>();

        service(chessCom).importGames("alice_test", new ImportListener() {
            @Override
            public void monthStarted(YearMonth month, int number, int of) {
                heard.add(month + " " + number + "/" + of);
            }

            @Override
            public void gameSaved(boolean added) {
                heard.add(added ? "added" : "already stored");
            }
        });

        assertThat(heard).containsExactly(
                "2026-09 1/2", "already stored",
                "2026-10 2/2", "already stored", "added");
    }

    @Test
    void reportsAPlayerWhoDoesNotExist() {
        GameImportService service = service(new StubChessComClient("alice_test"));

        assertThatThrownBy(() -> service.importGames("nobody_test"))
                .isInstanceOf(ChessComPlayerNotFoundException.class);
    }

    // --- helpers ---

    private GameImportService service(StubChessComClient chessCom) {
        return new GameImportService(chessCom, new ChesslibPgnReader(), repository, importedPlayers,
                Clock.fixed(NOW, ZoneOffset.UTC), events);
    }

    private static ChessComPlayer player(String uuid, String username, int rating) {
        return new ChessComPlayer(UUID.fromString(uuid), username, rating, "");
    }

    /** A rated blitz game between Alice (White) and Bob, with the given result codes. */
    private static ChessComGame game(int number, String whiteResult, String blackResult) {
        return new ChessComGame(
                UUID.fromString("0b1c2d3e-0000-4000-8000-%012d".formatted(number)),
                "https://www.chess.com/game/live/" + number,
                SCHOLARS_MATE, "180+2", "blitz", "chess", true,
                Instant.ofEpochSecond(1_791_000_000L + number),
                new ChessComPlayer(ALICE.uuid(), ALICE.username(), ALICE.rating(), whiteResult),
                new ChessComPlayer(BOB.uuid(), BOB.username(), BOB.rating(), blackResult));
    }

    private static ChessComGame withRules(ChessComGame g, String rules) {
        return new ChessComGame(g.uuid(), g.url(), g.pgn(), g.timeControl(), g.timeClass(), rules, g.rated(),
                g.endedAt(), g.white(), g.black());
    }

    private static ChessComGame withPgn(ChessComGame g, String pgn) {
        return new ChessComGame(g.uuid(), g.url(), pgn, g.timeControl(), g.timeClass(), g.rules(), g.rated(),
                g.endedAt(), g.white(), g.black());
    }
}

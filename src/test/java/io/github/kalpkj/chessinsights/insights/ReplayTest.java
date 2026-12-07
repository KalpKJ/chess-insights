package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

/** One game, ready to step through. Plain unit tests. */
class ReplayTest {

    private static final String AFTER_E4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -";
    private static final String AFTER_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    private static final Replay GAME = new Replay(7, "https://www.chess.com/game/live/7",
            Instant.parse("2026-10-02T22:05:06Z"), "blitz", "1-0", "resignation",
            "Alice_Test", 1500, "bob_test", 1480, "white",
            List.of(new ReplayMove(1, "e4", "e2e4", AFTER_E4), new ReplayMove(2, "e5", "e7e5", AFTER_E5)));

    @Test
    void startsFromTheStartingPosition() {
        assertThat(GAME.fenAt(0)).isEqualTo(Line.START);
        assertThat(GAME.fenAt(2)).isEqualTo(AFTER_E5);
        assertThat(GAME.lastMoveAt(0)).isNull();
        assertThat(GAME.lastMoveAt(1).uci()).isEqualTo("e2e4");
    }

    @Test
    void keepsAPlyInsideTheGame() {
        assertThat(GAME.clamp(-3)).isZero();
        assertThat(GAME.clamp(1)).isEqualTo(1);
        assertThat(GAME.clamp(99)).isEqualTo(2);
        assertThat(GAME.lastPly()).isEqualTo(2);
    }

    @Test
    void describesEachPositionForScreenReaders() {
        assertThat(GAME.describe(0)).isEqualTo("The starting position. White to move.");
        assertThat(GAME.describe(1)).isEqualTo("After 1. e4. Black to move.");
        assertThat(GAME.describe(2)).isEqualTo("After 1... e5. White to move.");
    }

    @Test
    void saysTheResultFromThePlayersSide() {
        assertThat(GAME.outcome()).isEqualTo("win");
        assertThat(new Replay(7, "u", GAME.endedAt(), "blitz", "1-0", "resignation",
                "bob_test", 1480, "Alice_Test", 1500, "black", List.of()).outcome()).isEqualTo("loss");
    }
}
